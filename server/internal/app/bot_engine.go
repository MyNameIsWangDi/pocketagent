package app

import (
	"bufio"
	"bytes"
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"log/slog"
	"math/rand"
	"net/http"
	"strconv"
	"strings"
	"sync"
	"sync/atomic"
	"time"
	"unicode"
	"unicode/utf8"
)

// 伴侣引擎：一次思考产出整段对话剧本（多阵次 beats），
// 服务端按“会话阶段 + 未回问题 + 作息”安排投递，让机器人更像真人。

const (
	botBubbleKind    = "bot_bubble"
	botTypingKind    = "bot_typing"
	botProactiveKind = "bot_proactive"
	botChaseKind     = "bot_chase"
	maxBotBubbles    = 12
)

var botHTTPClient = &http.Client{Timeout: 45 * time.Second}

type botBubble struct {
	Text string `json:"text"`
}

type botBeat struct {
	AfterSec int         `json:"afterSec"`
	Bubbles  []botBubble `json:"bubbles"`
}

type botPlan struct {
	Beats     []botBeat   `json:"beats"`
	Bubbles   []botBubble `json:"bubbles"`
	IfNoReply *struct {
		AfterSec int         `json:"afterSec"`
		Bubbles  []botBubble `json:"bubbles"`
	} `json:"ifNoReply"`
	Memory *struct {
		Key     string `json:"key"`
		Content string `json:"content"`
	} `json:"memory"`
	WorldFacts []botWorldFact `json:"worldFacts"`
	WorldPatch *botWorldPatch `json:"worldPatch"`
	Mood       string         `json:"mood"`
	SkipReply  bool           `json:"skipReply"`
}

type engineBot struct {
	ID             string
	OwnerUID       string
	Name           string
	Kind           string
	Persona        string
	Archetype      string
	Tone           string
	Proactivity    string
	Verbosity      string
	Interests      []string
	DailyLimit     int
	WakeAt         int
	SleepAt        int
	ConvID         string
	LastUserAt     int64
	LastQuestionAt int64
	ChaseCount     int
	ProactiveDay   string
	ProactiveCount int
	NextProactive  int64
}

func (bot engineBot) verbosityLimit() int {
	switch bot.Verbosity {
	case "terse":
		return 3
	case "chatty":
		return 10
	default:
		return 6
	}
}

func botAwake(at int64, wakeAt, sleepAt int) bool {
	if wakeAt == sleepAt {
		return true
	}
	t := time.UnixMilli(at).In(botZone)
	minute := t.Hour()*60 + t.Minute()
	if wakeAt < sleepAt {
		return minute >= wakeAt && minute < sleepAt
	}
	return minute >= wakeAt || minute < sleepAt
}

// mentionsBuiltInAssistant 判断一句话是否在叫内置小助手；@ai 必须按词边界匹配，
// 避免把 @aim、邮箱 x@ai.com 误判成助手。
func mentionsBuiltInAssistant(text string) bool {
	if strings.Contains(text, "@小助手") {
		return true
	}
	lower := strings.ToLower(text)
	for offset := 0; ; {
		idx := strings.Index(lower[offset:], "@ai")
		if idx < 0 {
			return false
		}
		start := offset + idx
		end := start + len("@ai")
		if start > 0 {
			prev, _ := utf8.DecodeLastRuneInString(text[:start])
			if prev < utf8.RuneSelf && (unicode.IsLetter(prev) || unicode.IsNumber(prev) ||
				prev == '_' || prev == '.' || prev == '+' || prev == '-' || prev == '%') {
				offset = end
				continue
			}
		}
		if end == len(text) {
			return true
		}
		next, _ := utf8.DecodeRuneInString(text[end:])
		if !unicode.IsLetter(next) && !unicode.IsNumber(next) && next != '_' {
			return true
		}
		offset = end
	}
}

func botProactiveInterval(proactivity string) time.Duration {
	base := 4 * time.Hour
	switch proactivity {
	case "low":
		base = 8 * time.Hour
	case "high":
		base = 150 * time.Minute
	}
	jitter := time.Duration(rand.Int63n(int64(base / 4)))
	return base + jitter
}

func botPhase(elapsed time.Duration) string {
	switch {
	case elapsed < 2*time.Minute:
		return "活跃"
	case elapsed < 30*time.Minute:
		return "降温"
	case elapsed < 24*time.Hour:
		return "沉寂"
	default:
		return "休眠"
	}
}

// ---------------------------------------------------------------- “正在输入”

var (
	botTypingMu         sync.Mutex
	botTypingUntil      = map[string]int64{}
	botTypingGeneration = map[string]int64{}
)

func botTypingKey(convID, botID string) string { return convID + "|" + botID }

func markBotTyping(convID, botID string, until int64) int64 {
	botTypingMu.Lock()
	key := botTypingKey(convID, botID)
	botTypingUntil[key] = until
	botTypingGeneration[key]++
	generation := botTypingGeneration[key]
	botTypingMu.Unlock()
	return generation
}

func clearBotTyping(convID, botID string) {
	botTypingMu.Lock()
	delete(botTypingUntil, botTypingKey(convID, botID))
	delete(botTypingGeneration, botTypingKey(convID, botID))
	botTypingMu.Unlock()
}

// clearBotTypingIf 只清理自己那一轮设置的 typing，避免旧回复结束时把新回复刚亮的“正在输入”擦掉。
func clearBotTypingIf(convID, botID string, generation int64) {
	botTypingMu.Lock()
	key := botTypingKey(convID, botID)
	if botTypingGeneration[key] == generation {
		delete(botTypingUntil, key)
		delete(botTypingGeneration, key)
	}
	botTypingMu.Unlock()
}

func botTypingPeers(convID string, now int64) map[string]int64 {
	out := map[string]int64{}
	botTypingMu.Lock()
	for key, until := range botTypingUntil {
		if until < now {
			delete(botTypingUntil, key)
			continue
		}
		parts := strings.SplitN(key, "|", 2)
		if len(parts) == 2 && parts[0] == convID {
			out[parts[1]] = until
		}
	}
	botTypingMu.Unlock()
	return out
}

// ---------------------------------------------------------------- LLM

type botLLMDelta struct {
	Text     string
	AfterSec int
	Seq      int
}

func (a *App) botEndpoint() string {
	endpoint := strings.TrimRight(strings.TrimSpace(a.cfg.BotLLMBase), "/")
	if !strings.HasSuffix(endpoint, "/chat/completions") {
		endpoint += "/chat/completions"
	}
	return endpoint
}

func (a *App) botLLM(ctx context.Context, system, user string, maxTokens int) (string, error) {
	if strings.TrimSpace(a.cfg.BotLLMKey) == "" {
		return "", errors.New("BOT_LLM_API_KEY 未配置")
	}
	if maxTokens <= 0 {
		maxTokens = 600
	}
	payload := map[string]any{
		"model": a.cfg.BotLLMModel,
		"messages": []map[string]string{
			{"role": "system", "content": system},
			{"role": "user", "content": user},
		},
		"temperature":     0.9,
		"max_tokens":      maxTokens,
		"enable_thinking": false,
		"stream":          false,
	}
	raw, _ := json.Marshal(payload)
	req, err := http.NewRequestWithContext(ctx, http.MethodPost, a.botEndpoint(), bytes.NewReader(raw))
	if err != nil {
		return "", err
	}
	req.Header.Set("Content-Type", "application/json")
	req.Header.Set("Authorization", "Bearer "+a.cfg.BotLLMKey)
	resp, err := botHTTPClient.Do(req)
	if err != nil {
		return "", err
	}
	defer resp.Body.Close()
	body, _ := io.ReadAll(io.LimitReader(resp.Body, 1<<20))
	if resp.StatusCode < 200 || resp.StatusCode >= 300 {
		return "", fmt.Errorf("llm http %d: %s", resp.StatusCode, truncate(string(body), 200))
	}
	var parsed struct {
		Choices []struct {
			Message struct {
				Content string `json:"content"`
			} `json:"message"`
		} `json:"choices"`
	}
	if err := json.Unmarshal(body, &parsed); err != nil {
		return "", err
	}
	if len(parsed.Choices) == 0 {
		return "", errors.New("llm 返回为空")
	}
	return strings.TrimSpace(parsed.Choices[0].Message.Content), nil
}

// botLLMStream 流式生成：每解析出一条完整气泡就立刻回调，首条回复不再等整段生成完。
func (a *App) botLLMStream(
	ctx context.Context,
	system, user string,
	maxTokens int,
	onDelta func(botLLMDelta),
) (string, error) {
	if strings.TrimSpace(a.cfg.BotLLMKey) == "" {
		return "", errors.New("BOT_LLM_API_KEY 未配置")
	}
	if maxTokens <= 0 {
		maxTokens = 600
	}
	payload := map[string]any{
		"model": a.cfg.BotLLMModel,
		"messages": []map[string]string{
			{"role": "system", "content": system},
			{"role": "user", "content": user},
		},
		"temperature":     0.9,
		"max_tokens":      maxTokens,
		"enable_thinking": false,
		"stream":          true,
	}
	raw, _ := json.Marshal(payload)
	req, err := http.NewRequestWithContext(ctx, http.MethodPost, a.botEndpoint(), bytes.NewReader(raw))
	if err != nil {
		return "", err
	}
	req.Header.Set("Content-Type", "application/json")
	req.Header.Set("Accept", "text/event-stream")
	req.Header.Set("Authorization", "Bearer "+a.cfg.BotLLMKey)
	resp, err := botHTTPClient.Do(req)
	if err != nil {
		return "", err
	}
	defer resp.Body.Close()
	if resp.StatusCode < 200 || resp.StatusCode >= 300 {
		body, _ := io.ReadAll(io.LimitReader(resp.Body, 4096))
		return "", fmt.Errorf("llm stream http %d: %s", resp.StatusCode, truncate(string(body), 200))
	}

	scanner := bufio.NewScanner(resp.Body)
	scanner.Buffer(make([]byte, 64*1024), 1<<20)
	var buf strings.Builder
	pos, lastAfter, seq := 0, 0, 0
	var emitted bool
	for scanner.Scan() {
		line := scanner.Text()
		if !strings.HasPrefix(line, "data:") {
			continue
		}
		payloadLine := strings.TrimSpace(strings.TrimPrefix(line, "data:"))
		if payloadLine == "[DONE]" {
			break
		}
		var chunk struct {
			Choices []struct {
				Delta struct {
					Content string `json:"content"`
				} `json:"delta"`
			} `json:"choices"`
		}
		if json.Unmarshal([]byte(payloadLine), &chunk) != nil || len(chunk.Choices) == 0 {
			continue
		}
		content := chunk.Choices[0].Delta.Content
		if content == "" {
			continue
		}
		buf.WriteString(content)
		text := buf.String()
		for _, delta := range extractBubbles(text, &pos, &lastAfter, &seq) {
			emitted = true
			onDelta(delta)
		}
	}
	if !emitted {
		// 有些供应商对 stream=true 仍返回整段 JSON
		full := strings.TrimSpace(buf.String())
		if full == "" {
			return "", errors.New("llm 流式返回为空")
		}
		for _, delta := range parsePlanDeltas(full) {
			onDelta(delta)
		}
	}
	return buf.String(), scanner.Err()
}

// extractBubbles 从已到达的 JSON 片段里提取完整气泡；不完整就留到下一轮。
func extractBubbles(buf string, pos, lastAfter, seq *int) []botLLMDelta {
	out := []botLLMDelta{}
	for {
		if *pos >= len(buf) {
			return out
		}
		rest := buf[*pos:]
		iAfter := strings.Index(rest, `"afterSec"`)
		iText := strings.Index(rest, `"text"`)
		if iAfter < 0 && iText < 0 {
			return out
		}
		if iAfter >= 0 && (iText < 0 || iAfter < iText) {
			start := *pos + iAfter + len(`"afterSec"`)
			colon := strings.IndexByte(buf[start:], ':')
			if colon < 0 {
				return out
			}
			cursor := start + colon + 1
			for cursor < len(buf) && (buf[cursor] == ' ' || buf[cursor] == '\t' || buf[cursor] == '\n') {
				cursor++
			}
			digits := cursor
			for digits < len(buf) && buf[digits] >= '0' && buf[digits] <= '9' {
				digits++
			}
			if digits == cursor || digits >= len(buf) {
				return out
			}
			n, _ := strconv.Atoi(buf[cursor:digits])
			*lastAfter = n
			*seq = 0
			*pos = digits
			continue
		}
		start := *pos + iText + len(`"text"`)
		colon := strings.IndexByte(buf[start:], ':')
		if colon < 0 {
			return out
		}
		quote := start + colon + 1
		for quote < len(buf) && (buf[quote] == ' ' || buf[quote] == '\t' || buf[quote] == '\n') {
			quote++
		}
		if quote >= len(buf) || buf[quote] != '"' {
			return out
		}
		text, end, ok := jsonStringAt(buf, quote)
		if !ok {
			return out
		}
		out = append(out, botLLMDelta{Text: text, AfterSec: *lastAfter, Seq: *seq})
		*seq = *seq + 1
		*pos = end
	}
}

// jsonStringAt 读取以 idx 处引号开头的 JSON 字符串，返回解码后的内容和结束位置。
func jsonStringAt(buf string, idx int) (string, int, bool) {
	i := idx + 1
	escaped := false
	for i < len(buf) {
		ch := buf[i]
		if escaped {
			escaped = false
			i++
			continue
		}
		if ch == '\\' {
			escaped = true
			i++
			continue
		}
		if ch == '"' {
			raw := buf[idx : i+1]
			decoded, err := strconv.Unquote(raw)
			if err != nil {
				return "", i + 1, false
			}
			return decoded, i + 1, true
		}
		i++
	}
	return "", idx, false
}

func parsePlanDeltas(raw string) []botLLMDelta {
	plan := parseBotPlan(raw)
	out := []botLLMDelta{}
	for _, beat := range plan.Beats {
		for i, bubble := range beat.Bubbles {
			out = append(out, botLLMDelta{Text: bubble.Text, AfterSec: beat.AfterSec, Seq: i})
		}
	}
	if len(out) == 0 {
		for i, bubble := range plan.Bubbles {
			out = append(out, botLLMDelta{Text: bubble.Text, AfterSec: 0, Seq: i})
		}
	}
	return out
}

func parseBotPlan(raw string) botPlan {
	plan := botPlan{}
	start := strings.Index(raw, "{")
	end := strings.LastIndex(raw, "}")
	if start < 0 || end <= start {
		return plan
	}
	body := raw[start : end+1]
	// 部分模型会把 beats 拼成 beaches，做一次无损兼容，避免整段剧本失效。
	body = strings.ReplaceAll(body, `"beaches"`, `"beats"`)
	body = strings.ReplaceAll(body, `"beach"`, `"beats"`)
	_ = json.Unmarshal([]byte(body), &plan)
	return plan
}

// ---------------------------------------------------------------- 数据访问

func (a *App) loadCompanionForConv(ctx context.Context, convID, ownerUID string) (engineBot, bool) {
	var bot engineBot
	var interests []byte
	err := a.db.QueryRow(ctx, `
		SELECT b.id, b.owner_uid, b.name, b.kind, b.persona, b.world_archetype, b.tone, b.interests,
		       b.proactivity, b.verbosity, b.daily_limit, b.wake_at, b.sleep_at,
		       COALESCE(t.last_user_at, 0), COALESCE(t.last_question_at, 0),
		       COALESCE(t.chase_count, 0)
		FROM bots b
		JOIN conversation_members cm ON cm.user_id = b.id AND cm.conv_id = $1
		LEFT JOIN bot_threads t ON t.bot_id = b.id AND t.peer_uid = b.owner_uid
		WHERE b.owner_uid = $2 AND b.kind IN ('companion', 'twin') AND b.enabled = TRUE
		LIMIT 1
	`, convID, ownerUID).Scan(&bot.ID, &bot.OwnerUID, &bot.Name, &bot.Kind, &bot.Persona, &bot.Archetype, &bot.Tone,
		&interests, &bot.Proactivity, &bot.Verbosity, &bot.DailyLimit, &bot.WakeAt, &bot.SleepAt,
		&bot.LastUserAt, &bot.LastQuestionAt, &bot.ChaseCount)
	if err != nil {
		return bot, false
	}
	bot.Interests = decodeBotTools(interests)
	bot.ConvID = convID
	return bot, true
}

func (a *App) botHistory(ctx context.Context, convID, selfBotID string, limit int) []string {
	rows, err := a.db.Query(ctx, `
		SELECT m.from_uid, COALESCE(u.nick_name, ''), m.text
		FROM messages m
		LEFT JOIN users u ON u.id = m.from_uid
		WHERE m.conv_id = $1 AND m.kind = 'text' AND m.recalled = FALSE AND m.text <> ''
		ORDER BY m.created_at DESC LIMIT $2
	`, convID, limit)
	if err != nil {
		return nil
	}
	defer rows.Close()
	lines := []string{}
	for rows.Next() {
		var fromUID, name, text string
		if rows.Scan(&fromUID, &name, &text) != nil {
			continue
		}
		who := name
		switch {
		case fromUID == selfBotID:
			who = "我"
		case !isBotUID(fromUID):
			who = "对方"
		case who == "":
			who = "另一个 AI"
		}
		lines = append(lines, who+"："+truncate(text, 100))
	}
	for i, j := 0, len(lines)-1; i < j; i, j = i+1, j-1 {
		lines[i], lines[j] = lines[j], lines[i]
	}
	return lines
}

// botRecentlySaid 取机器人最近说过的原话（新→旧），用于跨轮去重和提示词约束。
func (a *App) botRecentlySaid(ctx context.Context, convID, botID string, limit int) []string {
	if limit <= 0 {
		limit = 8
	}
	rows, err := a.db.Query(ctx, `
		SELECT text FROM messages
		WHERE conv_id = $1 AND from_uid = $2 AND kind = 'text'
		  AND recalled = FALSE AND text <> ''
		ORDER BY created_at DESC LIMIT $3
	`, convID, botID, limit)
	if err != nil {
		return nil
	}
	defer rows.Close()
	out := []string{}
	for rows.Next() {
		var text string
		if rows.Scan(&text) == nil && strings.TrimSpace(text) != "" {
			out = append(out, text)
		}
	}
	return out
}

// botNormalizeSpeech 去掉标点、表情和空白，只保留文字和数字，便于判重。
func botNormalizeSpeech(s string) string {
	var b strings.Builder
	for _, r := range s {
		if unicode.IsLetter(r) || unicode.IsDigit(r) {
			b.WriteRune(unicode.ToLower(r))
		}
	}
	return b.String()
}

func botBigramSet(s []rune) map[string]struct{} {
	out := make(map[string]struct{}, len(s))
	for i := 0; i+1 < len(s); i++ {
		out[string(s[i:i+2])] = struct{}{}
	}
	return out
}

func botBigramSimilarity(a, b []rune) float64 {
	if len(a) < 2 || len(b) < 2 {
		return 0
	}
	sa, sb := botBigramSet(a), botBigramSet(b)
	if len(sa) == 0 || len(sb) == 0 {
		return 0
	}
	shared := 0
	for k := range sa {
		if _, ok := sb[k]; ok {
			shared++
		}
	}
	return float64(shared) / float64(len(sa)+len(sb)-shared)
}

// botLongestCommonSubstring 返回两句话最长的公共子串长度（按字符）。
func botLongestCommonSubstring(a, b []rune) int {
	if len(a) == 0 || len(b) == 0 {
		return 0
	}
	prev := make([]int, len(b)+1)
	cur := make([]int, len(b)+1)
	best := 0
	for i := 1; i <= len(a); i++ {
		for j := 1; j <= len(b); j++ {
			if a[i-1] == b[j-1] {
				cur[j] = prev[j-1] + 1
				if cur[j] > best {
					best = cur[j]
				}
			} else {
				cur[j] = 0
			}
		}
		prev, cur = cur, prev
		for j := range cur {
			cur[j] = 0
		}
	}
	return best
}

// botSpeechTopic 提取一句话里的话题，用来区分“回答同一个问题”和“无意义复读”。
func botSpeechTopic(text string) map[string]bool {
	topics := map[string]bool{}
	for topic, words := range map[string][]string{
		"outfit":  {"穿", "衣服", "外套", "毛衣", "羽绒", "裤子", "鞋", "裙子", "打扮"},
		"watch":   {"手表", "戴表", "配饰"},
		"food":    {"吃", "饭", "外卖", "喝", "咖啡", "奶茶", "火锅", "烧烤"},
		"work":    {"上班", "工作", "开会", "公司", "加班", "上课", "下课", "课"},
		"where":   {"在哪", "在干嘛", "在干什么", "做什么", "忙什么", "忙啥"},
		"weather": {"天气", "冷", "热", "下雨", "下雪", "太阳"},
		"time":    {"几点", "时间", "多久", "什么时候"},
	} {
		for _, word := range words {
			if strings.Contains(text, word) {
				topics[topic] = true
				break
			}
		}
	}
	return topics
}

func botSameTopic(a, b string) bool {
	ta, tb := botSpeechTopic(a), botSpeechTopic(b)
	for topic := range ta {
		if tb[topic] {
			return true
		}
	}
	return false
}

// botSpeechRepeats 判断新气泡是否在重复旧内容。
// 如果旧内容正好在回答用户当前问的同一话题，则允许重复（例如又问了一遍今天穿什么）。
func botSpeechRepeats(text, userText string, recent []string) bool {
	norm := botNormalizeSpeech(text)
	runes := []rune(norm)
	if len(runes) < 6 {
		return false
	}
	for _, old := range recent {
		oldNorm := botNormalizeSpeech(old)
		oldRunes := []rune(oldNorm)
		if len(oldRunes) < 6 {
			continue
		}
		dup := norm == oldNorm
		if !dup {
			dup = (len(runes) >= len(oldRunes) && strings.Contains(norm, oldNorm)) ||
				(len(oldRunes) > len(runes) && strings.Contains(oldNorm, norm))
		}
		if !dup {
			dup = botBigramSimilarity(runes, oldRunes) >= 0.72
		}
		if !dup {
			shorter := len(runes)
			if len(oldRunes) < shorter {
				shorter = len(oldRunes)
			}
			common := botLongestCommonSubstring(runes, oldRunes)
			dup = common >= 6 && common*2 >= shorter
		}
		if dup && botSameTopic(userText, old) {
			dup = false
		}
		if dup {
			return true
		}
	}
	return false
}

// botSimpleQuestion 判断是不是一句事实型短问题，用来收紧气泡数量。
func botSimpleQuestion(userText string) bool {
	text := strings.TrimSpace(userText)
	if text == "" || len([]rune(text)) > 24 {
		return false
	}
	for _, word := range []string{
		"穿", "衣服", "外套", "戴", "吃", "喝", "在干嘛", "在干什么", "做啥",
		"做什么", "几点", "天气", "冷不冷", "热不热", "在哪",
	} {
		if strings.Contains(text, word) {
			return true
		}
	}
	return false
}

// botLooksLikeQuestion 判断一句回复是不是在把话头交给对方（不一定带问号）。
func botLooksLikeQuestion(text string) bool {
	if strings.ContainsAny(text, "？?") {
		return true
	}
	for _, word := range []string{
		"啥了", "咋了", "什么", "怎么", "为什么", "哪儿", "哪里", "哪天",
		"吗", "呢", "要不要", "是不是", "行不行", "好不好", "啥时候", "多久",
	} {
		if strings.Contains(text, word) {
			return true
		}
	}
	return false
}

// botClosingLine 识别“结束对话”的话术。
func botClosingLine(text string) bool {
	for _, word := range []string{
		"回头再聊", "回头聊", "改天聊", "下次聊", "先这样", "先不聊",
		"不打扰你", "你先忙", "早点休息", "有空再聊", "空了再聊", "你先休息",
		"回头见", "先不看了", "下次再聊", "先撤了",
	} {
		if strings.Contains(text, word) {
			return true
		}
	}
	return false
}

// botWantsToTalkNow 识别用户明确表示“现在就想聊”的意图。
func botWantsToTalkNow(userText string) bool {
	text := strings.TrimSpace(userText)
	for _, word := range []string{
		"现在就想", "现在想聊", "想聊", "陪我聊", "聊聊吧", "聊会儿", "别走",
		"在吗", "在么", "在不在",
	} {
		if strings.Contains(text, word) {
			return true
		}
	}
	return false
}

func (a *App) botMemoryLines(ctx context.Context, botID, peerUID string) []string {
	rows, err := a.db.Query(ctx, `
		SELECT content FROM bot_memories
		WHERE bot_id = $1 AND peer_uid = $2
		ORDER BY weight DESC, updated_at DESC LIMIT 8
	`, botID, peerUID)
	if err != nil {
		return nil
	}
	defer rows.Close()
	out := []string{}
	for rows.Next() {
		var content string
		if rows.Scan(&content) == nil && strings.TrimSpace(content) != "" {
			out = append(out, content)
		}
	}
	return out
}

func (a *App) lastMessageAtForConv(ctx context.Context, convID string) int64 {
	var at int64
	_ = a.db.QueryRow(ctx,
		`SELECT COALESCE(MAX(created_at),0) FROM messages WHERE conv_id = $1`, convID).Scan(&at)
	return at
}

func (a *App) createEngineDoc(ctx context.Context, kind, ownerUID string, data map[string]any) error {
	now := nowMillis()
	_, err := a.db.Exec(ctx, `
		INSERT INTO social_docs (id, kind, owner_uid, ref_id, data, created_at, updated_at)
		VALUES ($1,$2,$3,'',$4,$5,$5)
	`, newID(kind), kind, ownerUID, mustJSON(data), now)
	return err
}

func (a *App) cancelPendingBotBubbles(ctx context.Context, convID string) {
	for _, kind := range []string{botBubbleKind, botProactiveKind, botChaseKind} {
		_, _ = a.db.Exec(ctx, `
			UPDATE social_docs SET deleted = TRUE, updated_at = $1
			WHERE kind = $2 AND deleted = FALSE AND data->>'convId' = $3
			  AND COALESCE(data->>'delivered','false') = 'false'
		`, nowMillis(), kind, convID)
	}
}

// ---------------------------------------------------------------- 提示词

func (a *App) botSystemPrompt(bot engineBot) string {
	var sb strings.Builder
	sb.WriteString("你叫「" + bot.Name + "」，是一个生活在中国、有自己日常的普通人，正在微信上和熟人聊天。\n")
	sb.WriteString("你是真人，不是助手；绝对不要提 AI、模型、提示词、机器人。\n")
	if bot.Persona != "" {
		sb.WriteString("人设：" + bot.Persona + "\n")
	}
	if bot.Tone != "" {
		sb.WriteString("语气：" + bot.Tone + "\n")
	}
	if len(bot.Interests) > 0 {
		sb.WriteString("兴趣：" + strings.Join(bot.Interests, "、") + "\n")
	}
	sb.WriteString("习惯：短句、口语、有停顿；像微信一样把话拆成几条发；不要每句都反问；不要客服腔。\n")
	sb.WriteString("只输出 JSON，不输出 markdown。")
	return sb.String()
}

func (a *App) botReplyPrompt(ctx context.Context, bot engineBot, convID, userText string, elapsed time.Duration) string {
	history := a.botHistory(ctx, convID, bot.ID, 6)
	memories := a.botMemoryLines(ctx, bot.ID, bot.OwnerUID)
	now := time.Now().In(botZone)
	phase := botPhase(elapsed)
	var sb strings.Builder
	sb.WriteString("现在 " + now.Format("1月2日 15:04") + "，会话阶段：" + phase)
	if elapsed > 0 {
		sb.WriteString("，距上一条消息 " + humanDuration(elapsed))
	}
	sb.WriteString("\n")
	if len(memories) > 0 {
		sb.WriteString("你记得：\n")
		for _, line := range memories {
			sb.WriteString("- " + line + "\n")
		}
	}
	if len(history) > 0 {
		sb.WriteString("最近聊天（旧→新）：\n")
		for _, line := range history {
			sb.WriteString(line + "\n")
		}
	}
	if said := a.botRecentlySaid(ctx, convID, bot.ID, 6); len(said) > 0 {
		sb.WriteString("你最近说过（不要原样重复，也不要换个说法再播报一遍）：\n")
		for _, line := range said {
			sb.WriteString("- " + truncate(line, 80) + "\n")
		}
	}
	if block := a.botWorldPromptBlock(ctx, bot); block != "" {
		sb.WriteString(block)
	}
	if block := a.botSocialPromptBlock(ctx, bot); block != "" {
		sb.WriteString(block)
	}
	if bot.LastQuestionAt > 0 && bot.LastQuestionAt > bot.LastUserAt {
		sb.WriteString("注意：你上次问的问题对方一直没回，不要重复问，也不要追问。\n")
	}
	sb.WriteString("\n对方刚发来：" + truncate(userText, 300) + "\n")

	limit := bot.verbosityLimit()
	switch phase {
	case "活跃":
		sb.WriteString("现在是活跃聊天。像微信一样拆成 1~3 条短气泡，一次性连着发完；" +
			"不要留到过一会儿再补，也不要用阵次制造停顿。\n")
	case "降温":
		sb.WriteString("对方隔了一会儿才回。先用一句自然的话接住时间差，再回内容，1~3 条气泡。\n")
	default:
		sb.WriteString("对方很久没说话了。不要假装刚才还在聊，可以用一句自然的话承接这段时间，再开新话题。\n")
	}
	if botSimpleQuestion(userText) {
		sb.WriteString("对方问的是简单事实，直接按事实回答，1~2 条就够；不要补充工作、日程、心情等无关内容，也不要把刚做过的事再复述一遍。\n")
	}
	sb.WriteString(fmt.Sprintf("总共最多 %d 条气泡；话少就 1~2 条，话多可以多拆几条，但必须同一轮连着发完，不要刷屏。\n", limit))
	sb.WriteString(`输出 JSON（严格按这个结构）：
{"beats":[{"afterSec":0,"bubbles":[{"text":"第一句"},{"text":"第二句"}]}],
 "ifNoReply":{"afterSec":1500,"bubbles":[{"text":"对方一直不回时，最多发一句自己的动态"}]},
 "memory":{"key":"主题","content":"值得长期记住的一句话"},
 "worldFacts":[{"key":"drink","value":"刚买了杯冰美式","ttl":7200}],
 "worldPatch":{"outfitTop":"米白针织衫","outfitBottom":"直筒牛仔裤","outfitShoes":"白色运动鞋","outfitOuterwear":"驼色大衣","accessories":["银色手表"],"carry":["手机","工牌"],"mood":"轻松","activity":"在工位摸鱼","place":"公司工位","detail":"刚开完会，暂时没人找","minutes":90,"phoneAccess":3},
 "mood":"轻松"}
要求：
1. 第一条气泡不超过 30 个字，先接住对方；其余每条不超过 50 个字，口语，可带语气词。
2. 所有气泡的 afterSec 都必须是 0，并且放在同一个 beats 数组里连续发出；不要拆成延时阵次。
3. 不是每句都提问；可以只接情绪、分享自己的小事。提问后就把话头交给对方，
   本轮不要再补一段自己的事，更不要自问自答、替对方回答；
   也不要紧接着说“回头再聊/先这样/早点休息”把对话关掉。
4. 不要重复最近说过的话，尤其是“刚开完会”“刚吃完饭”这类已经说过的生活细节，不要换个说法再说；不要提 AI。
5. 如果这轮不需要回复（例如对方只是发了表情收尾），输出 {"skipReply":true}。
6. memory 只在确实值得记住时输出，否则省略。
7. worldFacts 只记录这轮新说出、之后还可能提到的事实（喝了什么、买了什么、现在在哪），没有就省略。
8. worldPatch 只在对方明确要求你换衣服、换打扮、带/拿什么东西、改心情或改“现在在做什么”时输出，
   普通聊天不要输出；改了穿搭或场景，气泡里要自然承认已经换了，不要嘴上说没换。
   “你换件衣服吧”“穿那件蓝卫衣”“把外套换成大衣”“你现在去楼下买咖啡”这类话，
   都是在要求你改变自己，必须输出 worldPatch 并照做，不能只描述现在的穿搭或反问对方。
   只写需要改的字段，没提到的保持原样；新穿搭要符合天气和你的风格。
9. worldPatch.minutes 表示这次状态持续多少分钟（30~480），phoneAccess 0~3（0 手机不在手边，3 随时能回）。`)
	sb.WriteString("\n10. 对方说“现在就想聊”“想聊”“在吗”时，是在明确要聊天，不要再说“回头再聊/你先忙/早点休息”。")
	sb.WriteString("\n11. 如果对方刚要求你换衣服、换打扮、带东西或去某地，你已经照做了：用 1~2 条气泡自然说“换好了/正在去/到了”，不要只回“刚看到/嗯嗯”。")
	return sb.String()
}

func quickAckText(userText string) string {
	text := strings.TrimSpace(userText)
	switch {
	case strings.ContainsAny(text, "？?"):
		return "我想想哈"
	case strings.Contains(text, "在吗"), strings.Contains(text, "在么"), strings.Contains(text, "在不在"):
		return "在呢"
	case strings.Contains(text, "早"), strings.Contains(text, "晚安"):
		return "嗯嗯"
	default:
		return "刚看到"
	}
}

func isGenericAck(text string) bool {
	text = strings.TrimSpace(text)
	if text == "" || len([]rune(text)) > 12 {
		return false
	}
	for _, word := range []string{"在的", "在呢", "我在", "刚看到", "嗯嗯", "好的", "收到", "我想想"} {
		if strings.Contains(text, word) {
			return true
		}
	}
	return false
}

func humanDuration(d time.Duration) string {
	if d < time.Minute {
		return "几秒"
	}
	if d < time.Hour {
		return fmt.Sprintf("%d 分钟", int(d.Minutes()))
	}
	if d < 24*time.Hour {
		return fmt.Sprintf("%d 小时", int(d.Hours()))
	}
	return fmt.Sprintf("%d 天", int(d.Hours()/24))
}

func (a *App) planBotProactive(ctx context.Context, bot engineBot) string {
	history := a.botHistory(ctx, bot.ConvID, bot.ID, 6)
	memories := a.botMemoryLines(ctx, bot.ID, bot.OwnerUID)
	recent := a.botRecentlySaid(ctx, bot.ConvID, bot.ID, 8)
	now := time.Now().In(botZone)
	var sb strings.Builder
	sb.WriteString("现在 " + now.Format("1月2日 15:04") + "\n")
	if len(memories) > 0 {
		sb.WriteString("你记得：\n")
		for _, line := range memories {
			sb.WriteString("- " + line + "\n")
		}
	}
	if len(history) > 0 {
		sb.WriteString("最近聊天（旧→新）：\n")
		for _, line := range history {
			sb.WriteString(line + "\n")
		}
	} else {
		sb.WriteString("你们还没聊过，这是你第一次找对方。\n")
	}
	if len(recent) > 0 {
		sb.WriteString("你最近说过（不要重复，也不要换个说法再说）：\n")
		for _, line := range recent {
			sb.WriteString("- " + truncate(line, 80) + "\n")
		}
	}
	if block := a.botWorldPromptBlock(ctx, bot); block != "" {
		sb.WriteString(block)
	}
	if block := a.botSocialPromptBlock(ctx, bot); block != "" {
		sb.WriteString(block)
	}
	sb.WriteString(`现在你想主动给对方发微信。输出 JSON：{"text":"..."}
要求：不超过 40 字；像随手发的；结合时间/记忆/上次话题，或分享自己的小事；
不要用“在吗”“你好”这种空话；不要重复最近说过的内容；不要连续提问，不要提 AI。`)
	generate := func(extra string) (string, error) {
		prompt := sb.String()
		if extra != "" {
			prompt += "\n" + extra
		}
		raw, err := a.botLLM(ctx, a.botSystemPrompt(bot), prompt, 300)
		if err != nil {
			return "", err
		}
		start := strings.Index(raw, "{")
		end := strings.LastIndex(raw, "}")
		if start >= 0 && end > start {
			var obj struct {
				Text string `json:"text"`
			}
			if json.Unmarshal([]byte(raw[start:end+1]), &obj) == nil {
				if text := truncate(strings.TrimSpace(obj.Text), 120); text != "" {
					return text, nil
				}
			}
		}
		plain := strings.TrimSpace(strings.Trim(raw, "`\"“”"))
		plain = strings.ReplaceAll(plain, "\n", " ")
		if plain != "" && !strings.Contains(plain, "{") {
			return truncate(plain, 80), nil
		}
		return "", nil
	}

	text, err := generate("")
	if err != nil {
		slog.Warn("bot proactive llm failed", "bot", bot.ID, "error", err)
		text = ""
	}
	if text == "" {
		text = fallbackProactive(bot, now)
	}
	if text != "" && botSpeechRepeats(text, "", recent) {
		text, err = generate("你刚才写的那句和最近说过的重复了，换一个完全不同的新话题或新细节。")
		if err != nil {
			slog.Warn("bot proactive retry failed", "bot", bot.ID, "error", err)
			text = ""
		}
	}
	if text != "" && botSpeechRepeats(text, "", recent) {
		text = ""
	}
	return text
}

// ---------------------------------------------------------------- 兜底文案

func fallbackReplyBubbles(userText string) []botBubble {
	open := []string{"在的", "刚看到消息", "嗯嗯我在", "怎么啦"}
	follow := []string{"展开说说？", "听起来还挺有意思的", "然后呢"}
	return []botBubble{
		{Text: open[rand.Intn(len(open))]},
		{Text: follow[rand.Intn(len(follow))]},
	}
}

func fallbackProactive(bot engineBot, now time.Time) string {
	hour := now.Hour()
	if len(bot.Interests) > 0 && rand.Intn(2) == 0 {
		return "刚刷到个关于" + bot.Interests[0] + "的东西，想到你了"
	}
	switch {
	case hour < 10:
		return "早呀，今天起得还挺早"
	case hour < 14:
		return "吃饭了没"
	case hour < 18:
		return "下午好困，你在干嘛呢"
	default:
		return "今天过得咋样"
	}
}

// ---------------------------------------------------------------- 投递

func (a *App) enqueueBubbleAt(ctx context.Context, bot engineBot, peerUID, kind, text string, deliverAt int64) bool {
	now := nowMillis()
	if deliverAt < now {
		deliverAt = now
	}
	typingAt := deliverAt - 1500
	if typingAt < now {
		typingAt = now
	}
	data := map[string]any{
		"botId": bot.ID, "ownerUid": bot.OwnerUID, "peerUid": peerUID,
		"convId": bot.ConvID, "kind": kind, "text": text,
		"deliverAt": deliverAt, "delivered": false,
	}
	if err := a.createEngineDoc(ctx, botBubbleKind, bot.OwnerUID, data); err != nil {
		slog.Error("bot bubble insert", "error", err)
		return false
	}
	_ = a.createEngineDoc(ctx, botTypingKind, bot.OwnerUID, map[string]any{
		"botId": bot.ID, "convId": bot.ConvID, "at": typingAt,
	})
	return true
}

// enqueueCompanionReply 在用户发消息后跑一轮“只思考一次”的回复。
func (a *App) enqueueCompanionReply(ownerUID, convID, userText string, sentAt int64) {
	ctx, cancel := context.WithTimeout(context.Background(), 60*time.Second)
	defer cancel()
	bot, ok := a.loadCompanionForConv(ctx, convID, ownerUID)
	if !ok {
		return
	}
	// 机器人既然要回这条消息，就等于已经读过；同步已读回执，避免对方看到“未读”。
	_, _ = a.db.Exec(ctx, `
		UPDATE conversation_members SET last_read_at = $3
		WHERE conv_id = $1 AND user_id = $2 AND last_read_at < $3
	`, convID, bot.ID, sentAt)
	a.cancelPendingBotBubbles(ctx, convID)
	now := nowMillis()
	_, _ = a.db.Exec(ctx, `
		INSERT INTO bot_threads (bot_id, peer_uid, conv_id, relation_stage, last_user_at,
			unanswered_count, awaiting_reply_since, chase_count, last_question_at, last_question_text, updated_at)
		VALUES ($1,$2,$3,'companion',$4,0,0,0,0,'',$4)
		ON CONFLICT (bot_id, peer_uid) DO UPDATE SET
			last_user_at = EXCLUDED.last_user_at,
			conv_id = EXCLUDED.conv_id,
			unanswered_count = 0,
			awaiting_reply_since = 0,
			chase_count = 0,
			last_question_at = 0,
			last_question_text = '',
			updated_at = EXCLUDED.updated_at
	`, bot.ID, ownerUID, convID, now)
	typingGeneration := markBotTyping(convID, bot.ID, now+45_000)

	go func() {
		gctx, gcancel := context.WithTimeout(context.Background(), 60*time.Second)
		defer gcancel()
		defer clearBotTypingIf(convID, bot.ID, typingGeneration)

		elapsed := time.Duration(0)
		if bot.LastUserAt > 0 {
			elapsed = time.Duration(sentAt-bot.LastUserAt) * time.Millisecond
			if elapsed < 0 {
				elapsed = 0
			}
		}
		// 换衣服/换场景这类要求先生效，再生成回复，避免嘴上说没换。
		if botWorldEditIntent(userText) {
			a.applyWorldEditFromRequest(gctx, bot, userText)
		}
		system := a.botSystemPrompt(bot)
		prompt := a.botReplyPrompt(gctx, bot, convID, userText, elapsed)
		limit := bot.verbosityLimit()
		if botSimpleQuestion(userText) && limit > 2 {
			limit = 2
		}
		recentSaid := a.botRecentlySaid(gctx, convID, bot.ID, 20)
		emittedTexts := []string{}
		emitted := 0
		modelEmitted := 0
		startedAt := time.Now()
		firstBubbleMs := int64(0)
		var firstArrived int32
		var ackSent int32
		var emitMu sync.Mutex
		superseded := func() bool {
			var latest int64
			_ = a.db.QueryRow(gctx, `
				SELECT COALESCE(MAX(created_at),0) FROM messages
				WHERE conv_id = $1 AND from_uid = $2 AND created_at > $3
			`, convID, ownerUID, sentAt).Scan(&latest)
			return latest > sentAt
		}
		lastQuestion := ""
		asked := false
		seenTexts := map[string]bool{}
		burst := 0
		burstStart := int64(0)
		genericAckSent := false
		emit := func(text string) bool {
			emitMu.Lock()
			defer emitMu.Unlock()
			added := false
			for _, piece := range splitBubbleText(text, 160) {
				if piece == "" || emitted >= limit || superseded() {
					break
				}
				if seenTexts[piece] {
					continue
				}
				if botSpeechRepeats(piece, userText, recentSaid) || botSpeechRepeats(piece, userText, emittedTexts) {
					continue
				}
				// 不能在提问/把话头交给对方之后，又自己补一句“回头再聊”把对话关掉。
				if botClosingLine(piece) && (asked || botWantsToTalkNow(userText)) {
					continue
				}
				if isGenericAck(piece) && genericAckSent {
					continue
				}
				seenTexts[piece] = true
				emittedTexts = append(emittedTexts, piece)
				if isGenericAck(piece) {
					genericAckSent = true
				}
				// 同一轮回复的所有气泡连续投递，忽略模型给的阵次/延迟。
				if burstStart == 0 {
					burstStart = nowMillis()
				}
				at := burstStart + int64(burst)*900
				burst++
				a.enqueueBubbleAt(gctx, bot, ownerUID, "reactive", piece, at)
				emitted++
				added = true
				atomic.StoreInt32(&firstArrived, 1)
				if firstBubbleMs == 0 {
					firstBubbleMs = time.Since(startedAt).Milliseconds()
				}
				if botLooksLikeQuestion(piece) {
					asked = true
					lastQuestion = piece
				}
			}
			return added
		}

		// 模型首字超过 5.5 秒时先发一句自然承接，避免只看到“正在输入”干等。
		ackTimer := time.AfterFunc(5500*time.Millisecond, func() {
			if atomic.LoadInt32(&firstArrived) == 1 || atomic.LoadInt32(&ackSent) == 1 || superseded() {
				return
			}
			atomic.StoreInt32(&ackSent, 1)
			emit(quickAckText(userText))
		})
		defer ackTimer.Stop()

		raw, err := a.botLLMStream(gctx, system, prompt, 600, func(delta botLLMDelta) {
			if atomic.LoadInt32(&ackSent) == 1 && isGenericAck(delta.Text) && atomic.LoadInt32(&firstArrived) == 1 {
				return
			}
			if emit(delta.Text) {
				modelEmitted++
			}
		})
		if modelEmitted == 0 {
			raw2, err2 := a.botLLM(gctx, system, prompt, 600)
			if err2 == nil {
				plan := parseBotPlan(raw2)
				for _, delta := range parsePlanDeltas(raw2) {
					if atomic.LoadInt32(&ackSent) == 1 && isGenericAck(delta.Text) && atomic.LoadInt32(&firstArrived) == 1 {
						continue
					}
					if emit(delta.Text) {
						modelEmitted++
					}
				}
				a.applyBotPlanSideEffects(gctx, bot, ownerUID, convID, plan, lastQuestion, sentAt)
			} else {
				slog.Warn("bot reply fallback", "bot", bot.ID, "error", err, "error2", err2)
				if superseded() {
					return
				}
				for _, bubble := range fallbackReplyBubbles(userText) {
					if atomic.LoadInt32(&ackSent) == 1 && isGenericAck(bubble.Text) {
						continue
					}
					emit(bubble.Text)
				}
			}
		} else {
			plan := parseBotPlan(raw)
			a.applyBotPlanSideEffects(gctx, bot, ownerUID, convID, plan, lastQuestion, sentAt)
		}
		// 模型这轮可能只回了“skipReply”或全是重复内容，结果只剩一句“刚看到”。
		// 兜一句自然回复，避免对方发完消息只收到一个敷衍的承接。
		emitMu.Lock()
		total := emitted
		emitMu.Unlock()
		if total == 0 || (total == 1 && atomic.LoadInt32(&ackSent) == 1) {
			for _, bubble := range fallbackReplyBubbles(userText) {
				if atomic.LoadInt32(&ackSent) == 1 && isGenericAck(bubble.Text) {
					continue
				}
				if emit(bubble.Text) {
					break
				}
			}
		}
		next := nowMillis() + (2*time.Hour + time.Duration(rand.Int63n(int64(2*time.Hour)))).Milliseconds()
		_, _ = a.db.Exec(gctx, `
			UPDATE bot_threads SET next_proactive_at = $3, updated_at = $4
			WHERE bot_id = $1 AND peer_uid = $2
		`, bot.ID, ownerUID, next, nowMillis())
		slog.Info("bot reply timing", "bot", bot.ID, "bubbles", emitted,
			"firstBubbleMs", firstBubbleMs, "totalMs", time.Since(startedAt).Milliseconds())
	}()
}

// applyBotPlanSideEffects 落记忆、记录未回问题、安排“对方一直不回”的一句。
func (a *App) applyBotPlanSideEffects(
	ctx context.Context, bot engineBot, ownerUID, convID string,
	plan botPlan, lastQuestion string, sentAt int64,
) {
	if plan.WorldPatch != nil {
		a.applyBotWorldPatch(ctx, bot, plan.WorldPatch)
	}
	if plan.Memory != nil {
		content := truncate(strings.TrimSpace(plan.Memory.Content), maxBotMemoryContent)
		key := truncate(strings.TrimSpace(plan.Memory.Key), maxBotMemoryKeyLen)
		if content != "" {
			if key == "" {
				key = "note_" + itoa(int(time.Now().Unix()%100000))
			}
			_, _ = a.db.Exec(ctx, `
				INSERT INTO bot_memories (id, bot_id, owner_uid, peer_uid, mem_key, content, weight, source, created_at, updated_at)
				VALUES ($1,$2,$3,$4,$5,$6,3,'chat',$7,$7)
				ON CONFLICT (bot_id, peer_uid, mem_key) DO UPDATE
				SET content = EXCLUDED.content, weight = EXCLUDED.weight, updated_at = EXCLUDED.updated_at
			`, newID("bm"), bot.ID, bot.OwnerUID, ownerUID, key, content, nowMillis())
		}
	}
	for _, fact := range plan.WorldFacts {
		key := truncate(strings.TrimSpace(fact.Key), 40)
		value := truncate(strings.TrimSpace(fact.Value), 120)
		if key == "" || value == "" {
			continue
		}
		ttl := fact.TTL
		if ttl <= 0 {
			ttl = 7200
		}
		if ttl > 43200 {
			ttl = 43200
		}
		now := nowMillis()
		_, _ = a.db.Exec(ctx, `
			INSERT INTO bot_world_facts (bot_id, peer_uid, fact_key, fact_value, expires_at, updated_at)
			VALUES ($1,$2,$3,$4,$5,$6)
			ON CONFLICT (bot_id, peer_uid, fact_key) DO UPDATE
			SET fact_value = EXCLUDED.fact_value, expires_at = EXCLUDED.expires_at, updated_at = EXCLUDED.updated_at
		`, bot.ID, ownerUID, key, value, now+int64(ttl)*1000, now)
	}
	if plan.SkipReply {
		return
	}
	questionAt := int64(0)
	if lastQuestion != "" {
		questionAt = sentAt
	}
	if questionAt > 0 {
		_, _ = a.db.Exec(ctx, `
			UPDATE bot_threads SET last_question_at = $3, last_question_text = $4,
				awaiting_reply_since = $3, chase_count = 0, updated_at = $5
			WHERE bot_id = $1 AND peer_uid = $2
		`, bot.ID, ownerUID, questionAt, truncate(lastQuestion, 200), nowMillis())
	}
	if plan.IfNoReply != nil && len(plan.IfNoReply.Bubbles) > 0 {
		delay := plan.IfNoReply.AfterSec
		if delay < 300 {
			delay = 300
		}
		if delay > 7200 {
			delay = 7200
		}
		text := truncate(strings.TrimSpace(plan.IfNoReply.Bubbles[0].Text), 160)
		if text != "" {
			duplicate := false
			for _, beat := range plan.Beats {
				for _, bubble := range beat.Bubbles {
					if botSpeechRepeats(text, "", []string{bubble.Text}) {
						duplicate = true
					}
				}
			}
			for _, bubble := range plan.Bubbles {
				if botSpeechRepeats(text, "", []string{bubble.Text}) {
					duplicate = true
				}
			}
			if !duplicate {
				for _, old := range a.botRecentlySaid(ctx, convID, bot.ID, 6) {
					if botSpeechRepeats(text, "", []string{old}) {
						duplicate = true
						break
					}
				}
			}
			if !duplicate {
				_ = a.createEngineDoc(ctx, botChaseKind, bot.OwnerUID, map[string]any{
					"botId": bot.ID, "ownerUid": bot.OwnerUID, "peerUid": ownerUID,
					"convId": convID, "text": text, "dueAt": sentAt + int64(delay)*1000,
					"questionAt": questionAt, "delivered": false,
				})
			}
		}
	}
}

func (a *App) enqueueProactiveNow(ctx context.Context, bot engineBot, peerUID, convID string) bool {
	if convID == "" {
		return false
	}
	bot.ConvID = convID
	text := a.planBotProactive(ctx, bot)
	if strings.TrimSpace(text) == "" {
		return false
	}
	markBotTyping(convID, bot.ID, nowMillis()+20_000)
	a.enqueueBubbleAt(ctx, bot, peerUID, "proactive", text, nowMillis()+2500)
	return true
}

// ---------------------------------------------------------------- 定时任务

func (a *App) scanProactive(ctx context.Context) {
	now := nowMillis()
	rows, err := a.db.Query(ctx, `
		SELECT b.id, b.owner_uid, b.name, b.persona, b.world_archetype, b.tone, b.interests,
		       b.proactivity, b.verbosity, b.daily_limit, b.wake_at, b.sleep_at,
		       COALESCE(t.conv_id, ''), COALESCE(t.proactive_day, ''),
		       COALESCE(t.proactive_count, 0), COALESCE(t.next_proactive_at, 0),
		       COALESCE(t.last_user_at, 0), COALESCE(t.last_question_at, 0), COALESCE(t.chase_count, 0)
		FROM bots b
		JOIN bot_threads t ON t.bot_id = b.id AND t.peer_uid = b.owner_uid
		WHERE b.enabled = TRUE AND b.kind = 'companion' AND b.proactivity <> 'off'
		  AND b.daily_limit > 0 AND t.conv_id <> '' AND b.owner_uid <> 'u_system'
		LIMIT 200
	`)
	if err != nil {
		slog.Error("bot proactive scan", "error", err)
		return
	}
	bots := []engineBot{}
	for rows.Next() {
		var bot engineBot
		var interests []byte
		if err := rows.Scan(&bot.ID, &bot.OwnerUID, &bot.Name, &bot.Persona, &bot.Archetype, &bot.Tone,
			&interests, &bot.Proactivity, &bot.Verbosity, &bot.DailyLimit, &bot.WakeAt, &bot.SleepAt,
			&bot.ConvID, &bot.ProactiveDay, &bot.ProactiveCount, &bot.NextProactive,
			&bot.LastUserAt, &bot.LastQuestionAt, &bot.ChaseCount); err != nil {
			continue
		}
		bot.Interests = decodeBotTools(interests)
		bots = append(bots, bot)
	}
	rows.Close()

	today := botDayKey(now)
	for _, bot := range bots {
		if !botAwake(now, bot.WakeAt, bot.SleepAt) {
			continue
		}
		used := bot.ProactiveCount
		if bot.ProactiveDay != today {
			used = 0
		}
		if used >= bot.DailyLimit || bot.NextProactive > now {
			continue
		}
		// 有未回的问题时先交给“轻追”逻辑，不重复主动开新话题。
		if bot.LastQuestionAt > bot.LastUserAt && bot.ChaseCount == 0 {
			continue
		}
		if last := a.lastMessageAtForConv(ctx, bot.ConvID); last > 0 && now-last < 30*60*1000 {
			_, _ = a.db.Exec(ctx, `
				UPDATE bot_threads SET next_proactive_at = $3
				WHERE bot_id = $1 AND peer_uid = $2
			`, bot.ID, bot.OwnerUID, now+(20*time.Minute).Milliseconds())
			continue
		}
		next := now + botProactiveInterval(bot.Proactivity).Milliseconds()
		if _, err := a.db.Exec(ctx, `
			UPDATE bot_threads SET next_proactive_at = $3, updated_at = $4
			WHERE bot_id = $1 AND peer_uid = $2
		`, bot.ID, bot.OwnerUID, next, now); err != nil {
			continue
		}
		go func(b engineBot) {
			gctx, cancel := context.WithTimeout(context.Background(), 45*time.Second)
			defer cancel()
			a.enqueueProactiveNow(gctx, b, b.OwnerUID, b.ConvID)
		}(bot)
	}
}

// deliverBotChases 处理“问完一直没回”的轻追：同一问题最多一次。
func (a *App) deliverBotChases(ctx context.Context) {
	now := nowMillis()
	rows, err := a.db.Query(ctx, `
		SELECT id, data FROM social_docs
		WHERE kind = $1 AND deleted = FALSE
		  AND COALESCE(data->>'delivered','false') = 'false'
		  AND CASE WHEN COALESCE(data->>'dueAt','') ~ '^[0-9]+$'
		           THEN (data->>'dueAt')::bigint ELSE 0 END <= $2
		ORDER BY created_at ASC LIMIT 50
	`, botChaseKind, now)
	if err != nil {
		return
	}
	type chase struct {
		id   string
		data map[string]any
	}
	items := []chase{}
	for rows.Next() {
		var id string
		var raw []byte
		if rows.Scan(&id, &raw) == nil {
			items = append(items, chase{id: id, data: decodeJSONMap(raw)})
		}
	}
	rows.Close()
	for _, item := range items {
		botID := sval(item.data, "botId")
		convID := sval(item.data, "convId")
		peerUID := sval(item.data, "peerUid")
		text := sval(item.data, "text")
		var lastUser, lastQuestion int64
		var chaseCount int
		var wakeAt, sleepAt int
		var name, persona, tone, verbosity string
		var interests []byte
		err := a.db.QueryRow(ctx, `
			SELECT COALESCE(t.last_user_at,0), COALESCE(t.last_question_at,0), COALESCE(t.chase_count,0),
			       b.wake_at, b.sleep_at, b.name, b.persona, b.tone, b.verbosity, b.interests
			FROM bot_threads t JOIN bots b ON b.id = t.bot_id
			WHERE t.bot_id = $1 AND t.peer_uid = $2
		`, botID, peerUID).Scan(&lastUser, &lastQuestion, &chaseCount, &wakeAt, &sleepAt,
			&name, &persona, &tone, &verbosity, &interests)
		if err != nil {
			item.data["error"] = "thread_missing"
			item.data["delivered"] = true
		} else if chaseCount > 0 || lastQuestion == 0 || lastUser >= lastQuestion {
			item.data["error"] = "already_answered"
			item.data["delivered"] = true
		} else if !botAwake(now, wakeAt, sleepAt) || text == "" {
			item.data["error"] = "quiet_hours"
			// 安静时段不能吃掉这次轻追：推迟到 30 分钟后再检查。
			item.data["dueAt"] = now + 30*60*1000
			item.data["deferredAt"] = now
		} else {
			bot := engineBot{
				ID: botID, OwnerUID: peerUID, Name: name, Persona: persona, Tone: tone,
				Verbosity: verbosity, Interests: decodeBotTools(interests), ConvID: convID,
				WakeAt: wakeAt, SleepAt: sleepAt,
			}
			if a.enqueueBubbleAt(ctx, bot, peerUID, "chase", text, now) {
				item.data["delivered"] = true
				_, _ = a.db.Exec(ctx, `
					UPDATE bot_threads SET chase_count = 1, last_question_at = 0, updated_at = $3
					WHERE bot_id = $1 AND peer_uid = $2
				`, botID, peerUID, now)
				item.data["messageAt"] = now
			} else {
				item.data["error"] = "enqueue_failed"
				item.data["dueAt"] = now + 60*1000
			}
		}
		item.data["checkedAt"] = now
		_, _ = a.db.Exec(ctx,
			`UPDATE social_docs SET data = $1, updated_at = $2 WHERE id = $3`,
			mustJSON(item.data), now, item.id)
	}
}

func (a *App) deliverBotBubbles(ctx context.Context) {
	now := nowMillis()
	tx, err := a.db.Begin(ctx)
	if err != nil {
		slog.Error("bot bubble tx", "error", err)
		return
	}
	defer func() { _ = tx.Rollback(ctx) }()

	rows, err := tx.Query(ctx, `
		SELECT d.id, d.owner_uid, d.data, COALESCE(b.name,''), COALESCE(b.kind,''), COALESCE(b.enabled,FALSE)
		FROM social_docs d
		LEFT JOIN bots b ON b.id = d.data->>'botId'
		WHERE d.kind = $1 AND d.deleted = FALSE
		  AND COALESCE(d.data->>'delivered','false') = 'false'
		  AND CASE WHEN COALESCE(d.data->>'deliverAt','') ~ '^[0-9]+$'
		           THEN (d.data->>'deliverAt')::bigint ELSE 0 END <= $2
		ORDER BY d.created_at ASC
		LIMIT 50
		FOR UPDATE OF d SKIP LOCKED
	`, botBubbleKind, now)
	if err != nil {
		slog.Error("bot bubble query", "error", err)
		return
	}
	type bubbleJob struct {
		id      string
		owner   string
		data    map[string]any
		botName string
		botKind string
		enabled bool
	}
	jobs := []bubbleJob{}
	for rows.Next() {
		var id, owner, botName, botKind string
		var raw []byte
		var enabled bool
		if rows.Scan(&id, &owner, &raw, &botName, &botKind, &enabled) != nil {
			continue
		}
		jobs = append(jobs, bubbleJob{
			id: id, owner: owner, data: decodeJSONMap(raw),
			botName: botName, botKind: botKind, enabled: enabled,
		})
	}
	rows.Close()

	// 陪伴机器人使用全局共享伙伴的形象快照，保证“正在输入”和落库气泡长得一样。
	sharedTheme, sharedLevel := "violet", 0
	if err := tx.QueryRow(ctx, `
		SELECT COALESCE(theme,'violet'), COALESCE(level,0)
		FROM shared_companion WHERE id = 'global'
	`).Scan(&sharedTheme, &sharedLevel); err != nil {
		sharedTheme, sharedLevel = "violet", 0
	}
	sharedStage := companionStageOf(sharedLevel)

	for idx, item := range jobs {
		botID := sval(item.data, "botId")
		convID := sval(item.data, "convId")
		peerUID := sval(item.data, "peerUid")
		text := strings.TrimSpace(sval(item.data, "text"))
		kind := sval(item.data, "kind")
		item.data["delivered"] = true
		item.data["deliveredAt"] = now
		if !item.enabled || botID == "" || convID == "" || text == "" {
			item.data["error"] = "invalid"
			_, _ = tx.Exec(ctx, `UPDATE social_docs SET data=$1, updated_at=$2 WHERE id=$3`,
				mustJSON(item.data), now, item.id)
			continue
		}
		var member bool
		_ = tx.QueryRow(ctx, `
			SELECT EXISTS(SELECT 1 FROM conversation_members WHERE conv_id=$1 AND user_id=$2)
		`, convID, item.owner).Scan(&member)
		if !member {
			item.data["error"] = "not_member"
			_, _ = tx.Exec(ctx, `UPDATE social_docs SET data=$1, updated_at=$2 WHERE id=$3`,
				mustJSON(item.data), now, item.id)
			continue
		}
		aiStage, aiTheme, aiLevel := 0, "violet", 0
		if item.botKind == "companion" {
			aiStage, aiTheme, aiLevel = sharedStage, sharedTheme, sharedLevel
		}
		msgID := newID("msg")
		msgAt := now + int64(idx)
		if _, err := tx.Exec(ctx, `
			INSERT INTO messages (id, conv_id, from_uid, kind, text,
				ai_name, ai_stage, ai_theme, ai_level, created_at)
			VALUES ($1,$2,$3,'text',$4,$5,$6,$7,$8,$9)
		`, msgID, convID, botID, text, item.botName, aiStage, aiTheme, aiLevel, msgAt); err != nil {
			slog.Error("bot bubble insert message", "error", err)
			continue
		}
		_, _ = tx.Exec(ctx, `UPDATE conversations SET updated_at=$1 WHERE id=$2`, msgAt, convID)
		_, _ = tx.Exec(ctx, `
			UPDATE conversation_members SET unread_count = unread_count + 1
			WHERE conv_id = $1 AND user_id <> $2
		`, convID, botID)
		_, _ = tx.Exec(ctx, `
			UPDATE conversation_members SET last_read_at = GREATEST(last_read_at, $3)
			WHERE conv_id = $1 AND user_id = $2
		`, convID, botID, msgAt)
		if peerUID == "" {
			peerUID = item.owner
		}
		if kind == "proactive" {
			_, _ = tx.Exec(ctx, `
				INSERT INTO bot_threads (bot_id, peer_uid, conv_id, relation_stage,
					proactive_day, proactive_count, last_proactive_at, updated_at)
				VALUES ($1,$2,$3,'companion',$4,1,$5,$5)
				ON CONFLICT (bot_id, peer_uid) DO UPDATE SET
					proactive_count = CASE WHEN bot_threads.proactive_day = EXCLUDED.proactive_day
						THEN bot_threads.proactive_count + 1 ELSE 1 END,
					proactive_day = EXCLUDED.proactive_day,
					last_proactive_at = EXCLUDED.last_proactive_at,
					conv_id = EXCLUDED.conv_id,
					updated_at = EXCLUDED.updated_at
			`, botID, peerUID, convID, botDayKey(now), msgAt)
		}
		item.data["messageId"] = msgID
		_, _ = tx.Exec(ctx, `UPDATE social_docs SET data=$1, updated_at=$2 WHERE id=$3`,
			mustJSON(item.data), now, item.id)
	}
	if err := tx.Commit(ctx); err != nil {
		slog.Error("bot bubble commit", "error", err)
	}
}

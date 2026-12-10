package app

import (
	"encoding/json"
	"errors"
	"strconv"
	"strings"

	"github.com/jackc/pgx/v5"
)

const (
	aiBotUID        = "u_ai_bot"
	aiBotName       = "小助手"
	aiDailyLimit    = 30
	aiBotDailyLimit = 300
	aiMaxTextSize   = 4000
)

var aiThemes = map[string]bool{
	"violet": true,
	"blue":   true,
	"coral":  true,
	"mint":   true,
}

type aiLook struct {
	Name  string
	Stage int
	Theme string
	Level int
}

func normalizeAiLook(body map[string]any) aiLook {
	stage := intArg(body, "aiStage")
	if stage < 0 {
		stage = 0
	}
	if stage > 5 {
		stage = 5
	}
	level := intArg(body, "aiLevel")
	if level < 0 {
		level = 0
	}
	if level > 99 {
		level = 99
	}
	if stage == 0 {
		level = 0
	}
	theme := strings.TrimSpace(stringArg(body, "aiTheme"))
	if !aiThemes[theme] {
		theme = "violet"
	}
	name := truncate(strings.TrimSpace(stringArg(body, "aiName")), 24)
	if name == "" {
		name = aiBotName
	}
	return aiLook{Name: name, Stage: stage, Theme: theme, Level: level}
}

// aiMetaArray 限制客户端提交的 AI 元数据体积，避免脏数据把消息撑爆。
func aiMetaArray(body map[string]any, key string, maxItems int) json.RawMessage {
	value, ok := body[key]
	if !ok || value == nil {
		return json.RawMessage("[]")
	}
	list, ok := value.([]any)
	if !ok {
		return json.RawMessage("[]")
	}
	if len(list) > maxItems {
		list = list[:maxItems]
	}
	raw, err := json.Marshal(list)
	if err != nil {
		return json.RawMessage("[]")
	}
	return raw
}

func (c *requestContext) aiUsage(uid, day string) (int, error) {
	used := 0
	err := c.App.db.QueryRow(c.Ctx,
		`SELECT count FROM ai_usage WHERE user_id = $1 AND day = $2`, uid, day,
	).Scan(&used)
	if errors.Is(err, pgx.ErrNoRows) {
		return 0, nil
	}
	if err != nil {
		return 0, err
	}
	return used, nil
}

// actAiPost 把客户端算好的 AI 回答落成一条真正的机器人消息。
// trace / cards / 形象快照都存进消息本身，会话双方读到的是同一份。
func (c *requestContext) actAiPost() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	if _, ok := c.isMemberOf(convID, me.ID); !ok {
		return nil, badRequest("FORBIDDEN", "不在这个会话里")
	}
	text := truncate(strings.TrimSpace(stringArg(c.Body, "text")), aiMaxTextSize)
	if text == "" {
		return nil, badRequest("EMPTY", "回答是空的")
	}

	now := nowMillis()
	day := dateKey(now)
	botID := strings.TrimSpace(stringArg(c.Body, "botId"))
	limit := aiDailyLimit
	senderUID := aiBotUID
	look := normalizeAiLook(c.Body)
	if botID != "" {
		// 自建机器人用的是用户自己的模型额度，服务端只做防刷保护。
		limit = aiBotDailyLimit
		bot, err := c.loadOwnedBot(botID, me.ID)
		if err != nil {
			return nil, err
		}
		if !bot.Enabled {
			return nil, badRequest("BOT_DISABLED", "「"+bot.Name+"」已停用，先在机器人管理里打开")
		}
		senderUID = bot.ID
		look = aiLook{Name: bot.Name, Stage: 0, Theme: "violet", Level: 0}
	}
	used, err := c.aiUsage(me.ID, day)
	if err != nil {
		return nil, err
	}
	if used >= limit {
		who := "小助手"
		if botID != "" {
			who = "「" + look.Name + "」"
		}
		return nil, badRequest("AI_LIMIT", "今天的"+who+"回复额度用完了（每天 "+
			strconv.Itoa(limit)+" 次）")
	}
	cards := aiMetaArray(c.Body, "cards", 6)
	trace := aiMetaArray(c.Body, "trace", 40)
	msgID := newID("msg")

	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return nil, err
	}
	defer func() { _ = tx.Rollback(c.Ctx) }()

	if _, err := tx.Exec(c.Ctx, `
		INSERT INTO messages (id, conv_id, from_uid, kind, text, payload, cards, trace,
			ai_name, ai_stage, ai_theme, ai_level, reply_to, mentions, recalled, created_at)
		VALUES ($1,$2,$3,'text',$4,'{}'::jsonb,$5,$6,$7,$8,$9,$10,NULL,'[]'::jsonb,FALSE,$11)
	`, msgID, convID, senderUID, text, cards, trace,
		look.Name, look.Stage, look.Theme, look.Level, now); err != nil {
		return nil, err
	}
	if _, err := tx.Exec(c.Ctx,
		`UPDATE conversations SET updated_at = $1 WHERE id = $2`, now, convID,
	); err != nil {
		return nil, err
	}
	if _, err := tx.Exec(c.Ctx, `
		UPDATE conversation_members SET unread_count = unread_count + 1
		WHERE conv_id = $1 AND user_id <> $2 AND user_id <> $3
	`, convID, me.ID, senderUID); err != nil {
		return nil, err
	}
	if _, err := tx.Exec(c.Ctx, `
		UPDATE conversation_members SET unread_count = 0, last_read_at = $1
		WHERE conv_id = $2 AND user_id = $3
	`, now, convID, me.ID); err != nil {
		return nil, err
	}
	if _, err := tx.Exec(c.Ctx, `
		INSERT INTO ai_usage (user_id, day, count, updated_at) VALUES ($1,$2,1,$3)
		ON CONFLICT (user_id, day) DO UPDATE
		SET count = ai_usage.count + 1, updated_at = EXCLUDED.updated_at
	`, me.ID, day, now); err != nil {
		return nil, err
	}
	if err := tx.Commit(c.Ctx); err != nil {
		return nil, err
	}

	return map[string]any{
		"id": msgID, "text": text, "trace": trace, "cards": cards,
		"aiName": look.Name, "aiStage": look.Stage, "aiTheme": look.Theme, "aiLevel": look.Level,
		"left": maxInt(0, limit-used-1),
	}, nil
}

func (c *requestContext) actAiBot() (map[string]any, error) {
	return map[string]any{
		"uid": aiBotUID, "nickName": aiBotName, "avatarSeed": 5,
		"signature": "在每个聊天里 @我 就能用", "dailyLimit": aiDailyLimit,
	}, nil
}

func maxInt(a, b int) int {
	if a > b {
		return a
	}
	return b
}

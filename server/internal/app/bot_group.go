package app

import (
	"context"
	"encoding/json"
	"log/slog"
	"strings"
	"time"
)

type groupBotContext struct {
	bot    engineBot
	remark string
}

func (a *App) groupBotMembers(ctx context.Context, convID string) []groupBotContext {
	rows, err := a.db.Query(ctx, `
		SELECT b.id, b.owner_uid, b.name, b.kind, b.persona, b.world_archetype,
		       b.tone, b.interests, b.proactivity, b.verbosity,
		       b.daily_limit, b.wake_at, b.sleep_at, COALESCE(b.remark, '')
		FROM bots b
		JOIN conversation_members cm ON cm.user_id = b.id
		WHERE cm.conv_id = $1 AND b.kind IN ('companion', 'twin') AND b.enabled = TRUE
		ORDER BY cm.joined_at ASC
	`, convID)
	if err != nil {
		return nil
	}
	defer rows.Close()
	out := []groupBotContext{}
	for rows.Next() {
		var item groupBotContext
		var interests []byte
		if err := rows.Scan(
			&item.bot.ID, &item.bot.OwnerUID, &item.bot.Name, &item.bot.Kind, &item.bot.Persona,
			&item.bot.Archetype, &item.bot.Tone, &interests, &item.bot.Proactivity,
			&item.bot.Verbosity, &item.bot.DailyLimit, &item.bot.WakeAt, &item.bot.SleepAt,
			&item.remark,
		); err != nil {
			continue
		}
		item.bot.Interests = decodeBotTools(interests)
		item.bot.ConvID = convID
		out = append(out, item)
	}
	return out
}

func (a *App) botGroupHistory(ctx context.Context, convID, selfBotID string, limit int) []string {
	if limit <= 0 {
		limit = 10
	}
	rows, err := a.db.Query(ctx, `
		SELECT m.from_uid, COALESCE(u.nick_name, ''), m.text
		FROM messages m
		LEFT JOIN users u ON u.id = m.from_uid
		WHERE m.conv_id = $1 AND m.kind = 'text' AND m.recalled = FALSE AND m.text <> ''
		ORDER BY m.created_at DESC
		LIMIT $2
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
		if fromUID == selfBotID {
			name = "你"
		}
		if name == "" {
			if isBotUID(fromUID) {
				name = "群友"
			} else {
				name = "用户"
			}
		}
		lines = append(lines, name+"："+truncate(text, 160))
	}
	for i, j := 0, len(lines)-1; i < j; i, j = i+1, j-1 {
		lines[i], lines[j] = lines[j], lines[i]
	}
	return lines
}

func (a *App) groupMemberNames(ctx context.Context, convID string) []string {
	rows, err := a.db.Query(ctx, `
		SELECT u.nick_name
		FROM conversation_members cm
		JOIN users u ON u.id = cm.user_id
		WHERE cm.conv_id = $1
		ORDER BY CASE cm.role WHEN 'owner' THEN 0 ELSE 1 END, cm.joined_at ASC
	`, convID)
	if err != nil {
		return nil
	}
	defer rows.Close()
	names := []string{}
	for rows.Next() {
		var name string
		if rows.Scan(&name) == nil && strings.TrimSpace(name) != "" {
			names = append(names, name)
		}
	}
	return names
}

func parseGroupReplyBubbles(raw string) []string {
	raw = strings.TrimSpace(raw)
	start := strings.Index(raw, "{")
	end := strings.LastIndex(raw, "}")
	if start >= 0 && end > start {
		var obj struct {
			Bubbles []string `json:"bubbles"`
			Text    string   `json:"text"`
		}
		if json.Unmarshal([]byte(raw[start:end+1]), &obj) == nil {
			out := []string{}
			for _, text := range obj.Bubbles {
				text = strings.TrimSpace(text)
				if text != "" {
					out = append(out, text)
				}
			}
			if text := strings.TrimSpace(obj.Text); text != "" {
				out = append(out, text)
			}
			if len(out) > 0 {
				return out
			}
		}
	}
	raw = strings.ReplaceAll(raw, "\r", "\n")
	out := []string{}
	for _, line := range strings.Split(raw, "\n") {
		line = strings.TrimSpace(strings.TrimLeft(line, "-•0123456789.、 "))
		if line != "" && !strings.ContainsAny(line, "{}[]") {
			out = append(out, line)
		}
	}
	return out
}

func (a *App) groupBotPrompt(ctx context.Context, bot engineBot, convID, text string) string {
	names := a.groupMemberNames(ctx, convID)
	history := a.botGroupHistory(ctx, convID, bot.ID, 10)
	memories := a.botMemoryLines(ctx, bot.ID, bot.OwnerUID)
	var sb strings.Builder
	sb.WriteString("你正在一个微信群聊里。\n")
	sb.WriteString("群成员：" + strings.Join(names, "、") + "\n")
	if len(memories) > 0 {
		sb.WriteString("你记得关于群主的事（只在相关时自然带出，不要公开隐私）：\n")
		for _, line := range memories {
			sb.WriteString("- " + line + "\n")
		}
	}
	if len(history) > 0 {
		sb.WriteString("最近群聊（旧→新）：\n")
		for _, line := range history {
			sb.WriteString(line + "\n")
		}
	}
	if block := a.botWorldPromptBlock(ctx, bot); block != "" {
		sb.WriteString(block)
	}
	if block := a.botSocialPromptBlock(ctx, bot); block != "" {
		sb.WriteString(block)
	}
	sb.WriteString("你刚被点到了：" + truncate(text, 300) + "\n")
	sb.WriteString(`这是在群聊里，不是一对一私聊。请输出 JSON：
{"bubbles":["第一句","第二句"]}
要求：只回 1~2 条，每条不超过 45 个字；像群里随口接话，不要客服腔；
只回应被点到的内容，不要替别人回答，也不要假装知道没有出现在上面的关系或经历；
不要连续提问，不要自我介绍，不要提 AI、机器人、模型。`)
	return sb.String()
}

func (a *App) enqueueGroupBotReplies(convID, senderUID, text string, sentAt int64, mentions []string) {
	if isBotUID(senderUID) {
		return
	}
	lookupCtx, lookupCancel := context.WithTimeout(context.Background(), 10*time.Second)
	bots := a.groupBotMembers(lookupCtx, convID)
	lookupCancel()
	if len(bots) == 0 {
		return
	}
	mentionSet := map[string]bool{}
	for _, uid := range mentions {
		mentionSet[uid] = true
	}
	matched := []groupBotContext{}
	for _, item := range bots {
		nameHit := strings.Contains(text, "@"+item.bot.Name)
		remarkHit := item.remark != "" && strings.Contains(text, "@"+item.remark)
		if mentionSet[item.bot.ID] || nameHit || remarkHit {
			matched = append(matched, item)
		}
	}
	// 用户说“你们聊聊”时，让群里的机器人自然接一轮。
	groupBanter := strings.Contains(text, "你们聊") ||
		strings.Contains(text, "你们自己聊") ||
		(strings.Contains(text, "你们") &&
			(strings.Contains(text, "聊聊") || strings.Contains(text, "说两句") || strings.Contains(text, "聊会儿")))
	if len(matched) == 0 && groupBanter {
		// 分身型只响应明确 @，不参与“你们聊聊”这类自动接话。
		for _, item := range bots {
			if item.bot.Kind == "companion" {
				matched = append(matched, item)
			}
		}
	}
	if len(matched) == 0 {
		return
	}
	if len(matched) > 3 {
		matched = matched[:3]
	}

	// daily_limit 只限制“主动开口”；这里是被 @ 的回复，不占用主动消息额度。
	for index, item := range matched {
		item := item
		delay := int64(index) * 900
		go func() {
			ctx, cancel := context.WithTimeout(context.Background(), 60*time.Second)
			defer cancel()
			bot := item.bot
			bot.ConvID = convID
			typingGeneration := markBotTyping(convID, bot.ID, nowMillis()+40_000)
			defer clearBotTypingIf(convID, bot.ID, typingGeneration)

			prompt := a.groupBotPrompt(ctx, bot, convID, text)
			raw, err := a.botLLM(ctx, a.botSystemPrompt(bot), prompt, 320)
			if err != nil {
				slog.Warn("group bot reply failed", "bot", bot.ID, "conv", convID, "error", err)
				raw = ""
			}
			bubbles := parseGroupReplyBubbles(raw)
			if len(bubbles) == 0 {
				bubbles = []string{fallbackReplyBubbles(text)[0].Text}
			}
			recent := a.botRecentlySaid(ctx, convID, bot.ID, 8)
			emitted := 0
			limit := bot.verbosityLimit()
			if limit > 3 {
				limit = 3
			}
			for _, bubble := range bubbles {
				for _, piece := range splitBubbleText(bubble, 120) {
					if piece == "" || emitted >= limit {
						break
					}
					if botSpeechRepeats(piece, text, recent) {
						continue
					}
					at := sentAt + delay + 1400 + int64(emitted)*800
					if a.enqueueBubbleAt(ctx, bot, bot.OwnerUID, "group", piece, at) {
						emitted++
					}
				}
			}
		}()
	}
}

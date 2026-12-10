package app

import (
	"context"
	"strings"
	"time"
)

const (
	maxBotMemoryKeyLen   = 48
	maxBotMemoryContent  = 400
	maxBotMemoriesPerBot = 200
	maxBotProactiveItems = 5
	maxBotProactiveText  = 500
)

// 主动消息的作息按国内时间计算，避免服务器用 UTC 时把“早上 8 点”算错。
var botZone = time.FixedZone("CST", 8*3600)

func botDayKey(ms int64) string {
	return time.UnixMilli(ms).In(botZone).Format("2006-01-02")
}

func botMemoryJSON(row map[string]any) map[string]any { return row }

// actBotMemoryList 返回某个机器人对某个聊天对象的独立记忆。
func (c *requestContext) actBotMemoryList() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	botID := strings.TrimSpace(stringArg(c.Body, "botId"))
	if _, err := c.loadOwnedBot(botID, me.ID); err != nil {
		return nil, err
	}
	peerUID := strings.TrimSpace(stringArg(c.Body, "peerUid"))
	if peerUID == "" {
		peerUID = me.ID
	}
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT id, mem_key, content, weight, source, created_at, updated_at
		FROM bot_memories WHERE bot_id = $1 AND peer_uid = $2
		ORDER BY weight DESC, updated_at DESC LIMIT $3
	`, botID, peerUID, maxBotMemoriesPerBot)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	items := []any{}
	for rows.Next() {
		var id, key, content, source string
		var weight int
		var createdAt, updatedAt int64
		if err := rows.Scan(&id, &key, &content, &weight, &source, &createdAt, &updatedAt); err != nil {
			return nil, err
		}
		items = append(items, map[string]any{
			"id": id, "key": key, "content": content, "weight": weight,
			"source": source, "createdAt": createdAt, "updatedAt": updatedAt,
		})
	}
	return map[string]any{"memories": items, "peerUid": peerUID}, rows.Err()
}

// actBotMemoryUpsert 以 stable key 覆盖同一主题的记忆。
func (c *requestContext) actBotMemoryUpsert() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	botID := strings.TrimSpace(stringArg(c.Body, "botId"))
	bot, err := c.loadOwnedBot(botID, me.ID)
	if err != nil {
		return nil, err
	}
	peerUID := strings.TrimSpace(stringArg(c.Body, "peerUid"))
	if peerUID == "" {
		peerUID = me.ID
	}
	key := truncate(strings.TrimSpace(stringArg(c.Body, "key")), maxBotMemoryKeyLen)
	content := truncate(strings.TrimSpace(stringArg(c.Body, "content")), maxBotMemoryContent)
	if key == "" || content == "" {
		return nil, badRequest("EMPTY", "记忆的 key 和内容都要有")
	}
	weight := clampInt(intArg(c.Body, "weight"), 1, 5)
	source := truncate(strings.TrimSpace(stringArg(c.Body, "source")), 24)
	if source == "" {
		source = "chat"
	}
	now := nowMillis()
	var id string
	err = c.App.db.QueryRow(c.Ctx, `
		INSERT INTO bot_memories (id, bot_id, owner_uid, peer_uid, mem_key, content, weight, source, created_at, updated_at)
		VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$9)
		ON CONFLICT (bot_id, peer_uid, mem_key) DO UPDATE
		SET content = EXCLUDED.content, weight = EXCLUDED.weight,
		    source = EXCLUDED.source, updated_at = EXCLUDED.updated_at
		RETURNING id
	`, newID("bm"), bot.ID, me.ID, peerUID, key, content, weight, source, now).Scan(&id)
	if err != nil {
		return nil, err
	}
	return map[string]any{"memory": map[string]any{
		"id": id, "key": key, "content": content, "weight": weight,
		"source": source, "createdAt": now, "updatedAt": now,
	}, "peerUid": peerUID}, nil
}

func (c *requestContext) actBotMemoryDelete() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	botID := strings.TrimSpace(stringArg(c.Body, "botId"))
	if _, err := c.loadOwnedBot(botID, me.ID); err != nil {
		return nil, err
	}
	memoryID := strings.TrimSpace(stringArg(c.Body, "memoryId"))
	key := strings.TrimSpace(stringArg(c.Body, "key"))
	peerUID := strings.TrimSpace(stringArg(c.Body, "peerUid"))
	if peerUID == "" {
		peerUID = me.ID
	}
	if memoryID != "" {
		_, err = c.App.db.Exec(c.Ctx,
			`DELETE FROM bot_memories WHERE id = $1 AND bot_id = $2 AND owner_uid = $3`,
			memoryID, botID, me.ID)
	} else if key != "" {
		_, err = c.App.db.Exec(c.Ctx,
			`DELETE FROM bot_memories WHERE bot_id = $1 AND peer_uid = $2 AND mem_key = $3 AND owner_uid = $4`,
			botID, peerUID, key, me.ID)
	} else {
		return nil, badRequest("EMPTY", "缺少要删除的记忆")
	}
	if err != nil {
		return nil, err
	}
	return map[string]any{"ok": true}, nil
}

// actBotCompanionOpen 打开（或创建）与陪伴型机器人的 1:1 会话。
func (c *requestContext) actBotCompanionOpen() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	botID := strings.TrimSpace(stringArg(c.Body, "botId"))
	bot, err := c.loadOwnedBot(botID, me.ID)
	if err != nil {
		return nil, err
	}
	if !bot.Enabled {
		return nil, badRequest("BOT_DISABLED", "机器人已停用")
	}
	convID := singleConversationID(me.ID, bot.ID)
	now := nowMillis()
	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return nil, err
	}
	defer func() { _ = tx.Rollback(c.Ctx) }()
	if _, err := tx.Exec(c.Ctx, `
		INSERT INTO conversations (id, type, created_at, updated_at) VALUES ($1,'single',$2,$2)
		ON CONFLICT (id) DO NOTHING
	`, convID, now); err != nil {
		return nil, err
	}
	for _, uid := range []string{me.ID, bot.ID} {
		if _, err := tx.Exec(c.Ctx, `
			INSERT INTO conversation_members (conv_id, user_id, role, joined_at)
			VALUES ($1,$2,'member',$3) ON CONFLICT DO NOTHING
		`, convID, uid, now); err != nil {
			return nil, err
		}
	}
	if _, err := tx.Exec(c.Ctx, `
		INSERT INTO bot_threads (bot_id, peer_uid, conv_id, relation_stage, updated_at)
		VALUES ($1,$2,$3,'companion',$4)
		ON CONFLICT (bot_id, peer_uid) DO UPDATE SET conv_id = EXCLUDED.conv_id, updated_at = EXCLUDED.updated_at
	`, bot.ID, me.ID, convID, now); err != nil {
		return nil, err
	}
	if err := tx.Commit(c.Ctx); err != nil {
		return nil, err
	}
	return map[string]any{"convId": convID, "bot": bot.json()}, nil
}

type botProactiveSlot struct {
	text      string
	deliverAt int64
}

// ensureCompanionConversation 保证陪伴型机器人在消息列表里有一条真实会话。
// 可重复调用，已存在的会话和成员关系不会重复插入。
func (c *requestContext) ensureCompanionConversation(ownerUID, botID string) (string, error) {
	convID := singleConversationID(ownerUID, botID)
	now := nowMillis()
	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return "", err
	}
	defer func() { _ = tx.Rollback(c.Ctx) }()
	if _, err := tx.Exec(c.Ctx, `
		INSERT INTO conversations (id, type, created_at, updated_at) VALUES ($1,'single',$2,$2)
		ON CONFLICT (id) DO NOTHING
	`, convID, now); err != nil {
		return "", err
	}
	for _, uid := range []string{ownerUID, botID} {
		if _, err := tx.Exec(c.Ctx, `
			INSERT INTO conversation_members (conv_id, user_id, role, joined_at)
			VALUES ($1,$2,'member',$3) ON CONFLICT DO NOTHING
		`, convID, uid, now); err != nil {
			return "", err
		}
	}
	if _, err := tx.Exec(c.Ctx, `
		INSERT INTO bot_threads (bot_id, peer_uid, conv_id, relation_stage, updated_at)
		VALUES ($1,$2,$3,'companion',$4)
		ON CONFLICT (bot_id, peer_uid) DO UPDATE
		SET conv_id = EXCLUDED.conv_id, updated_at = EXCLUDED.updated_at
	`, botID, ownerUID, convID, now); err != nil {
		return "", err
	}
	if err := tx.Commit(c.Ctx); err != nil {
		return "", err
	}
	return convID, nil
}

func shiftOutOfQuietHours(at int64, wakeAt, sleepAt int) int64 {
	if wakeAt == sleepAt {
		return at
	}
	t := time.UnixMilli(at).In(botZone)
	minute := t.Hour()*60 + t.Minute()
	inQuiet := false
	if wakeAt < sleepAt {
		inQuiet = minute >= sleepAt || minute < wakeAt
	} else {
		inQuiet = minute >= sleepAt && minute < wakeAt
	}
	if !inQuiet {
		return at
	}
	next := time.Date(t.Year(), t.Month(), t.Day(), wakeAt/60, wakeAt%60, 0, 0, t.Location())
	if !next.After(t) {
		next = next.Add(24 * time.Hour)
	}
	return next.UnixMilli()
}

// actBotProactiveSchedule 接收客户端预生成的主动消息，交给 jobs.go 定时投递。
func (c *requestContext) actBotProactiveSchedule() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	botID := strings.TrimSpace(stringArg(c.Body, "botId"))
	bot, err := c.loadOwnedBot(botID, me.ID)
	if err != nil {
		return nil, err
	}
	if !bot.Enabled {
		return nil, badRequest("BOT_DISABLED", "机器人已停用")
	}
	if bot.Proactivity == "off" || bot.DailyLimit <= 0 {
		return nil, badRequest("PROACTIVE_OFF", "这个机器人没有开启主动消息")
	}
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	if _, ok := c.isMemberOf(convID, me.ID); !ok {
		return nil, badRequest("FORBIDDEN", "不在这个会话里")
	}
	peerUID := strings.TrimSpace(stringArg(c.Body, "peerUid"))
	if peerUID == "" {
		peerUID = me.ID
	}
	raw, _ := c.Body["items"].([]any)
	slots := make([]botProactiveSlot, 0, len(raw))
	for _, item := range raw {
		m, ok := item.(map[string]any)
		if !ok {
			continue
		}
		text := truncate(strings.TrimSpace(stringValue(m["text"])), maxBotProactiveText)
		if text == "" {
			continue
		}
		deliverAt := int64Value(m["deliverAt"])
		slots = append(slots, botProactiveSlot{text: text, deliverAt: deliverAt})
		if len(slots) >= maxBotProactiveItems {
			break
		}
	}
	if len(slots) == 0 {
		return nil, badRequest("EMPTY", "没有可安排的主动消息")
	}

	now := nowMillis()
	today := botDayKey(now)
	var pending int
	_ = c.App.db.QueryRow(c.Ctx, `
		SELECT COUNT(*) FROM social_docs
		WHERE kind = 'bot_proactive' AND deleted = FALSE
		  AND data->>'botId' = $1 AND data->>'convId' = $2
		  AND COALESCE(data->>'delivered','false') = 'false'
	`, bot.ID, convID).Scan(&pending)
	var deliveredToday int
	_ = c.App.db.QueryRow(c.Ctx, `
		SELECT CASE WHEN proactive_day = $3 THEN proactive_count ELSE 0 END
		FROM bot_threads WHERE bot_id = $1 AND peer_uid = $2
	`, bot.ID, peerUID, today).Scan(&deliveredToday)
	allowed := bot.DailyLimit - deliveredToday - pending
	if allowed <= 0 {
		return map[string]any{"scheduled": 0, "reason": "daily_limit"}, nil
	}
	if len(slots) > allowed {
		slots = slots[:allowed]
	}

	minAt := now + 60_000
	maxAt := now + 30*24*3600*1000
	scheduled := []any{}
	for _, slot := range slots {
		at := slot.deliverAt
		if at < minAt {
			at = minAt
		}
		if at > maxAt {
			at = maxAt
		}
		at = shiftOutOfQuietHours(at, bot.WakeAt, bot.SleepAt)
		data := map[string]any{
			"botId": bot.ID, "ownerUid": me.ID, "peerUid": peerUID,
			"convId": convID, "text": slot.text, "deliverAt": at,
		}
		doc, err := c.createDoc("bot_proactive", data)
		if err != nil {
			return nil, err
		}
		// 后台任务 15 秒一轮，提前 20 秒亮“正在输入”才能在消息到达前被看到。
		typingAtMillis := at - 20_000
		if typingAtMillis < now {
			typingAtMillis = now
		}
		_, _ = c.createDoc("bot_typing", map[string]any{
			"botId": bot.ID, "convId": convID, "at": typingAtMillis,
		})
		scheduled = append(scheduled, map[string]any{
			"id": doc.ID, "text": slot.text, "deliverAt": at,
		})
	}
	return map[string]any{"scheduled": len(scheduled), "items": scheduled}, nil
}

func (c *requestContext) actBotProactiveCancel() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	botID := strings.TrimSpace(stringArg(c.Body, "botId"))
	if _, err := c.loadOwnedBot(botID, me.ID); err != nil {
		return nil, err
	}
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	if convID == "" {
		return nil, badRequest("EMPTY", "缺少会话")
	}
	for _, kind := range []string{"bot_proactive", "bot_typing"} {
		_, _ = c.App.db.Exec(c.Ctx, `
			UPDATE social_docs SET deleted = TRUE, updated_at = $1
			WHERE kind = $2 AND deleted = FALSE AND data->>'botId' = $3 AND data->>'convId' = $4
			  AND COALESCE(data->>'delivered','false') = 'false'
		`, nowMillis(), kind, botID, convID)
	}
	return map[string]any{"ok": true}, nil
}

// actBotProactiveNudge 手动让机器人立刻说一句，生成放在服务端，App 关着也能收到。
func (c *requestContext) actBotProactiveNudge() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	botID := strings.TrimSpace(stringArg(c.Body, "botId"))
	bot, err := c.loadOwnedBot(botID, me.ID)
	if err != nil {
		return nil, err
	}
	if !bot.Enabled {
		return nil, badRequest("BOT_DISABLED", "机器人已停用")
	}
	if bot.Kind != "companion" {
		return map[string]any{"scheduled": 0, "reason": "twin_no_proactive"}, nil
	}
	if bot.Proactivity == "off" {
		return map[string]any{"scheduled": 0, "reason": "proactivity_off"}, nil
	}
	now := nowMillis()
	if !botAwake(now, bot.WakeAt, bot.SleepAt) {
		return map[string]any{"scheduled": 0, "reason": "sleeping"}, nil
	}
	if bot.DailyLimit <= 0 {
		return map[string]any{"scheduled": 0, "reason": "daily_limit"}, nil
	}
	convID, ensureErr := c.ensureCompanionConversation(me.ID, bot.ID)
	if ensureErr != nil {
		return nil, ensureErr
	}
	today := botDayKey(now)
	var deliveredToday int
	_ = c.App.db.QueryRow(c.Ctx, `
		SELECT CASE WHEN proactive_day = $3 THEN proactive_count ELSE 0 END
		FROM bot_threads WHERE bot_id = $1 AND peer_uid = $2
	`, bot.ID, me.ID, today).Scan(&deliveredToday)
	if deliveredToday >= bot.DailyLimit {
		return map[string]any{"scheduled": 0, "reason": "daily_limit", "convId": convID}, nil
	}
	_, _ = c.App.db.Exec(c.Ctx, `
		UPDATE bot_threads SET next_proactive_at = 0, updated_at = $3
		WHERE bot_id = $1 AND peer_uid = $2
	`, bot.ID, me.ID, now)
	// 客户端同步动作读超时 25 秒；这里必须更短，超时后由 planBotProactive 自动降级兜底文案。
	ctx, cancel := context.WithTimeout(context.Background(), 15*time.Second)
	defer cancel()
	engine := engineBot{
		ID: bot.ID, OwnerUID: bot.OwnerUID, Name: bot.Name, Kind: bot.Kind, Persona: bot.Persona,
		Archetype: bot.Archetype, Tone: bot.Tone, Proactivity: bot.Proactivity,
		Verbosity: bot.Verbosity, Interests: bot.Interests,
		DailyLimit: bot.DailyLimit, WakeAt: bot.WakeAt, SleepAt: bot.SleepAt,
		ConvID: convID,
	}
	c.App.cancelPendingBotBubbles(ctx, convID)
	markBotTyping(convID, bot.ID, nowMillis()+20_000)
	if !c.App.enqueueProactiveNow(ctx, engine, me.ID, convID) {
		return map[string]any{"scheduled": 0, "reason": "generation_failed", "convId": convID}, nil
	}
	return map[string]any{"scheduled": 1, "reason": "", "convId": convID}, nil
}

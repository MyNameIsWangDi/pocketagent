package app

import (
	"context"
	"log/slog"
	"strings"
	"time"
)

// RunJobs 启动轻量后台任务：定时消息投递、过期会话与匹配队列清理。
// 单机部署足够用；后续多实例时把定时消息改成独立 worker 即可。
func (a *App) RunJobs(ctx context.Context) {
	// 拟人回复、轻追、主动消息都以秒级体验为目标；2 秒轮询在单机小规模下开销很低。
	ticker := time.NewTicker(2 * time.Second)
	defer ticker.Stop()
	a.deliverScheduled(ctx)
	a.deliverBotProactive(ctx)
	a.deliverBotBubbles(ctx)
	a.deliverBotChases(ctx)
	a.deliverBotBubbles(ctx)
	a.scanProactive(ctx)
		a.cleanupRemote(ctx)
	for {
		select {
		case <-ctx.Done():
			return
		case <-ticker.C:
			a.deliverScheduled(ctx)
			a.deliverBotProactive(ctx)
			a.deliverBotBubbles(ctx)
			a.deliverBotChases(ctx)
			a.deliverBotBubbles(ctx)
			a.scanProactive(ctx)
			a.cleanupExpired(ctx)
			a.cleanupRemote(ctx)
		}
	}
}

func (a *App) deliverBotProactive(ctx context.Context) {
	a.emitBotTyping(ctx)
	a.deliverBotMessages(ctx)
}

// emitBotTyping 在主动消息到达前几秒把机器人写进"正在输入"状态。
func (a *App) emitBotTyping(ctx context.Context) {
	now := nowMillis()
	rows, err := a.db.Query(ctx, `
		SELECT id, data FROM social_docs
		WHERE kind = 'bot_typing' AND deleted = FALSE
		  AND COALESCE(data->>'delivered', 'false') = 'false'
		  AND CASE WHEN COALESCE(data->>'at','') ~ '^[0-9]+$'
		           THEN (data->>'at')::bigint ELSE 0 END <= $1
		ORDER BY created_at ASC LIMIT 100
	`, now)
	if err != nil {
		slog.Error("bot typing query", "error", err)
		return
	}
	type item struct {
		id     string
		convID string
		botID  string
	}
	items := []item{}
	for rows.Next() {
		var id string
		var raw []byte
		if err := rows.Scan(&id, &raw); err != nil {
			continue
		}
		data := decodeJSONMap(raw)
		items = append(items, item{
			id: id, convID: sval(data, "convId"), botID: sval(data, "botId"),
		})
	}
	rows.Close()
	for _, it := range items {
		if it.convID != "" && it.botID != "" {
			typingMu.Lock()
			bucket := typingAt[it.convID]
			if bucket == nil {
				bucket = map[string]int64{}
				typingAt[it.convID] = bucket
			}
			bucket[it.botID] = now
			typingMu.Unlock()
		}
		_, _ = a.db.Exec(ctx,
			`UPDATE social_docs SET data = data || '{"delivered":true}'::jsonb, updated_at = $1 WHERE id = $2`,
			now, it.id)
	}
}

func (a *App) deliverBotMessages(ctx context.Context) {
	now := nowMillis()
	tx, err := a.db.Begin(ctx)
	if err != nil {
		slog.Error("bot proactive tx", "error", err)
		return
	}
	defer func() { _ = tx.Rollback(ctx) }()

	rows, err := tx.Query(ctx, `
		SELECT d.id, d.owner_uid, d.data, COALESCE(b.name, ''), COALESCE(b.enabled, FALSE)
		FROM social_docs d
		LEFT JOIN bots b ON b.id = d.data->>'botId'
		WHERE d.kind = 'bot_proactive' AND d.deleted = FALSE
		  AND COALESCE(d.data->>'delivered', 'false') = 'false'
		  AND CASE WHEN COALESCE(d.data->>'deliverAt','') ~ '^[0-9]+$'
		           THEN (d.data->>'deliverAt')::bigint ELSE 0 END <= $1
		ORDER BY d.created_at ASC
		LIMIT 50
		FOR UPDATE OF d SKIP LOCKED
	`, now)
	if err != nil {
		slog.Error("bot proactive query", "error", err)
		return
	}
	type job struct {
		id      string
		owner   string
		data    map[string]any
		botName string
		enabled bool
	}
	jobs := []job{}
	for rows.Next() {
		var id, owner, botName string
		var raw []byte
		var enabled bool
		if err := rows.Scan(&id, &owner, &raw, &botName, &enabled); err != nil {
			slog.Error("bot proactive scan", "error", err)
			continue
		}
		jobs = append(jobs, job{
			id: id, owner: owner, data: decodeJSONMap(raw),
			botName: botName, enabled: enabled,
		})
	}
	rows.Close()

	for _, item := range jobs {
		botID := sval(item.data, "botId")
		convID := sval(item.data, "convId")
		peerUID := sval(item.data, "peerUid")
		text := strings.TrimSpace(sval(item.data, "text"))
		item.data["delivered"] = true
		item.data["deliveredAt"] = now
		if !item.enabled || item.botName == "" || botID == "" || convID == "" || text == "" {
			item.data["error"] = "invalid"
			_, _ = tx.Exec(ctx,
				`UPDATE social_docs SET data = $1, updated_at = $2 WHERE id = $3`,
				mustJSON(item.data), now, item.id)
			continue
		}
		var member bool
		_ = tx.QueryRow(ctx, `
			SELECT EXISTS(SELECT 1 FROM conversation_members WHERE conv_id = $1 AND user_id = $2)
		`, convID, item.owner).Scan(&member)
		if !member {
			item.data["error"] = "not_member"
			_, _ = tx.Exec(ctx,
				`UPDATE social_docs SET data = $1, updated_at = $2 WHERE id = $3`,
				mustJSON(item.data), now, item.id)
			continue
		}
		msgID := newID("msg")
		if _, err := tx.Exec(ctx, `
			INSERT INTO messages (id, conv_id, from_uid, kind, text, ai_name, ai_theme, created_at)
			VALUES ($1,$2,$3,'text',$4,$5,'violet',$6)
		`, msgID, convID, botID, text, item.botName, now); err != nil {
			slog.Error("bot proactive insert", "error", err, "id", item.id)
			continue
		}
		_, _ = tx.Exec(ctx,
			`UPDATE conversations SET updated_at = $1 WHERE id = $2`, now, convID)
		_, _ = tx.Exec(ctx, `
			UPDATE conversation_members SET unread_count = unread_count + 1
			WHERE conv_id = $1 AND user_id <> $2
		`, convID, botID)
		if peerUID == "" {
			peerUID = item.owner
		}
		_, _ = tx.Exec(ctx, `
			INSERT INTO bot_threads (bot_id, peer_uid, conv_id, proactive_day, proactive_count, last_proactive_at, updated_at)
			VALUES ($1,$2,$3,$4,1,$5,$5)
			ON CONFLICT (bot_id, peer_uid) DO UPDATE SET
				proactive_count = CASE WHEN bot_threads.proactive_day = EXCLUDED.proactive_day
					THEN bot_threads.proactive_count + 1 ELSE 1 END,
				proactive_day = EXCLUDED.proactive_day,
				last_proactive_at = EXCLUDED.last_proactive_at,
				conv_id = EXCLUDED.conv_id,
				updated_at = EXCLUDED.updated_at
		`, botID, peerUID, convID, botDayKey(now), now)
		item.data["messageId"] = msgID
		_, _ = tx.Exec(ctx,
			`UPDATE social_docs SET data = $1, updated_at = $2 WHERE id = $3`,
			mustJSON(item.data), now, item.id)
	}
	if err := tx.Commit(ctx); err != nil {
		slog.Error("bot proactive commit", "error", err)
	}
}

func (a *App) deliverScheduled(ctx context.Context) {
	now := nowMillis()
	tx, err := a.db.Begin(ctx)
	if err != nil {
		slog.Error("scheduled tx", "error", err)
		return
	}
	defer func() { _ = tx.Rollback(ctx) }()

	rows, err := tx.Query(ctx, `
		SELECT id, owner_uid, data
		FROM social_docs
		WHERE kind = 'scheduled' AND deleted = FALSE
		  AND COALESCE(data->>'delivered', 'false') = 'false'
		  AND CASE WHEN COALESCE(data->>'deliverAt','') ~ '^[0-9]+$'
		           THEN (data->>'deliverAt')::bigint ELSE 0 END <= $1
		ORDER BY created_at ASC
		LIMIT 50
		FOR UPDATE SKIP LOCKED
	`, now)
	if err != nil {
		slog.Error("scheduled query", "error", err)
		return
	}
	type job struct {
		id     string
		owner  string
		convID string
		text   string
		data   map[string]any
	}
	jobs := []job{}
	for rows.Next() {
		var id, owner string
		var raw []byte
		if err := rows.Scan(&id, &owner, &raw); err != nil {
			rows.Close()
			slog.Error("scheduled scan", "error", err)
			return
		}
		data := decodeJSONMap(raw)
		jobs = append(jobs, job{
			id: id, owner: owner, convID: sval(data, "convId"),
			text: sval(data, "text"), data: data,
		})
	}
	rows.Close()
	if err := rows.Err(); err != nil {
		slog.Error("scheduled rows", "error", err)
		return
	}

	for _, item := range jobs {
		item.data["delivered"] = true
		item.data["deliveredAt"] = now
		if item.convID == "" || item.text == "" {
			item.data["error"] = "invalid"
			if _, err := tx.Exec(ctx,
				`UPDATE social_docs SET data = $1, updated_at = $2 WHERE id = $3`,
				mustJSON(item.data), now, item.id); err != nil {
				slog.Error("scheduled invalid update", "error", err)
			}
			continue
		}
		var member bool
		err := tx.QueryRow(ctx, `
			SELECT EXISTS(SELECT 1 FROM conversation_members WHERE conv_id = $1 AND user_id = $2)
		`, item.convID, item.owner).Scan(&member)
		if err != nil || !member {
			item.data["error"] = "not_member"
			if _, err := tx.Exec(ctx,
				`UPDATE social_docs SET data = $1, updated_at = $2 WHERE id = $3`,
				mustJSON(item.data), now, item.id); err != nil {
				slog.Error("scheduled missing member update", "error", err)
			}
			continue
		}
		msgID := newID("msg")
		if _, err := tx.Exec(ctx, `
			INSERT INTO messages (id, conv_id, from_uid, kind, text, created_at)
			VALUES ($1,$2,$3,'text',$4,$5)
		`, msgID, item.convID, item.owner, item.text, now); err != nil {
			slog.Error("scheduled insert message", "error", err, "id", item.id)
			continue
		}
		if _, err := tx.Exec(ctx,
			`UPDATE conversations SET updated_at = $1 WHERE id = $2`, now, item.convID,
		); err != nil {
			slog.Error("scheduled touch conversation", "error", err)
		}
		if _, err := tx.Exec(ctx, `
			UPDATE conversation_members SET unread_count = unread_count + 1
			WHERE conv_id = $1 AND user_id <> $2
		`, item.convID, item.owner); err != nil {
			slog.Error("scheduled unread", "error", err)
		}
		item.data["messageId"] = msgID
		if _, err := tx.Exec(ctx,
			`UPDATE social_docs SET data = $1, updated_at = $2 WHERE id = $3`,
			mustJSON(item.data), now, item.id); err != nil {
			slog.Error("scheduled finish update", "error", err)
		}
	}
	if err := tx.Commit(ctx); err != nil {
		slog.Error("scheduled commit", "error", err)
	}
}

func (a *App) cleanupExpired(ctx context.Context) {
	now := nowMillis()
	if _, err := a.db.Exec(ctx, `DELETE FROM sessions WHERE expires_at < $1`, now); err != nil {
		slog.Error("cleanup sessions", "error", err)
	}
	if _, err := a.db.Exec(ctx,
		`DELETE FROM match_queue WHERE status = 'waiting' AND expires_at < $1`, now,
	); err != nil {
		slog.Error("cleanup match queue", "error", err)
	}
}

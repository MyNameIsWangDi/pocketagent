package app

import (
	"encoding/json"
	"strings"
)

func (c *requestContext) requireGroupOwner(convID string) (*conversation, error) {
	conv, err := c.loadConversation(convID, c.User.ID)
	if err != nil {
		return nil, badRequest("NO_GROUP", "群聊不存在")
	}
	if conv.Type == "single" {
		return nil, badRequest("NOT_GROUP", "这不是群聊")
	}
	if conv.Owner != c.User.ID && !c.isAdmin() {
		return nil, badRequest("FORBIDDEN", "只有群主可以操作")
	}
	return conv, nil
}

func (c *requestContext) actGroupCreate() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	name := truncate(strings.TrimSpace(stringArg(c.Body, "name")), 30)
	if name == "" {
		name = "我们的群聊"
	}
	members := stringListArg(c.Body, "memberUids")
	now := nowMillis()
	convID := newID("g")
	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return nil, err
	}
	defer func() { _ = tx.Rollback(c.Ctx) }()
	if _, err := tx.Exec(c.Ctx, `
		INSERT INTO conversations (id, type, name, avatar_seed, owner_uid, join_code, created_at, updated_at)
		VALUES ($1,'group',$2,$3,$4,$5,$6,$6)
	`, convID, name, now%6, me.ID, shortCode(6), now); err != nil {
		return nil, err
	}
	seen := map[string]bool{me.ID: true}
	if _, err := tx.Exec(c.Ctx, `
		INSERT INTO conversation_members (conv_id, user_id, role, joined_at) VALUES ($1,$2,'owner',$3)
	`, convID, me.ID, now); err != nil {
		return nil, err
	}
	for _, uid := range members {
		if uid == "" || seen[uid] {
			continue
		}
		seen[uid] = true
		if _, err := tx.Exec(c.Ctx, `
			INSERT INTO conversation_members (conv_id, user_id, role, joined_at) VALUES ($1,$2,'member',$3)
			ON CONFLICT DO NOTHING
		`, convID, uid, now); err != nil {
			return nil, err
		}
	}
	if _, err := tx.Exec(c.Ctx, `
		INSERT INTO messages (id, conv_id, from_uid, kind, text, created_at)
		VALUES ($1,$2,$3,'system',$4,$5)
	`, newID("msg"), convID, me.ID, "群聊已创建", now); err != nil {
		return nil, err
	}
	if err := tx.Commit(c.Ctx); err != nil {
		return nil, err
	}
	return map[string]any{"convId": convID}, nil
}

func (c *requestContext) actGroupAdd() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	conv, err := c.loadConversation(convID, c.User.ID)
	if err != nil {
		return nil, badRequest("NO_GROUP", "群聊不存在")
	}
	if conv.Type == "single" {
		return nil, badRequest("NOT_GROUP", "这不是群聊")
	}
	now := nowMillis()
	for _, uid := range stringListArg(c.Body, "memberUids") {
		uid = strings.TrimSpace(uid)
		if uid == "" || uid == me.ID {
			continue
		}
		// 机器人只能由领养它的用户拉进群，不能把别人的机器人塞进群。
		if isBotUID(uid) {
			var ownerUID string
			if err := c.App.db.QueryRow(c.Ctx, `
				SELECT owner_uid FROM bots
				WHERE id = $1 AND kind = 'companion' AND enabled = TRUE
			`, uid).Scan(&ownerUID); err != nil || ownerUID != me.ID {
				continue
			}
		}
		_, _ = c.App.db.Exec(c.Ctx, `
			INSERT INTO conversation_members (conv_id, user_id, role, joined_at) VALUES ($1,$2,'member',$3)
			ON CONFLICT DO NOTHING
		`, convID, uid, now)
	}
	// 成员变化要触发其他成员的增量同步
	_, _ = c.App.db.Exec(c.Ctx,
		`UPDATE conversations SET updated_at = $1 WHERE id = $2`, nowMillis(), convID)
	return map[string]any{}, nil
}

func (c *requestContext) actGroupLeave() (map[string]any, error) {
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	conv, err := c.loadConversation(convID, c.User.ID)
	if err != nil {
		return nil, badRequest("NO_GROUP", "群聊不存在")
	}
	if conv.Owner == c.User.ID {
		// 群主退群：转给最早加入的成员，没有别人就解散。
		var next string
		_ = c.App.db.QueryRow(c.Ctx, `
			SELECT user_id FROM conversation_members
			WHERE conv_id = $1 AND user_id <> $2 ORDER BY joined_at ASC LIMIT 1`,
			convID, c.User.ID).Scan(&next)
		if next == "" {
			_, _ = c.App.db.Exec(c.Ctx, `DELETE FROM conversations WHERE id = $1`, convID)
			return map[string]any{}, nil
		}
		_, _ = c.App.db.Exec(c.Ctx,
			`UPDATE conversations SET owner_uid = $1 WHERE id = $2`, next, convID)
		_, _ = c.App.db.Exec(c.Ctx,
			`UPDATE conversations SET updated_at = $1 WHERE id = $2`, nowMillis(), convID)
		_, _ = c.App.db.Exec(c.Ctx,
			`UPDATE conversation_members SET role = 'owner' WHERE conv_id = $1 AND user_id = $2`,
			convID, next)
	}
	_, err = c.App.db.Exec(c.Ctx,
		`DELETE FROM conversation_members WHERE conv_id = $1 AND user_id = $2`, convID, c.User.ID)
	_, _ = c.App.db.Exec(c.Ctx,
		`UPDATE conversations SET updated_at = $1 WHERE id = $2`, nowMillis(), convID)
	return map[string]any{}, err
}

func (c *requestContext) actGroupMembers() (map[string]any, error) {
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	conv, err := c.loadConversation(convID, c.User.ID)
	if err != nil {
		return nil, badRequest("NO_GROUP", "群聊不存在")
	}
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT `+profileColumns+`, cm.role
		FROM conversation_members cm JOIN users u ON u.id = cm.user_id
		WHERE cm.conv_id = $1 ORDER BY CASE cm.role WHEN 'owner' THEN 0 ELSE 1 END, cm.joined_at ASC
	`, convID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	members := []any{}
	for rows.Next() {
		var interests, privacy, badges []byte
		var p profile
		var role string
		dest := append(profileScanDest(&p, &interests, &privacy, &badges), &role)
		if err := rows.Scan(dest...); err != nil {
			return nil, err
		}
		p.Interests = jsonStrings(interests)
		p.Badges = jsonStrings(badges)
		p.Privacy = normalizePrivacy(privacy)
		c.applyMeta(&p, c.User.ID)
		members = append(members, p.publicJSON())
	}
	return map[string]any{"members": members, "owner": conv.Owner}, nil
}

func (c *requestContext) actGroupRename() (map[string]any, error) {
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	if _, err := c.requireGroupOwner(convID); err != nil {
		return nil, err
	}
	name := truncate(strings.TrimSpace(stringArg(c.Body, "name")), 30)
	if name == "" {
		return nil, badRequest("EMPTY", "群名称不能为空")
	}
	_, err := c.App.db.Exec(c.Ctx,
		`UPDATE conversations SET name = $1, updated_at = $2 WHERE id = $3`, name, nowMillis(), convID)
	return map[string]any{}, err
}

func (c *requestContext) actGroupAnnouncement() (map[string]any, error) {
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	if _, err := c.requireGroupOwner(convID); err != nil {
		return nil, err
	}
	text := truncate(strings.TrimSpace(stringArg(c.Body, "announcement")), 500)
	_, err := c.App.db.Exec(c.Ctx,
		`UPDATE conversations SET announcement = $1, updated_at = $2 WHERE id = $3`,
		text, nowMillis(), convID)
	return map[string]any{}, err
}

func (c *requestContext) actGroupPinMessage() (map[string]any, error) {
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	conv, err := c.requireGroupOwner(convID)
	if err != nil {
		return nil, err
	}
	_ = conv
	msgID := strings.TrimSpace(stringArg(c.Body, "messageId"))
	if msgID == "" {
		_, err = c.App.db.Exec(c.Ctx,
			`UPDATE conversations SET pinned_message = NULL, updated_at = $1 WHERE id = $2`,
			nowMillis(), convID)
		return map[string]any{"pinnedMessage": nil}, err
	}
	var text, fromUID string
	var createdAt int64
	if err := c.App.db.QueryRow(c.Ctx,
		`SELECT text, from_uid, created_at FROM messages WHERE id = $1 AND conv_id = $2`,
		msgID, convID).Scan(&text, &fromUID, &createdAt); err != nil {
		return nil, badRequest("NO_MESSAGE", "消息不存在")
	}
	name := ""
	if p, err := c.loadProfile(fromUID); err == nil {
		name = p.NickName
	}
	pinned := map[string]any{
		"id": msgID, "text": truncate(text, 200), "fromUid": fromUID, "senderName": name,
		"createdAt": createdAt, "addedBy": c.User.ID, "addedAt": nowMillis(),
	}
	if _, err := c.App.db.Exec(c.Ctx,
		`UPDATE conversations SET pinned_message = $1, updated_at = $2 WHERE id = $3`,
		mustJSON(pinned), nowMillis(), convID); err != nil {
		return nil, err
	}
	return map[string]any{"pinnedMessage": pinned}, nil
}

func (c *requestContext) actGroupSlowMode() (map[string]any, error) {
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	if _, err := c.requireGroupOwner(convID); err != nil {
		return nil, err
	}
	seconds := intArg(c.Body, "seconds")
	if seconds != 0 && seconds != 5 && seconds != 10 && seconds != 30 && seconds != 60 {
		seconds = 0
	}
	_, err := c.App.db.Exec(c.Ctx,
		`UPDATE conversations SET slow_mode_seconds = $1, updated_at = $2 WHERE id = $3`,
		seconds, nowMillis(), convID)
	return map[string]any{"seconds": seconds}, err
}

func (c *requestContext) actGroupEssence() (map[string]any, error) {
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	conv, err := c.loadConversation(convID, c.User.ID)
	if err != nil {
		return nil, badRequest("NO_GROUP", "群聊不存在")
	}
	items := []map[string]any{}
	if len(conv.PinnedMessage) > 0 {
		_ = json.Unmarshal(conv.PinnedMessage, &items)
	}
	op := stringArg(c.Body, "op")
	if op == "" {
		op = "list"
	}
	if op == "add" {
		if conv.Owner != c.User.ID && !c.isAdmin() {
			return nil, badRequest("FORBIDDEN", "只有群主可以设置群精华")
		}
		msgID := strings.TrimSpace(stringArg(c.Body, "messageId"))
		var text, fromUID string
		var createdAt int64
		if err := c.App.db.QueryRow(c.Ctx,
			`SELECT text, from_uid, created_at FROM messages WHERE id = $1 AND conv_id = $2`,
			msgID, convID).Scan(&text, &fromUID, &createdAt); err != nil {
			return nil, badRequest("NO_MESSAGE", "消息不存在")
		}
		name := ""
		if p, err := c.loadProfile(fromUID); err == nil {
			name = p.NickName
		}
		exists := false
		for _, item := range items {
			if item["id"] == msgID {
				exists = true
			}
		}
		if !exists {
			items = append([]map[string]any{{
				"id": msgID, "text": truncate(text, 200), "fromUid": fromUID,
				"senderName": name, "createdAt": createdAt, "addedBy": c.User.ID, "addedAt": nowMillis(),
			}}, items...)
			if len(items) > 50 {
				items = items[:50]
			}
		}
	}
	if op == "remove" {
		if conv.Owner != c.User.ID && !c.isAdmin() {
			return nil, badRequest("FORBIDDEN", "只有群主可以移除群精华")
		}
		msgID := strings.TrimSpace(stringArg(c.Body, "messageId"))
		next := items[:0]
		for _, item := range items {
			if item["id"] != msgID {
				next = append(next, item)
			}
		}
		items = next
	}
	if op == "add" || op == "remove" {
		if _, err := c.App.db.Exec(c.Ctx,
			`UPDATE conversations SET essence = $1, updated_at = $2 WHERE id = $3`,
			mustJSON(items), nowMillis(), convID); err != nil {
			return nil, err
		}
	}
	if items == nil {
		items = []map[string]any{}
	}
	out := make([]any, 0, len(items))
	for _, item := range items {
		out = append(out, item)
	}
	return map[string]any{"items": out}, nil
}

func (c *requestContext) actGroupKick() (map[string]any, error) {
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	if _, err := c.requireGroupOwner(convID); err != nil {
		return nil, err
	}
	uid := strings.TrimSpace(stringArg(c.Body, "uid"))
	_, err := c.App.db.Exec(c.Ctx,
		`DELETE FROM conversation_members WHERE conv_id = $1 AND user_id = $2 AND role <> 'owner'`,
		convID, uid)
	_, _ = c.App.db.Exec(c.Ctx,
		`UPDATE conversations SET updated_at = $1 WHERE id = $2`, nowMillis(), convID)
	return map[string]any{}, err
}

func (c *requestContext) actGroupJoin() (map[string]any, error) {
	code := strings.TrimSpace(stringArg(c.Body, "code"))
	if code == "" {
		return nil, badRequest("EMPTY", "请输入群号或邀请码")
	}
	var convID string
	err := c.App.db.QueryRow(c.Ctx, `
		SELECT id FROM conversations
		WHERE type = 'group' AND (id = $1 OR UPPER(join_code) = UPPER($1) OR LOWER(name) = LOWER($1))
		LIMIT 1`, code).Scan(&convID)
	if err != nil {
		return nil, badRequest("NO_GROUP", "未找到群聊")
	}
	var exists bool
	_ = c.App.db.QueryRow(c.Ctx,
		`SELECT EXISTS(SELECT 1 FROM conversation_members WHERE conv_id = $1 AND user_id = $2)`,
		convID, c.User.ID).Scan(&exists)
	if !exists {
		_, err = c.App.db.Exec(c.Ctx, `
			INSERT INTO conversation_members (conv_id, user_id, role, joined_at) VALUES ($1,$2,'member',$3)
			ON CONFLICT DO NOTHING
		`, convID, c.User.ID, nowMillis())
		// 新成员本地没有这个会话，必须 bump 让增量同步把它推下去
		_, _ = c.App.db.Exec(c.Ctx,
			`UPDATE conversations SET updated_at = $1 WHERE id = $2`, nowMillis(), convID)
	}
	return map[string]any{"convId": convID, "alreadyIn": exists}, err
}

func (c *requestContext) actGroupTransfer() (map[string]any, error) {
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	if _, err := c.requireGroupOwner(convID); err != nil {
		return nil, err
	}
	uid := strings.TrimSpace(stringArg(c.Body, "uid"))
	var exists bool
	_ = c.App.db.QueryRow(c.Ctx,
		`SELECT EXISTS(SELECT 1 FROM conversation_members WHERE conv_id = $1 AND user_id = $2)`,
		convID, uid).Scan(&exists)
	if !exists {
		return nil, badRequest("NO_MEMBER", "对方不在群里")
	}
	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return nil, err
	}
	defer func() { _ = tx.Rollback(c.Ctx) }()
	_, _ = tx.Exec(c.Ctx, `UPDATE conversations SET owner_uid = $1 WHERE id = $2`, uid, convID)
	_, _ = tx.Exec(c.Ctx,
		`UPDATE conversation_members SET role = 'member' WHERE conv_id = $1 AND user_id = $2`,
		convID, c.User.ID)
	_, _ = tx.Exec(c.Ctx,
		`UPDATE conversation_members SET role = 'owner' WHERE conv_id = $1 AND user_id = $2`,
		convID, uid)
	return map[string]any{}, tx.Commit(c.Ctx)
}

func (c *requestContext) actGroupDismiss() (map[string]any, error) {
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	if _, err := c.requireGroupOwner(convID); err != nil {
		return nil, err
	}
	_, err := c.App.db.Exec(c.Ctx, `DELETE FROM conversations WHERE id = $1 AND type = 'group'`, convID)
	return map[string]any{}, err
}

func (c *requestContext) actGroupVisibility() (map[string]any, error) {
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	if _, err := c.requireGroupOwner(convID); err != nil {
		return nil, err
	}
	description := truncate(strings.TrimSpace(stringArg(c.Body, "description")), 160)
	tags := stringListArg(c.Body, "tags")
	if len(tags) > 5 {
		tags = tags[:5]
	}
	if tags == nil {
		tags = []string{}
	}
	_, err := c.App.db.Exec(c.Ctx, `
		UPDATE conversations SET discoverable = $1, description = $2, tags = $3, updated_at = $4
		WHERE id = $5
	`, boolArg(c.Body, "discoverable"), description, mustJSON(tags), nowMillis(), convID)
	return map[string]any{}, err
}

func (c *requestContext) actGroupDiscover() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	keyword := strings.TrimSpace(stringArg(c.Body, "keyword"))
	tag := strings.TrimSpace(stringArg(c.Body, "tag"))
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT c.id FROM conversations c
		WHERE c.discoverable = TRUE AND c.type = 'group'
		  AND ($1 = '' OR c.name ILIKE '%'||$1||'%' OR c.description ILIKE '%'||$1||'%')
		  AND ($2 = '' OR c.tags @> $3::jsonb)
		ORDER BY c.updated_at DESC LIMIT 60
	`, keyword, tag, string(mustJSON([]string{tag})))
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	ids := []string{}
	for rows.Next() {
		var id string
		if rows.Scan(&id) == nil {
			ids = append(ids, id)
		}
	}
	out := []any{}
	for _, id := range ids {
		cv, err := c.loadConversation(id, me.ID)
		if err != nil {
			continue
		}
		out = append(out, c.conversationJSON(cv, me.ID))
	}
	return map[string]any{"rooms": out}, nil
}

func (c *requestContext) actGroupButler() (map[string]any, error) {
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	if _, err := c.requireGroupOwner(convID); err != nil {
		return nil, err
	}
	butler := map[string]any{}
	if value, ok := c.Body["butler"]; ok && value != nil {
		if parsed, ok := value.(map[string]any); ok {
			butler = parsed
		}
	} else {
		butler = map[string]any{
			"enabled":     boolArg(c.Body, "enabled"),
			"welcomeText": truncate(strings.TrimSpace(stringArg(c.Body, "welcomeText")), 200),
			"qaRules":     jsonAny(rawArg(c.Body, "qaRules"), []any{}),
		}
	}
	_, err := c.App.db.Exec(c.Ctx,
		`UPDATE conversations SET butler = $1, updated_at = $2 WHERE id = $3`,
		mustJSON(butler), nowMillis(), convID)
	return map[string]any{}, err
}

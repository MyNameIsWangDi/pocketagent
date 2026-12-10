package app

import (
	"encoding/json"
	"strings"
	"time"
)

func docInt64(value any) int64 {
	switch typed := value.(type) {
	case json.Number:
		parsed, _ := typed.Int64()
		return parsed
	case float64:
		return int64(typed)
	case int64:
		return typed
	case int:
		return int64(typed)
	default:
		return 0
	}
}

// ---------------------------------------------------------------- 草稿箱

func (c *requestContext) actDraftSave() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	draft, _ := c.Body["draft"].(map[string]any)
	if draft == nil {
		return nil, badRequest("EMPTY", "草稿内容为空")
	}
	id := strings.TrimSpace(stringArg(c.Body, "id"))
	if id != "" {
		doc, err := c.getDoc("post_draft", id)
		if err == nil && doc.Owner == me.ID {
			doc.Data = draft
			if err := c.saveDoc(doc); err != nil {
				return nil, err
			}
			return map[string]any{"id": doc.ID, "updatedAt": doc.UpdatedAt}, nil
		}
	}
	doc, err := c.createDoc("post_draft", draft)
	if err != nil {
		return nil, err
	}
	return map[string]any{"id": doc.ID, "updatedAt": doc.UpdatedAt}, nil
}

func (c *requestContext) actDraftList() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	docs, err := c.listDocs("post_draft", 60, "owner_uid = $2", me.ID)
	if err != nil {
		return nil, err
	}
	out := []any{}
	for _, doc := range docs {
		out = append(out, map[string]any{
			"id": doc.ID, "draft": doc.Data, "updatedAt": doc.UpdatedAt,
		})
	}
	return map[string]any{"items": out}, nil
}

func (c *requestContext) actDraftDelete() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	id := strings.TrimSpace(stringArg(c.Body, "id"))
	if id == "" {
		return nil, badRequest("EMPTY", "缺少草稿 ID")
	}
	_, err = c.App.db.Exec(c.Ctx, `
		UPDATE social_docs SET deleted = TRUE, updated_at = $1
		WHERE id = $2 AND kind = 'post_draft' AND owner_uid = $3`,
		nowMillis(), id, me.ID)
	return map[string]any{}, err
}

// ---------------------------------------------------------------- 访客

func (c *requestContext) actVisitRecord() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	target := strings.TrimSpace(stringArg(c.Body, "uid"))
	if target == "" || target == me.ID {
		return map[string]any{"recorded": false}, nil
	}
	if hide, _ := me.Privacy["hideVisits"].(bool); hide {
		return map[string]any{"recorded": false}, nil
	}
	var exists bool
	if err := c.App.db.QueryRow(c.Ctx,
		`SELECT EXISTS(SELECT 1 FROM users WHERE id = $1)`, target).Scan(&exists); err != nil || !exists {
		return map[string]any{"recorded": false}, nil
	}
	now := nowMillis()
	var id string
	var updated int64
	err = c.App.db.QueryRow(c.Ctx, `
		SELECT COALESCE(MAX(id), ''), COALESCE(MAX(updated_at), 0) FROM social_docs
		WHERE kind = 'profile_visit' AND owner_uid = $1
		  AND data->>'visitorUid' = $2 AND deleted = FALSE`, target, me.ID).Scan(&id, &updated)
	if err != nil {
		return nil, err
	}
	switch {
	case id != "" && now-updated < int64((24*time.Hour)/time.Millisecond):
		_, err = c.App.db.Exec(c.Ctx, `
			UPDATE social_docs SET data = $1, updated_at = $2 WHERE id = $3`,
			mustJSON(map[string]any{"visitorUid": me.ID, "at": now}), now, id)
	default:
		_, err = c.App.db.Exec(c.Ctx, `
			INSERT INTO social_docs (id, kind, owner_uid, ref_id, data, created_at, updated_at)
			VALUES ($1, 'profile_visit', $2, '', $3, $4, $4)`,
			newID("visit"), target, mustJSON(map[string]any{"visitorUid": me.ID, "at": now}), now)
	}
	if err != nil {
		return nil, err
	}
	return map[string]any{"recorded": true}, nil
}

func (c *requestContext) actVisitList() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	docs, err := c.listDocs("profile_visit", 120, "owner_uid = $2", me.ID)
	if err != nil {
		return nil, err
	}
	seen := map[string]bool{}
	type visitRow struct {
		uid string
		at  int64
	}
	rows := []visitRow{}
	uids := []string{}
	for _, doc := range docs {
		uid := stringValue(doc.Data["visitorUid"])
		if uid == "" || seen[uid] {
			continue
		}
		seen[uid] = true
		at := docInt64(doc.Data["at"])
		if at == 0 {
			at = doc.UpdatedAt
		}
		rows = append(rows, visitRow{uid: uid, at: at})
		uids = append(uids, uid)
	}
	profiles := c.loadProfiles(uids)
	out := []any{}
	for _, row := range rows {
		profile, ok := profiles[row.uid]
		if !ok {
			continue
		}
		out = append(out, map[string]any{"profile": profile.json(), "at": row.at})
	}
	return map[string]any{"visitors": out}, nil
}

package app

import (
	"errors"
	"strings"

	"github.com/jackc/pgx/v5"
)

var matchTopics = []string{
	"随便聊", "聊天解闷", "学习", "工作", "游戏", "音乐",
	"电影", "旅行", "情感", "AI 科技", "运动", "美食",
}

func (c *requestContext) matchResult(status, convID string, peer *profile, shared []string, wait int, anonymous bool) map[string]any {
	var peerJSON any
	if peer != nil && !anonymous {
		p := *peer
		peerJSON = p.publicJSON()
	}
	icebreaker := ""
	if len(shared) > 0 {
		switch shared[0] {
		case "学习":
			icebreaker = "你们都喜欢学习，聊聊最近在准备什么考试？"
		case "游戏":
			icebreaker = "都在玩游戏，最近在肝哪一款？"
		case "音乐":
			icebreaker = "从最近单曲循环的一首歌开始聊吧。"
		case "电影":
			icebreaker = "最近看过的电影里，哪部最想推荐？"
		case "美食":
			icebreaker = "先安利一家你学校附近最好吃的店。"
		default:
			icebreaker = "你们都对「" + shared[0] + "」感兴趣，从它开始聊吧。"
		}
	} else if status == "matched" {
		icebreaker = "打个招呼，介绍一下今天的自己吧。"
	}
	return map[string]any{
		"status": status, "convId": convID, "peer": peerJSON,
		"sharedTags": tagsOrEmpty(shared), "waitSeconds": wait,
		"icebreaker": icebreaker, "anonymous": anonymous,
	}
}

func (c *requestContext) actMatchFind() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	topics := stringListArg(c.Body, "topics")
	if len(topics) > 5 {
		topics = topics[:5]
	}
	if len(topics) == 0 {
		topics = []string{"随便聊"}
	}
	sameCampus := boolArg(c.Body, "sameCampus")
	sameGrade := boolArg(c.Body, "sameGrade")
	anonymous := boolArg(c.Body, "anonymous")
	if sameCampus && me.Campus == "" {
		sameCampus = false
	}
	if sameGrade && me.Grade == "" {
		sameGrade = false
	}
	now := nowMillis()
	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return nil, err
	}
	defer func() { _ = tx.Rollback(c.Ctx) }()
	_, _ = tx.Exec(c.Ctx, `DELETE FROM match_queue WHERE user_id = $1`, me.ID)
	if _, err := tx.Exec(c.Ctx, `
		INSERT INTO match_queue (user_id, topics, same_campus, same_grade, anonymous, status,
			created_at, updated_at, expires_at)
		VALUES ($1,$2,$3,$4,$5,'waiting',$6,$6,$7)
	`, me.ID, mustJSON(topics), sameCampus, sameGrade, anonymous, now, now+5*60*1000); err != nil {
		return nil, err
	}
	args := []any{me.ID, now}
	where := []string{"q.user_id <> $1", "q.status = 'waiting'", "q.expires_at > $2"}
	if sameCampus {
		args = append(args, me.Campus)
		where = append(where, "COALESCE(u.campus,'') = $"+itoa(len(args)))
	}
	if sameGrade {
		args = append(args, me.Grade)
		where = append(where, "COALESCE(u.grade,'') = $"+itoa(len(args)))
	}
	args = append(args, topics)
	where = append(where, "q.topics ?| $"+itoa(len(args))+"::text[]")
	query := `
		SELECT q.user_id, q.topics, q.anonymous
		FROM match_queue q JOIN users u ON u.id = q.user_id
		WHERE ` + strings.Join(where, " AND ") + `
		  AND NOT EXISTS(SELECT 1 FROM blocks b
			WHERE (b.user_id = $1 AND b.target_uid = q.user_id) OR (b.user_id = q.user_id AND b.target_uid = $1))
		ORDER BY q.created_at ASC
		FOR UPDATE OF q SKIP LOCKED
		LIMIT 1`
	var peerUID string
	var peerTopicsRaw []byte
	var peerAnon bool
	err = tx.QueryRow(c.Ctx, query, args...).Scan(&peerUID, &peerTopicsRaw, &peerAnon)
	if errors.Is(err, pgx.ErrNoRows) {
		if err := tx.Commit(c.Ctx); err != nil {
			return nil, err
		}
		shared := topics
		return c.matchResult("waiting", "", nil, shared, 0, anonymous), nil
	}
	if err != nil {
		return nil, err
	}
	peer, err := c.loadProfile(peerUID)
	if err != nil {
		return nil, err
	}
	peerTopics := jsonStrings(peerTopicsRaw)
	shared := intersect(topics, peerTopics)
	convID := singleConversationID(me.ID, peerUID)
	if _, err := tx.Exec(c.Ctx, `
		INSERT INTO conversations (id, type, created_at, updated_at) VALUES ($1,'single',$2,$2)
		ON CONFLICT (id) DO UPDATE SET updated_at = EXCLUDED.updated_at
	`, convID, now); err != nil {
		return nil, err
	}
	for _, uid := range []string{me.ID, peerUID} {
		if _, err := tx.Exec(c.Ctx, `
			INSERT INTO conversation_members (conv_id, user_id, role, joined_at) VALUES ($1,$2,'member',$3)
			ON CONFLICT DO NOTHING
		`, convID, uid, now); err != nil {
			return nil, err
		}
	}
	_, _ = tx.Exec(c.Ctx, `
		UPDATE match_queue SET status = 'matched', matched_uid = $1, conv_id = $2,
			updated_at = $3, expires_at = $4 WHERE user_id = $5
	`, peerUID, convID, now, now+24*3600*1000, me.ID)
	_, _ = tx.Exec(c.Ctx, `
		UPDATE match_queue SET status = 'matched', matched_uid = $1, conv_id = $2,
			updated_at = $3, expires_at = $4 WHERE user_id = $5
	`, me.ID, convID, now, now+24*3600*1000, peerUID)
	for _, uid := range []string{me.ID, peerUID} {
		_, _ = tx.Exec(c.Ctx, `
			INSERT INTO match_history (id, user_id, peer_uid, conv_id, topics, anonymous, created_at)
			VALUES ($1,$2,$3,$4,$5,$6,$7)
		`, newID("mh"), uid, map[string]string{me.ID: peerUID, peerUID: me.ID}[uid],
			convID, mustJSON(shared), anonymous || peerAnon, now)
	}
	if _, err := tx.Exec(c.Ctx, `
		INSERT INTO messages (id, conv_id, from_uid, kind, text, created_at)
		VALUES ($1,$2,$3,'system',$4,$5)
	`, newID("msg"), convID, "u_ai_bot", "你们匹配成功啦，从共同话题开始聊吧", now); err != nil {
		return nil, err
	}
	if err := tx.Commit(c.Ctx); err != nil {
		return nil, err
	}
	return c.matchResult("matched", convID, &peer, shared, 0, anonymous), nil
}

func intersect(a, b []string) []string {
	set := map[string]bool{}
	for _, item := range b {
		set[item] = true
	}
	out := []string{}
	for _, item := range a {
		if set[item] {
			out = append(out, item)
		}
	}
	return out
}

func (c *requestContext) actMatchStatus() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	var status, convID, peerUID string
	var anonymous bool
	var createdAt int64
	err = c.App.db.QueryRow(c.Ctx, `
		SELECT status, conv_id, matched_uid, anonymous, created_at FROM match_queue WHERE user_id = $1
	`, me.ID).Scan(&status, &convID, &peerUID, &anonymous, &createdAt)
	if errors.Is(err, pgx.ErrNoRows) {
		return c.matchResult("idle", "", nil, nil, 0, false), nil
	}
	if err != nil {
		return nil, err
	}
	if status == "matched" {
		var peer profile
		peer, err = c.loadProfile(peerUID)
		if err != nil {
			return c.matchResult("idle", "", nil, nil, 0, anonymous), nil
		}
		return c.matchResult("matched", convID, &peer, nil, 0, anonymous), nil
	}
	wait := int((nowMillis() - createdAt) / 1000)
	return c.matchResult(status, "", nil, nil, wait, anonymous), nil
}

func (c *requestContext) actMatchStats() (map[string]any, error) {
	if _, err := c.me(); err != nil {
		return nil, err
	}
	var count int
	if err := c.App.db.QueryRow(c.Ctx, `
		SELECT COUNT(*) FROM match_queue WHERE status = 'waiting' AND expires_at > $1
	`, nowMillis()).Scan(&count); err != nil {
		return nil, err
	}
	return map[string]any{"count": count}, nil
}

func (c *requestContext) actMatchCancel() (map[string]any, error) {
	if _, err := c.me(); err != nil {
		return nil, err
	}
	_, err := c.App.db.Exec(c.Ctx, `DELETE FROM match_queue WHERE user_id = $1`, c.User.ID)
	return map[string]any{}, err
}

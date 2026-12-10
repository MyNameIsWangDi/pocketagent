package app

import (
	"strings"
)

type socialDoc struct {
	ID        string
	Kind      string
	Owner     string
	RefID     string
	Data      map[string]any
	CreatedAt int64
	UpdatedAt int64
}

func (c *requestContext) createDoc(kind string, data map[string]any) (socialDoc, error) {
	now := nowMillis()
	doc := socialDoc{
		ID: newID(kind), Kind: kind, Owner: c.User.ID, Data: data, CreatedAt: now, UpdatedAt: now,
	}
	_, err := c.App.db.Exec(c.Ctx, `
		INSERT INTO social_docs (id, kind, owner_uid, ref_id, data, created_at, updated_at)
		VALUES ($1,$2,$3,$4,$5,$6,$6)
	`, doc.ID, kind, doc.Owner, stringValue(data["refId"]), mustJSON(data), now)
	return doc, err
}

func (c *requestContext) getDoc(kind, id string) (socialDoc, error) {
	var doc socialDoc
	var raw []byte
	err := c.App.db.QueryRow(c.Ctx, `
		SELECT id, kind, owner_uid, ref_id, data, created_at, updated_at
		FROM social_docs WHERE id = $1 AND kind = $2 AND deleted = FALSE
	`, id, kind).Scan(&doc.ID, &doc.Kind, &doc.Owner, &doc.RefID, &raw, &doc.CreatedAt, &doc.UpdatedAt)
	if err != nil {
		return doc, err
	}
	doc.Data = decodeJSONMap(raw)
	return doc, nil
}

func (c *requestContext) saveDoc(doc socialDoc) error {
	now := nowMillis()
	_, err := c.App.db.Exec(c.Ctx, `
		UPDATE social_docs SET data = $1, updated_at = $2 WHERE id = $3
	`, mustJSON(doc.Data), now, doc.ID)
	doc.UpdatedAt = now
	return err
}

func (c *requestContext) listDocs(kind string, limit int, filter string, args ...any) ([]socialDoc, error) {
	if limit <= 0 || limit > 200 {
		limit = 60
	}
	query := `SELECT id, kind, owner_uid, ref_id, data, created_at, updated_at
		FROM social_docs WHERE kind = $1 AND deleted = FALSE`
	if filter != "" {
		query += " AND " + filter
	}
	query += " ORDER BY created_at DESC LIMIT " + itoa(limit)
	rows, err := c.App.db.Query(c.Ctx, query, append([]any{kind}, args...)...)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []socialDoc{}
	for rows.Next() {
		var doc socialDoc
		var raw []byte
		if err := rows.Scan(&doc.ID, &doc.Kind, &doc.Owner, &doc.RefID, &raw,
			&doc.CreatedAt, &doc.UpdatedAt); err != nil {
			return nil, err
		}
		doc.Data = decodeJSONMap(raw)
		out = append(out, doc)
	}
	return out, nil
}

func sval(m map[string]any, key string) string {
	return stringValue(m[key])
}

func ival(m map[string]any, key string) int {
	return intValue(m[key])
}

func lval(m map[string]any, key string) int64 {
	return int64Value(m[key])
}

func bval(m map[string]any, key string) bool {
	value, _ := m[key].(bool)
	return value
}

func sliceOf(m map[string]any, key string) []any {
	if value, ok := m[key].([]any); ok {
		return value
	}
	return []any{}
}

/* ---------------------------------------------------------------- 状态圈 */

func (c *requestContext) actStoryList() (map[string]any, error) {
	if c.User == nil {
		return map[string]any{"stories": []any{}}, nil
	}
	docs, err := c.listDocs("story", 80, "created_at > $2", nowMillis()-24*3600*1000)
	if err != nil {
		return nil, err
	}
	out := []any{}
	for _, doc := range docs {
		data := doc.Data
		out = append(out, map[string]any{
			"id": doc.ID, "uid": doc.Owner, "nickName": sval(data, "nickName"),
			"avatarSeed": ival(data, "avatarSeed"), "avatarUrl": sval(data, "avatarUrl"),
			"emoji": sval(data, "emoji"), "text": sval(data, "text"), "bgKey": sval(data, "bgKey"),
			"reactions": data["reactions"], "createdAt": doc.CreatedAt,
			"expiresAt": doc.CreatedAt + 24*3600*1000, "mine": doc.Owner == c.User.ID,
		})
	}
	return map[string]any{"stories": out}, nil
}

func (c *requestContext) actStoryPublish() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	text := truncate(strings.TrimSpace(stringArg(c.Body, "text")), 60)
	if text == "" {
		return nil, badRequest("EMPTY", "写点什么吧")
	}
	data := map[string]any{
		"nickName": me.NickName, "avatarSeed": me.AvatarSeed, "avatarUrl": me.AvatarURL,
		"emoji": defaultString(stringArg(c.Body, "emoji"), "✨"), "text": text,
		"bgKey": defaultString(stringArg(c.Body, "bgKey"), "emerald"), "reactions": map[string]any{},
	}
	doc, err := c.createDoc("story", data)
	if err != nil {
		return nil, err
	}
	return map[string]any{"story": map[string]any{
		"id": doc.ID, "uid": me.ID, "nickName": me.NickName, "avatarSeed": me.AvatarSeed,
		"avatarUrl": me.AvatarURL, "emoji": data["emoji"], "text": text, "bgKey": data["bgKey"],
		"reactions": map[string]any{}, "createdAt": doc.CreatedAt,
		"expiresAt": doc.CreatedAt + 24*3600*1000, "mine": true,
	}}, nil
}

func (c *requestContext) actStoryReact() (map[string]any, error) {
	if _, err := c.me(); err != nil {
		return nil, err
	}
	doc, err := c.getDoc("story", stringArg(c.Body, "storyId"))
	if err != nil {
		return nil, badRequest("NO_STORY", "动态不存在")
	}
	emoji := truncate(stringArg(c.Body, "emoji"), 4)
	if emoji == "" {
		emoji = "❤️"
	}
	reactions, _ := doc.Data["reactions"].(map[string]any)
	if reactions == nil {
		reactions = map[string]any{}
	}
	list := toStringList(reactions[emoji])
	next := []string{}
	found := false
	for _, uid := range list {
		if uid == c.User.ID {
			found = true
			continue
		}
		next = append(next, uid)
	}
	if !found {
		next = append(next, c.User.ID)
	}
	reactions[emoji] = next
	doc.Data["reactions"] = reactions
	if err := c.saveDoc(doc); err != nil {
		return nil, err
	}
	return map[string]any{"reactions": reactions}, nil
}

/* ---------------------------------------------------------------- 漂流瓶 */

func (c *requestContext) bottleJSON(doc socialDoc, me string) map[string]any {
	data := doc.Data
	messages := []any{}
	for _, item := range sliceOf(data, "messages") {
		entry, _ := item.(map[string]any)
		if entry == nil {
			continue
		}
		messages = append(messages, map[string]any{
			"id": sval(entry, "id"), "fromMe": sval(entry, "fromUid") == me,
			"senderAlias": sval(entry, "senderAlias"), "text": sval(entry, "text"),
			"createdAt": lval(entry, "createdAt"),
		})
	}
	return map[string]any{
		"id": doc.ID, "mine": doc.Owner == me, "status": sval(data, "status"),
		"mood": sval(data, "mood"), "text": sval(data, "text"), "card": data["card"],
		"campus": sval(data, "campus"), "myAlias": sval(data, "myAlias"),
		"peerAlias": sval(data, "peerAlias"), "peerProfile": nil,
		"messages": messages, "myUnlocked": bval(data, "myUnlocked"),
		"peerUnlocked": bval(data, "peerUnlocked"), "convId": sval(data, "convId"),
		"createdAt": doc.CreatedAt, "updatedAt": doc.UpdatedAt,
	}
}

func (c *requestContext) actBottleThrow() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	text := truncate(strings.TrimSpace(stringArg(c.Body, "text")), 400)
	if text == "" {
		return nil, badRequest("EMPTY", "写点心事再扔出去")
	}
	alias := "海岸" + itoa(int(nowMillis()%900)+100)
	data := map[string]any{
		"status": "floating", "mood": defaultString(stringArg(c.Body, "mood"), "倾诉"),
		"text": text, "card": c.Body["card"], "campus": me.Campus, "myAlias": alias,
		"peerAlias": "", "peerUid": "", "messages": []any{}, "myUnlocked": false,
		"peerUnlocked": false, "convId": "",
	}
	doc, err := c.createDoc("bottle", data)
	if err != nil {
		return nil, err
	}
	return map[string]any{"bottle": c.bottleJSON(doc, me.ID)}, nil
}

func (c *requestContext) actBottleMine() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	docs, err := c.listDocs("bottle", 50, "(owner_uid = $2 OR data->>'peerUid' = $2)", me.ID)
	if err != nil {
		return nil, err
	}
	out := []any{}
	for _, doc := range docs {
		out = append(out, c.bottleJSON(doc, me.ID))
	}
	return map[string]any{"bottles": out}, nil
}

func (c *requestContext) actBottlePick() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	var id string
	err = c.App.db.QueryRow(c.Ctx, `
		SELECT id FROM social_docs
		WHERE kind = 'bottle' AND deleted = FALSE AND owner_uid <> $1
		  AND data->>'peerUid' = '' AND data->>'status' = 'floating'
		ORDER BY RANDOM() LIMIT 1`, me.ID).Scan(&id)
	if err != nil {
		return nil, badRequest("NO_BOTTLE", "海里暂时没有漂流瓶，过一会儿再来")
	}
	doc, err := c.getDoc("bottle", id)
	if err != nil {
		return nil, err
	}
	doc.Data["peerUid"] = me.ID
	doc.Data["peerAlias"] = "拾光" + itoa(int(nowMillis()%900)+100)
	doc.Data["status"] = "active"
	if err := c.saveDoc(doc); err != nil {
		return nil, err
	}
	return map[string]any{"bottle": c.bottleJSON(doc, me.ID)}, nil
}

func (c *requestContext) actBottleReply() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	doc, err := c.getDoc("bottle", stringArg(c.Body, "bottleId"))
	if err != nil {
		return nil, badRequest("NO_BOTTLE", "漂流瓶不存在")
	}
	text := truncate(strings.TrimSpace(stringArg(c.Body, "text")), 400)
	if text == "" {
		return nil, badRequest("EMPTY", "回复不能为空")
	}
	messages := sliceOf(doc.Data, "messages")
	messages = append(messages, map[string]any{
		"id": newID("bm"), "fromUid": me.ID, "senderAlias": sval(doc.Data, "peerAlias"),
		"text": text, "createdAt": nowMillis(),
	})
	doc.Data["messages"] = messages
	if err := c.saveDoc(doc); err != nil {
		return nil, err
	}
	return map[string]any{"bottle": c.bottleJSON(doc, me.ID)}, nil
}

func (c *requestContext) actBottleUnlock() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	doc, err := c.getDoc("bottle", stringArg(c.Body, "bottleId"))
	if err != nil {
		return nil, badRequest("NO_BOTTLE", "漂流瓶不存在")
	}
	if doc.Owner == me.ID {
		doc.Data["myUnlocked"] = true
	} else {
		doc.Data["peerUnlocked"] = true
	}
	convID := sval(doc.Data, "convId")
	peerUID := sval(doc.Data, "peerUid")
	if bval(doc.Data, "myUnlocked") && bval(doc.Data, "peerUnlocked") && peerUID != "" {
		if convID == "" {
			convID = singleConversationID(doc.Owner, peerUID)
			now := nowMillis()
			_, _ = c.App.db.Exec(c.Ctx, `
				INSERT INTO conversations (id, type, created_at, updated_at) VALUES ($1,'single',$2,$2)
				ON CONFLICT DO NOTHING`, convID, now)
			for _, uid := range []string{doc.Owner, peerUID} {
				_, _ = c.App.db.Exec(c.Ctx, `
					INSERT INTO conversation_members (conv_id, user_id, role, joined_at)
					VALUES ($1,$2,'member',$3) ON CONFLICT DO NOTHING`, convID, uid, now)
			}
			doc.Data["convId"] = convID
		}
		doc.Data["status"] = "unlocked"
	}
	if err := c.saveDoc(doc); err != nil {
		return nil, err
	}
	return map[string]any{"bottle": c.bottleJSON(doc, me.ID), "convId": convID}, nil
}

func (c *requestContext) actBottleDiscard() (map[string]any, error) {
	if _, err := c.me(); err != nil {
		return nil, err
	}
	_, err := c.App.db.Exec(c.Ctx,
		`UPDATE social_docs SET deleted = TRUE WHERE id = $1 AND kind = 'bottle' AND owner_uid = $2`,
		stringArg(c.Body, "bottleId"), c.User.ID)
	return map[string]any{}, err
}

/* ---------------------------------------------------------------- 时光胶囊 */

func (c *requestContext) capsuleJSON(doc socialDoc, me string) map[string]any {
	data := doc.Data
	unlockAt := lval(data, "unlockAt")
	return map[string]any{
		"id": doc.ID, "title": sval(data, "title"), "fromUid": doc.Owner,
		"fromName": sval(data, "fromName"), "toUid": sval(data, "toUid"),
		"toName": sval(data, "toName"), "text": sval(data, "text"),
		"opened": bval(data, "opened"), "canOpen": nowMillis() >= unlockAt,
		"unlockAt": unlockAt, "createdAt": doc.CreatedAt, "mine": doc.Owner == me,
	}
}

func (c *requestContext) actCapsuleList() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	docs, err := c.listDocs("capsule", 50, "(owner_uid = $2 OR data->>'toUid' = $2)", me.ID)
	if err != nil {
		return nil, err
	}
	out := []any{}
	for _, doc := range docs {
		out = append(out, c.capsuleJSON(doc, me.ID))
	}
	return map[string]any{"capsules": out}, nil
}

func (c *requestContext) actCapsuleCreate() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	title := truncate(strings.TrimSpace(stringArg(c.Body, "title")), 40)
	text := truncate(strings.TrimSpace(stringArg(c.Body, "text")), 1000)
	if text == "" {
		return nil, badRequest("EMPTY", "写点想留给未来的话")
	}
	days := intArg(c.Body, "days")
	if days < 1 {
		days = 30
	}
	if days > 3650 {
		days = 3650
	}
	toUID := strings.TrimSpace(stringArg(c.Body, "toUid"))
	toName := ""
	if toUID != "" {
		if p, err := c.loadProfile(toUID); err == nil {
			toName = p.NickName
		}
	}
	data := map[string]any{
		"title": title, "fromName": me.NickName, "toUid": toUID, "toName": toName,
		"text": text, "opened": false, "unlockAt": nowMillis() + int64(days)*24*3600*1000,
	}
	if _, err := c.createDoc("capsule", data); err != nil {
		return nil, err
	}
	return map[string]any{}, nil
}

func (c *requestContext) actCapsuleOpen() (map[string]any, error) {
	if _, err := c.me(); err != nil {
		return nil, err
	}
	doc, err := c.getDoc("capsule", stringArg(c.Body, "capsuleId"))
	if err != nil {
		return nil, badRequest("NO_CAPSULE", "胶囊不存在")
	}
	if lval(doc.Data, "unlockAt") > nowMillis() {
		return nil, badRequest("LOCKED", "还没到开启时间")
	}
	doc.Data["opened"] = true
	_ = c.saveDoc(doc)
	return map[string]any{"text": sval(doc.Data, "text")}, nil
}

/* ---------------------------------------------------------------- 辩论擂台 */

func (c *requestContext) debateJSON(doc socialDoc, me string) map[string]any {
	data := doc.Data
	pro := toStringList(data["proVoters"])
	con := toStringList(data["conVoters"])
	comments := []any{}
	for _, item := range sliceOf(data, "comments") {
		if entry, ok := item.(map[string]any); ok {
			comments = append(comments, entry)
		}
	}
	mySide := ""
	for _, uid := range pro {
		if uid == me {
			mySide = "pro"
		}
	}
	for _, uid := range con {
		if uid == me {
			mySide = "con"
		}
	}
	return map[string]any{
		"id": doc.ID, "title": sval(data, "title"), "proLabel": sval(data, "proLabel"),
		"conLabel": sval(data, "conLabel"), "proCount": len(pro), "conCount": len(con),
		"mySide": mySide, "comments": comments, "creatorName": sval(data, "creatorName"),
		"createdAt": doc.CreatedAt,
	}
}

func (c *requestContext) actDebateList() (map[string]any, error) {
	me := ""
	if c.User != nil {
		me = c.User.ID
	}
	docs, err := c.listDocs("debate", 40, "")
	if err != nil {
		return nil, err
	}
	out := []any{}
	for _, doc := range docs {
		out = append(out, c.debateJSON(doc, me))
	}
	return map[string]any{"debates": out}, nil
}

func (c *requestContext) actDebateCreate() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	title := truncate(strings.TrimSpace(stringArg(c.Body, "title")), 80)
	if title == "" {
		return nil, badRequest("EMPTY", "请输入辩题")
	}
	data := map[string]any{
		"title": title, "proLabel": defaultString(stringArg(c.Body, "proLabel"), "支持"),
		"conLabel": defaultString(stringArg(c.Body, "conLabel"), "反对"),
		"proVoters": []string{}, "conVoters": []string{}, "comments": []any{},
		"creatorName": me.NickName,
	}
	doc, err := c.createDoc("debate", data)
	if err != nil {
		return nil, err
	}
	return map[string]any{"debate": c.debateJSON(doc, me.ID)}, nil
}

func (c *requestContext) actDebateVote() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	doc, err := c.getDoc("debate", stringArg(c.Body, "debateId"))
	if err != nil {
		return nil, badRequest("NO_DEBATE", "辩论不存在")
	}
	side := stringArg(c.Body, "side")
	pro := toStringList(doc.Data["proVoters"])
	con := toStringList(doc.Data["conVoters"])
	nextPro, nextCon := []string{}, []string{}
	for _, uid := range pro {
		if uid != me.ID {
			nextPro = append(nextPro, uid)
		}
	}
	for _, uid := range con {
		if uid != me.ID {
			nextCon = append(nextCon, uid)
		}
	}
	if side == "pro" {
		nextPro = append(nextPro, me.ID)
	} else if side == "con" {
		nextCon = append(nextCon, me.ID)
	}
	doc.Data["proVoters"] = nextPro
	doc.Data["conVoters"] = nextCon
	if err := c.saveDoc(doc); err != nil {
		return nil, err
	}
	return map[string]any{"debate": c.debateJSON(doc, me.ID)}, nil
}

func (c *requestContext) actDebateComment() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	doc, err := c.getDoc("debate", stringArg(c.Body, "debateId"))
	if err != nil {
		return nil, badRequest("NO_DEBATE", "辩论不存在")
	}
	text := truncate(strings.TrimSpace(stringArg(c.Body, "text")), 200)
	if text == "" {
		return nil, badRequest("EMPTY", "说点什么")
	}
	comments := sliceOf(doc.Data, "comments")
	comments = append(comments, map[string]any{
		"id": newID("dc"), "uid": me.ID, "nickName": me.NickName,
		"side": defaultString(stringArg(c.Body, "side"), "pro"), "text": text,
		"createdAt": nowMillis(),
	})
	doc.Data["comments"] = comments
	if err := c.saveDoc(doc); err != nil {
		return nil, err
	}
	return map[string]any{"debate": c.debateJSON(doc, me.ID)}, nil
}

/* ---------------------------------------------------------------- 习惯打卡 */

func (c *requestContext) habitJSON(doc socialDoc) map[string]any {
	data := doc.Data
	return map[string]any{
		"id": doc.ID, "uid": doc.Owner, "nickName": sval(data, "nickName"),
		"title": sval(data, "title"), "icon": sval(data, "icon"),
		"targetDays": ival(data, "targetDays"), "checkedDates": toStringList(data["checkedDates"]),
		"streak": ival(data, "streak"), "totalCheckins": ival(data, "totalCheckins"),
		"checkedToday": bval(data, "checkedToday"), "createdAt": doc.CreatedAt,
	}
}

func (c *requestContext) actHabitList() (map[string]any, error) {
	me := ""
	if c.User != nil {
		me = c.User.ID
	}
	docs, err := c.listDocs("habit", 80, "")
	if err != nil {
		return nil, err
	}
	mine := []any{}
	community := []any{}
	for _, doc := range docs {
		item := c.habitJSON(doc)
		if doc.Owner == me {
			mine = append(mine, item)
		} else {
			community = append(community, item)
		}
	}
	if len(community) > 20 {
		community = community[:20]
	}
	return map[string]any{"myHabits": mine, "communityHabits": community}, nil
}

func (c *requestContext) actHabitCreate() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	title := truncate(strings.TrimSpace(stringArg(c.Body, "title")), 40)
	if title == "" {
		return nil, badRequest("EMPTY", "请输入习惯名称")
	}
	data := map[string]any{
		"nickName": me.NickName, "title": title, "icon": defaultString(stringArg(c.Body, "icon"), "🔥"),
		"targetDays": intArg(c.Body, "targetDays"), "checkedDates": []string{},
		"streak": 0, "totalCheckins": 0, "checkedToday": false,
	}
	if ival(data, "targetDays") <= 0 {
		data["targetDays"] = 21
	}
	if _, err := c.createDoc("habit", data); err != nil {
		return nil, err
	}
	return c.actHabitList()
}

func (c *requestContext) actHabitCheckin() (map[string]any, error) {
	if _, err := c.me(); err != nil {
		return nil, err
	}
	doc, err := c.getDoc("habit", stringArg(c.Body, "habitId"))
	if err != nil {
		return nil, badRequest("NO_HABIT", "习惯不存在")
	}
	dates := toStringList(doc.Data["checkedDates"])
	today := dateKey(nowMillis())
	found := false
	for _, value := range dates {
		if value == today {
			found = true
		}
	}
	if !found {
		dates = append(dates, today)
		doc.Data["totalCheckins"] = ival(doc.Data, "totalCheckins") + 1
		doc.Data["streak"] = ival(doc.Data, "streak") + 1
	}
	doc.Data["checkedDates"] = dates
	doc.Data["checkedToday"] = true
	if err := c.saveDoc(doc); err != nil {
		return nil, err
	}
	return c.actHabitList()
}

/* ---------------------------------------------------------------- 跳蚤拍卖 */

func (c *requestContext) auctionJSON(doc socialDoc) map[string]any {
	data := doc.Data
	bids := []any{}
	for _, item := range sliceOf(data, "bids") {
		if entry, ok := item.(map[string]any); ok {
			bids = append(bids, entry)
		}
	}
	return map[string]any{
		"id": doc.ID, "title": sval(data, "title"), "description": sval(data, "description"),
		"category": sval(data, "category"), "startPriceCents": lval(data, "startPriceCents"),
		"stepCents": lval(data, "stepCents"), "currentPriceCents": lval(data, "currentPriceCents"),
		"sellerUid": doc.Owner, "sellerName": sval(data, "sellerName"),
		"topBidderUid": sval(data, "topBidderUid"), "topBidderName": sval(data, "topBidderName"),
		"bids": bids, "endsAt": lval(data, "endsAt"), "createdAt": doc.CreatedAt,
	}
}

func (c *requestContext) actAuctionList() (map[string]any, error) {
	docs, err := c.listDocs("auction", 40, "")
	if err != nil {
		return nil, err
	}
	out := []any{}
	for _, doc := range docs {
		out = append(out, c.auctionJSON(doc))
	}
	return map[string]any{"auctions": out}, nil
}

func (c *requestContext) actAuctionCreate() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	title := truncate(strings.TrimSpace(stringArg(c.Body, "title")), 60)
	if title == "" {
		return nil, badRequest("EMPTY", "请输入商品名称")
	}
	start := int64Arg(c.Body, "startPriceCents")
	if start <= 0 {
		start = 100
	}
	hours := intArg(c.Body, "hours")
	if hours <= 0 {
		hours = 24
	}
	data := map[string]any{
		"title": title, "description": truncate(stringArg(c.Body, "description"), 300),
		"category": defaultString(stringArg(c.Body, "category"), "数码闲置"),
		"startPriceCents": start, "stepCents": int64Arg(c.Body, "stepCents"),
		"currentPriceCents": start, "sellerName": me.NickName, "topBidderUid": "",
		"topBidderName": "", "bids": []any{}, "endsAt": nowMillis() + int64(hours)*3600*1000,
	}
	if lval(data, "stepCents") <= 0 {
		data["stepCents"] = 500
	}
	doc, err := c.createDoc("auction", data)
	if err != nil {
		return nil, err
	}
	return map[string]any{"auction": c.auctionJSON(doc)}, nil
}

func (c *requestContext) actAuctionBid() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	doc, err := c.getDoc("auction", stringArg(c.Body, "auctionId"))
	if err != nil {
		return nil, badRequest("NO_AUCTION", "拍卖不存在")
	}
	if lval(doc.Data, "endsAt") < nowMillis() {
		return nil, badRequest("ENDED", "拍卖已结束")
	}
	price := int64Arg(c.Body, "priceCents")
	if price < lval(doc.Data, "currentPriceCents")+lval(doc.Data, "stepCents") {
		return nil, badRequest("LOW_BID", "出价需要高于当前价加价幅度")
	}
	bids := sliceOf(doc.Data, "bids")
	bids = append([]any{map[string]any{
		"uid": me.ID, "nickName": me.NickName, "priceCents": price, "createdAt": nowMillis(),
	}}, bids...)
	doc.Data["bids"] = bids
	doc.Data["currentPriceCents"] = price
	doc.Data["topBidderUid"] = me.ID
	doc.Data["topBidderName"] = me.NickName
	if err := c.saveDoc(doc); err != nil {
		return nil, err
	}
	return map[string]any{"auction": c.auctionJSON(doc)}, nil
}

/* ---------------------------------------------------------------- 悬赏问答 */

func (c *requestContext) bountyJSON(doc socialDoc) map[string]any {
	data := doc.Data
	replies := []any{}
	for _, item := range sliceOf(data, "replies") {
		if entry, ok := item.(map[string]any); ok {
			replies = append(replies, entry)
		}
	}
	return map[string]any{
		"id": doc.ID, "title": sval(data, "title"), "detail": sval(data, "detail"),
		"subject": sval(data, "subject"), "rewardPoints": ival(data, "rewardPoints"),
		"authorUid": doc.Owner, "authorName": sval(data, "authorName"),
		"solved": bval(data, "solved"), "acceptedReplyId": sval(data, "acceptedReplyId"),
		"replies": replies, "createdAt": doc.CreatedAt,
	}
}

func (c *requestContext) actBountyList() (map[string]any, error) {
	subject := stringArg(c.Body, "subject")
	filter := ""
	args := []any{}
	if subject != "" && subject != "全部" {
		filter = "data->>'subject' = $2"
		args = append(args, subject)
	}
	docs, err := c.listDocs("bounty", 50, filter, args...)
	if err != nil {
		return nil, err
	}
	out := []any{}
	for _, doc := range docs {
		out = append(out, c.bountyJSON(doc))
	}
	return map[string]any{"bounties": out}, nil
}

func (c *requestContext) actBountyCreate() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	title := truncate(strings.TrimSpace(stringArg(c.Body, "title")), 80)
	if title == "" {
		return nil, badRequest("EMPTY", "请输入问题标题")
	}
	data := map[string]any{
		"title": title, "detail": truncate(stringArg(c.Body, "detail"), 1000),
		"subject": defaultString(stringArg(c.Body, "subject"), "高数/专业课"),
		"rewardPoints": intArg(c.Body, "rewardPoints"), "authorName": me.NickName,
		"solved": false, "acceptedReplyId": "", "replies": []any{},
	}
	if ival(data, "rewardPoints") <= 0 {
		data["rewardPoints"] = 15
	}
	doc, err := c.createDoc("bounty", data)
	if err != nil {
		return nil, err
	}
	return map[string]any{"bounty": c.bountyJSON(doc)}, nil
}

func (c *requestContext) actBountyReply() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	doc, err := c.getDoc("bounty", stringArg(c.Body, "bountyId"))
	if err != nil {
		return nil, badRequest("NO_BOUNTY", "悬赏不存在")
	}
	text := truncate(strings.TrimSpace(stringArg(c.Body, "text")), 600)
	if text == "" {
		return nil, badRequest("EMPTY", "回复不能为空")
	}
	replies := sliceOf(doc.Data, "replies")
	replies = append(replies, map[string]any{
		"id": newID("br"), "uid": me.ID, "nickName": me.NickName, "text": text,
		"createdAt": nowMillis(),
	})
	doc.Data["replies"] = replies
	if err := c.saveDoc(doc); err != nil {
		return nil, err
	}
	return map[string]any{"bounty": c.bountyJSON(doc)}, nil
}

func (c *requestContext) actBountyAccept() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	doc, err := c.getDoc("bounty", stringArg(c.Body, "bountyId"))
	if err != nil {
		return nil, badRequest("NO_BOUNTY", "悬赏不存在")
	}
	if doc.Owner != me.ID {
		return nil, badRequest("FORBIDDEN", "只有提问者可以采纳")
	}
	doc.Data["solved"] = true
	doc.Data["acceptedReplyId"] = stringArg(c.Body, "replyId")
	if err := c.saveDoc(doc); err != nil {
		return nil, err
	}
	return map[string]any{"bounty": c.bountyJSON(doc)}, nil
}

/* ---------------------------------------------------------------- 社团 */

func (c *requestContext) clubJSON(doc socialDoc, me string) map[string]any {
	data := doc.Data
	members := []any{}
	joined := false
	for _, item := range sliceOf(data, "members") {
		entry, ok := item.(map[string]any)
		if !ok {
			continue
		}
		members = append(members, entry)
		if sval(entry, "uid") == me {
			joined = true
		}
	}
	return map[string]any{
		"id": doc.ID, "name": sval(data, "name"), "category": sval(data, "category"),
		"slogan": sval(data, "slogan"), "emoji": sval(data, "emoji"),
		"presidentName": sval(data, "presidentName"), "memberCount": len(members),
		"members": members, "joined": joined, "convId": sval(data, "convId"),
		"createdAt": doc.CreatedAt,
	}
}

func (c *requestContext) actClubList() (map[string]any, error) {
	me := ""
	if c.User != nil {
		me = c.User.ID
	}
	docs, err := c.listDocs("club", 60, "")
	if err != nil {
		return nil, err
	}
	out := []any{}
	for _, doc := range docs {
		out = append(out, c.clubJSON(doc, me))
	}
	return map[string]any{"clubs": out}, nil
}

func (c *requestContext) actClubCreate() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	name := truncate(strings.TrimSpace(stringArg(c.Body, "name")), 40)
	if name == "" {
		return nil, badRequest("EMPTY", "请输入社团名称")
	}
	data := map[string]any{
		"name": name, "category": defaultString(stringArg(c.Body, "category"), "兴趣"),
		"slogan": truncate(stringArg(c.Body, "slogan"), 80),
		"emoji":  defaultString(stringArg(c.Body, "emoji"), "🎪"),
		"presidentName": me.NickName, "members": []any{map[string]any{
			"uid": me.ID, "nickName": me.NickName, "avatarSeed": me.AvatarSeed,
		}}, "convId": "",
	}
	doc, err := c.createDoc("club", data)
	if err != nil {
		return nil, err
	}
	return map[string]any{"clubId": doc.ID}, nil
}

func (c *requestContext) actClubJoin() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	doc, err := c.getDoc("club", stringArg(c.Body, "clubId"))
	if err != nil {
		return nil, badRequest("NO_CLUB", "社团不存在")
	}
	members := sliceOf(doc.Data, "members")
	found := false
	for _, item := range members {
		if entry, ok := item.(map[string]any); ok && sval(entry, "uid") == me.ID {
			found = true
		}
	}
	if !found {
		members = append(members, map[string]any{
			"uid": me.ID, "nickName": me.NickName, "avatarSeed": me.AvatarSeed,
		})
	}
	doc.Data["members"] = members
	if err := c.saveDoc(doc); err != nil {
		return nil, err
	}
	return map[string]any{"clubId": doc.ID}, nil
}

/* ---------------------------------------------------------------- 毕业墙 / 心愿 */

func (c *requestContext) actMemoryList() (map[string]any, error) {
	me := ""
	if c.User != nil {
		me = c.User.ID
	}
	docs, err := c.listDocs("memory", 60, "")
	if err != nil {
		return nil, err
	}
	out := []any{}
	for _, doc := range docs {
		data := doc.Data
		likes := toStringList(data["likes"])
		liked := false
		for _, uid := range likes {
			if uid == me {
				liked = true
			}
		}
		out = append(out, map[string]any{
			"id": doc.ID, "tag": sval(data, "tag"), "yearLabel": sval(data, "yearLabel"),
			"title": sval(data, "title"), "text": sval(data, "text"), "authorUid": doc.Owner,
			"authorName": sval(data, "authorName"), "avatarSeed": ival(data, "avatarSeed"),
			"likeCount": len(likes), "liked": liked, "createdAt": doc.CreatedAt,
		})
	}
	return map[string]any{"memories": out}, nil
}

func (c *requestContext) actMemoryCreate() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	text := truncate(strings.TrimSpace(stringArg(c.Body, "text")), 600)
	if text == "" {
		return nil, badRequest("EMPTY", "写点回忆吧")
	}
	data := map[string]any{
		"tag": defaultString(stringArg(c.Body, "tag"), "毕业墙"),
		"yearLabel": defaultString(stringArg(c.Body, "yearLabel"), ""),
		"title": truncate(stringArg(c.Body, "title"), 60), "text": text,
		"authorName": me.NickName, "avatarSeed": me.AvatarSeed, "likes": []string{},
	}
	doc, err := c.createDoc("memory", data)
	if err != nil {
		return nil, err
	}
	return map[string]any{"memory": map[string]any{
		"id": doc.ID, "tag": data["tag"], "yearLabel": data["yearLabel"], "title": data["title"],
		"text": text, "authorUid": me.ID, "authorName": me.NickName, "avatarSeed": me.AvatarSeed,
		"likeCount": 0, "liked": false, "createdAt": doc.CreatedAt,
	}}, nil
}

func (c *requestContext) actMemoryLike() (map[string]any, error) {
	if _, err := c.me(); err != nil {
		return nil, err
	}
	doc, err := c.getDoc("memory", stringArg(c.Body, "memoryId"))
	if err != nil {
		return nil, badRequest("NO_MEMORY", "内容不存在")
	}
	likes := toStringList(doc.Data["likes"])
	next := []string{}
	found := false
	for _, uid := range likes {
		if uid == c.User.ID {
			found = true
			continue
		}
		next = append(next, uid)
	}
	if !found {
		next = append(next, c.User.ID)
	}
	doc.Data["likes"] = next
	if err := c.saveDoc(doc); err != nil {
		return nil, err
	}
	return map[string]any{"memory": map[string]any{
		"id": doc.ID, "likeCount": len(next), "liked": !found,
	}}, nil
}

func (c *requestContext) wishJSON(doc socialDoc) map[string]any {
	data := doc.Data
	supporters := []any{}
	for _, item := range sliceOf(data, "supporters") {
		if entry, ok := item.(map[string]any); ok {
			supporters = append(supporters, entry)
		}
	}
	return map[string]any{
		"id": doc.ID, "title": sval(data, "title"), "emoji": sval(data, "emoji"),
		"note": sval(data, "note"), "targetPoints": ival(data, "targetPoints"),
		"currentPoints": ival(data, "currentPoints"), "authorUid": doc.Owner,
		"authorName": sval(data, "authorName"), "supporters": supporters,
		"fulfilled": bval(data, "fulfilled"), "createdAt": doc.CreatedAt,
	}
}

func (c *requestContext) actWishList() (map[string]any, error) {
	docs, err := c.listDocs("wish", 40, "")
	if err != nil {
		return nil, err
	}
	out := []any{}
	for _, doc := range docs {
		out = append(out, c.wishJSON(doc))
	}
	return map[string]any{"wishes": out}, nil
}

func (c *requestContext) actWishCreate() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	title := truncate(strings.TrimSpace(stringArg(c.Body, "title")), 60)
	if title == "" {
		return nil, badRequest("EMPTY", "请输入心愿")
	}
	target := intArg(c.Body, "targetPoints")
	if target <= 0 {
		target = 50
	}
	data := map[string]any{
		"title": title, "emoji": defaultString(stringArg(c.Body, "emoji"), "🌟"),
		"note": truncate(stringArg(c.Body, "note"), 200), "targetPoints": target,
		"currentPoints": 0, "authorName": me.NickName, "supporters": []any{}, "fulfilled": false,
	}
	doc, err := c.createDoc("wish", data)
	if err != nil {
		return nil, err
	}
	return map[string]any{"wish": c.wishJSON(doc)}, nil
}

func (c *requestContext) actWishSupport() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	doc, err := c.getDoc("wish", stringArg(c.Body, "wishId"))
	if err != nil {
		return nil, badRequest("NO_WISH", "心愿不存在")
	}
	points := intArg(c.Body, "points")
	if points <= 0 || points > 100 {
		points = 10
	}
	supporters := sliceOf(doc.Data, "supporters")
	supporters = append(supporters, map[string]any{
		"uid": me.ID, "nickName": me.NickName, "points": points, "createdAt": nowMillis(),
	})
	doc.Data["supporters"] = supporters
	current := ival(doc.Data, "currentPoints") + points
	doc.Data["currentPoints"] = current
	if current >= ival(doc.Data, "targetPoints") {
		doc.Data["fulfilled"] = true
	}
	if err := c.saveDoc(doc); err != nil {
		return nil, err
	}
	return map[string]any{"wish": c.wishJSON(doc)}, nil
}

/* ---------------------------------------------------------------- 匿名提问箱 */

func (c *requestContext) askJSON(doc socialDoc, me string) map[string]any {
	data := doc.Data
	return map[string]any{
		"id": doc.ID, "targetUid": sval(data, "targetUid"), "targetName": sval(data, "targetName"),
		"anonAlias": sval(data, "anonAlias"), "question": sval(data, "question"),
		"answer": sval(data, "answer"), "createdAt": doc.CreatedAt,
		"answeredAt": lval(data, "answeredAt"),
	}
}

func (c *requestContext) actAskList() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	target := strings.TrimSpace(stringArg(c.Body, "targetUid"))
	mine := []any{}
	public := []any{}
	if target == "" || target == me.ID {
		docs, err := c.listDocs("ask", 60, "data->>'targetUid' = $2", me.ID)
		if err == nil {
			for _, doc := range docs {
				mine = append(mine, c.askJSON(doc, me.ID))
			}
		}
	}
	docs, err := c.listDocs("ask", 60, "data->>'answer' <> ''")
	if err == nil {
		for _, doc := range docs {
			public = append(public, c.askJSON(doc, me.ID))
		}
	}
	if len(public) > 30 {
		public = public[:30]
	}
	return map[string]any{"myQuestions": mine, "publicFeed": public}, nil
}

func (c *requestContext) actAskSubmit() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	target := strings.TrimSpace(stringArg(c.Body, "targetUid"))
	question := truncate(strings.TrimSpace(stringArg(c.Body, "question")), 200)
	if target == "" || question == "" {
		return nil, badRequest("EMPTY", "请输入问题")
	}
	targetName := ""
	if p, err := c.loadProfile(target); err == nil {
		targetName = p.NickName
	}
	data := map[string]any{
		"targetUid": target, "targetName": targetName,
		"anonAlias": defaultString(stringArg(c.Body, "anonAlias"), "神秘同学"),
		"question": question, "answer": "", "answeredAt": 0, "askerUid": me.ID,
	}
	if _, err := c.createDoc("ask", data); err != nil {
		return nil, err
	}
	return map[string]any{}, nil
}

func (c *requestContext) actAskAnswer() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	doc, err := c.getDoc("ask", stringArg(c.Body, "askId"))
	if err != nil {
		return nil, badRequest("NO_ASK", "提问不存在")
	}
	if sval(doc.Data, "targetUid") != me.ID {
		return nil, badRequest("FORBIDDEN", "只有被提问者可以回答")
	}
	answer := truncate(strings.TrimSpace(stringArg(c.Body, "answer")), 500)
	if answer == "" {
		return nil, badRequest("EMPTY", "回答不能为空")
	}
	doc.Data["answer"] = answer
	doc.Data["answeredAt"] = nowMillis()
	if err := c.saveDoc(doc); err != nil {
		return nil, err
	}
	return map[string]any{}, nil
}

/* ---------------------------------------------------------------- 收藏夹 */

func (c *requestContext) actBookmarkList() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	docs, err := c.listDocs("bookmark", 60, "")
	if err != nil {
		return nil, err
	}
	out := []any{}
	for _, doc := range docs {
		if doc.Owner != me.ID {
			continue
		}
		data := doc.Data
		out = append(out, map[string]any{
			"id": doc.ID, "messageId": sval(data, "messageId"), "convId": sval(data, "convId"),
			"convName": sval(data, "convName"), "senderName": sval(data, "senderName"),
			"kind": sval(data, "kind"), "text": sval(data, "text"),
			"imageUrl": sval(data, "imageUrl"), "createdAt": doc.CreatedAt,
		})
	}
	return map[string]any{"items": out}, nil
}

func (c *requestContext) actBookmarkAdd() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	data := map[string]any{
		"messageId": stringArg(c.Body, "messageId"), "convId": stringArg(c.Body, "convId"),
		"convName": stringArg(c.Body, "convName"), "senderName": stringArg(c.Body, "senderName"),
		"kind": defaultString(stringArg(c.Body, "kind"), "text"), "text": truncate(stringArg(c.Body, "text"), 400),
		"imageUrl": stringArg(c.Body, "imageUrl"),
	}
	_, err = c.createDoc("bookmark", data)
	_ = me
	return map[string]any{}, err
}

func (c *requestContext) actBookmarkRemove() (map[string]any, error) {
	if _, err := c.me(); err != nil {
		return nil, err
	}
	_, err := c.App.db.Exec(c.Ctx,
		`UPDATE social_docs SET deleted = TRUE WHERE id = $1 AND kind = 'bookmark' AND owner_uid = $2`,
		stringArg(c.Body, "id"), c.User.ID)
	return map[string]any{}, err
}

/* ---------------------------------------------------------------- 搭子 */

func (c *requestContext) buddyJSON(doc socialDoc, me string) map[string]any {
	data := doc.Data
	members := []any{}
	for _, item := range sliceOf(data, "members") {
		if entry, ok := item.(map[string]any); ok {
			members = append(members, entry)
		}
	}
	return map[string]any{
		"id": doc.ID, "uid": doc.Owner, "nickName": sval(data, "nickName"),
		"avatarSeed": ival(data, "avatarSeed"), "category": sval(data, "category"),
		"title": sval(data, "title"), "timeLabel": sval(data, "timeLabel"),
		"place": sval(data, "place"), "maxCount": ival(data, "maxCount"),
		"members": members, "convId": sval(data, "convId"), "createdAt": doc.CreatedAt,
	}
}

func (c *requestContext) actBuddyList() (map[string]any, error) {
	me := ""
	if c.User != nil {
		me = c.User.ID
	}
	category := stringArg(c.Body, "category")
	filter := ""
	args := []any{}
	if category != "" && category != "全部" {
		filter = "data->>'category' = $2"
		args = append(args, category)
	}
	docs, err := c.listDocs("buddy", 50, filter, args...)
	if err != nil {
		return nil, err
	}
	out := []any{}
	for _, doc := range docs {
		out = append(out, c.buddyJSON(doc, me))
	}
	return map[string]any{"buddies": out}, nil
}

func (c *requestContext) actBuddyCreate() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	title := truncate(strings.TrimSpace(stringArg(c.Body, "title")), 60)
	if title == "" {
		return nil, badRequest("EMPTY", "请输入约什么")
	}
	max := intArg(c.Body, "maxCount")
	if max <= 0 || max > 20 {
		max = 4
	}
	data := map[string]any{
		"nickName": me.NickName, "avatarSeed": me.AvatarSeed,
		"category": defaultString(stringArg(c.Body, "category"), "约饭"), "title": title,
		"timeLabel": truncate(stringArg(c.Body, "timeLabel"), 40),
		"place": truncate(stringArg(c.Body, "place"), 40), "maxCount": max,
		"members": []any{map[string]any{
			"uid": me.ID, "nickName": me.NickName, "avatarSeed": me.AvatarSeed,
		}}, "convId": "",
	}
	doc, err := c.createDoc("buddy", data)
	if err != nil {
		return nil, err
	}
	return map[string]any{"id": doc.ID}, nil
}

func (c *requestContext) actBuddyJoin() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	doc, err := c.getDoc("buddy", stringArg(c.Body, "buddyId"))
	if err != nil {
		return nil, badRequest("NO_BUDDY", "搭子局不存在")
	}
	members := sliceOf(doc.Data, "members")
	for _, item := range members {
		if entry, ok := item.(map[string]any); ok && sval(entry, "uid") == me.ID {
			return map[string]any{"buddyId": doc.ID}, nil
		}
	}
	if len(members) >= ival(doc.Data, "maxCount") {
		return nil, badRequest("FULL", "人数已满")
	}
	members = append(members, map[string]any{
		"uid": me.ID, "nickName": me.NickName, "avatarSeed": me.AvatarSeed,
	})
	doc.Data["members"] = members
	if err := c.saveDoc(doc); err != nil {
		return nil, err
	}
	return map[string]any{"buddyId": doc.ID}, nil
}

/* ---------------------------------------------------------------- 心情日历 / 倒数日 */

func (c *requestContext) actMoodList() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	docs, err := c.listDocs("mood", 60, "")
	if err != nil {
		return nil, err
	}
	out := []any{}
	for _, doc := range docs {
		if doc.Owner != me.ID {
			continue
		}
		data := doc.Data
		out = append(out, map[string]any{
			"id": doc.ID, "dateKey": sval(data, "dateKey"), "mood": sval(data, "mood"),
			"emoji": sval(data, "emoji"), "score": ival(data, "score"),
			"note": sval(data, "note"), "createdAt": doc.CreatedAt,
		})
	}
	return map[string]any{"entries": out}, nil
}

func (c *requestContext) actMoodLog() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	mood := truncate(strings.TrimSpace(stringArg(c.Body, "mood")), 20)
	if mood == "" {
		return nil, badRequest("EMPTY", "选择今天的心情")
	}
	score := intArg(c.Body, "score")
	if score <= 0 {
		score = 3
	}
	data := map[string]any{
		"dateKey": dateKey(nowMillis()), "mood": mood,
		"emoji": defaultString(stringArg(c.Body, "emoji"), "🌿"), "score": score,
		"note": truncate(stringArg(c.Body, "note"), 200),
	}
	_, _ = c.createDoc("mood", data)
	_ = me
	return c.actMoodList()
}

func (c *requestContext) actCountdownList() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	docs, err := c.listDocs("countdown", 60, "")
	if err != nil {
		return nil, err
	}
	out := []any{}
	for _, doc := range docs {
		if doc.Owner != me.ID {
			continue
		}
		data := doc.Data
		out = append(out, map[string]any{
			"id": doc.ID, "title": sval(data, "title"), "targetDate": sval(data, "targetDate"),
			"emoji": sval(data, "emoji"), "pinned": bval(data, "pinned"),
			"note": sval(data, "note"), "createdAt": doc.CreatedAt,
		})
	}
	return map[string]any{"items": out}, nil
}

func (c *requestContext) actCountdownSave() (map[string]any, error) {
	if _, err := c.me(); err != nil {
		return nil, err
	}
	title := truncate(strings.TrimSpace(stringArg(c.Body, "title")), 40)
	if title == "" {
		return nil, badRequest("EMPTY", "请输入名称")
	}
	data := map[string]any{
		"title": title, "targetDate": truncate(stringArg(c.Body, "targetDate"), 20),
		"emoji": defaultString(stringArg(c.Body, "emoji"), "📅"), "pinned": boolArg(c.Body, "pinned"),
		"note": truncate(stringArg(c.Body, "note"), 100),
	}
	if _, err := c.createDoc("countdown", data); err != nil {
		return nil, err
	}
	return c.actCountdownList()
}

func (c *requestContext) actCountdownDelete() (map[string]any, error) {
	if _, err := c.me(); err != nil {
		return nil, err
	}
	_, err := c.App.db.Exec(c.Ctx,
		`UPDATE social_docs SET deleted = TRUE WHERE id = $1 AND kind = 'countdown' AND owner_uid = $2`,
		stringArg(c.Body, "id"), c.User.ID)
	if err != nil {
		return nil, err
	}
	return c.actCountdownList()
}

/* ---------------------------------------------------------------- 爪印 / 账本 */

func (c *requestContext) actPawprintList() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	docs, err := c.listDocs("pawprint", 60, "(owner_uid = $2 OR data->>'toUid' = $2)", me.ID)
	if err != nil {
		return nil, err
	}
	out := []any{}
	for _, doc := range docs {
		data := doc.Data
		out = append(out, map[string]any{
			"id": doc.ID, "fromUid": doc.Owner, "fromName": sval(data, "fromName"),
			"fromSeed": ival(data, "fromSeed"), "toUid": sval(data, "toUid"),
			"toName": sval(data, "toName"), "companionName": sval(data, "companionName"),
			"note": sval(data, "note"), "giftEmoji": sval(data, "giftEmoji"),
			"createdAt": doc.CreatedAt,
		})
	}
	return map[string]any{"pawprints": out}, nil
}

func (c *requestContext) actPawprintVisit() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	toUID := strings.TrimSpace(stringArg(c.Body, "toUid"))
	if toUID == "" || toUID == me.ID {
		return nil, badRequest("BAD_USER", "选择一位好友")
	}
	toName := ""
	if p, err := c.loadProfile(toUID); err == nil {
		toName = p.NickName
	}
	data := map[string]any{
		"fromName": me.NickName, "fromSeed": me.AvatarSeed, "toUid": toUID, "toName": toName,
		"companionName": defaultString(stringArg(c.Body, "companionName"), "AI 伙伴"),
		"note": truncate(stringArg(c.Body, "note"), 80),
		"giftEmoji": defaultString(stringArg(c.Body, "giftEmoji"), "🐾"),
	}
	doc, err := c.createDoc("pawprint", data)
	if err != nil {
		return nil, err
	}
	return map[string]any{"pawprint": map[string]any{
		"id": doc.ID, "fromUid": me.ID, "fromName": me.NickName, "fromSeed": me.AvatarSeed,
		"toUid": toUID, "toName": toName, "companionName": data["companionName"],
		"note": data["note"], "giftEmoji": data["giftEmoji"], "createdAt": doc.CreatedAt,
	}}, nil
}

func (c *requestContext) actLedgerList() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	docs, err := c.listDocs("ledger", 100, "")
	if err != nil {
		return nil, err
	}
	out := []any{}
	for _, doc := range docs {
		if doc.Owner != me.ID {
			continue
		}
		data := doc.Data
		out = append(out, map[string]any{
			"id": doc.ID, "title": sval(data, "title"), "category": sval(data, "category"),
			"amountCents": lval(data, "amountCents"), "isExpense": bval(data, "isExpense"),
			"note": sval(data, "note"), "createdAt": doc.CreatedAt,
		})
	}
	return map[string]any{"items": out}, nil
}

func (c *requestContext) actLedgerAdd() (map[string]any, error) {
	if _, err := c.me(); err != nil {
		return nil, err
	}
	title := truncate(strings.TrimSpace(stringArg(c.Body, "title")), 40)
	if title == "" {
		return nil, badRequest("EMPTY", "请输入名称")
	}
	data := map[string]any{
		"title": title, "category": defaultString(stringArg(c.Body, "category"), "餐饮"),
		"amountCents": int64Arg(c.Body, "amountCents"), "isExpense": boolArg(c.Body, "isExpense"),
		"note": truncate(stringArg(c.Body, "note"), 100),
	}
	if _, err := c.createDoc("ledger", data); err != nil {
		return nil, err
	}
	return c.actLedgerList()
}

func (c *requestContext) actLedgerDelete() (map[string]any, error) {
	if _, err := c.me(); err != nil {
		return nil, err
	}
	_, err := c.App.db.Exec(c.Ctx,
		`UPDATE social_docs SET deleted = TRUE WHERE id = $1 AND kind = 'ledger' AND owner_uid = $2`,
		stringArg(c.Body, "itemId"), c.User.ID)
	if err != nil {
		return nil, err
	}
	return c.actLedgerList()
}

/* ---------------------------------------------------------------- Citywalk / 共创 / 专栏 */

func (c *requestContext) citywalkJSON(doc socialDoc, me string) map[string]any {
	data := doc.Data
	likes := toStringList(data["likes"])
	liked := false
	for _, uid := range likes {
		if uid == me {
			liked = true
		}
	}
	return map[string]any{
		"id": doc.ID, "title": sval(data, "title"), "area": sval(data, "area"),
		"durationLabel": sval(data, "durationLabel"), "budgetLabel": sval(data, "budgetLabel"),
		"summary": sval(data, "summary"), "stops": data["stops"], "authorUid": doc.Owner,
		"authorName": sval(data, "authorName"), "likeCount": len(likes), "liked": liked,
		"createdAt": doc.CreatedAt,
	}
}

func (c *requestContext) actCitywalkList() (map[string]any, error) {
	me := ""
	if c.User != nil {
		me = c.User.ID
	}
	docs, err := c.listDocs("citywalk", 40, "")
	if err != nil {
		return nil, err
	}
	out := []any{}
	for _, doc := range docs {
		out = append(out, c.citywalkJSON(doc, me))
	}
	return map[string]any{"items": out}, nil
}

func (c *requestContext) actCitywalkCreate() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	title := truncate(strings.TrimSpace(stringArg(c.Body, "title")), 60)
	if title == "" {
		return nil, badRequest("EMPTY", "请输入路线名称")
	}
	data := map[string]any{
		"title": title, "area": truncate(stringArg(c.Body, "area"), 40),
		"durationLabel": defaultString(stringArg(c.Body, "durationLabel"), "2小时"),
		"budgetLabel":   defaultString(stringArg(c.Body, "budgetLabel"), "¥40"),
		"summary":       truncate(stringArg(c.Body, "summary"), 300),
		"stops":         jsonAny(rawArg(c.Body, "stops"), []any{}),
		"authorName":    me.NickName, "likes": []string{},
	}
	doc, err := c.createDoc("citywalk", data)
	if err != nil {
		return nil, err
	}
	return map[string]any{"item": c.citywalkJSON(doc, me.ID)}, nil
}

func (c *requestContext) actCitywalkLike() (map[string]any, error) {
	if _, err := c.me(); err != nil {
		return nil, err
	}
	doc, err := c.getDoc("citywalk", stringArg(c.Body, "walkId"))
	if err != nil {
		return nil, badRequest("NO_WALK", "路线不存在")
	}
	likes := toStringList(doc.Data["likes"])
	next := []string{}
	found := false
	for _, uid := range likes {
		if uid == c.User.ID {
			found = true
			continue
		}
		next = append(next, uid)
	}
	if !found {
		next = append(next, c.User.ID)
	}
	doc.Data["likes"] = next
	if err := c.saveDoc(doc); err != nil {
		return nil, err
	}
	return map[string]any{"item": c.citywalkJSON(doc, c.User.ID)}, nil
}

func (c *requestContext) cochainJSON(doc socialDoc) map[string]any {
	data := doc.Data
	entries := []any{}
	for _, item := range sliceOf(data, "entries") {
		if entry, ok := item.(map[string]any); ok {
			entries = append(entries, entry)
		}
	}
	return map[string]any{
		"id": doc.ID, "mode": sval(data, "mode"), "title": sval(data, "title"),
		"authorUid": doc.Owner, "authorName": sval(data, "authorName"),
		"entries": entries, "updatedAt": doc.UpdatedAt, "createdAt": doc.CreatedAt,
	}
}

func (c *requestContext) actCochainList() (map[string]any, error) {
	docs, err := c.listDocs("cochain", 40, "")
	if err != nil {
		return nil, err
	}
	out := []any{}
	for _, doc := range docs {
		out = append(out, c.cochainJSON(doc))
	}
	return map[string]any{"items": out}, nil
}

func (c *requestContext) actCochainCreate() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	title := truncate(strings.TrimSpace(stringArg(c.Body, "title")), 60)
	first := truncate(strings.TrimSpace(stringArg(c.Body, "firstEntry")), 300)
	if title == "" || first == "" {
		return nil, badRequest("EMPTY", "请输入标题和第一句")
	}
	data := map[string]any{
		"mode": defaultString(stringArg(c.Body, "mode"), "story"), "title": title,
		"authorName": me.NickName, "entries": []any{map[string]any{
			"uid": me.ID, "nickName": me.NickName, "content": first, "createdAt": nowMillis(),
		}},
	}
	doc, err := c.createDoc("cochain", data)
	if err != nil {
		return nil, err
	}
	return map[string]any{"item": c.cochainJSON(doc)}, nil
}

func (c *requestContext) actCochainAppend() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	doc, err := c.getDoc("cochain", stringArg(c.Body, "cochainId"))
	if err != nil {
		return nil, badRequest("NO_COCHAIN", "接龙不存在")
	}
	content := truncate(strings.TrimSpace(stringArg(c.Body, "content")), 300)
	if content == "" {
		return nil, badRequest("EMPTY", "接一句吧")
	}
	entries := sliceOf(doc.Data, "entries")
	entries = append(entries, map[string]any{
		"uid": me.ID, "nickName": me.NickName, "content": content, "createdAt": nowMillis(),
	})
	doc.Data["entries"] = entries
	if err := c.saveDoc(doc); err != nil {
		return nil, err
	}
	return map[string]any{"item": c.cochainJSON(doc)}, nil
}

func (c *requestContext) columnJSON(doc socialDoc, me string) map[string]any {
	data := doc.Data
	chapters := []any{}
	for _, item := range sliceOf(data, "chapters") {
		if entry, ok := item.(map[string]any); ok {
			chapters = append(chapters, entry)
		}
	}
	subs := toStringList(data["subscribers"])
	subscribed := false
	for _, uid := range subs {
		if uid == me {
			subscribed = true
		}
	}
	return map[string]any{
		"id": doc.ID, "title": sval(data, "title"), "intro": sval(data, "intro"),
		"category": sval(data, "category"), "authorUid": doc.Owner,
		"authorName": sval(data, "authorName"), "chapters": chapters,
		"subscriberCount": len(subs), "subscribed": subscribed,
		"updatedAt": doc.UpdatedAt, "createdAt": doc.CreatedAt,
	}
}

func (c *requestContext) actColumnList() (map[string]any, error) {
	me := ""
	if c.User != nil {
		me = c.User.ID
	}
	docs, err := c.listDocs("column", 40, "")
	if err != nil {
		return nil, err
	}
	out := []any{}
	for _, doc := range docs {
		out = append(out, c.columnJSON(doc, me))
	}
	return map[string]any{"items": out}, nil
}

func (c *requestContext) actColumnCreate() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	title := truncate(strings.TrimSpace(stringArg(c.Body, "title")), 60)
	if title == "" {
		return nil, badRequest("EMPTY", "请输入专栏名称")
	}
	data := map[string]any{
		"title": title, "intro": truncate(stringArg(c.Body, "intro"), 200),
		"category": defaultString(stringArg(c.Body, "category"), "求职面试"),
		"authorName": me.NickName, "chapters": []any{}, "subscribers": []string{},
	}
	doc, err := c.createDoc("column", data)
	if err != nil {
		return nil, err
	}
	return map[string]any{"item": c.columnJSON(doc, me.ID)}, nil
}

func (c *requestContext) actColumnAddChapter() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	doc, err := c.getDoc("column", stringArg(c.Body, "columnId"))
	if err != nil {
		return nil, badRequest("NO_COLUMN", "专栏不存在")
	}
	if doc.Owner != me.ID {
		return nil, badRequest("FORBIDDEN", "只有作者可以更新专栏")
	}
	title := truncate(strings.TrimSpace(stringArg(c.Body, "title")), 80)
	content := truncate(stringArrayJoined(c.Body, "content"), 4000)
	if title == "" {
		title = "第 " + itoa(len(sliceOf(doc.Data, "chapters"))+1) + " 章"
	}
	chapters := sliceOf(doc.Data, "chapters")
	chapters = append(chapters, map[string]any{
		"id": newID("ch"), "title": title, "content": content, "createdAt": nowMillis(),
	})
	doc.Data["chapters"] = chapters
	if err := c.saveDoc(doc); err != nil {
		return nil, err
	}
	return map[string]any{"item": c.columnJSON(doc, me.ID)}, nil
}

func stringArrayJoined(body map[string]any, key string) string {
	if value, ok := body[key]; ok {
		if text, ok := value.(string); ok {
			return strings.TrimSpace(text)
		}
	}
	return ""
}

func (c *requestContext) actColumnSubscribe() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	doc, err := c.getDoc("column", stringArg(c.Body, "columnId"))
	if err != nil {
		return nil, badRequest("NO_COLUMN", "专栏不存在")
	}
	subs := toStringList(doc.Data["subscribers"])
	next := []string{}
	found := false
	for _, uid := range subs {
		if uid == me.ID {
			found = true
			continue
		}
		next = append(next, uid)
	}
	if !found {
		next = append(next, me.ID)
	}
	doc.Data["subscribers"] = next
	if err := c.saveDoc(doc); err != nil {
		return nil, err
	}
	return map[string]any{"item": c.columnJSON(doc, me.ID)}, nil
}

/* ---------------------------------------------------------------- 自习室 */

func (c *requestContext) actStudyStatus() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	docs, err := c.listDocs("study", 100, "created_at > $2", nowMillis()-6*3600*1000)
	if err != nil {
		return nil, err
	}
	peers := []any{}
	var mine any
	for _, doc := range docs {
		data := doc.Data
		if lval(data, "endsAt") < nowMillis()-10*60*1000 {
			continue
		}
		item := map[string]any{
			"uid": doc.Owner, "nickName": sval(data, "nickName"),
			"avatarSeed": ival(data, "avatarSeed"), "avatarUrl": sval(data, "avatarUrl"),
			"campus": sval(data, "campus"), "zone": sval(data, "zone"), "goal": sval(data, "goal"),
			"durationMin": ival(data, "durationMin"), "startedAt": lval(data, "startedAt"),
			"endsAt": lval(data, "endsAt"), "totalFocusMin": ival(data, "totalFocusMin"),
		}
		if doc.Owner == me.ID {
			mine = item
		} else {
			peers = append(peers, item)
		}
	}
	if len(peers) > 30 {
		peers = peers[:30]
	}
	return map[string]any{
		"activePeers": peers, "mySession": mine, "totalFocusMin": 0, "leaderboard": []any{},
	}, nil
}

func (c *requestContext) actStudyStart() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	duration := intArg(c.Body, "durationMin")
	if duration <= 0 || duration > 240 {
		duration = 25
	}
	now := nowMillis()
	data := map[string]any{
		"nickName": me.NickName, "avatarSeed": me.AvatarSeed, "avatarUrl": me.AvatarURL,
		"campus": me.Campus, "zone": defaultString(stringArg(c.Body, "zone"), "自由专注"),
		"goal": truncate(stringArg(c.Body, "goal"), 60), "durationMin": duration,
		"startedAt": now, "endsAt": now + int64(duration)*60*1000, "totalFocusMin": 0,
	}
	_, _ = c.App.db.Exec(c.Ctx,
		`UPDATE social_docs SET deleted = TRUE WHERE kind = 'study' AND owner_uid = $1 AND deleted = FALSE`,
		me.ID)
	if _, err := c.createDoc("study", data); err != nil {
		return nil, err
	}
	return c.actStudyStatus()
}

func (c *requestContext) actStudyFinish() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	completed := intArg(c.Body, "completedMin")
	if completed < 0 {
		completed = 0
	}
	_, _ = c.App.db.Exec(c.Ctx,
		`UPDATE social_docs SET deleted = TRUE WHERE kind = 'study' AND owner_uid = $1 AND deleted = FALSE`,
		me.ID)
	if completed > 0 {
		_, _ = c.App.db.Exec(c.Ctx,
			`UPDATE users SET credit_score = credit_score + 1 WHERE id = $1`, me.ID)
	}
	return c.actStudyStatus()
}

/* ---------------------------------------------------------------- 聊天卡片操作 */

func (c *requestContext) messageForAction() (string, map[string]any, error) {
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	messageID := strings.TrimSpace(stringArg(c.Body, "messageId"))
	if _, ok := c.isMemberOf(convID, c.User.ID); !ok {
		return "", nil, badRequest("FORBIDDEN", "不在这个会话里")
	}
	var raw []byte
	if err := c.App.db.QueryRow(c.Ctx,
		`SELECT payload FROM messages WHERE id = $1 AND conv_id = $2`,
		messageID, convID).Scan(&raw); err != nil {
		return "", nil, badRequest("NO_MESSAGE", "消息不存在")
	}
	return messageID, decodeJSONMap(raw), nil
}

func (c *requestContext) savePayload(messageID string, payload map[string]any) error {
	_, err := c.App.db.Exec(c.Ctx,
		`UPDATE messages SET payload = $1, edited_at = $2 WHERE id = $3`,
		mustJSON(payload), nowMillis(), messageID)
	return err
}

func (c *requestContext) actChatPollVote() (map[string]any, error) {
	if _, err := c.me(); err != nil {
		return nil, err
	}
	messageID, payload, err := c.messageForAction()
	if err != nil {
		return nil, err
	}
	poll, _ := payload["poll"].(map[string]any)
	if poll == nil {
		return nil, badRequest("NO_POLL", "投票不存在")
	}
	options, _ := poll["options"].([]any)
	index := intArg(c.Body, "optionIndex")
	if index < 0 || index >= len(options) {
		return nil, badRequest("BAD_OPTION", "选项不存在")
	}
	option, _ := options[index].(map[string]any)
	voters := toStringList(option["voters"])
	next := []string{}
	found := false
	for _, uid := range voters {
		if uid == c.User.ID {
			found = true
			continue
		}
		next = append(next, uid)
	}
	if !found {
		next = append(next, c.User.ID)
	}
	option["voters"] = next
	if err := c.savePayload(messageID, payload); err != nil {
		return nil, err
	}
	return map[string]any{"poll": poll}, nil
}

func (c *requestContext) actChatChainJoin() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	messageID, payload, err := c.messageForAction()
	if err != nil {
		return nil, err
	}
	chain, _ := payload["chain"].(map[string]any)
	if chain == nil {
		return nil, badRequest("NO_CHAIN", "接龙不存在")
	}
	content := truncate(strings.TrimSpace(stringArg(c.Body, "content")), 200)
	if content == "" {
		return nil, badRequest("EMPTY", "接一句吧")
	}
	entries := sliceOf(chain, "entries")
	entries = append(entries, map[string]any{
		"uid": me.ID, "nickName": me.NickName, "content": content, "updatedAt": nowMillis(),
	})
	chain["entries"] = entries
	if err := c.savePayload(messageID, payload); err != nil {
		return nil, err
	}
	return map[string]any{"chain": chain}, nil
}

func (c *requestContext) actChatOfferRespond() (map[string]any, error) {
	if _, err := c.me(); err != nil {
		return nil, err
	}
	messageID, payload, err := c.messageForAction()
	if err != nil {
		return nil, err
	}
	offer, _ := payload["offer"].(map[string]any)
	if offer == nil {
		return nil, badRequest("NO_OFFER", "出价不存在")
	}
	action := stringArg(c.Body, "action")
	if action != "accept" && action != "reject" {
		return nil, badRequest("BAD_ACTION", "不支持的操作")
	}
	offer["status"] = map[bool]string{true: "accepted", false: "rejected"}[action == "accept"]
	if err := c.savePayload(messageID, payload); err != nil {
		return nil, err
	}
	return map[string]any{"offer": offer}, nil
}

func (c *requestContext) actChatReact() (map[string]any, error) {
	if _, err := c.me(); err != nil {
		return nil, err
	}
	messageID, payload, err := c.messageForAction()
	if err != nil {
		return nil, err
	}
	emoji := truncate(stringArg(c.Body, "emoji"), 4)
	if emoji == "" {
		emoji = "❤️"
	}
	reactions, _ := payload["reactions"].(map[string]any)
	if reactions == nil {
		reactions = map[string]any{}
	}
	list := toStringList(reactions[emoji])
	next := []string{}
	found := false
	for _, uid := range list {
		if uid == c.User.ID {
			found = true
			continue
		}
		next = append(next, uid)
	}
	if !found {
		next = append(next, c.User.ID)
	}
	if len(next) == 0 {
		delete(reactions, emoji)
	} else {
		reactions[emoji] = next
	}
	payload["reactions"] = reactions
	if err := c.savePayload(messageID, payload); err != nil {
		return nil, err
	}
	return map[string]any{"reactions": reactions}, nil
}

func (c *requestContext) actChatBillAction() (map[string]any, error) {
	if _, err := c.me(); err != nil {
		return nil, err
	}
	messageID, payload, err := c.messageForAction()
	if err != nil {
		return nil, err
	}
	bill, _ := payload["splitBill"].(map[string]any)
	if bill == nil {
		return nil, badRequest("NO_BILL", "账单不存在")
	}
	target := defaultString(stringArg(c.Body, "targetUid"), c.User.ID)
	op := stringArg(c.Body, "op")
	status := map[string]string{"pay": "paid", "confirm": "confirmed", "unpay": "unpaid"}[op]
	if sval(bill, "payerUid") == c.User.ID && op == "confirm" {
		status = "confirmed"
	}
	participants, _ := bill["participants"].([]any)
	for _, item := range participants {
		entry, ok := item.(map[string]any)
		if !ok || sval(entry, "uid") != target {
			continue
		}
		if status == "" {
			status = "paid"
		}
		entry["status"] = status
	}
	if err := c.savePayload(messageID, payload); err != nil {
		return nil, err
	}
	return map[string]any{"splitBill": bill}, nil
}

func (c *requestContext) actChatTimeVote() (map[string]any, error) {
	if _, err := c.me(); err != nil {
		return nil, err
	}
	messageID, payload, err := c.messageForAction()
	if err != nil {
		return nil, err
	}
	vote, _ := payload["timeVote"].(map[string]any)
	if vote == nil {
		return nil, badRequest("NO_VOTE", "投票不存在")
	}
	op := stringArg(c.Body, "op")
	if op == "finalize" {
		var best string
		bestCount := 0
		for _, item := range sliceOf(vote, "slots") {
			slot, ok := item.(map[string]any)
			if !ok {
				continue
			}
			if count := len(toStringList(slot["voters"])); count > bestCount {
				bestCount = count
				best = sval(slot, "label")
			}
		}
		vote["finalSlot"] = best
	} else {
		index := intArg(c.Body, "slotIndex")
		slots := sliceOf(vote, "slots")
		if index < 0 || index >= len(slots) {
			return nil, badRequest("BAD_SLOT", "时间不存在")
		}
		slot, _ := slots[index].(map[string]any)
		voters := toStringList(slot["voters"])
		next := []string{}
		found := false
		for _, uid := range voters {
			if uid == c.User.ID {
				found = true
				continue
			}
			next = append(next, uid)
		}
		if !found {
			next = append(next, c.User.ID)
		}
		slot["voters"] = next
	}
	if err := c.savePayload(messageID, payload); err != nil {
		return nil, err
	}
	return map[string]any{"timeVote": vote}, nil
}

func (c *requestContext) actChatBurnRead() (map[string]any, error) {
	if _, err := c.me(); err != nil {
		return nil, err
	}
	messageID, payload, err := c.messageForAction()
	if err != nil {
		return nil, err
	}
	payload["burnReadAt"] = nowMillis()
	if err := c.savePayload(messageID, payload); err != nil {
		return nil, err
	}
	return map[string]any{"burnReadAt": payload["burnReadAt"]}, nil
}

func (c *requestContext) actChatNudge() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	if _, ok := c.isMemberOf(convID, me.ID); !ok {
		return nil, badRequest("FORBIDDEN", "不在这个会话里")
	}
	target := strings.TrimSpace(stringArg(c.Body, "targetUid"))
	name := "对方"
	if p, err := c.loadProfile(target); err == nil {
		name = p.NickName
	}
	text := me.NickName + " 拍了拍 " + name
	now := nowMillis()
	_, err = c.App.db.Exec(c.Ctx, `
		INSERT INTO messages (id, conv_id, from_uid, kind, text, created_at)
		VALUES ($1,$2,$3,'system',$4,$5)
	`, newID("msg"), convID, me.ID, text, now)
	return map[string]any{"text": text}, err
}

func (c *requestContext) actChatChecklistAction() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	messageID, payload, err := c.messageForAction()
	if err != nil {
		return nil, err
	}
	card, _ := payload["checklist"].(map[string]any)
	if card == nil {
		return nil, badRequest("NO_LIST", "清单不存在")
	}
	items := sliceOf(card, "items")
	op := stringArg(c.Body, "op")
	itemID := stringArg(c.Body, "itemId")
	switch op {
	case "add":
		text := truncate(strings.TrimSpace(stringArg(c.Body, "text")), 60)
		if text != "" {
			items = append(items, map[string]any{
				"id": newID("ci"), "text": text, "done": false, "doneByName": "",
			})
		}
	case "delete":
		next := []any{}
		for _, item := range items {
			if entry, ok := item.(map[string]any); ok && sval(entry, "id") == itemID {
				continue
			}
			next = append(next, item)
		}
		items = next
	default:
		for _, item := range items {
			entry, ok := item.(map[string]any)
			if !ok || sval(entry, "id") != itemID {
				continue
			}
			done := op == "check"
			entry["done"] = done
			if done {
				entry["doneByName"] = me.NickName
			} else {
				entry["doneByName"] = ""
			}
		}
	}
	card["items"] = items
	if err := c.savePayload(messageID, payload); err != nil {
		return nil, err
	}
	return map[string]any{"checklist": card}, nil
}

func (c *requestContext) actChatClaimPacket() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	messageID, payload, err := c.messageForAction()
	if err != nil {
		return nil, err
	}
	packet, _ := payload["redPacket"].(map[string]any)
	if packet == nil {
		return nil, badRequest("NO_PACKET", "红包不存在")
	}
	claims := sliceOf(packet, "claims")
	for _, item := range claims {
		if entry, ok := item.(map[string]any); ok && sval(entry, "uid") == me.ID {
			return map[string]any{"redPacket": packet}, nil
		}
	}
	total := ival(packet, "totalCoins")
	count := ival(packet, "count")
	if count <= 0 {
		count = 1
	}
	if len(claims) >= count {
		return nil, badRequest("EMPTY_PACKET", "红包已经领完了")
	}
	remaining := total
	for _, item := range claims {
		if entry, ok := item.(map[string]any); ok {
			remaining -= ival(entry, "amount")
		}
	}
	amount := remaining / (count - len(claims))
	if amount <= 0 {
		amount = 1
	}
	if remaining < amount {
		amount = remaining
	}
	claims = append(claims, map[string]any{
		"uid": me.ID, "nickName": me.NickName, "amount": amount,
		"bestLuck": false, "createdAt": nowMillis(),
	})
	packet["claims"] = claims
	if err := c.savePayload(messageID, payload); err != nil {
		return nil, err
	}
	return map[string]any{"redPacket": packet}, nil
}

func (c *requestContext) actChatGuessWord() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	messageID, payload, err := c.messageForAction()
	if err != nil {
		return nil, err
	}
	game, _ := payload["wordGame"].(map[string]any)
	if game == nil {
		return nil, badRequest("NO_GAME", "游戏不存在")
	}
	guess := strings.TrimSpace(stringArg(c.Body, "guess"))
	if guess == "" {
		return nil, badRequest("EMPTY", "输入你猜的词")
	}
	answer := sval(game, "answer")
	correct := strings.EqualFold(strings.TrimSpace(guess), strings.TrimSpace(answer))
	guesses := sliceOf(game, "guesses")
	guesses = append(guesses, map[string]any{
		"uid": me.ID, "nickName": me.NickName, "guess": guess, "correct": correct,
		"createdAt": nowMillis(),
	})
	if len(guesses) > 30 {
		guesses = guesses[len(guesses)-30:]
	}
	game["guesses"] = guesses
	if correct && !bval(game, "solved") {
		game["solved"] = true
		game["winnerUid"] = me.ID
		game["winnerName"] = me.NickName
	}
	if err := c.savePayload(messageID, payload); err != nil {
		return nil, err
	}
	game["answer"] = ""
	return map[string]any{"wordGame": game, "correct": correct}, nil
}

func (c *requestContext) actChatCheckinSign() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	messageID, payload, err := c.messageForAction()
	if err != nil {
		return nil, err
	}
	card, _ := payload["checkin"].(map[string]any)
	if card == nil {
		return nil, badRequest("NO_CHECKIN", "签到不存在")
	}
	secret := sval(card, "secretCode")
	if secret != "" && !c.isAdmin() && sval(card, "creatorUid") != me.ID &&
		strings.TrimSpace(stringArg(c.Body, "secretCode")) != secret {
		return nil, badRequest("BAD_CODE", "签到暗号不正确")
	}
	entries := sliceOf(card, "entries")
	for _, item := range entries {
		if entry, ok := item.(map[string]any); ok && sval(entry, "uid") == me.ID {
			return map[string]any{"checkin": card}, nil
		}
	}
	entries = append(entries, map[string]any{
		"uid": me.ID, "nickName": me.NickName, "signedAt": nowMillis(),
	})
	card["entries"] = entries
	if err := c.savePayload(messageID, payload); err != nil {
		return nil, err
	}
	return map[string]any{"checkin": card}, nil
}

func (c *requestContext) actChatSurveySubmit() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	messageID, payload, err := c.messageForAction()
	if err != nil {
		return nil, err
	}
	card, _ := payload["survey"].(map[string]any)
	if card == nil {
		return nil, badRequest("NO_SURVEY", "问卷不存在")
	}
	responses := sliceOf(card, "responses")
	next := []any{}
	for _, item := range responses {
		if entry, ok := item.(map[string]any); ok && sval(entry, "uid") == me.ID {
			continue
		}
		next = append(next, item)
	}
	next = append(next, map[string]any{
		"uid": me.ID, "nickName": me.NickName, "optionIndex": intArg(c.Body, "optionIndex"),
		"note": truncate(stringArg(c.Body, "note"), 100), "submittedAt": nowMillis(),
	})
	card["responses"] = next
	if err := c.savePayload(messageID, payload); err != nil {
		return nil, err
	}
	return map[string]any{"survey": card}, nil
}

func (c *requestContext) actChatSchedule() (map[string]any, error) {
	if _, err := c.me(); err != nil {
		return nil, err
	}
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	if _, ok := c.isMemberOf(convID, c.User.ID); !ok {
		return nil, badRequest("FORBIDDEN", "不在这个会话里")
	}
	text := truncate(strings.TrimSpace(stringArg(c.Body, "text")), 1000)
	if text == "" {
		return nil, badRequest("EMPTY", "消息不能为空")
	}
	delay := intArg(c.Body, "delayMinutes")
	if delay < 1 {
		delay = 1
	}
	now := nowMillis()
	data := map[string]any{
		"convId": convID, "text": text, "deliverAt": now + int64(delay)*60*1000, "delivered": false,
	}
	doc, err := c.createDoc("scheduled", data)
	if err != nil {
		return nil, err
	}
	return map[string]any{"scheduled": map[string]any{
		"id": doc.ID, "convId": convID, "text": text,
		"deliverAt": data["deliverAt"], "delivered": false, "createdAt": doc.CreatedAt,
	}}, nil
}

func (c *requestContext) actChatScheduledList() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	docs, err := c.listDocs("scheduled", 50,
		"owner_uid = $2 AND data->>'convId' = $3 AND (data->>'delivered') = 'false'", me.ID, convID)
	if err != nil {
		return nil, err
	}
	out := []any{}
	for _, doc := range docs {
		out = append(out, map[string]any{
			"id": doc.ID, "convId": sval(doc.Data, "convId"), "text": sval(doc.Data, "text"),
			"deliverAt": lval(doc.Data, "deliverAt"), "delivered": bval(doc.Data, "delivered"),
			"createdAt": doc.CreatedAt,
		})
	}
	return map[string]any{"items": out}, nil
}

func dateKey(ms int64) string {
	t := timeFromMillis(ms)
	return t.Format("2006-01-02")
}

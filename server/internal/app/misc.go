package app

import (
	"encoding/base64"
	"os"
	"path/filepath"
	"strconv"
	"strings"
	"time"
)

func (c *requestContext) actNotifyList() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT id, type, post_id, comment_id, text, post_preview, read, created_at, actor_uid
		FROM notifications WHERE user_id = $1 ORDER BY created_at DESC LIMIT 100`, me.ID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	type row struct {
		id, kind, postID, commentID, text, preview, actor string
		read                                              bool
		createdAt                                         int64
	}
	list := []row{}
	actors := []string{}
	for rows.Next() {
		var item row
		if err := rows.Scan(&item.id, &item.kind, &item.postID, &item.commentID, &item.text,
			&item.preview, &item.read, &item.createdAt, &item.actor); err != nil {
			return nil, err
		}
		list = append(list, item)
		actors = append(actors, item.actor)
	}
	profiles := c.loadProfiles(actors)
	out := []any{}
	for _, item := range list {
		actor, ok := profiles[item.actor]
		var actorJSON any = map[string]any{}
		if ok {
			actorJSON = actor.publicJSON()
		}
		out = append(out, map[string]any{
			"id": item.id, "type": item.kind, "postId": item.postID, "commentId": item.commentID,
			"text": item.text, "postPreview": item.preview, "read": item.read,
			"createdAt": item.createdAt, "actor": actorJSON,
		})
	}
	return map[string]any{"items": out}, nil
}

func (c *requestContext) actNotifyRead() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	if id := strings.TrimSpace(stringArg(c.Body, "id")); id != "" {
		_, err = c.App.db.Exec(c.Ctx,
			`UPDATE notifications SET read = TRUE WHERE id = $1 AND user_id = $2`, id, me.ID)
		return map[string]any{}, err
	}
	_, err = c.App.db.Exec(c.Ctx,
		`UPDATE notifications SET read = TRUE WHERE user_id = $1 AND read = FALSE`, me.ID)
	return map[string]any{}, err
}

func (c *requestContext) reportJSON(row scanner) (map[string]any, error) {
	var id, targetType, targetID, targetUID, reason, detail, status, handling string
	var createdAt, handledAt int64
	var reporterUID string
	if err := row.Scan(&id, &reporterUID, &targetType, &targetID, &targetUID, &reason, &detail,
		&status, &handling, &createdAt, &handledAt); err != nil {
		return nil, err
	}
	var reporter, target any
	if p, err := c.loadProfile(reporterUID); err == nil {
		reporter = p.publicJSON()
	}
	if targetUID != "" {
		if p, err := c.loadProfile(targetUID); err == nil {
			target = p.publicJSON()
		}
	}
	return map[string]any{
		"id": id, "targetType": targetType, "targetId": targetID, "targetUid": targetUID,
		"reason": reason, "detail": detail, "status": status, "createdAt": createdAt,
		"handling": handling, "handledAt": handledAt, "reporter": reporter, "target": target,
	}, nil
}

func (c *requestContext) actReportSubmit() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	targetType := truncate(strings.TrimSpace(stringArg(c.Body, "targetType")), 20)
	targetID := strings.TrimSpace(stringArg(c.Body, "targetId"))
	reason := truncate(strings.TrimSpace(stringArg(c.Body, "reason")), 40)
	detail := truncate(strings.TrimSpace(stringArg(c.Body, "detail")), 300)
	if targetType == "" || targetID == "" || reason == "" {
		return nil, badRequest("EMPTY", "请选择举报原因")
	}
	targetUID := ""
	groupExists := false
	switch targetType {
	case "post":
		_ = c.App.db.QueryRow(c.Ctx,
			`SELECT author_uid FROM posts WHERE id = $1 AND deleted = FALSE`, targetID).Scan(&targetUID)
	case "comment":
		_ = c.App.db.QueryRow(c.Ctx,
			`SELECT author_uid FROM comments WHERE id = $1 AND deleted = FALSE`, targetID).Scan(&targetUID)
	case "message":
		_ = c.App.db.QueryRow(c.Ctx,
			`SELECT from_uid FROM messages WHERE id = $1`, targetID).Scan(&targetUID)
	case "user":
		targetUID = targetID
	case "group":
		var convType string
		_ = c.App.db.QueryRow(c.Ctx,
			`SELECT owner_uid, type FROM conversations WHERE id = $1`, targetID).Scan(&targetUID, &convType)
		groupExists = convType == "group" || convType == "public"
	}
	if targetUID == "" && !groupExists {
		return nil, badRequest("NO_TARGET", "举报对象不存在或已删除")
	}
	if targetUID == me.ID {
		return nil, badRequest("BAD_TARGET", "不能举报自己")
	}
	var duplicate bool
	_ = c.App.db.QueryRow(c.Ctx, `
		SELECT EXISTS(
			SELECT 1 FROM reports
			WHERE reporter_uid = $1 AND target_type = $2 AND target_id = $3
			  AND status = 'open' AND created_at > $4
		)
	`, me.ID, targetType, targetID, nowMillis()-24*3600*1000).Scan(&duplicate)
	if duplicate {
		return nil, badRequest("DUPLICATE_REPORT", "你已举报过这条内容，我们正在处理")
	}
	var todayCount int
	_ = c.App.db.QueryRow(c.Ctx, `
		SELECT COUNT(*) FROM reports WHERE reporter_uid = $1 AND created_at > $2
	`, me.ID, nowMillis()-24*3600*1000).Scan(&todayCount)
	if todayCount >= 20 {
		return nil, badRequest("RATE_LIMITED", "今天举报次数已达上限，请明天再试")
	}
	_, err = c.App.db.Exec(c.Ctx, `
		INSERT INTO reports (id, reporter_uid, target_type, target_id, target_uid, reason, detail,
			status, created_at)
		VALUES ($1,$2,$3,$4,$5,$6,$7,'open',$8)
	`, newID("rp"), me.ID, targetType, targetID, targetUID, reason, detail, nowMillis())
	return map[string]any{}, err
}

func (c *requestContext) actReportMine() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT id, reporter_uid, target_type, target_id, target_uid, reason, detail, status,
		       handling, created_at, handled_at
		FROM reports WHERE reporter_uid = $1 ORDER BY created_at DESC LIMIT 50`, me.ID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []any{}
	for rows.Next() {
		item, err := c.reportJSON(rows)
		if err != nil {
			return nil, err
		}
		out = append(out, item)
	}
	return map[string]any{"reports": out}, nil
}

func (c *requestContext) actAdminReports() (map[string]any, error) {
	if !c.isAdmin() {
		return nil, badRequest("FORBIDDEN", "需要管理员权限")
	}
	status := stringArg(c.Body, "status")
	if status == "" {
		status = "open"
	}
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT id, reporter_uid, target_type, target_id, target_uid, reason, detail, status,
		       handling, created_at, handled_at
		FROM reports WHERE ($1 = 'all' OR status = $1) ORDER BY created_at DESC LIMIT 200`, status)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []any{}
	for rows.Next() {
		item, err := c.reportJSON(rows)
		if err != nil {
			return nil, err
		}
		out = append(out, item)
	}
	return map[string]any{"reports": out}, nil
}

func (c *requestContext) actAdminReportResolve() (map[string]any, error) {
	if !c.isAdmin() {
		return nil, badRequest("FORBIDDEN", "需要管理员权限")
	}
	id := strings.TrimSpace(stringArg(c.Body, "id"))
	action := stringArg(c.Body, "action")
	if id == "" || action == "" {
		return nil, badRequest("EMPTY", "缺少举报 id 或处理动作")
	}
	status := "resolved"
	if action == "dismiss" {
		status = "dismissed"
	}
	var targetType, targetID, targetUID, reporterUID string
	if err := c.App.db.QueryRow(c.Ctx, `
		SELECT target_type, target_id, target_uid, reporter_uid FROM reports WHERE id = $1
	`, id).Scan(&targetType, &targetID, &targetUID, &reporterUID); err != nil {
		return nil, badRequest("NO_REPORT", "举报记录不存在")
	}
	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return nil, err
	}
	defer func() { _ = tx.Rollback(c.Ctx) }()
	handling := truncate(action, 100)
	switch action {
	case "remove", "take_down", "hide":
		switch targetType {
		case "post":
			_, err = tx.Exec(c.Ctx, `UPDATE posts SET deleted = TRUE, review_status = 'removed' WHERE id = $1`, targetID)
		case "comment":
			_, err = tx.Exec(c.Ctx, `UPDATE comments SET deleted = TRUE WHERE id = $1`, targetID)
		case "message":
			_, err = tx.Exec(c.Ctx, `UPDATE messages SET recalled = TRUE WHERE id = $1`, targetID)
		case "group":
			_, err = tx.Exec(c.Ctx, `UPDATE conversations SET discoverable = FALSE WHERE id = $1`, targetID)
		}
		handling = "内容已下架"
	case "ban7", "ban30", "ban_forever":
		until := nowMillis() + 7*24*3600*1000
		if action == "ban30" {
			until = nowMillis() + 30*24*3600*1000
		} else if action == "ban_forever" {
			until = nowMillis() + 100*365*24*3600*1000
		}
		reason := truncate(strings.TrimSpace(stringArg(c.Body, "reason")), 120)
		if reason == "" {
			reason = "因举报核实违规，账号已被限制"
		}
		_, err = tx.Exec(c.Ctx,
			`UPDATE users SET banned_until = $1, ban_reason = $2 WHERE id = $3`,
			until, reason, targetUID)
		handling = "账号已封禁"
	case "warn":
		handling = "已警告"
	case "dismiss":
		handling = "举报不成立"
	case "resolve":
		handling = "已处理"
	}
	if err != nil {
		return nil, err
	}
	if _, err = tx.Exec(c.Ctx, `
		UPDATE reports SET status = $1, handling = $2, handled_at = $3 WHERE id = $4
	`, status, handling, nowMillis(), id); err != nil {
		return nil, err
	}
	if _, err = tx.Exec(c.Ctx, `
		INSERT INTO admin_audit_logs (id, admin_uid, action, target_type, target_id, created_at)
		VALUES ($1,$2,$3,'report',$4,$5)
	`, newID("log"), c.User.ID, "report."+action, id, nowMillis()); err != nil {
		return nil, err
	}
	if reporterUID != "" {
		text := "你的举报已处理：" + handling
		_, _ = tx.Exec(c.Ctx, `
			INSERT INTO notifications (id,user_id,type,text,read,created_at)
			VALUES ($1,$2,'report',$3,FALSE,$4)
		`, newID("ntf"), reporterUID, truncate(text, 120), nowMillis())
	}
	if err := tx.Commit(c.Ctx); err != nil {
		return nil, err
	}
	return map[string]any{"status": status, "handling": handling}, nil
}

func (c *requestContext) actAdminPostUpdate() (map[string]any, error) {
	if !c.isAdmin() {
		return nil, badRequest("FORBIDDEN", "需要管理员权限")
	}
	id := strings.TrimSpace(stringArg(c.Body, "id"))
	if id == "" {
		return nil, badRequest("EMPTY", "缺少帖子 id")
	}
	sets := []string{}
	args := []any{}
	if _, ok := c.Body["pinned"]; ok {
		args = append(args, boolArg(c.Body, "pinned"))
		sets = append(sets, "pinned = $"+itoa(len(args)))
	}
	if _, ok := c.Body["featured"]; ok {
		args = append(args, boolArg(c.Body, "featured"))
		sets = append(sets, "featured = $"+itoa(len(args)))
	}
	if status := strings.TrimSpace(stringArg(c.Body, "reviewStatus")); status != "" {
		args = append(args, status)
		sets = append(sets, "review_status = $"+itoa(len(args)))
	}
	if _, ok := c.Body["deleted"]; ok {
		args = append(args, boolArg(c.Body, "deleted"))
		sets = append(sets, "deleted = $"+itoa(len(args)))
	}
	if len(sets) == 0 {
		return nil, badRequest("EMPTY", "没有需要更新的字段")
	}
	args = append(args, id)
	tag, err := c.App.db.Exec(c.Ctx,
		`UPDATE posts SET `+strings.Join(sets, ", ")+` WHERE id = $`+itoa(len(args)), args...)
	if err != nil {
		return nil, err
	}
	if tag.RowsAffected() == 0 {
		return nil, badRequest("NO_POST", "帖子不存在")
	}
	_, _ = c.App.db.Exec(c.Ctx, `
		INSERT INTO admin_audit_logs (id, admin_uid, action, target_type, target_id, created_at)
		VALUES ($1,$2,'post.update','post',$3,$4)
	`, newID("log"), c.User.ID, id, nowMillis())
	return map[string]any{"ok": true}, nil
}

func (c *requestContext) actAdminPosts() (map[string]any, error) {
	if !c.isAdmin() {
		return nil, badRequest("FORBIDDEN", "需要管理员权限")
	}
	keyword := strings.TrimSpace(stringArg(c.Body, "keyword"))
	limit := intArg(c.Body, "limit")
	if limit <= 0 || limit > 100 {
		limit = 60
	}
	pattern := "%" + keyword + "%"
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT p.id, p.text, p.category, p.tags, p.product, p.activity,
		       p.pinned, p.featured, p.deleted, p.review_status, p.created_at, u.nick_name
		FROM posts p JOIN users u ON u.id = p.author_uid
		WHERE $1 = ''
		   OR p.id ILIKE $2
		   OR p.text ILIKE $2
		   OR p.category ILIKE $2
		   OR p.tags::text ILIKE $2
		   OR COALESCE(p.product->>'title','') ILIKE $2
		   OR COALESCE(p.activity->>'title','') ILIKE $2
		ORDER BY p.created_at DESC LIMIT $3
	`, keyword, pattern, limit)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	items := []any{}
	for rows.Next() {
		var id, text, category, author, productTitle, activityTitle, reviewStatus string
		var tags, product, activity []byte
		var pinned, featured, deleted bool
		var createdAt int64
		if err := rows.Scan(&id, &text, &category, &tags, &product, &activity,
			&pinned, &featured, &deleted, &reviewStatus, &createdAt, &author); err != nil {
			return nil, err
		}
		if value := decodeJSONMap(product); value != nil {
			productTitle, _ = value["title"].(string)
		}
		if value := decodeJSONMap(activity); value != nil {
			activityTitle, _ = value["title"].(string)
		}
		items = append(items, map[string]any{
			"id": id, "text": text, "category": category, "tags": jsonStrings(tags),
			"productTitle": productTitle, "activityTitle": activityTitle,
			"pinned": pinned, "featured": featured, "deleted": deleted,
			"reviewStatus": reviewStatus, "createdAt": createdAt,
			"author": map[string]any{"nickName": author},
		})
	}
	return map[string]any{"items": items}, nil
}

func (c *requestContext) actAdminPostFlag() (map[string]any, error) {
	if !c.isAdmin() {
		return nil, badRequest("FORBIDDEN", "需要管理员权限")
	}
	postID := strings.TrimSpace(stringArg(c.Body, "postId"))
	flag := stringArg(c.Body, "flag")
	if postID == "" || (flag != "pinned" && flag != "featured") {
		return nil, badRequest("EMPTY", "缺少帖子 id 或标记类型")
	}
	value := boolArg(c.Body, "value")
	_, err := c.App.db.Exec(c.Ctx,
		`UPDATE posts SET `+flag+` = $1 WHERE id = $2`, value, postID)
	if err != nil {
		return nil, err
	}
	_, _ = c.App.db.Exec(c.Ctx, `
		INSERT INTO admin_audit_logs (id, admin_uid, action, target_type, target_id, created_at)
		VALUES ($1,$2,$3,'post',$4,$5)
	`, newID("log"), c.User.ID, "post."+flag, postID, nowMillis())
	return map[string]any{"ok": true}, nil
}

func (c *requestContext) actAdminPostRemove() (map[string]any, error) {
	if !c.isAdmin() {
		return nil, badRequest("FORBIDDEN", "需要管理员权限")
	}
	postID := strings.TrimSpace(stringArg(c.Body, "postId"))
	if postID == "" {
		return nil, badRequest("EMPTY", "缺少帖子 id")
	}
	hidden := boolArg(c.Body, "hidden")
	_, err := c.App.db.Exec(c.Ctx,
		`UPDATE posts SET deleted = $1 WHERE id = $2`, hidden, postID)
	if err != nil {
		return nil, err
	}
	_, _ = c.App.db.Exec(c.Ctx, `
		INSERT INTO admin_audit_logs (id, admin_uid, action, target_type, target_id, created_at)
		VALUES ($1,$2,$3,'post',$4,$5)
	`, newID("log"), c.User.ID, "post.remove", postID, nowMillis())
	return map[string]any{"ok": true}, nil
}

func (c *requestContext) actAdminStats() (map[string]any, error) {
	if !c.isAdmin() {
		return nil, badRequest("FORBIDDEN", "需要管理员权限")
	}
	var users, posts, openReports int
	_ = c.App.db.QueryRow(c.Ctx, `SELECT COUNT(*) FROM users`).Scan(&users)
	_ = c.App.db.QueryRow(c.Ctx, `SELECT COUNT(*) FROM posts WHERE deleted = FALSE`).Scan(&posts)
	_ = c.App.db.QueryRow(c.Ctx, `SELECT COUNT(*) FROM reports WHERE status = 'open'`).Scan(&openReports)
	return map[string]any{"users": users, "posts": posts, "openReports": openReports}, nil
}

func (c *requestContext) marketJSON(row scanner) (map[string]any, error) {
	var id, sellerUID, title, description, category, condition, campus, status string
	var schoolID string
	var price int64
	var createdAt, updatedAt int64
	if err := row.Scan(&id, &sellerUID, &title, &description, &price, &category, &condition,
		&campus, &status, &createdAt, &updatedAt, &schoolID); err != nil {
		return nil, err
	}
	seller, err := c.loadProfile(sellerUID)
	if err != nil {
		return nil, err
	}
	c.applyMeta(&seller, c.User.ID)
	mine := c.User != nil && sellerUID == c.User.ID
	schoolName := c.schoolNameByID(schoolID)
	return map[string]any{
		"id": id, "title": title, "description": description, "priceCents": price,
		"category": category, "condition": condition, "campus": campus, "status": status,
		"createdAt": createdAt, "updatedAt": updatedAt, "seller": seller.publicJSON(), "mine": mine,
		"schoolId": schoolID, "schoolName": schoolName, "sellerVerified": seller.SchoolVerified,
	}, nil
}

func (c *requestContext) actMarketList() (map[string]any, error) {
	limit := intArg(c.Body, "limit")
	if limit <= 0 || limit > 100 {
		limit = 50
	}
	category := strings.TrimSpace(stringArg(c.Body, "category"))
	keyword := strings.TrimSpace(stringArg(c.Body, "keyword"))
	campus := strings.TrimSpace(stringArg(c.Body, "campus"))
	scope := strings.TrimSpace(stringArg(c.Body, "scope"))
	sort := stringArg(c.Body, "sort")
	args := []any{}
	where := []string{"deleted = FALSE", "status = 'active'"}
	if category != "" && category != "全部" {
		args = append(args, category)
		where = append(where, "category = $"+itoa(len(args)))
	}
	if keyword != "" {
		args = append(args, "%"+keyword+"%")
		where = append(where, "(title ILIKE $"+itoa(len(args))+" OR description ILIKE $"+itoa(len(args))+")")
	}
	if campus != "" {
		args = append(args, campus)
		where = append(where, "campus = $"+itoa(len(args)))
	}
	needSchool := false
	if scope == "mine" {
		if c.User == nil {
			needSchool = true
			where = append(where, "FALSE")
		} else {
			var schoolID string
			_ = c.App.db.QueryRow(c.Ctx, `SELECT school_id FROM users WHERE id = $1`, c.User.ID).Scan(&schoolID)
			if schoolID == "" {
				needSchool = true
				where = append(where, "FALSE")
			} else {
				args = append(args, schoolID)
				where = append(where, "school_id = $"+itoa(len(args)))
			}
		}
	}
	order := "created_at DESC"
	switch sort {
	case "priceAsc":
		order = "price_cents ASC"
	case "priceDesc":
		order = "price_cents DESC"
	}
	args = append(args, limit)
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT id, seller_uid, title, description, price_cents, category, condition, campus,
		       status, created_at, updated_at, school_id
		FROM market_items WHERE `+strings.Join(where, " AND ")+`
		ORDER BY `+order+` LIMIT $`+itoa(len(args)), args...)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []any{}
	for rows.Next() {
		item, err := c.marketJSON(rows)
		if err != nil {
			return nil, err
		}
		out = append(out, item)
	}
	if boolArg(c.Body, "includeMine") && c.User != nil {
		rows2, err := c.App.db.Query(c.Ctx, `
			SELECT id, seller_uid, title, description, price_cents, category, condition, campus,
			       status, created_at, updated_at, school_id
			FROM market_items WHERE seller_uid = $1 AND deleted = FALSE AND status <> 'active'
			ORDER BY created_at DESC LIMIT 30`, c.User.ID)
		if err == nil {
			defer rows2.Close()
			for rows2.Next() {
				item, err := c.marketJSON(rows2)
				if err == nil {
					out = append(out, item)
				}
			}
		}
	}
	return map[string]any{"items": out, "scope": scope, "needSchool": needSchool}, nil
}

func (c *requestContext) actMarketDetail() (map[string]any, error) {
	id := strings.TrimSpace(stringArg(c.Body, "itemId"))
	row := c.App.db.QueryRow(c.Ctx, `
		SELECT id, seller_uid, title, description, price_cents, category, condition, campus,
		       status, created_at, updated_at, school_id
		FROM market_items WHERE id = $1 AND deleted = FALSE`, id)
	item, err := c.marketJSON(row)
	if err != nil {
		return nil, badRequest("NO_ITEM", "商品不存在或已下架")
	}
	return map[string]any{"item": item}, nil
}

func (c *requestContext) actMarketPublish() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	if me.SchoolID == "" {
		return nil, badRequest("NEED_SCHOOL", "请先绑定学校再发布商品")
	}
	if c.App.cfg.IdentityRequired && !me.IdentityVerified {
		return nil, badRequest("NEED_IDENTITY", "根据社区管理规定，完成身份认证后才能发布商品")
	}
	title := truncate(strings.TrimSpace(stringArg(c.Body, "title")), 60)
	if title == "" {
		return nil, badRequest("EMPTY", "请填写商品标题")
	}
	id := newID("mk")
	now := nowMillis()
	_, err = c.App.db.Exec(c.Ctx, `
		INSERT INTO market_items (id, seller_uid, title, description, price_cents, category,
			condition, campus, status, images, created_at, updated_at, school_id)
		VALUES ($1,$2,$3,$4,$5,$6,$7,$8,'active',$9,$10,$10,$11)
	`, id, me.ID, title, truncate(strings.TrimSpace(stringArg(c.Body, "description")), 1000),
		int64Arg(c.Body, "priceCents"), defaultString(stringArg(c.Body, "category"), "其他"),
		defaultString(stringArg(c.Body, "condition"), "九成新"),
		truncate(strings.TrimSpace(stringArg(c.Body, "campus")), 40),
		rawOrEmpty(c.Body, "images"), now, me.SchoolID)
	if err != nil {
		return nil, err
	}
	return map[string]any{"id": id}, nil
}

func (c *requestContext) actMarketUpdate() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	id := strings.TrimSpace(stringArg(c.Body, "itemId"))
	var seller string
	if err := c.App.db.QueryRow(c.Ctx,
		`SELECT seller_uid FROM market_items WHERE id = $1 AND deleted = FALSE`, id).Scan(&seller); err != nil {
		return nil, badRequest("NO_ITEM", "商品不存在")
	}
	if seller != me.ID && !c.isAdmin() {
		return nil, badRequest("FORBIDDEN", "只能修改自己的商品")
	}
	sets := []string{}
	args := []any{}
	add := func(column string, value any) {
		args = append(args, value)
		sets = append(sets, column+" = $"+itoa(len(args)))
	}
	if _, ok := c.Body["title"]; ok {
		add("title", truncate(strings.TrimSpace(stringArg(c.Body, "title")), 60))
	}
	if _, ok := c.Body["description"]; ok {
		add("description", truncate(strings.TrimSpace(stringArg(c.Body, "description")), 1000))
	}
	if _, ok := c.Body["priceCents"]; ok {
		add("price_cents", int64Arg(c.Body, "priceCents"))
	}
	if _, ok := c.Body["category"]; ok {
		add("category", stringArg(c.Body, "category"))
	}
	if _, ok := c.Body["condition"]; ok {
		add("condition", stringArg(c.Body, "condition"))
	}
	if _, ok := c.Body["campus"]; ok {
		add("campus", stringArg(c.Body, "campus"))
	}
	if len(sets) == 0 {
		return map[string]any{}, nil
	}
	add("updated_at", nowMillis())
	args = append(args, id)
	_, err = c.App.db.Exec(c.Ctx, `UPDATE market_items SET `+strings.Join(sets, ", ")+
		` WHERE id = $`+itoa(len(args)), args...)
	return map[string]any{}, err
}

func (c *requestContext) actMarketStatus() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	id := strings.TrimSpace(stringArg(c.Body, "itemId"))
	status := "sold"
	if !boolArg(c.Body, "sold") {
		status = "active"
	}
	_, err = c.App.db.Exec(c.Ctx, `
		UPDATE market_items SET status = $1, updated_at = $2
		WHERE id = $3 AND (seller_uid = $4 OR $5)`,
		status, nowMillis(), id, me.ID, c.isAdmin())
	return map[string]any{}, err
}

func (c *requestContext) actMarketDelete() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	id := strings.TrimSpace(stringArg(c.Body, "itemId"))
	_, err = c.App.db.Exec(c.Ctx, `
		UPDATE market_items SET deleted = TRUE, updated_at = $1
		WHERE id = $2 AND (seller_uid = $3 OR $4)`,
		nowMillis(), id, me.ID, c.isAdmin())
	return map[string]any{}, err
}

func (c *requestContext) actMediaPrepare() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	kind := stringArg(c.Body, "kind")
	if kind != "video" && kind != "audio" && kind != "file" {
		kind = "image"
	}
	ext := sanitizeExt(stringArg(c.Body, "ext"), kind)
	mime := stringArg(c.Body, "mime")
	if mime == "" {
		mime = defaultMime(kind)
	}
	size := int64Arg(c.Body, "size")
	if kind == "video" && size > 80*1024*1024 {
		return nil, badRequest("TOO_LARGE", "视频请控制在 80MB 内")
	}
	if kind != "video" && size > 20*1024*1024 {
		if kind == "file" {
			return nil, badRequest("TOO_LARGE", "文件请控制在 20MB 内")
		}
		return nil, badRequest("TOO_LARGE", "图片请控制在 20MB 内")
	}
	id := newID("m")
	uploadToken := newID("ut")
	visibility := strings.TrimSpace(stringArg(c.Body, "visibility"))
	if visibility != "private" {
		visibility = "public"
	}
	if _, err := c.App.db.Exec(c.Ctx, `
		INSERT INTO media_files (id, owner_uid, kind, mime, ext, size_bytes, upload_token, visibility, created_at)
		VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9)
	`, id, me.ID, kind, mime, ext, size, uploadToken, visibility, nowMillis()); err != nil {
		return nil, err
	}
	fileID := c.App.cfg.PublicBase + "/media/" + id + "." + ext
	return map[string]any{
		"uploadUrl": c.App.cfg.PublicBase + "/media/upload/" + id + "?token=" + uploadToken,
		"fileId":    fileID, "downloadUrl": fileID,
		"authorization": "", "token": "", "cosFileId": "", "mime": mime,
	}, nil
}

func sanitizeExt(ext, kind string) string {
	ext = strings.ToLower(strings.TrimPrefix(strings.TrimSpace(ext), "."))
	clean := strings.Builder{}
	for _, r := range ext {
		if r >= 'a' && r <= 'z' || r >= '0' && r <= '9' {
			clean.WriteRune(r)
		}
	}
	value := clean.String()
	if value == "" || len(value) > 6 {
		switch kind {
		case "video":
			return "mp4"
		case "audio":
			return "m4a"
		case "file":
			return "bin"
		default:
			return "jpg"
		}
	}
	return value
}

func defaultMime(kind string) string {
	switch kind {
	case "video":
		return "video/mp4"
	case "audio":
		return "audio/mp4"
	case "file":
		return "application/octet-stream"
	default:
		return "image/jpeg"
	}
}

func (c *requestContext) actMediaUpload() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	data := stringArg(c.Body, "data")
	if data == "" {
		return nil, badRequest("EMPTY", "语音内容为空")
	}
	raw, err := base64.StdEncoding.DecodeString(data)
	if err != nil || len(raw) == 0 {
		return nil, badRequest("EMPTY", "语音内容为空")
	}
	if len(raw) > 1024*1024 {
		return nil, badRequest("TOO_LARGE", "语音太大，请控制在 1MB 内")
	}
	ext := sanitizeExt(stringArg(c.Body, "ext"), "audio")
	id := newID("m")
	if err := os.MkdirAll(c.App.cfg.MediaDir, 0o755); err != nil {
		return nil, err
	}
	path := filepath.Join(c.App.cfg.MediaDir, id+"."+ext)
	if err := os.WriteFile(path, raw, 0o644); err != nil {
		return nil, err
	}
	now := nowMillis()
	if _, err := c.App.db.Exec(c.Ctx, `
		INSERT INTO media_files (id, owner_uid, kind, mime, ext, size_bytes, path, created_at)
		VALUES ($1,$2,'audio','audio/mp4',$3,$4,$5,$6)
	`, id, me.ID, ext, len(raw), path, now); err != nil {
		return nil, err
	}
	return map[string]any{"fileId": c.App.cfg.PublicBase + "/media/" + id + "." + ext}, nil
}

func (c *requestContext) actMediaURL() (map[string]any, error) {
	fileID := strings.TrimSpace(stringArg(c.Body, "fileId"))
	if fileID == "" {
		return nil, badRequest("EMPTY", "缺少 fileId")
	}
	if strings.HasPrefix(fileID, "cloud://") {
		return nil, badRequest("NO_URL", "该文件仍在旧存储里，请重新上传")
	}
	mediaID := mediaIDFromURL(fileID)
	if mediaID == "" {
		return map[string]any{"url": fileID}, nil
	}
	var visibility, ext, mime string
	var sizeBytes int64
	if err := c.App.db.QueryRow(c.Ctx,
		`SELECT visibility, ext, mime, size_bytes FROM media_files WHERE id = $1`, mediaID,
	).Scan(&visibility, &ext, &mime, &sizeBytes); err != nil {
		return map[string]any{"url": fileID}, nil
	}
	if visibility == "private" {
		name := mediaID + "." + ext
		exp := mediaURLExpiry()
		base := stripURLQuery(fileID)
		signed := base + "?exp=" + itoa64(exp) + "&sig=" + c.App.mediaSignature(name, exp)
		return map[string]any{
			"url": signed, "expiresAt": exp * 1000,
			"mime": mime, "ext": ext, "size": sizeBytes,
		}, nil
	}
	return map[string]any{"url": fileID, "mime": mime, "ext": ext, "size": sizeBytes}, nil
}

// mediaURLExpiry 把过期时间对齐到「天」的边界：同一天内同一张图拿到同一个签名，
// 客户端的图片磁盘缓存可以正常命中；链接仍然会在 7 天内滚动失效。
func mediaURLExpiry() int64 {
	const day = int64(86400)
	now := time.Now().Unix()
	return (now/day + 7) * day
}

func itoa64(v int64) string {
	return strconv.FormatInt(v, 10)
}

// mediaIDFromURL 从 http(s)://host/media/m_xxx.jpg?x=1 这种地址里取出 m_xxx。
func mediaIDFromURL(raw string) string {
	raw = strings.TrimSpace(raw)
	if raw == "" {
		return ""
	}
	if i := strings.IndexAny(raw, "?#"); i >= 0 {
		raw = raw[:i]
	}
	base := filepath.Base(raw)
	if i := strings.LastIndex(base, "."); i > 0 {
		base = base[:i]
	}
	if !strings.HasPrefix(base, "m_") || len(base) < 6 {
		return ""
	}
	return base
}

func stripURLQuery(raw string) string {
	if i := strings.IndexAny(raw, "?#"); i >= 0 {
		return raw[:i]
	}
	return raw
}

func (c *requestContext) actScheduleLoad() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	var raw []byte
	var updatedAt int64
	err = c.App.db.QueryRow(c.Ctx,
		`SELECT data, updated_at FROM schedules WHERE user_id = $1`, me.ID).Scan(&raw, &updatedAt)
	if err != nil {
		return map[string]any{
			"courses": []any{}, "ddls": []any{}, "shareFreeSlots": true, "updatedAt": 0,
		}, nil
	}
	data := decodeJSONMap(raw)
	return map[string]any{
		"courses": data["courses"], "ddls": data["ddls"],
		"shareFreeSlots": data["shareFreeSlots"], "updatedAt": updatedAt,
	}, nil
}

func (c *requestContext) actScheduleSave() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	data := map[string]any{
		"courses":        jsonAny(rawArg(c.Body, "courses"), []any{}),
		"ddls":           jsonAny(rawArg(c.Body, "ddls"), []any{}),
		"shareFreeSlots": boolArg(c.Body, "shareFreeSlots"),
	}
	now := nowMillis()
	_, err = c.App.db.Exec(c.Ctx, `
		INSERT INTO schedules (user_id, data, updated_at) VALUES ($1,$2,$3)
		ON CONFLICT (user_id) DO UPDATE SET data = EXCLUDED.data, updated_at = EXCLUDED.updated_at
	`, me.ID, mustJSON(data), now)
	if err != nil {
		return nil, err
	}
	return map[string]any{
		"courses": data["courses"], "ddls": data["ddls"],
		"shareFreeSlots": data["shareFreeSlots"], "updatedAt": now,
	}, nil
}

func (c *requestContext) actScheduleMatches() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	day := intArg(c.Body, "dayOfWeek")
	slot := strings.TrimSpace(stringArg(c.Body, "slotBlock"))
	rows, err := c.App.db.Query(c.Ctx, `SELECT user_id, data FROM schedules WHERE user_id <> $1 LIMIT 200`, me.ID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []any{}
	for rows.Next() {
		var uid string
		var raw []byte
		if rows.Scan(&uid, &raw) != nil {
			continue
		}
		data := decodeJSONMap(raw)
		if share, ok := data["shareFreeSlots"].(bool); ok && !share {
			continue
		}
		courses, _ := data["courses"].([]any)
		busy := false
		for _, entry := range courses {
			course, ok := entry.(map[string]any)
			if !ok {
				continue
			}
			if intValue(course["dayOfWeek"]) == day && (slot == "" || stringValue(course["slotBlock"]) == slot) {
				busy = true
				break
			}
		}
		if busy {
			continue
		}
		p, err := c.loadProfile(uid)
		if err != nil {
			continue
		}
		blocks := []string{}
		if slot != "" {
			blocks = append(blocks, slot)
		}
		out = append(out, map[string]any{
			"profile": p.publicJSON(), "sharedBlocks": blocks, "campus": p.Campus,
		})
		if len(out) >= 30 {
			break
		}
	}
	return map[string]any{"matches": out}, nil
}

func (c *requestContext) actCompanionLoad() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	var companion, memories []byte
	var updatedAt int64
	err = c.App.db.QueryRow(c.Ctx,
		`SELECT companion, memories, updated_at FROM companions WHERE user_id = $1`, me.ID,
	).Scan(&companion, &memories, &updatedAt)
	if err != nil {
		return map[string]any{"companion": map[string]any{}, "memories": []any{}, "updatedAt": 0}, nil
	}
	return map[string]any{
		"companion": jsonRawOr(companion, "{}"), "memories": jsonRawOr(memories, "[]"),
		"updatedAt": updatedAt,
	}, nil
}

func (c *requestContext) actCompanionSave() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	companion := rawArg(c.Body, "companion")
	if len(companion) == 0 {
		companion = []byte("{}")
	}
	if err := rejectCompanionPublicFields(companion); err != nil {
		return nil, err
	}
	memories := rawArg(c.Body, "memories")
	if len(memories) == 0 {
		memories = []byte("[]")
	}
	now := nowMillis()
	_, err = c.App.db.Exec(c.Ctx, `
		INSERT INTO companions (user_id, companion, memories, updated_at) VALUES ($1,$2,$3,$4)
		ON CONFLICT (user_id) DO UPDATE SET companion = EXCLUDED.companion,
			memories = EXCLUDED.memories, updated_at = EXCLUDED.updated_at
	`, me.ID, companion, memories, now)
	return map[string]any{"updatedAt": now}, err
}

func (c *requestContext) actReputationMe() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	var posts, likes, comments int
	_ = c.App.db.QueryRow(c.Ctx, `SELECT COUNT(*) FROM posts WHERE author_uid = $1 AND deleted = FALSE`, me.ID).Scan(&posts)
	_ = c.App.db.QueryRow(c.Ctx, `SELECT COUNT(*) FROM post_likes pl JOIN posts p ON p.id = pl.post_id WHERE p.author_uid = $1`, me.ID).Scan(&likes)
	_ = c.App.db.QueryRow(c.Ctx, `SELECT COUNT(*) FROM comments WHERE author_uid = $1 AND deleted = FALSE`, me.ID).Scan(&comments)
	score := 100 + posts*2 + likes + comments
	level := "校园新生"
	switch {
	case score >= 300:
		level = "校园红人"
	case score >= 200:
		level = "活跃达人"
	case score >= 140:
		level = "热心同学"
	}
	badges := []string{}
	if posts >= 1 {
		badges = append(badges, "初次发帖")
	}
	if likes >= 10 {
		badges = append(badges, "人气之星")
	}
	if comments >= 10 {
		badges = append(badges, "评论达人")
	}
	_, _ = c.App.db.Exec(c.Ctx,
		`UPDATE users SET credit_score = $1, credit_level = $2, badges = $3 WHERE id = $4`,
		score, level, mustJSON(badges), me.ID)
	leaderboard := []any{}
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT `+profileColumns+` FROM users u ORDER BY u.credit_score DESC LIMIT 10`)
	if err == nil {
		defer rows.Close()
		for rows.Next() {
			p, err := scanProfile(rows)
			if err == nil {
				leaderboard = append(leaderboard, p.publicJSON())
			}
		}
	}
	return map[string]any{
		"score": score, "level": level, "badges": badges,
		"stats": map[string]any{
			"bestAnswers": comments, "errandsDone": 0, "lostResolved": 0, "dealsDone": 0,
			"reviewsCount": posts, "bottleUnlocks": 0, "schedulesShared": 0,
		},
		"logs":        []any{},
		"leaderboard": leaderboard,
	}, nil
}

func (c *requestContext) actFeedbackSubmit() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	content := truncate(strings.TrimSpace(stringArg(c.Body, "content")), 1000)
	if content == "" {
		return map[string]any{}, nil
	}
	_, err = c.App.db.Exec(c.Ctx, `
		INSERT INTO feedback (id, user_id, content, contact, created_at) VALUES ($1,$2,$3,$4,$5)
	`, newID("fb"), me.ID, content, truncate(strings.TrimSpace(stringArg(c.Body, "contact")), 80), nowMillis())
	return map[string]any{}, err
}

func (c *requestContext) actOmniSearch() (map[string]any, error) {
	if c.User == nil {
		return nil, badRequest("NOT_LOGGED_IN", "请先登录")
	}
	query := strings.TrimSpace(stringArg(c.Body, "query"))
	kind := stringArg(c.Body, "type")
	if kind == "" {
		kind = "all"
	}
	page := intArg(c.Body, "page")
	if page < 1 {
		page = 1
	}
	pageSize := intArg(c.Body, "pageSize")
	if pageSize <= 0 || pageSize > 20 {
		pageSize = 8
	}
	maxPrice := int64Arg(c.Body, "maxPriceCents")
	items := []any{}
	counts := map[string]int{"all": 0, "group": 0, "post": 0, "product": 0, "activity": 0, "file": 0, "user": 0}
	add := func(item map[string]any) {
		items = append(items, item)
		counts["all"]++
		if key, ok := item["kind"].(string); ok {
			if _, exists := counts[key]; exists {
				counts[key]++
			}
		}
	}
	like := "%" + query + "%"
	if query != "" && (kind == "all" || kind == "post" || kind == "product" || kind == "activity") {
		rows, err := c.App.db.Query(c.Ctx, `
			SELECT id, author_uid, text, category, tags, product, activity, created_at
			FROM posts WHERE deleted = FALSE AND review_status = 'approved'
			  AND ($1 = '' OR text ILIKE $2 OR category ILIKE $2 OR tags::text ILIKE $2)
			ORDER BY created_at DESC LIMIT 40`, query, like)
		if err == nil {
			defer rows.Close()
			for rows.Next() {
				var id, author, text, category string
				var tags, product, activity []byte
				var createdAt int64
				if rows.Scan(&id, &author, &text, &category, &tags, &product, &activity, &createdAt) != nil {
					continue
				}
				itemKind := "post"
				title := truncate(text, 40)
				subtitle := category
				if len(product) > 0 && string(product) != "null" {
					itemKind = "product"
					p := decodeJSONMap(product)
					title = stringValue(p["title"])
					if price := int64Value(p["priceCents"]); price > 0 {
						if maxPrice > 0 && price > maxPrice {
							continue
						}
						subtitle = formatPriceCents(price)
					}
				} else if len(activity) > 0 && string(activity) != "null" {
					itemKind = "activity"
					a := decodeJSONMap(activity)
					title = stringValue(a["title"])
					subtitle = stringValue(a["timeText"])
				}
				if kind != "all" && kind != itemKind {
					continue
				}
				add(map[string]any{
					"kind": itemKind, "id": id, "refId": id, "convId": "", "title": title,
					"subtitle": subtitle, "badge": category, "tags": jsonStrings(tags),
					"extra": "", "avatarSeed": 0, "avatarUrl": "", "createdAt": createdAt,
				})
			}
		}
	}
	if query != "" && (kind == "all" || kind == "user") {
		rows, err := c.App.db.Query(c.Ctx, `
			SELECT id, nick_name, avatar_seed, avatar_url, signature, created_at
			FROM users WHERE id <> $1 AND (nick_name ILIKE $2 OR account ILIKE $2)
			ORDER BY last_seen_at DESC LIMIT 20`, c.User.ID, like)
		if err == nil {
			defer rows.Close()
			for rows.Next() {
				var uid, name, avatar, signature string
				var seed int
				var createdAt int64
				if rows.Scan(&uid, &name, &seed, &avatar, &signature, &createdAt) != nil {
					continue
				}
				add(map[string]any{
					"kind": "user", "id": uid, "refId": uid, "convId": "", "title": name,
					"subtitle": signature, "badge": "同学", "tags": []string{},
					"extra": "", "avatarSeed": seed, "avatarUrl": avatar, "createdAt": createdAt,
				})
			}
		}
	}
	if query != "" && (kind == "all" || kind == "group") {
		rows, err := c.App.db.Query(c.Ctx, `
			SELECT c.id, c.name, c.description, c.avatar_seed, c.avatar_url, c.tags, c.updated_at
			FROM conversations c WHERE c.type = 'group' AND c.discoverable = TRUE
			  AND (c.name ILIKE $1 OR c.description ILIKE $1)
			ORDER BY c.updated_at DESC LIMIT 20`, like)
		if err == nil {
			defer rows.Close()
			for rows.Next() {
				var id, name, description, avatar string
				var seed int
				var tags []byte
				var updatedAt int64
				if rows.Scan(&id, &name, &description, &seed, &avatar, &tags, &updatedAt) != nil {
					continue
				}
				add(map[string]any{
					"kind": "group", "id": id, "refId": id, "convId": id, "title": name,
					"subtitle": description, "badge": "群聊", "tags": jsonStrings(tags),
					"extra": "", "avatarSeed": seed, "avatarUrl": avatar, "createdAt": updatedAt,
				})
			}
		}
	}
	if query != "" {
		_, _ = c.App.db.Exec(c.Ctx, `
			INSERT INTO search_hot (keyword, hits, updated_at) VALUES ($1,1,$2)
			ON CONFLICT (keyword) DO UPDATE SET hits = search_hot.hits + 1, updated_at = $2
		`, query, nowMillis())
	}
	total := len(items)
	start := (page - 1) * pageSize
	if start > total {
		start = total
	}
	end := start + pageSize
	if end > total {
		end = total
	}
	totalPages := (total + pageSize - 1) / pageSize
	if totalPages < 1 {
		totalPages = 1
	}
	return map[string]any{
		"query": query, "type": kind, "page": page, "pageSize": pageSize, "total": total,
		"totalPages": totalPages, "counts": counts, "items": items[start:end],
	}, nil
}

func (c *requestContext) actOmniHot() (map[string]any, error) {
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT keyword FROM search_hot ORDER BY hits DESC, updated_at DESC LIMIT 10`)
	keywords := []string{}
	if err == nil {
		defer rows.Close()
		for rows.Next() {
			var keyword string
			if rows.Scan(&keyword) == nil {
				keywords = append(keywords, keyword)
			}
		}
	}
	if len(keywords) == 0 {
		keywords = []string{"二手书", "考研", "拼车", "食堂", "失物招领"}
	}
	rows2, err := c.App.db.Query(c.Ctx, `
		SELECT id, name, description, avatar_seed, avatar_url, tags, updated_at
		FROM conversations WHERE type = 'group' AND discoverable = TRUE
		ORDER BY updated_at DESC LIMIT 6`)
	groups := []any{}
	if err == nil {
		defer rows2.Close()
		for rows2.Next() {
			var id, name, description, avatar string
			var seed int
			var tags []byte
			var updatedAt int64
			if rows2.Scan(&id, &name, &description, &seed, &avatar, &tags, &updatedAt) != nil {
				continue
			}
			groups = append(groups, map[string]any{
				"kind": "group", "id": id, "refId": id, "convId": id, "title": name,
				"subtitle": description, "badge": "群聊", "tags": jsonStrings(tags),
				"extra": "", "avatarSeed": seed, "avatarUrl": avatar, "createdAt": updatedAt,
			})
		}
	}
	return map[string]any{"keywords": keywords, "featuredGroups": groups}, nil
}

func (c *requestContext) actOmniSubmit() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	title := truncate(strings.TrimSpace(stringArg(c.Body, "title")), 60)
	content := truncate(strings.TrimSpace(stringArg(c.Body, "content")), 1000)
	if title == "" && content == "" {
		return nil, badRequest("EMPTY", "内容不能为空")
	}
	tags := stringListArg(c.Body, "tags")
	if len(tags) > 4 {
		tags = tags[:4]
	}
	postID := newID("post")
	now := nowMillis()
	visibility := "school"
	if me.SchoolID == "" {
		visibility = "public"
	}
	_, err = c.App.db.Exec(c.Ctx, `
		INSERT INTO posts (id, author_uid, text, images, videos, cards, category, tags,
			allow_comments, comment_to_chat, sync_to_profile, review_status, created_at, updated_at,
			school_id, visibility)
		VALUES ($1,$2,$3,'[]','[]','[]','学习',$4,TRUE,FALSE,TRUE,'approved',$5,$5,$6,$7)
	`, postID, me.ID, strings.TrimSpace(title+"\n"+content), mustJSON(tags), now, me.SchoolID, visibility)
	if err != nil {
		return nil, err
	}
	return map[string]any{"postId": postID}, nil
}

func (c *requestContext) actRadarList() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT id, data, created_at FROM social_docs
		WHERE kind = 'radar' AND owner_uid = $1 AND deleted = FALSE
		ORDER BY created_at DESC LIMIT 30`, me.ID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []any{}
	for rows.Next() {
		var id string
		var raw []byte
		var createdAt int64
		if rows.Scan(&id, &raw, &createdAt) != nil {
			continue
		}
		data := decodeJSONMap(raw)
		out = append(out, map[string]any{
			"id": id, "keyword": stringValue(data["keyword"]), "type": stringValue(data["type"]),
			"maxPriceCents": int64Value(data["maxPriceCents"]),
			"hitCount":      intValue(data["hitCount"]), "createdAt": createdAt,
			"lastHitAt": int64Value(data["lastHitAt"]),
		})
	}
	return map[string]any{"items": out}, nil
}

func (c *requestContext) actRadarAdd() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	keyword := truncate(strings.TrimSpace(stringArg(c.Body, "keyword")), 24)
	if keyword == "" {
		return nil, badRequest("EMPTY", "请输入关键词")
	}
	data := map[string]any{
		"keyword": keyword, "type": defaultString(stringArg(c.Body, "type"), "all"),
		"maxPriceCents": int64Arg(c.Body, "maxPriceCents"), "hitCount": 0, "lastHitAt": 0,
	}
	id := newID("rd")
	now := nowMillis()
	if _, err := c.App.db.Exec(c.Ctx, `
		INSERT INTO social_docs (id, kind, owner_uid, data, created_at, updated_at)
		VALUES ($1,'radar',$2,$3,$4,$4)
	`, id, me.ID, mustJSON(data), now); err != nil {
		return nil, err
	}
	return map[string]any{"item": map[string]any{
		"id": id, "keyword": keyword, "type": data["type"],
		"maxPriceCents": data["maxPriceCents"], "hitCount": 0, "createdAt": now, "lastHitAt": 0,
	}}, nil
}

func (c *requestContext) actRadarRemove() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	_, err = c.App.db.Exec(c.Ctx,
		`UPDATE social_docs SET deleted = TRUE WHERE id = $1 AND owner_uid = $2 AND kind = 'radar'`,
		stringArg(c.Body, "id"), me.ID)
	return map[string]any{}, err
}

func (c *requestContext) actInviteInfo() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	code := ""
	_ = c.App.db.QueryRow(c.Ctx, `SELECT invite_code FROM users WHERE id = $1`, me.ID).Scan(&code)
	if code == "" {
		code = shortCode(6)
		_, _ = c.App.db.Exec(c.Ctx, `UPDATE users SET invite_code = $1 WHERE id = $2`, code, me.ID)
	}
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT u.id, u.nick_name, u.avatar_seed, i.created_at
		FROM invites i JOIN users u ON u.id = i.invitee_uid
		WHERE i.inviter_uid = $1 ORDER BY i.created_at DESC LIMIT 30`, me.ID)
	recent := []any{}
	invited := 0
	if err == nil {
		defer rows.Close()
		for rows.Next() {
			var uid, name string
			var seed int
			var createdAt int64
			if rows.Scan(&uid, &name, &seed, &createdAt) == nil {
				invited++
				recent = append(recent, map[string]any{
					"uid": uid, "nickName": name, "avatarSeed": seed, "createdAt": createdAt,
				})
			}
		}
	}
	return map[string]any{
		"code": code, "invited": invited, "reward": invited * 10, "recent": recent,
	}, nil
}

func (c *requestContext) actInviteRedeem() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	code := strings.TrimSpace(stringArg(c.Body, "code"))
	if code == "" {
		return nil, badRequest("EMPTY", "请输入邀请码")
	}
	var inviter string
	if err := c.App.db.QueryRow(c.Ctx,
		`SELECT id FROM users WHERE UPPER(invite_code) = UPPER($1) AND id <> $2`,
		code, me.ID).Scan(&inviter); err != nil {
		return nil, badRequest("BAD_CODE", "邀请码无效")
	}
	_, _ = c.App.db.Exec(c.Ctx, `
		INSERT INTO invites (id, inviter_uid, invitee_uid, created_at) VALUES ($1,$2,$3,$4)
		ON CONFLICT (invitee_uid) DO NOTHING
	`, newID("inv"), inviter, me.ID, nowMillis())
	_, _ = c.App.db.Exec(c.Ctx, `UPDATE users SET invited_by = $1 WHERE id = $2`, inviter, me.ID)
	return c.actInviteInfo()
}

func defaultString(value, fallback string) string {
	if strings.TrimSpace(value) == "" {
		return fallback
	}
	return value
}

func rawOrEmpty(body map[string]any, key string) []byte {
	raw := rawArg(body, key)
	if len(raw) == 0 {
		return []byte("[]")
	}
	return raw
}

func formatPriceCents(cents int64) string {
	if cents%100 == 0 {
		return "¥" + itoa(int(cents/100))
	}
	return "¥" + itoa(int(cents/100)) + "." + pad2(int(cents%100))
}

func pad2(value int) string {
	if value < 10 {
		return "0" + itoa(value)
	}
	return itoa(value)
}


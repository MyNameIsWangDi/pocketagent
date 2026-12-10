package app

import (
	"encoding/json"
	"strings"
)

type post struct {
	ID              string
	AuthorUID       string
	Text            string
	Images          []byte
	Videos          []byte
	Cards           []byte
	Category        string
	Tags            []string
	Product         []byte
	Activity        []byte
	LostFound       []byte
	Errand          []byte
	CourseReview    []byte
	Carpool         []byte
	FoodReview      []byte
	Wanted          []byte
	Anonymous       bool
	AnonAlias       string
	Campus          string
	SchoolID        string
	Visibility      string
	AllowComments   bool
	CommentToChat   bool
	SyncToProfile   bool
	ReviewStatus    string
	ReviewReason    string
	Pinned          bool
	Featured        bool
	CreatedAt       int64
	UpdatedAt       int64
	PublishAt       int64
	LikeCount       int
	CommentCount    int
	AcceptedComment string
}

const postColumns = `p.id, p.author_uid, p.text, p.images, p.videos, p.cards, p.category, p.tags,
	p.product, p.activity, p.lost_found, p.errand, p.course_review, p.carpool, p.food_review,
	p.wanted, p.anonymous, p.anon_alias, p.campus, p.allow_comments, p.comment_to_chat,
	p.sync_to_profile, p.review_status, p.review_reason, p.pinned, p.featured, p.created_at,
	p.updated_at, p.publish_at, p.like_count, p.comment_count, p.accepted_comment_id, p.school_id,
	p.visibility`

func scanPost(row scanner) (post, error) {
	var p post
	var tags []byte
	err := row.Scan(&p.ID, &p.AuthorUID, &p.Text, &p.Images, &p.Videos, &p.Cards, &p.Category, &tags,
		&p.Product, &p.Activity, &p.LostFound, &p.Errand, &p.CourseReview, &p.Carpool, &p.FoodReview,
		&p.Wanted, &p.Anonymous, &p.AnonAlias, &p.Campus, &p.AllowComments, &p.CommentToChat,
		&p.SyncToProfile, &p.ReviewStatus, &p.ReviewReason, &p.Pinned, &p.Featured, &p.CreatedAt,
		&p.UpdatedAt, &p.PublishAt, &p.LikeCount, &p.CommentCount, &p.AcceptedComment, &p.SchoolID,
		&p.Visibility)
	if err != nil {
		return p, err
	}
	p.Tags = jsonStrings(tags)
	return p, nil
}

func nullableJSON(raw []byte) any {
	if len(raw) == 0 || string(raw) == "null" {
		return nil
	}
	return json.RawMessage(raw)
}

func (c *requestContext) postJSON(p post, viewer string, author *profile) map[string]any {
	authorJSON := any(map[string]any{})
	if p.Anonymous {
		authorJSON = anonymizedProfile(p.AnonAlias, len(p.ID)%6)
	} else if author != nil {
		authorJSON = author.publicJSON()
	}
	liked := false
	favorited := false
	commented := false
	reason := ""
	if viewer != "" {
		_ = c.App.db.QueryRow(c.Ctx,
			`SELECT EXISTS(SELECT 1 FROM post_likes WHERE post_id=$1 AND user_id=$2)`,
			p.ID, viewer).Scan(&liked)
		_ = c.App.db.QueryRow(c.Ctx,
			`SELECT EXISTS(SELECT 1 FROM post_favorites WHERE post_id=$1 AND user_id=$2)`,
			p.ID, viewer).Scan(&favorited)
		_ = c.App.db.QueryRow(c.Ctx,
			`SELECT EXISTS(SELECT 1 FROM comments WHERE post_id=$1 AND author_uid=$2 AND deleted=FALSE)`,
			p.ID, viewer).Scan(&commented)
		if !p.Anonymous && author != nil {
			if author.SchoolID != "" && author.SchoolID == c.viewerSchool(viewer) {
				reason = "同校同学"
			}
			if shared := c.sharedInterest(viewer, author.Interests); shared != "" {
				reason = "你常看 #" + shared
			}
		}
	}
	productJSON := nullableJSON(p.Product)
	schoolName := ""
	resolvedSchoolName := ""
	if !p.Anonymous {
		resolvedSchoolName = c.schoolNameByID(p.SchoolID)
	}
	if p.Product != nil && !p.Anonymous && author != nil {
		product := decodeJSONMap(p.Product)
		product["schoolId"] = p.SchoolID
		product["schoolName"] = resolvedSchoolName
		product["sellerVerified"] = author.SchoolVerified
		productJSON = product
	}
	if !p.Anonymous && resolvedSchoolName != "" {
		schoolName = resolvedSchoolName
	} else if !p.Anonymous && author != nil {
		schoolName = author.SchoolName
	}
	return map[string]any{
		"id": p.ID, "text": p.Text, "images": jsonRawOr(p.Images, "[]"),
		"videos": jsonRawOr(p.Videos, "[]"), "cards": jsonRawOr(p.Cards, "[]"),
		"category": p.Category, "tags": tagsOrEmpty(p.Tags), "pinned": p.Pinned,
		"featured": p.Featured, "product": productJSON, "activity": nullableJSON(p.Activity),
		"lostFound": nullableJSON(p.LostFound), "errand": nullableJSON(p.Errand),
		"courseReview": nullableJSON(p.CourseReview), "carpool": nullableJSON(p.Carpool),
		"foodReview": nullableJSON(p.FoodReview), "wanted": nullableJSON(p.Wanted),
		"anonymous": p.Anonymous, "anonAlias": p.AnonAlias, "campus": p.Campus,
		"schoolId": p.SchoolID, "schoolName": schoolName, "visibility": p.Visibility,
		"acceptedCommentId": p.AcceptedComment, "allowComments": p.AllowComments,
		"commentToChat": p.CommentToChat, "commentedByMe": commented,
		"syncToProfile": p.SyncToProfile, "createdAt": p.CreatedAt, "updatedAt": p.UpdatedAt,
		"publishAt": p.PublishAt, "reviewStatus": p.ReviewStatus, "reviewReason": p.ReviewReason,
		"author": authorJSON, "likeCount": p.LikeCount, "commentCount": p.CommentCount,
		"liked": liked, "favorited": favorited, "mine": viewer != "" && p.AuthorUID == viewer,
		"recommendReason": reason,
	}
}

func (c *requestContext) viewerSchool(viewer string) string {
	var schoolID string
	_ = c.App.db.QueryRow(c.Ctx, `SELECT school_id FROM users WHERE id = $1`, viewer).Scan(&schoolID)
	return schoolID
}

// canViewPost 统一裁决帖子可见性：
//   - 作者本人、管理员始终可见；
//   - public 对所有登录用户可见；
//   - school 只对同校用户可见。
func (c *requestContext) canViewPost(p post, viewer string) bool {
	if viewer != "" && p.AuthorUID == viewer {
		return true
	}
	if viewer != "" && c.isAdmin() {
		return true
	}
	if p.Visibility == "public" {
		return true
	}
	if viewer == "" {
		return false
	}
	school := c.viewerSchool(viewer)
	return school != "" && school == p.SchoolID
}

func (c *requestContext) sharedInterest(viewer string, interests []string) string {
	if viewer == "" || len(interests) == 0 {
		return ""
	}
	var raw []byte
	_ = c.App.db.QueryRow(c.Ctx, `SELECT interests FROM users WHERE id = $1`, viewer).Scan(&raw)
	mine := map[string]bool{}
	for _, item := range jsonStrings(raw) {
		mine[item] = true
	}
	for _, item := range interests {
		if mine[item] {
			return item
		}
	}
	return ""
}

func (c *requestContext) actFeedList() (map[string]any, error) {
	viewer := ""
	if c.User != nil {
		viewer = c.User.ID
	}
	limit := 20
	if value := intArg(c.Body, "limit"); value > 0 && value <= 60 {
		limit = value
	}
	before := int64Arg(c.Body, "before")
	offset := intArg(c.Body, "offset")
	category := strings.TrimSpace(stringArg(c.Body, "category"))
	tag := strings.TrimSpace(stringArg(c.Body, "tag"))
	keyword := strings.TrimSpace(stringArg(c.Body, "keyword"))
	campus := strings.TrimSpace(stringArg(c.Body, "campus"))
	sort := stringArg(c.Body, "sort")
	if sort == "" {
		sort = "latest"
	}
	onlyActive := boolArg(c.Body, "onlyActiveProduct")
	onlyAnonymous := boolArg(c.Body, "onlyAnonymous")
	hasMedia := boolArg(c.Body, "hasMedia")
	scope := strings.TrimSpace(stringArg(c.Body, "scope"))

	args := []any{nowMillis()}
	where := []string{"p.deleted = FALSE", "p.review_status = 'approved'",
		"(p.publish_at = 0 OR p.publish_at <= $1)"}
	if category != "" && category != "全部" {
		args = append(args, category)
		where = append(where, "p.category = $"+itoa(len(args)))
	}
	if tag != "" {
		args = append(args, string(mustJSON([]string{tag})))
		where = append(where, "p.tags @> $"+itoa(len(args))+"::jsonb")
	}
	if keyword != "" {
		args = append(args, "%"+keyword+"%")
		n := itoa(len(args))
		where = append(where, `(
			p.text ILIKE $`+n+`
			OR p.category ILIKE $`+n+`
			OR p.tags::text ILIKE $`+n+`
			OR (NOT p.anonymous AND au.nick_name ILIKE $`+n+`)
			OR COALESCE(p.product->>'title','') ILIKE $`+n+`
			OR COALESCE(p.activity->>'title','') ILIKE $`+n+`
			OR COALESCE(p.wanted->>'title','') ILIKE $`+n+`
			OR COALESCE(p.lost_found->>'item','') ILIKE $`+n+`
		)`)
	}
	if campus != "" {
		args = append(args, campus)
		where = append(where, "p.campus = $"+itoa(len(args)))
	}
	if onlyActive {
		where = append(where, "p.product IS NOT NULL AND COALESCE(p.product->>'status','active') = 'active'")
	}
	viewerSchool := ""
	if viewer != "" {
		_ = c.App.db.QueryRow(c.Ctx, `SELECT school_id FROM users WHERE id = $1`, viewer).Scan(&viewerSchool)
	}
	needSchool := false
	// 新客户端使用 school / public；mine 与 all 保留一个版本兼容旧安装包。
	switch scope {
	case "mine", "school":
		if viewerSchool == "" {
			needSchool = true
			where = append(where, "FALSE")
		} else {
			where = append(where, "p.visibility = 'school'")
			args = append(args, viewerSchool)
			where = append(where, "p.school_id = $"+itoa(len(args)))
		}
	case "all", "public":
		where = append(where, "p.visibility = 'public'")
	default:
		// 未显式指定范围时按当前用户的默认广场返回：
		// 已绑定学校 = 本校；未绑定 = 公共广场。
		if viewerSchool != "" {
			where = append(where, "p.visibility = 'school'")
			args = append(args, viewerSchool)
			where = append(where, "p.school_id = $"+itoa(len(args)))
		} else {
			where = append(where, "p.visibility = 'public'")
		}
	}
	if onlyAnonymous {
		where = append(where, "p.anonymous = TRUE")
	}
	if hasMedia {
		// 只返回带图或带视频的帖子（精选页用），避免客户端过滤导致翻页空洞。
		where = append(where, "(jsonb_array_length(p.images) > 0 OR jsonb_array_length(p.videos) > 0)")
	}
	if viewer != "" {
		where = append(where, `p.author_uid NOT IN (SELECT target_uid FROM blocks WHERE user_id = `+
			quoteLiteral(viewer)+`)`)
		where = append(where, `p.author_uid NOT IN (SELECT target_uid FROM blocks WHERE user_id = p.author_uid AND target_uid = `+
			quoteLiteral(viewer)+`)`)
		where = append(where, `NOT EXISTS(SELECT 1 FROM feed_feedback f WHERE f.user_id = `+
			quoteLiteral(viewer)+` AND f.post_id = p.id AND f.action IN ('less','hide_author'))`)
	}
	order := "p.pinned DESC, p.created_at DESC"
	switch sort {
	case "hot":
		order = "p.pinned DESC, (p.like_count*2 + p.comment_count*3) DESC, p.created_at DESC"
	case "recommended":
		order = "p.pinned DESC, (p.like_count*2 + p.comment_count*3 + CASE WHEN p.featured THEN 10 ELSE 0 END) DESC, p.created_at DESC"
	case "following":
		if viewer != "" {
			where = append(where, `(p.author_uid = `+quoteLiteral(viewer)+
				` OR p.author_uid IN (SELECT followee_uid FROM user_follows WHERE follower_uid = `+
				quoteLiteral(viewer)+`) OR p.tags ?| (SELECT COALESCE(array_agg(tag),'{}') FROM topic_follows WHERE user_id = `+
				quoteLiteral(viewer)+`))`)
		}
	}
	if before > 0 {
		args = append(args, before)
		where = append(where, "p.created_at < $"+itoa(len(args)))
	}
	args = append(args, limit+offset+1)
	query := `SELECT ` + postColumns + ` FROM posts p
		LEFT JOIN users au ON au.id = p.author_uid
		WHERE ` + strings.Join(where, " AND ") +
		` ORDER BY ` + order + ` LIMIT $` + itoa(len(args))
	rows, err := c.App.db.Query(c.Ctx, query, args...)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	list := []post{}
	for rows.Next() {
		item, err := scanPost(rows)
		if err != nil {
			return nil, err
		}
		list = append(list, item)
	}
	hasMore := len(list) > limit+offset
	if offset > 0 {
		if offset >= len(list) {
			list = nil
		} else {
			list = list[offset:]
		}
	}
	if len(list) > limit {
		list = list[:limit]
	}
	authorIDs := []string{}
	for _, item := range list {
		authorIDs = append(authorIDs, item.AuthorUID)
	}
	profiles := c.loadProfiles(authorIDs)
	out := []any{}
	for _, item := range list {
		author := profiles[item.AuthorUID]
		out = append(out, c.postJSON(item, viewer, &author))
	}
	return map[string]any{
		"posts": out, "hasMore": hasMore,
		"scope": scope, "needSchool": needSchool,
	}, nil
}

func (c *requestContext) loadPost(postID string) (post, error) {
	row := c.App.db.QueryRow(c.Ctx, `SELECT `+postColumns+` FROM posts p WHERE p.id = $1 AND p.deleted = FALSE`, postID)
	return scanPost(row)
}

func (c *requestContext) actFeedDetail() (map[string]any, error) {
	viewer := ""
	if c.User != nil {
		viewer = c.User.ID
	}
	postID := strings.TrimSpace(stringArg(c.Body, "postId"))
	item, err := c.loadPost(postID)
	if err != nil {
		return nil, badRequest("NO_POST", "动态不存在或已删除")
	}
	if item.PublishAt > nowMillis() && item.AuthorUID != viewer {
		return nil, badRequest("NO_POST", "动态不存在或已删除")
	}
	if !c.canViewPost(item, viewer) {
		return nil, badRequest("NO_POST", "动态不存在或已删除")
	}
	author, _ := c.loadProfile(item.AuthorUID)
	return map[string]any{"post": c.postJSON(item, viewer, &author)}, nil
}

func (c *requestContext) actFeedUserPosts() (map[string]any, error) {
	viewer := ""
	if c.User != nil {
		viewer = c.User.ID
	}
	uid := strings.TrimSpace(stringArg(c.Body, "uid"))
	if uid == "" {
		uid = viewer
	}
	viewerSchool := ""
	if viewer != "" {
		viewerSchool = c.viewerSchool(viewer)
	}
	rows, err := c.App.db.Query(c.Ctx, `SELECT `+postColumns+`
		FROM posts p WHERE p.author_uid = $1 AND p.deleted = FALSE
		  AND (p.publish_at = 0 OR p.publish_at <= $2)
		  AND ($3 = $1 OR p.review_status = 'approved')
		  AND (p.visibility = 'public' OR p.author_uid = $3 OR p.school_id = $4)
		ORDER BY p.created_at DESC LIMIT 60`, uid, nowMillis(), viewer, viewerSchool)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	author, err := c.loadProfile(uid)
	if err != nil {
		return map[string]any{"posts": []any{}}, nil
	}
	if author.HideTimeline && viewer != uid && !c.isFriend(viewer, uid) {
		return map[string]any{"posts": []any{}}, nil
	}
	out := []any{}
	for rows.Next() {
		item, err := scanPost(rows)
		if err != nil {
			return nil, err
		}
		authorRow := author
		out = append(out, c.postJSON(item, viewer, &authorRow))
	}
	return map[string]any{"posts": out}, nil
}

func (c *requestContext) postFromBody(existing *post) (post, []byte, error) {
	now := nowMillis()
	p := post{ID: newID("post"), AuthorUID: c.User.ID, CreatedAt: now, UpdatedAt: now}
	if existing != nil {
		p = *existing
		p.UpdatedAt = now
	}
	if _, ok := c.Body["text"]; ok || existing == nil {
		p.Text = truncate(strings.TrimSpace(stringArg(c.Body, "text")), 2000)
	}
	if value, ok := c.Body["images"]; ok {
		p.Images = mustJSON(value)
	} else if existing == nil {
		p.Images = []byte("[]")
	}
	if value, ok := c.Body["videos"]; ok {
		p.Videos = mustJSON(value)
	} else if existing == nil {
		p.Videos = []byte("[]")
	}
	if value, ok := c.Body["cards"]; ok {
		p.Cards = mustJSON(value)
	} else if existing == nil {
		p.Cards = []byte("[]")
	}
	if value, ok := c.Body["category"]; ok {
		p.Category = truncate(strings.TrimSpace(stringValue(value)), 20)
	} else if existing == nil {
		p.Category = "校园动态"
	}
	if _, ok := c.Body["tags"]; ok {
		tags := stringListArg(c.Body, "tags")
		if len(tags) > 5 {
			tags = tags[:5]
		}
		p.Tags = tags
	}
	if value, ok := c.Body["product"]; ok {
		p.Product = nilOrJSON(value)
	}
	me, err := c.me()
	if err != nil {
		return p, nil, err
	}
	if existing != nil && existing.SchoolID != "" {
		p.SchoolID = existing.SchoolID
	} else {
		p.SchoolID = me.SchoolID
	}
	visibility := strings.TrimSpace(stringValue(c.Body["visibility"]))
	if visibility == "" {
		if existing != nil {
			visibility = existing.Visibility
		} else if me.SchoolID == "" {
			visibility = "public"
		} else {
			visibility = "school"
		}
	}
	if visibility != "public" {
		visibility = "school"
	}
	if visibility == "school" && me.SchoolID == "" {
		return p, nil, badRequest("NEED_SCHOOL", "请先绑定学校再发布本校动态")
	}
	p.Visibility = visibility
	if visibility == "public" && p.Product != nil {
		return p, nil, badRequest("PUBLIC_NO_PRODUCT", "公共广场不支持商品，请发布到本校广场")
	}
	if p.Product != nil {
		if me.SchoolID == "" {
			return p, nil, badRequest("NEED_SCHOOL", "请先绑定学校再发布商品")
		}
	}
	if value, ok := c.Body["activity"]; ok {
		p.Activity = nilOrJSON(value)
	}
	if value, ok := c.Body["lostFound"]; ok {
		p.LostFound = nilOrJSON(value)
	}
	if value, ok := c.Body["errand"]; ok {
		p.Errand = nilOrJSON(value)
	}
	if value, ok := c.Body["courseReview"]; ok {
		p.CourseReview = nilOrJSON(value)
	}
	if value, ok := c.Body["carpool"]; ok {
		p.Carpool = nilOrJSON(value)
	}
	if value, ok := c.Body["foodReview"]; ok {
		p.FoodReview = nilOrJSON(value)
	}
	if value, ok := c.Body["wanted"]; ok {
		p.Wanted = nilOrJSON(value)
	}
	if value, ok := c.Body["anonymous"]; ok {
		anon, _ := value.(bool)
		if anon && !p.Anonymous {
			p.AnonAlias = "匿名同学" + itoa(int(now%900)+100)
		}
		p.Anonymous = anon
	}
	if value, ok := c.Body["campus"]; ok {
		p.Campus = truncate(strings.TrimSpace(stringValue(value)), 40)
	}
	if _, ok := c.Body["allowComments"]; ok {
		p.AllowComments = boolArg(c.Body, "allowComments")
	} else if existing == nil {
		p.AllowComments = true
	}
	if _, ok := c.Body["commentToChat"]; ok {
		p.CommentToChat = boolArg(c.Body, "commentToChat")
	}
	if _, ok := c.Body["syncToProfile"]; ok {
		p.SyncToProfile = boolArg(c.Body, "syncToProfile")
	} else if existing == nil {
		p.SyncToProfile = true
	}
	if value := int64Arg(c.Body, "publishAt"); value > 0 {
		p.PublishAt = value
	}
	if p.Category == "" {
		p.Category = "校园动态"
	}
	p.ReviewStatus = "approved"
	if p.Images == nil {
		p.Images = []byte("[]")
	}
	if p.Videos == nil {
		p.Videos = []byte("[]")
	}
	if p.Cards == nil {
		p.Cards = []byte("[]")
	}
	hasContent := p.Text != "" || len(jsonStrings(p.Images)) > 0 || len(jsonStrings(p.Videos)) > 0 ||
		len(decodeJSONList(p.Cards)) > 0 || p.Product != nil || p.Activity != nil ||
		p.LostFound != nil || p.Errand != nil || p.CourseReview != nil || p.Carpool != nil ||
		p.FoodReview != nil || p.Wanted != nil
	if !hasContent {
		return p, nil, badRequest("EMPTY", "写点什么再发")
	}
	return p, mustJSON(p.Tags), nil
}

func nilOrJSON(value any) []byte {
	if value == nil {
		return nil
	}
	raw, err := json.Marshal(value)
	if err != nil || string(raw) == "null" {
		return nil
	}
	return raw
}

func (c *requestContext) actFeedPublish() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	if c.App.cfg.IdentityRequired && !me.IdentityVerified {
		return nil, badRequest("NEED_IDENTITY", "根据社区管理规定，完成身份认证后才能发布信息")
	}
	p, tags, err := c.postFromBody(nil)
	if err != nil {
		return nil, err
	}
	_, err = c.App.db.Exec(c.Ctx, `
		INSERT INTO posts (id, author_uid, text, images, videos, cards, category, tags, product,
			activity, lost_found, errand, course_review, carpool, food_review, wanted, anonymous,
			anon_alias, campus, allow_comments, comment_to_chat, sync_to_profile, review_status,
			created_at, updated_at, publish_at, school_id, visibility)
		VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20,$21,$22,
			$23,$24,$24,$25,$26,$27)
	`, p.ID, p.AuthorUID, p.Text, p.Images, p.Videos, p.Cards, p.Category, tags, p.Product,
		p.Activity, p.LostFound, p.Errand, p.CourseReview, p.Carpool, p.FoodReview, p.Wanted,
		p.Anonymous, p.AnonAlias, p.Campus, p.AllowComments, p.CommentToChat, p.SyncToProfile,
		p.ReviewStatus, p.CreatedAt, p.PublishAt, p.SchoolID, p.Visibility)
	if err != nil {
		return nil, err
	}
	pending := p.PublishAt > nowMillis()
	message := ""
	if pending {
		message = "已加入定时发布"
	}
	return map[string]any{"id": p.ID, "pending": pending, "publishAt": p.PublishAt, "message": message}, nil
}

func (c *requestContext) actFeedUpdate() (map[string]any, error) {
	postID := strings.TrimSpace(stringArg(c.Body, "postId"))
	existing, err := c.loadPost(postID)
	if err != nil {
		return nil, badRequest("NO_POST", "动态不存在或已删除")
	}
	if existing.AuthorUID != c.User.ID && !c.isAdmin() {
		return nil, badRequest("FORBIDDEN", "只能编辑自己的动态")
	}
	p, tags, err := c.postFromBody(&existing)
	if err != nil {
		return nil, err
	}
	_, err = c.App.db.Exec(c.Ctx, `
		UPDATE posts SET text=$1, images=$2, videos=$3, cards=$4, category=$5, tags=$6, product=$7,
			activity=$8, lost_found=$9, errand=$10, course_review=$11, carpool=$12, food_review=$13,
			wanted=$14, anonymous=$15, anon_alias=$16, campus=$17, allow_comments=$18,
			comment_to_chat=$19, sync_to_profile=$20, updated_at=$21, publish_at=$22,
			school_id=$23, visibility=$24
		WHERE id=$25
	`, p.Text, p.Images, p.Videos, p.Cards, p.Category, tags, p.Product, p.Activity, p.LostFound,
		p.Errand, p.CourseReview, p.Carpool, p.FoodReview, p.Wanted, p.Anonymous, p.AnonAlias,
		p.Campus, p.AllowComments, p.CommentToChat, p.SyncToProfile, p.UpdatedAt, p.PublishAt,
		p.SchoolID, p.Visibility, postID)
	return map[string]any{}, err
}

func (c *requestContext) actFeedDelete() (map[string]any, error) {
	postID := strings.TrimSpace(stringArg(c.Body, "postId"))
	var author string
	if err := c.App.db.QueryRow(c.Ctx,
		`SELECT author_uid FROM posts WHERE id = $1`, postID).Scan(&author); err != nil {
		return nil, badRequest("NO_POST", "动态不存在")
	}
	if author != c.User.ID && !c.isAdmin() {
		return nil, badRequest("FORBIDDEN", "只能删除自己的动态")
	}
	_, err := c.App.db.Exec(c.Ctx,
		`UPDATE posts SET deleted = TRUE, updated_at = $1 WHERE id = $2`, nowMillis(), postID)
	return map[string]any{}, err
}

func (c *requestContext) actFeedProductStatus() (map[string]any, error) {
	postID := strings.TrimSpace(stringArg(c.Body, "postId"))
	var author string
	var raw []byte
	if err := c.App.db.QueryRow(c.Ctx,
		`SELECT author_uid, product FROM posts WHERE id = $1 AND deleted = FALSE`,
		postID).Scan(&author, &raw); err != nil {
		return nil, badRequest("NO_POST", "动态不存在")
	}
	if author != c.User.ID && !c.isAdmin() {
		return nil, badRequest("FORBIDDEN", "只能修改自己的商品")
	}
	product := decodeJSONMap(raw)
	status := stringArg(c.Body, "status")
	if status != "sold" {
		status = "active"
	}
	product["status"] = status
	_, err := c.App.db.Exec(c.Ctx,
		`UPDATE posts SET product = $1, updated_at = $2 WHERE id = $3`,
		mustJSON(product), nowMillis(), postID)
	return map[string]any{}, err
}

func (c *requestContext) actFeedLike() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	postID := strings.TrimSpace(stringArg(c.Body, "postId"))
	postItem, err := c.loadPost(postID)
	if err != nil || !c.canViewPost(postItem, me.ID) {
		return nil, badRequest("NO_POST", "动态不存在或已删除")
	}
	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return nil, err
	}
	defer func() { _ = tx.Rollback(c.Ctx) }()
	var exists bool
	if err := tx.QueryRow(c.Ctx,
		`SELECT EXISTS(SELECT 1 FROM post_likes WHERE post_id=$1 AND user_id=$2)`,
		postID, me.ID).Scan(&exists); err != nil {
		return nil, err
	}
	liked := !exists
	if exists {
		_, _ = tx.Exec(c.Ctx, `DELETE FROM post_likes WHERE post_id=$1 AND user_id=$2`, postID, me.ID)
	} else {
		if _, err := tx.Exec(c.Ctx,
			`INSERT INTO post_likes (post_id, user_id, created_at) VALUES ($1,$2,$3)`,
			postID, me.ID, nowMillis()); err != nil {
			return nil, err
		}
	}
	if _, err := tx.Exec(c.Ctx, `
		UPDATE posts SET like_count = GREATEST(0, like_count + $1) WHERE id = $2
	`, map[bool]int{true: 1, false: -1}[liked], postID); err != nil {
		return nil, err
	}
	if err := tx.Commit(c.Ctx); err != nil {
		return nil, err
	}
	if liked {
		c.notifyPostOwner(postID, me.ID, "like", "", "赞了你的动态")
	}
	return map[string]any{"liked": liked}, nil
}

func (c *requestContext) notifyPostOwner(postID, actor, kind, commentID, text string) {
	var owner string
	var preview string
	if err := c.App.db.QueryRow(c.Ctx,
		`SELECT author_uid, text FROM posts WHERE id = $1`, postID).Scan(&owner, &preview); err != nil {
		return
	}
	if owner == actor {
		return
	}
	_, _ = c.App.db.Exec(c.Ctx, `
		INSERT INTO notifications (id, user_id, type, post_id, comment_id, text, post_preview, actor_uid, read, created_at)
		VALUES ($1,$2,$3,$4,$5,$6,$7,$8,FALSE,$9)
	`, newID("ntf"), owner, kind, postID, commentID, truncate(text, 120), truncate(preview, 60), actor, nowMillis())
}

func (c *requestContext) actFeedFavorite() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	postID := strings.TrimSpace(stringArg(c.Body, "postId"))
	postItem, err := c.loadPost(postID)
	if err != nil || !c.canViewPost(postItem, me.ID) {
		return nil, badRequest("NO_POST", "动态不存在或已删除")
	}
	var exists bool
	_ = c.App.db.QueryRow(c.Ctx,
		`SELECT EXISTS(SELECT 1 FROM post_favorites WHERE post_id=$1 AND user_id=$2)`,
		postID, me.ID).Scan(&exists)
	favorited := !exists
	if exists {
		_, err = c.App.db.Exec(c.Ctx,
			`DELETE FROM post_favorites WHERE post_id=$1 AND user_id=$2`, postID, me.ID)
	} else {
		_, err = c.App.db.Exec(c.Ctx,
			`INSERT INTO post_favorites (post_id, user_id, created_at) VALUES ($1,$2,$3)`,
			postID, me.ID, nowMillis())
	}
	return map[string]any{"favorited": favorited}, err
}

func (c *requestContext) actFeedFavorites() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	rows, err := c.App.db.Query(c.Ctx, `SELECT `+postColumns+`
		FROM post_favorites f JOIN posts p ON p.id = f.post_id
		WHERE f.user_id = $1 AND p.deleted = FALSE
		ORDER BY f.created_at DESC LIMIT 60`, me.ID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	list := []post{}
	for rows.Next() {
		item, err := scanPost(rows)
		if err != nil {
			return nil, err
		}
		list = append(list, item)
	}
	authors := []string{}
	for _, item := range list {
		authors = append(authors, item.AuthorUID)
	}
	profiles := c.loadProfiles(authors)
	out := []any{}
	for _, item := range list {
		author := profiles[item.AuthorUID]
		out = append(out, c.postJSON(item, me.ID, &author))
	}
	return map[string]any{"posts": out}, nil
}

// actFeedLiked 返回我点过赞的动态，最新点赞在前。
func (c *requestContext) actFeedLiked() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	rows, err := c.App.db.Query(c.Ctx, `SELECT `+postColumns+`
		FROM post_likes l JOIN posts p ON p.id = l.post_id
		WHERE l.user_id = $1 AND p.deleted = FALSE AND p.review_status = 'approved'
		  AND (p.publish_at = 0 OR p.publish_at <= $2)
		ORDER BY l.created_at DESC LIMIT 60`, me.ID, nowMillis())
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	list := []post{}
	for rows.Next() {
		item, err := scanPost(rows)
		if err != nil {
			return nil, err
		}
		list = append(list, item)
	}
	authors := []string{}
	for _, item := range list {
		authors = append(authors, item.AuthorUID)
	}
	profiles := c.loadProfiles(authors)
	out := []any{}
	for _, item := range list {
		author := profiles[item.AuthorUID]
		out = append(out, c.postJSON(item, me.ID, &author))
	}
	return map[string]any{"posts": out}, nil
}

func (c *requestContext) actFeedComment() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	if c.App.cfg.IdentityRequired && !me.IdentityVerified {
		return nil, badRequest("NEED_IDENTITY", "根据社区管理规定，完成身份认证后才能发布评论")
	}
	postID := strings.TrimSpace(stringArg(c.Body, "postId"))
	text := truncate(strings.TrimSpace(stringArg(c.Body, "text")), 300)
	if text == "" {
		return nil, badRequest("EMPTY", "评论不能为空")
	}
	var allow bool
	var authorUID, visibility, schoolID string
	if err := c.App.db.QueryRow(c.Ctx,
		`SELECT allow_comments, author_uid, visibility, school_id
		 FROM posts WHERE id = $1 AND deleted = FALSE`, postID).
		Scan(&allow, &authorUID, &visibility, &schoolID); err != nil {
		return nil, badRequest("NO_POST", "动态不存在")
	}
	if !c.canViewPost(post{ID: postID, AuthorUID: authorUID, Visibility: visibility, SchoolID: schoolID}, me.ID) {
		return nil, badRequest("NO_POST", "动态不存在")
	}
	if !allow {
		return nil, badRequest("COMMENTS_CLOSED", "作者关闭了评论")
	}
	rootID := ""
	replyToID := strings.TrimSpace(stringArg(c.Body, "replyToId"))
	replyToName := ""
	if replyToID != "" {
		var parentRoot, parentAuthor, parentText string
		if err := c.App.db.QueryRow(c.Ctx,
			`SELECT root_id, author_uid, text FROM comments WHERE id = $1 AND post_id = $2 AND deleted = FALSE`,
			replyToID, postID).Scan(&parentRoot, &parentAuthor, &parentText); err != nil {
			return nil, badRequest("NO_COMMENT", "回复的评论不存在")
		}
		if parentRoot != "" {
			rootID = parentRoot
		} else {
			rootID = replyToID
		}
		if p, err := c.loadProfile(parentAuthor); err == nil {
			replyToName = p.NickName
		}
	}
	anon := boolArg(c.Body, "anonymous")
	alias := ""
	if anon {
		alias = "匿名同学" + itoa(int(nowMillis()%900)+100)
	}
	id := newID("cmt")
	now := nowMillis()
	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return nil, err
	}
	defer func() { _ = tx.Rollback(c.Ctx) }()
	if _, err := tx.Exec(c.Ctx, `
		INSERT INTO comments (id, post_id, author_uid, text, root_id, reply_to_id, anonymous,
			anon_alias, created_at)
		VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9)
	`, id, postID, me.ID, text, rootID, replyToID, anon, alias, now); err != nil {
		return nil, err
	}
	if _, err := tx.Exec(c.Ctx,
		`UPDATE posts SET comment_count = comment_count + 1 WHERE id = $1`, postID); err != nil {
		return nil, err
	}
	if err := tx.Commit(c.Ctx); err != nil {
		return nil, err
	}
	if replyToID != "" {
		var parentAuthor string
		_ = c.App.db.QueryRow(c.Ctx, `SELECT author_uid FROM comments WHERE id = $1`, replyToID).Scan(&parentAuthor)
		if parentAuthor != "" && parentAuthor != me.ID {
			_, _ = c.App.db.Exec(c.Ctx, `
				INSERT INTO notifications (id,user_id,type,post_id,comment_id,text,actor_uid,read,created_at)
				VALUES ($1,$2,'reply',$3,$4,$5,$6,FALSE,$7)
			`, newID("ntf"), parentAuthor, postID, id, truncate("回复了你："+text, 120), me.ID, now)
		}
	}
	if replyToID == "" || replyToName == "" {
		c.notifyPostOwner(postID, me.ID, "comment", id, "评论了你的动态："+text)
	}
	return map[string]any{"id": id}, nil
}

func (c *requestContext) actFeedComments() (map[string]any, error) {
	viewer := ""
	if c.User != nil {
		viewer = c.User.ID
	}
	postID := strings.TrimSpace(stringArg(c.Body, "postId"))
	postItem, err := c.loadPost(postID)
	if err != nil || !c.canViewPost(postItem, viewer) {
		return nil, badRequest("NO_POST", "动态不存在或已删除")
	}
	before := int64Arg(c.Body, "before")
	limit := 50
	args := []any{postID, viewer}
	where := []string{"c.post_id = $1", "c.deleted = FALSE"}
	if before > 0 {
		args = append(args, before)
		where = append(where, "c.created_at < $"+itoa(len(args)))
	}
	args = append(args, limit+1)
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT c.id, c.text, c.created_at, c.root_id, c.reply_to_id, c.anonymous, c.anon_alias,
		       c.accepted, c.author_uid,
		       (SELECT COUNT(*) FROM comment_likes cl WHERE cl.comment_id = c.id) AS like_count,
		       CASE WHEN $2 = '' THEN FALSE ELSE EXISTS(
		           SELECT 1 FROM comment_likes cl WHERE cl.comment_id = c.id AND cl.user_id = $2
		       ) END AS liked,
		       `+profileColumns+`
		FROM comments c JOIN users u ON u.id = c.author_uid
		WHERE `+strings.Join(where, " AND ")+`
		ORDER BY c.created_at DESC LIMIT $`+itoa(len(args)), args...)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	type row struct {
		id        string
		text      string
		createdAt int64
		rootID    string
		replyToID string
		anon      bool
		alias     string
		accepted  bool
		authorUID string
		likeCount int
		liked     bool
		author    profile
	}
	items := []row{}
	for rows.Next() {
		var item row
		var interests, privacy, badges []byte
		dest := []any{&item.id, &item.text, &item.createdAt, &item.rootID, &item.replyToID,
			&item.anon, &item.alias, &item.accepted, &item.authorUID, &item.likeCount, &item.liked}
		dest = append(dest, profileScanDest(&item.author, &interests, &privacy, &badges)...)
		if err := rows.Scan(dest...); err != nil {
			return nil, err
		}
		item.author.Interests = jsonStrings(interests)
		item.author.Badges = jsonStrings(badges)
		item.author.Privacy = normalizePrivacy(privacy)
		items = append(items, item)
	}
	hasMore := len(items) > limit
	if hasMore {
		items = items[:limit]
	}
	for left, right := 0, len(items)-1; left < right; left, right = left+1, right-1 {
		items[left], items[right] = items[right], items[left]
	}
	// 补被回复人昵称
	names := map[string]string{}
	ids := []string{}
	for _, item := range items {
		if item.replyToID != "" {
			ids = append(ids, item.replyToID)
		}
	}
	if len(ids) > 0 {
		r, err := c.App.db.Query(c.Ctx, `
			SELECT c.id, u.nick_name FROM comments c JOIN users u ON u.id = c.author_uid
			WHERE c.id = ANY($1)
		`, ids)
		if err == nil {
			defer r.Close()
			for r.Next() {
				var id, name string
				if r.Scan(&id, &name) == nil {
					names[id] = name
				}
			}
		}
	}
	out := []any{}
	for _, item := range items {
		authorJSON := any(item.author.publicJSON())
		if item.anon {
			authorJSON = anonymizedProfile(item.alias, len(item.id)%6)
		}
		out = append(out, map[string]any{
			"id": item.id, "text": item.text, "createdAt": item.createdAt,
			"author": authorJSON, "rootId": item.rootID, "replyToId": item.replyToID,
			"replyToName": names[item.replyToID], "anonymous": item.anon, "anonAlias": item.alias,
			"accepted": item.accepted, "mine": viewer != "" && item.authorUID == viewer,
			"likeCount": item.likeCount, "liked": item.liked,
		})
	}
	return map[string]any{"comments": out, "hasMore": hasMore}, nil
}

func (c *requestContext) actFeedCommentLike() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	postID := strings.TrimSpace(stringArg(c.Body, "postId"))
	commentID := strings.TrimSpace(stringArg(c.Body, "commentId"))
	if postID == "" || commentID == "" {
		return nil, badRequest("BAD_REQUEST", "缺少帖子或评论 ID")
	}
	var exists bool
	if err := c.App.db.QueryRow(c.Ctx, `
		SELECT EXISTS(
			SELECT 1 FROM comments
			WHERE id = $1 AND post_id = $2 AND deleted = FALSE
		)
	`, commentID, postID).Scan(&exists); err != nil {
		return nil, err
	}
	if !exists {
		return nil, badRequest("NO_COMMENT", "评论不存在")
	}
	var liked bool
	if err := c.App.db.QueryRow(c.Ctx, `
		SELECT EXISTS(
			SELECT 1 FROM comment_likes WHERE comment_id = $1 AND user_id = $2
		)
	`, commentID, me.ID).Scan(&liked); err != nil {
		return nil, err
	}
	if liked {
		if _, err := c.App.db.Exec(c.Ctx,
			`DELETE FROM comment_likes WHERE comment_id = $1 AND user_id = $2`,
			commentID, me.ID); err != nil {
			return nil, err
		}
	} else {
		if _, err := c.App.db.Exec(c.Ctx, `
			INSERT INTO comment_likes (comment_id, user_id, created_at)
			VALUES ($1, $2, $3)
			ON CONFLICT DO NOTHING
		`, commentID, me.ID, nowMillis()); err != nil {
			return nil, err
		}
	}
	var count int
	if err := c.App.db.QueryRow(c.Ctx,
		`SELECT COUNT(*) FROM comment_likes WHERE comment_id = $1`, commentID).Scan(&count); err != nil {
		return nil, err
	}
	return map[string]any{"liked": !liked, "likeCount": count}, nil
}

func (c *requestContext) actFeedCommentDelete() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	commentID := strings.TrimSpace(stringArg(c.Body, "commentId"))
	var author, postID string
	if err := c.App.db.QueryRow(c.Ctx,
		`SELECT author_uid, post_id FROM comments WHERE id = $1 AND deleted = FALSE`,
		commentID).Scan(&author, &postID); err != nil {
		return nil, badRequest("NO_COMMENT", "评论不存在")
	}
	if author != me.ID && !c.isAdmin() {
		return nil, badRequest("FORBIDDEN", "只能删除自己的评论")
	}
	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return nil, err
	}
	defer func() { _ = tx.Rollback(c.Ctx) }()
	var removed int
	if err := tx.QueryRow(c.Ctx,
		`SELECT COUNT(*) FROM comments WHERE deleted = FALSE AND (id = $1 OR root_id = $1)`,
		commentID).Scan(&removed); err != nil {
		return nil, err
	}
	_, _ = tx.Exec(c.Ctx,
		`UPDATE comments SET deleted = TRUE WHERE id = $1 OR root_id = $1`, commentID)
	_, _ = tx.Exec(c.Ctx,
		`UPDATE posts SET comment_count = GREATEST(0, comment_count - $2) WHERE id = $1`,
		postID, removed)
	return map[string]any{}, tx.Commit(c.Ctx)
}

func (c *requestContext) actFeedAcceptComment() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	postID := strings.TrimSpace(stringArg(c.Body, "postId"))
	commentID := strings.TrimSpace(stringArg(c.Body, "commentId"))
	var author string
	if err := c.App.db.QueryRow(c.Ctx,
		`SELECT author_uid FROM posts WHERE id = $1`, postID).Scan(&author); err != nil {
		return nil, badRequest("NO_POST", "动态不存在")
	}
	if author != me.ID {
		return nil, badRequest("FORBIDDEN", "只有作者可以采纳")
	}
	if commentID != "" {
		_, _ = c.App.db.Exec(c.Ctx, `UPDATE comments SET accepted = TRUE WHERE id = $1`, commentID)
	}
	_, err = c.App.db.Exec(c.Ctx,
		`UPDATE posts SET accepted_comment_id = $1 WHERE id = $2`, commentID, postID)
	return map[string]any{"acceptedCommentId": commentID}, err
}

func (c *requestContext) actFeedTopics() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	rows, err := c.App.db.Query(c.Ctx,
		`SELECT tag FROM topic_follows WHERE user_id = $1 ORDER BY created_at DESC`, me.ID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []string{}
	for rows.Next() {
		var tag string
		if rows.Scan(&tag) == nil {
			out = append(out, tag)
		}
	}
	return map[string]any{"topics": out}, nil
}

func (c *requestContext) actFeedTopicFollow() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	tag := strings.TrimSpace(stringArg(c.Body, "tag"))
	if tag == "" {
		return nil, badRequest("EMPTY", "缺少话题")
	}
	if boolArg(c.Body, "follow") {
		_, err = c.App.db.Exec(c.Ctx,
			`INSERT INTO topic_follows (user_id, tag, created_at) VALUES ($1,$2,$3)
			 ON CONFLICT DO NOTHING`, me.ID, tag, nowMillis())
	} else {
		_, err = c.App.db.Exec(c.Ctx,
			`DELETE FROM topic_follows WHERE user_id = $1 AND tag = $2`, me.ID, tag)
	}
	if err != nil {
		return nil, err
	}
	return c.actFeedTopics()
}

func (c *requestContext) actFeedTopic() (map[string]any, error) {
	tag := strings.TrimSpace(stringArg(c.Body, "tag"))
	if tag == "" {
		return nil, badRequest("EMPTY", "缺少话题")
	}
	c.Body["tag"] = tag
	if _, ok := c.Body["sort"]; !ok {
		c.Body["sort"] = "latest"
	}
	result, err := c.actFeedList()
	if err != nil {
		return nil, err
	}
	viewerSchool := ""
	if c.User != nil {
		viewerSchool = c.viewerSchool(c.User.ID)
	}
	scope := strings.TrimSpace(stringArg(c.Body, "scope"))
	countArgs := []any{string(mustJSON([]string{tag}))}
	countWhere := []string{
		"tags @> $1::jsonb", "deleted = FALSE", "review_status = 'approved'",
	}
	switch {
	case scope == "public" || scope == "all":
		countWhere = append(countWhere, "visibility = 'public'")
	case scope == "school" || scope == "mine":
		if viewerSchool == "" {
			countWhere = append(countWhere, "FALSE")
		} else {
			countArgs = append(countArgs, viewerSchool)
			countWhere = append(countWhere, "visibility = 'school'",
				"school_id = $"+itoa(len(countArgs)))
		}
	case viewerSchool == "":
		countWhere = append(countWhere, "visibility = 'public'")
	default:
		countArgs = append(countArgs, viewerSchool)
		countWhere = append(countWhere, "visibility = 'school'",
			"school_id = $"+itoa(len(countArgs)))
	}
	var count int
	_ = c.App.db.QueryRow(c.Ctx,
		`SELECT COUNT(*) FROM posts WHERE `+strings.Join(countWhere, " AND "),
		countArgs...).Scan(&count)
	return map[string]any{
		"tag": tag, "postCount": count, "posts": result["posts"], "groups": []any{},
	}, nil
}

func (c *requestContext) actFeedHot() (map[string]any, error) {
	c.Body["sort"] = "hot"
	c.Body["limit"] = 10
	result, err := c.actFeedList()
	if err != nil {
		return nil, err
	}
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT tag, COUNT(*) AS c FROM posts p, jsonb_array_elements_text(p.tags) AS tag
		WHERE p.deleted = FALSE AND p.created_at > $1
		GROUP BY tag ORDER BY c DESC LIMIT 12
	`, nowMillis()-7*24*3600*1000)
	tags := []any{}
	if err == nil {
		defer rows.Close()
		for rows.Next() {
			var tag string
			var count int
			if rows.Scan(&tag, &count) == nil {
				tags = append(tags, map[string]any{"tag": tag, "count": count})
			}
		}
	}
	return map[string]any{"posts": result["posts"], "tags": tags}, nil
}

func (c *requestContext) actFeedFeedback() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	postID := strings.TrimSpace(stringArg(c.Body, "postId"))
	action := stringArg(c.Body, "action")
	if action != "less" && action != "hide_author" {
		return nil, badRequest("BAD_ACTION", "不支持的反馈类型")
	}
	_, err = c.App.db.Exec(c.Ctx,
		`INSERT INTO feed_feedback (user_id, post_id, action, created_at) VALUES ($1,$2,$3,$4)
		 ON CONFLICT DO NOTHING`, me.ID, postID, action, nowMillis())
	return map[string]any{}, err
}

func (c *requestContext) actFeedWeekly() (map[string]any, error) {
	if _, err := c.me(); err != nil {
		return nil, err
	}
	now := nowMillis()
	since := now - 7*24*3600*1000
	var posts, likes, comments int
	_ = c.App.db.QueryRow(c.Ctx,
		`SELECT COUNT(*) FROM posts WHERE deleted = FALSE AND created_at >= $1`, since).Scan(&posts)
	_ = c.App.db.QueryRow(c.Ctx,
		`SELECT COUNT(*) FROM post_likes WHERE created_at >= $1`, since).Scan(&likes)
	_ = c.App.db.QueryRow(c.Ctx,
		`SELECT COUNT(*) FROM comments WHERE deleted = FALSE AND created_at >= $1`, since).Scan(&comments)
	var activeUsers, newFriends int
	_ = c.App.db.QueryRow(c.Ctx,
		`SELECT COUNT(*) FROM users WHERE last_seen_at >= $1`, since).Scan(&activeUsers)
	_ = c.App.db.QueryRow(c.Ctx,
		`SELECT COUNT(*) FROM friendships WHERE created_at >= $1`, since).Scan(&newFriends)
	c.Body["sort"] = "hot"
	c.Body["limit"] = 5
	top, _ := c.actFeedList()
	topPosts := any([]any{})
	if top != nil {
		topPosts = top["posts"]
	}
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT tag, COUNT(*) FROM posts p, jsonb_array_elements_text(p.tags) AS tag
		WHERE p.deleted = FALSE AND p.created_at >= $1 GROUP BY tag ORDER BY 2 DESC LIMIT 8`, since)
	topics := []any{}
	if err == nil {
		defer rows.Close()
		for rows.Next() {
			var tag string
			var count int
			if rows.Scan(&tag, &count) == nil {
				topics = append(topics, map[string]any{"tag": tag, "count": count})
			}
		}
	}
	days := []any{}
	for i := 6; i >= 0; i-- {
		start := now - int64(i+1)*24*3600*1000
		end := now - int64(i)*24*3600*1000
		var dayPosts, dayLikes, dayComments int
		_ = c.App.db.QueryRow(c.Ctx,
			`SELECT COUNT(*) FROM posts WHERE deleted=FALSE AND created_at >= $1 AND created_at < $2`,
			start, end).Scan(&dayPosts)
		_ = c.App.db.QueryRow(c.Ctx,
			`SELECT COUNT(*) FROM post_likes WHERE created_at >= $1 AND created_at < $2`,
			start, end).Scan(&dayLikes)
		_ = c.App.db.QueryRow(c.Ctx,
			`SELECT COUNT(*) FROM comments WHERE deleted=FALSE AND created_at >= $1 AND created_at < $2`,
			start, end).Scan(&dayComments)
		days = append(days, map[string]any{
			"day": start, "posts": dayPosts, "likes": dayLikes, "comments": dayComments,
		})
	}
	var marketActive, marketSold int
	_ = c.App.db.QueryRow(c.Ctx,
		`SELECT COUNT(*) FROM market_items WHERE deleted=FALSE AND status='active'`).Scan(&marketActive)
	_ = c.App.db.QueryRow(c.Ctx,
		`SELECT COUNT(*) FROM market_items WHERE deleted=FALSE AND status='sold' AND updated_at >= $1`,
		since).Scan(&marketSold)
	return map[string]any{
		"since": since, "until": now, "posts": posts, "likes": likes, "comments": comments,
		"activeUsers": activeUsers, "newFriends": newFriends, "marketActive": marketActive,
		"marketSold": marketSold, "topPosts": topPosts, "topTopics": topics,
		"topUsers": []any{}, "days": days,
	}, nil
}

func (c *requestContext) actFeedCourseBooks() (map[string]any, error) {
	course := strings.TrimSpace(stringArg(c.Body, "course"))
	args := []any{nowMillis()}
	where := []string{"deleted = FALSE", "review_status = 'approved'", "product IS NOT NULL",
		"COALESCE(product->>'category','') = '教材书籍'",
		"(publish_at = 0 OR publish_at <= $1)"}
	if course != "" {
		args = append(args, course)
		where = append(where, "COALESCE(product->>'course','') = $"+itoa(len(args)))
	}
	rows, err := c.App.db.Query(c.Ctx, `SELECT `+postColumns+` FROM posts p WHERE `+
		strings.Join(where, " AND ")+` ORDER BY created_at DESC LIMIT 200`, args...)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	list := []post{}
	authors := []string{}
	for rows.Next() {
		item, err := scanPost(rows)
		if err != nil {
			return nil, err
		}
		list = append(list, item)
		authors = append(authors, item.AuthorUID)
	}
	profiles := c.loadProfiles(authors)
	groups := map[string][]any{}
	order := []string{}
	for _, item := range list {
		product := decodeJSONMap(item.Product)
		name := strings.TrimSpace(stringValue(product["course"]))
		if name == "" {
			name = "未标注课程"
		}
		if _, ok := groups[name]; !ok {
			order = append(order, name)
		}
		author := profiles[item.AuthorUID]
		groups[name] = append(groups[name], c.postJSON(item, c.User.ID, &author))
	}
	out := []any{}
	for _, name := range order {
		out = append(out, map[string]any{
			"course": name, "count": len(groups[name]), "posts": groups[name],
		})
	}
	return map[string]any{"groups": out, "total": len(list)}, nil
}

func (c *requestContext) actFeedSignup() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	postID := strings.TrimSpace(stringArg(c.Body, "postId"))
	item, err := c.loadPost(postID)
	if err != nil {
		return nil, badRequest("NO_POST", "动态不存在")
	}
	raw := item.Activity
	if len(raw) == 0 {
		raw = item.Carpool
	}
	if len(raw) == 0 {
		return nil, badRequest("NO_ACTIVITY", "这条动态没有报名信息")
	}
	data := decodeJSONMap(raw)
	members := toStringList(data["members"])
	memberNames := toStringList(data["memberNames"])
	mode := stringArg(c.Body, "mode")
	joined := false
	for _, uid := range members {
		if uid == me.ID {
			joined = true
		}
	}
	if mode == "create_group" || mode == "toggle" {
		if joined {
			nextMembers := []string{}
			nextNames := []string{}
			for i, uid := range members {
				if uid == me.ID {
					continue
				}
				nextMembers = append(nextMembers, uid)
				if i < len(memberNames) {
					nextNames = append(nextNames, memberNames[i])
				}
			}
			members, memberNames = nextMembers, nextNames
		} else {
			max := intValue(data["maxMembers"])
			if max <= 0 {
				max = 4
			}
			if len(members) >= max {
				return nil, badRequest("FULL", "人数已满")
			}
			members = append(members, me.ID)
			memberNames = append(memberNames, me.NickName)
		}
	}
	data["members"] = members
	data["memberNames"] = memberNames
	convID := stringValue(data["groupConvId"])
	if mode == "create_group" && convID == "" {
		c.Body["name"] = truncate(stringValue(data["title"]), 30)
		if c.Body["name"] == "" {
			c.Body["name"] = "活动小组"
		}
		c.Body["memberUids"] = members
		res, err := c.actGroupCreate()
		if err == nil {
			convID = stringValue(res["convId"])
			data["groupConvId"] = convID
		}
	}
	column := "activity"
	if len(item.Activity) == 0 {
		column = "carpool"
	}
	_, err = c.App.db.Exec(c.Ctx,
		`UPDATE posts SET `+column+` = $1, updated_at = $2 WHERE id = $3`,
		mustJSON(data), nowMillis(), postID)
	return map[string]any{"convId": convID}, err
}

func toStringList(value any) []string {
	switch typed := value.(type) {
	case []any:
		out := make([]string, 0, len(typed))
		for _, item := range typed {
			if text, ok := item.(string); ok {
				out = append(out, text)
			}
		}
		return out
	case []string:
		return typed
	}
	return []string{}
}

func (c *requestContext) actFeedModuleAction() (map[string]any, error) {
	postID := strings.TrimSpace(stringArg(c.Body, "postId"))
	module := stringArg(c.Body, "module")
	op := stringArg(c.Body, "op")
	item, err := c.loadPost(postID)
	if err != nil {
		return nil, badRequest("NO_POST", "动态不存在")
	}
	if item.AuthorUID != c.User.ID && !c.isAdmin() {
		return nil, badRequest("FORBIDDEN", "只有作者可以操作")
	}
	var raw []byte
	column := ""
	status := "open"
	switch module {
	case "errand":
		raw, column = item.Errand, "errand"
	case "lostfound", "lost_found":
		raw, column, status = item.LostFound, "lost_found", "resolved"
	case "wanted":
		raw, column, status = item.Wanted, "wanted", "closed"
	case "carpool":
		raw, column = item.Carpool, "carpool"
	default:
		return nil, badRequest("BAD_MODULE", "不支持的类型")
	}
	if len(raw) == 0 {
		return nil, badRequest("NO_MODULE", "没有这个信息")
	}
	data := decodeJSONMap(raw)
	switch op {
	case "close", "resolve", "done":
		data["status"] = status
	case "reopen":
		data["status"] = "open"
	case "take":
		data["status"] = "taken"
		data["helperUid"] = c.User.ID
	case "create_group":
		return c.actFeedSignup()
	default:
		data["status"] = status
	}
	if _, err := c.App.db.Exec(c.Ctx,
		`UPDATE posts SET `+column+` = $1, updated_at = $2 WHERE id = $3`,
		mustJSON(data), nowMillis(), postID); err != nil {
		return nil, err
	}
	return map[string]any{"convId": stringValue(data["groupConvId"])}, nil
}

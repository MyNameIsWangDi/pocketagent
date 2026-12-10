package app

import (
	"math"
	"strings"
	"unicode"
)

// 食堂模块：食堂(canteen) → 楼层(floor) → 菜品(dish) → 点评(dish_reviews)。
// 数据按学校隔离，菜品评分聚合在 dishes 上，避免列表页做聚合查询。

const (
	dishWeekWindowMs    = int64(7 * 24 * 3600 * 1000)
	dishAutoHideReports = 3
)

type rowScanner interface {
	Scan(dest ...any) error
}

// requireSchoolMember 读取当前登录用户，并要求已绑定学校。
func (c *requestContext) requireSchoolMember() (*profile, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	if strings.TrimSpace(me.SchoolID) == "" {
		return nil, badRequest("NEED_SCHOOL", "请先绑定学校后再使用食堂")
	}
	return me, nil
}

// dishNameKey 归一化菜名，用于查重：去掉空格、标点、符号并转小写。
func dishNameKey(name string) string {
	var b strings.Builder
	for _, r := range strings.ToLower(strings.TrimSpace(name)) {
		if unicode.IsSpace(r) || unicode.IsPunct(r) || unicode.IsSymbol(r) {
			continue
		}
		b.WriteRune(r)
	}
	return b.String()
}

func dishRating(sum, count int) float64 {
	if count <= 0 {
		return 0
	}
	return math.Round(float64(sum)/float64(count)*10) / 10
}

const dishSelectColumns = `d.id, d.canteen_id, COALESCE(cn.name, ''), d.name, d.floor, d.stall,
	d.price_cents, d.price_at, d.tags, d.images, d.rating_sum, d.rating_count, d.photo_count,
	d.created_at, COALESCE(w.cnt, 0)`

// dishFromClause 固定 $1 为「本周窗口起点」。
const dishFromClause = ` FROM dishes d
	LEFT JOIN canteens cn ON cn.id = d.canteen_id
	LEFT JOIN (
		SELECT dish_id, COUNT(*) AS cnt FROM dish_reviews
		WHERE status = 'active' AND created_at >= $1
		GROUP BY dish_id
	) w ON w.dish_id = d.id`

func scanDish(s rowScanner) (map[string]any, error) {
	var id, canteenID, canteenName, name, stall string
	var floor, ratingSum, ratingCount, photoCount, weekReviews int
	var price, priceAt, createdAt int64
	var tags, images []byte
	err := s.Scan(&id, &canteenID, &canteenName, &name, &floor, &stall, &price, &priceAt,
		&tags, &images, &ratingSum, &ratingCount, &photoCount, &createdAt, &weekReviews)
	if err != nil {
		return nil, err
	}
	return map[string]any{
		"id": id, "canteenId": canteenID, "canteenName": canteenName, "name": name,
		"floor": floor, "stall": stall, "priceCents": price, "priceAt": priceAt,
		"tags": decodeJSONList(tags), "images": decodeJSONList(images),
		"ratingAvg": dishRating(ratingSum, ratingCount), "ratingCount": ratingCount,
		"photoCount": photoCount, "weekReviews": weekReviews, "createdAt": createdAt,
	}, nil
}

type dishQuery struct {
	CanteenID string
	SchoolID  string
	Floor     int
	Sort      string
	Keyword   string
	Before    int64
	Limit     int
}

func dishOrder(sort string) string {
	switch sort {
	case "week":
		return "COALESCE(w.cnt, 0) DESC, d.rating_count DESC, d.created_at DESC"
	case "score":
		return "(d.rating_sum + 19)::float / (d.rating_count + 5) DESC, d.rating_count DESC"
	case "cheap":
		return "(d.price_cents = 0), d.price_cents ASC, d.rating_count DESC"
	case "new":
		return "d.created_at DESC"
	default:
		return "d.rating_count DESC, d.rating_sum DESC, d.created_at DESC"
	}
}

func (c *requestContext) queryDishes(q dishQuery) ([]any, error) {
	limit := q.Limit
	if limit <= 0 || limit > 100 {
		limit = 40
	}
	args := []any{nowMillis() - dishWeekWindowMs}
	where := []string{"d.deleted = FALSE", "d.status = 'active'"}
	if q.CanteenID != "" {
		args = append(args, q.CanteenID)
		where = append(where, "d.canteen_id = $"+itoa(len(args)))
	}
	if q.SchoolID != "" {
		args = append(args, q.SchoolID)
		where = append(where, "d.school_id = $"+itoa(len(args)))
	}
	if q.Floor > 0 {
		args = append(args, q.Floor)
		where = append(where, "d.floor = $"+itoa(len(args)))
	}
	if q.Keyword != "" {
		args = append(args, "%"+q.Keyword+"%")
		where = append(where, "(d.name ILIKE $"+itoa(len(args))+" OR d.stall ILIKE $"+itoa(len(args))+
			" OR cn.name ILIKE $"+itoa(len(args))+")")
	}
	if q.Before > 0 {
		args = append(args, q.Before)
		where = append(where, "d.created_at < $"+itoa(len(args)))
	}
	args = append(args, limit)
	rows, err := c.App.db.Query(c.Ctx,
		`SELECT `+dishSelectColumns+dishFromClause+`
		WHERE `+strings.Join(where, " AND ")+`
		ORDER BY `+dishOrder(q.Sort)+` LIMIT $`+itoa(len(args)), args...)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []any{}
	for rows.Next() {
		dish, err := scanDish(rows)
		if err != nil {
			return nil, err
		}
		out = append(out, dish)
	}
	return out, rows.Err()
}

func (c *requestContext) loadDish(id string) (map[string]any, error) {
	row := c.App.db.QueryRow(c.Ctx,
		`SELECT `+dishSelectColumns+dishFromClause+` WHERE d.id = $2 AND d.deleted = FALSE`,
		nowMillis()-dishWeekWindowMs, id)
	dish, err := scanDish(row)
	if err != nil {
		return nil, badRequest("NO_DISH", "菜品不存在或已下架")
	}
	return dish, nil
}

func canteenJSON(id, schoolID, name, location, cover string, floors int, createdAt int64,
	dishCount, ratingSum, ratingCount int) map[string]any {
	return map[string]any{
		"id": id, "schoolId": schoolID, "name": name, "location": location, "cover": cover,
		"floors": floors, "createdAt": createdAt, "dishCount": dishCount,
		"ratingAvg": dishRating(ratingSum, ratingCount), "ratingCount": ratingCount,
	}
}

const canteenSelectColumns = `c.id, c.school_id, c.name, c.location, c.cover, c.floors, c.created_at,
	COALESCE(s.dish_count, 0), COALESCE(s.rating_sum, 0), COALESCE(s.rating_count, 0)`

const canteenFromClause = ` FROM canteens c
	LEFT JOIN LATERAL (
		SELECT COUNT(*) AS dish_count, COALESCE(SUM(d.rating_sum), 0) AS rating_sum,
		       COALESCE(SUM(d.rating_count), 0) AS rating_count
		FROM dishes d
		WHERE d.canteen_id = c.id AND d.deleted = FALSE AND d.status = 'active'
	) s ON TRUE`

func scanCanteen(s rowScanner) (map[string]any, error) {
	var id, schoolID, name, location, cover string
	var floors, dishCount, ratingSum, ratingCount int
	var createdAt int64
	err := s.Scan(&id, &schoolID, &name, &location, &cover, &floors, &createdAt,
		&dishCount, &ratingSum, &ratingCount)
	if err != nil {
		return nil, err
	}
	return canteenJSON(id, schoolID, name, location, cover, floors, createdAt,
		dishCount, ratingSum, ratingCount), nil
}

func (c *requestContext) actCanteenList() (map[string]any, error) {
	schoolID := strings.TrimSpace(stringArg(c.Body, "schoolId"))
	if schoolID == "" && c.User != nil {
		_ = c.App.db.QueryRow(c.Ctx, `SELECT school_id FROM users WHERE id = $1`, c.User.ID).Scan(&schoolID)
	}
	if schoolID == "" {
		return map[string]any{"canteens": []any{}, "needSchool": true, "schoolName": ""}, nil
	}
	keyword := strings.TrimSpace(stringArg(c.Body, "keyword"))
	args := []any{schoolID}
	where := []string{"c.school_id = $1", "c.deleted = FALSE", "c.status = 'active'"}
	if keyword != "" {
		args = append(args, "%"+keyword+"%")
		where = append(where, "(c.name ILIKE $"+itoa(len(args))+" OR c.location ILIKE $"+itoa(len(args))+")")
	}
	rows, err := c.App.db.Query(c.Ctx,
		`SELECT `+canteenSelectColumns+canteenFromClause+`
		WHERE `+strings.Join(where, " AND ")+`
		ORDER BY c.created_at ASC`, args...)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []any{}
	for rows.Next() {
		item, err := scanCanteen(rows)
		if err != nil {
			return nil, err
		}
		out = append(out, item)
	}
	if err := rows.Err(); err != nil {
		return nil, err
	}
	// 本周热门菜：按最近 7 天点评数排，用于食堂首页推荐位。
	hot, _ := c.queryDishes(dishQuery{SchoolID: schoolID, Sort: "week", Limit: 12})
	if hot == nil {
		hot = []any{}
	}
	return map[string]any{
		"canteens": out, "hotDishes": hot, "needSchool": false,
		"schoolName": c.schoolNameByID(schoolID),
	}, nil
}

func (c *requestContext) actCanteenDetail() (map[string]any, error) {
	id := strings.TrimSpace(stringArg(c.Body, "canteenId"))
	if id == "" {
		return nil, badRequest("EMPTY", "缺少食堂")
	}
	row := c.App.db.QueryRow(c.Ctx,
		`SELECT `+canteenSelectColumns+canteenFromClause+`
		WHERE c.id = $1 AND c.deleted = FALSE`, id)
	canteen, err := scanCanteen(row)
	if err != nil {
		return nil, badRequest("NO_CANTEEN", "食堂不存在或已下架")
	}
	floor := intArg(c.Body, "floor")
	dishes, err := c.queryDishes(dishQuery{
		CanteenID: id, Floor: floor, Sort: stringArg(c.Body, "sort"), Limit: 100,
	})
	if err != nil {
		return nil, err
	}
	canteen["dishes"] = dishes
	return map[string]any{"canteen": canteen, "dishes": dishes}, nil
}

func (c *requestContext) actCanteenCreate() (map[string]any, error) {
	me, err := c.requireSchoolMember()
	if err != nil {
		return nil, err
	}
	name := truncate(strings.TrimSpace(stringArg(c.Body, "name")), 30)
	if name == "" {
		return nil, badRequest("EMPTY", "请填写食堂名称")
	}
	if dishNameKey(name) == "" {
		return nil, badRequest("BAD_NAME", "食堂名称不合法")
	}
	floors := intArg(c.Body, "floors")
	if floors <= 0 || floors > 10 {
		floors = 1
	}
	var existingID string
	_ = c.App.db.QueryRow(c.Ctx, `
		SELECT id FROM canteens
		WHERE school_id = $1 AND LOWER(name) = LOWER($2) AND deleted = FALSE
	`, me.SchoolID, name).Scan(&existingID)
	if existingID != "" {
		row := c.App.db.QueryRow(c.Ctx,
			`SELECT `+canteenSelectColumns+canteenFromClause+` WHERE c.id = $1`, existingID)
		if item, err := scanCanteen(row); err == nil {
			return map[string]any{"created": false, "canteen": item}, nil
		}
	}
	id := newID("cn")
	now := nowMillis()
	_, err = c.App.db.Exec(c.Ctx, `
		INSERT INTO canteens (id, school_id, name, location, floors, cover, created_by, status, created_at)
		VALUES ($1,$2,$3,$4,$5,$6,$7,'active',$8)
	`, id, me.SchoolID, name, truncate(strings.TrimSpace(stringArg(c.Body, "location")), 60),
		floors, strings.TrimSpace(stringArg(c.Body, "cover")), me.ID, now)
	if err != nil {
		return nil, err
	}
	row := c.App.db.QueryRow(c.Ctx,
		`SELECT `+canteenSelectColumns+canteenFromClause+` WHERE c.id = $1`, id)
	item, err := scanCanteen(row)
	if err != nil {
		return nil, err
	}
	return map[string]any{"created": true, "canteen": item}, nil
}

func (c *requestContext) actDishList() (map[string]any, error) {
	schoolID := strings.TrimSpace(stringArg(c.Body, "schoolId"))
	if schoolID == "" && c.User != nil {
		_ = c.App.db.QueryRow(c.Ctx, `SELECT school_id FROM users WHERE id = $1`, c.User.ID).Scan(&schoolID)
	}
	if schoolID == "" {
		return map[string]any{"dishes": []any{}, "needSchool": true}, nil
	}
	dishes, err := c.queryDishes(dishQuery{
		CanteenID: strings.TrimSpace(stringArg(c.Body, "canteenId")),
		SchoolID:  schoolID,
		Floor:     intArg(c.Body, "floor"),
		Sort:      strings.TrimSpace(stringArg(c.Body, "sort")),
		Keyword:   strings.TrimSpace(stringArg(c.Body, "keyword")),
		Before:    int64Arg(c.Body, "before"),
		Limit:     intArg(c.Body, "limit"),
	})
	if err != nil {
		return nil, err
	}
	return map[string]any{"dishes": dishes}, nil
}

// actDishLookup 加菜时的实时查重：返回可能重复的已有菜品。
func (c *requestContext) actDishLookup() (map[string]any, error) {
	canteenID := strings.TrimSpace(stringArg(c.Body, "canteenId"))
	name := strings.TrimSpace(stringArg(c.Body, "name"))
	key := dishNameKey(name)
	if key == "" {
		return map[string]any{"matches": []any{}}, nil
	}
	args := []any{nowMillis() - dishWeekWindowMs, canteenID, key}
	rows, err := c.App.db.Query(c.Ctx,
		`SELECT `+dishSelectColumns+dishFromClause+`
		WHERE d.canteen_id = $2 AND d.name_key = $3 AND d.deleted = FALSE AND d.status = 'active'
		LIMIT 3`, args...)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []any{}
	for rows.Next() {
		dish, err := scanDish(rows)
		if err != nil {
			return nil, err
		}
		out = append(out, dish)
	}
	if len(out) == 0 && len(name) >= 2 {
		// 精确键没命中时再给模糊候选，帮助用户挂到已有菜品上。
		fuzzy, err := c.queryDishes(dishQuery{CanteenID: canteenID, Keyword: name, Limit: 3})
		if err == nil {
			out = fuzzy
		}
	}
	return map[string]any{"matches": out}, nil
}

func (c *requestContext) actDishDetail() (map[string]any, error) {
	id := strings.TrimSpace(stringArg(c.Body, "dishId"))
	if id == "" {
		return nil, badRequest("EMPTY", "缺少菜品")
	}
	dish, err := c.loadDish(id)
	if err != nil {
		return nil, err
	}
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT score, COUNT(*) FROM dish_reviews
		WHERE dish_id = $1 AND status = 'active' GROUP BY score
	`, id)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	dist := map[string]any{"1": 0, "2": 0, "3": 0, "4": 0, "5": 0}
	for rows.Next() {
		var score, count int
		if rows.Scan(&score, &count) == nil {
			dist[itoa(score)] = count
		}
	}
	mine := map[string]any{}
	if c.User != nil {
		review, err := c.loadReviewOf(id, c.User.ID)
		if err == nil && review != nil {
			mine = review
		}
	}
	reviews, err := c.queryReviews(id, 0, 20)
	if err != nil {
		return nil, err
	}
	return map[string]any{"dish": dish, "distribution": dist, "reviews": reviews, "mine": mine}, nil
}

func (c *requestContext) actDishCreate() (map[string]any, error) {
	me, err := c.requireSchoolMember()
	if err != nil {
		return nil, err
	}
	name := truncate(strings.TrimSpace(stringArg(c.Body, "name")), 40)
	if name == "" {
		return nil, badRequest("EMPTY", "请填写菜名")
	}
	key := dishNameKey(name)
	if key == "" || len([]rune(key)) < 1 {
		return nil, badRequest("BAD_NAME", "菜名不合法")
	}
	if len([]rune(key)) > 40 {
		return nil, badRequest("BAD_NAME", "菜名过长")
	}
	canteenID := strings.TrimSpace(stringArg(c.Body, "canteenId"))
	if canteenID == "" {
		return nil, badRequest("EMPTY", "请选择食堂")
	}
	var canteenSchool string
	var canteenFloors int
	err = c.App.db.QueryRow(c.Ctx, `
		SELECT school_id, floors FROM canteens WHERE id = $1 AND deleted = FALSE AND status = 'active'
	`, canteenID).Scan(&canteenSchool, &canteenFloors)
	if err != nil {
		return nil, badRequest("NO_CANTEEN", "食堂不存在或已下架")
	}
	if canteenSchool != me.SchoolID {
		return nil, badRequest("NO_CANTEEN", "只能给自己学校的食堂添加菜品")
	}
	floor := intArg(c.Body, "floor")
	if floor <= 0 {
		floor = 1
	}
	if canteenFloors > 0 && floor > canteenFloors {
		floor = canteenFloors
	}
	// 同名菜直接挂到已有菜品，避免同一道菜分裂成多条。
	var existingID string
	_ = c.App.db.QueryRow(c.Ctx, `
		SELECT id FROM dishes
		WHERE canteen_id = $1 AND name_key = $2 AND deleted = FALSE AND status = 'active'
	`, canteenID, key).Scan(&existingID)
	if existingID != "" {
		existing, err := c.loadDish(existingID)
		if err == nil {
			return map[string]any{"created": false, "dish": existing}, nil
		}
	}
	tags := stringListArg(c.Body, "tags")
	if len(tags) > 6 {
		tags = tags[:6]
	}
	for i, tag := range tags {
		tags[i] = truncate(tag, 8)
	}
	images := stringListArg(c.Body, "images")
	if len(images) > 3 {
		images = images[:3]
	}
	price := int64Arg(c.Body, "priceCents")
	if price < 0 {
		price = 0
	}
	if price > 200000 {
		price = 200000
	}
	dishID := newID("dish")
	now := nowMillis()
	_, err = c.App.db.Exec(c.Ctx, `
		INSERT INTO dishes (id, canteen_id, school_id, name, name_key, floor, stall, price_cents,
			price_at, tags, images, created_by, status, created_at, updated_at)
		VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,'active',$13,$13)
	`, dishID, canteenID, me.SchoolID, name, key, floor,
		truncate(strings.TrimSpace(stringArg(c.Body, "stall")), 20), price, now,
		mustJSON(tags), mustJSON(images), me.ID, now)
	if err != nil {
		return nil, err
	}
	dish, err := c.loadDish(dishID)
	if err != nil {
		return nil, err
	}
	return map[string]any{"created": true, "dish": dish}, nil
}

func (c *requestContext) loadReviewOf(dishID, uid string) (map[string]any, error) {
	var id, text, status string
	var score int
	var images []byte
	var createdAt, updatedAt int64
	err := c.App.db.QueryRow(c.Ctx, `
		SELECT id, score, text, images, status, created_at, updated_at
		FROM dish_reviews WHERE dish_id = $1 AND uid = $2
	`, dishID, uid).Scan(&id, &score, &text, &images, &status, &createdAt, &updatedAt)
	if err != nil {
		return nil, err
	}
	return map[string]any{
		"id": id, "dishId": dishID, "score": score, "text": text,
		"images": decodeJSONList(images), "createdAt": createdAt, "updatedAt": updatedAt,
	}, nil
}

func (c *requestContext) queryReviews(dishID string, before int64, limit int) ([]any, error) {
	if limit <= 0 || limit > 50 {
		limit = 20
	}
	args := []any{dishID}
	where := []string{"r.dish_id = $1", "r.status = 'active'"}
	if before > 0 {
		args = append(args, before)
		where = append(where, "r.created_at < $"+itoa(len(args)))
	}
	args = append(args, limit)
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT r.id, r.uid, r.score, r.text, r.images, r.created_at, r.updated_at
		FROM dish_reviews r
		WHERE `+strings.Join(where, " AND ")+`
		ORDER BY r.created_at DESC LIMIT $`+itoa(len(args)), args...)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	type reviewRow struct {
		id        string
		uid       string
		score     int
		text      string
		images    []byte
		createdAt int64
		updatedAt int64
	}
	items := []reviewRow{}
	uids := []string{}
	for rows.Next() {
		var item reviewRow
		if err := rows.Scan(&item.id, &item.uid, &item.score, &item.text, &item.images,
			&item.createdAt, &item.updatedAt); err != nil {
			return nil, err
		}
		items = append(items, item)
		uids = append(uids, item.uid)
	}
	if err := rows.Err(); err != nil {
		return nil, err
	}
	profiles := c.loadProfiles(uids)
	viewer := ""
	if c.User != nil {
		viewer = c.User.ID
	}
	out := []any{}
	for _, item := range items {
		author := profiles[item.uid]
		out = append(out, map[string]any{
			"id": item.id, "dishId": dishID, "score": item.score, "text": item.text,
			"images": decodeJSONList(item.images), "createdAt": item.createdAt,
			"updatedAt": item.updatedAt, "mine": item.uid == viewer,
			"author": author.publicJSON(),
		})
	}
	return out, nil
}

// refreshDishAggregates 从 dish_reviews 重算聚合值，避免增量更新出现漂移。
func (c *requestContext) refreshDishAggregates(dishID string) {
	_, _ = c.App.db.Exec(c.Ctx, `
		UPDATE dishes d SET
			rating_sum = COALESCE((SELECT SUM(score) FROM dish_reviews r
				WHERE r.dish_id = d.id AND r.status = 'active'), 0),
			rating_count = COALESCE((SELECT COUNT(*) FROM dish_reviews r
				WHERE r.dish_id = d.id AND r.status = 'active'), 0),
			photo_count = COALESCE((SELECT SUM(jsonb_array_length(r.images)) FROM dish_reviews r
				WHERE r.dish_id = d.id AND r.status = 'active'), 0),
			updated_at = $2
		WHERE d.id = $1
	`, dishID, nowMillis())
}

func (c *requestContext) actDishReviewSubmit() (map[string]any, error) {
	me, err := c.requireSchoolMember()
	if err != nil {
		return nil, err
	}
	dishID := strings.TrimSpace(stringArg(c.Body, "dishId"))
	if dishID == "" {
		return nil, badRequest("EMPTY", "缺少菜品")
	}
	score := intArg(c.Body, "score")
	if score < 1 || score > 5 {
		return nil, badRequest("BAD_SCORE", "评分需要在 1-5 星之间")
	}
	text := truncate(strings.TrimSpace(stringArg(c.Body, "text")), 500)
	images := stringListArg(c.Body, "images")
	if len(images) > 9 {
		images = images[:9]
	}
	var dishSchool string
	var rawImages []byte
	err = c.App.db.QueryRow(c.Ctx, `
		SELECT school_id, images FROM dishes WHERE id = $1 AND deleted = FALSE AND status = 'active'
	`, dishID).Scan(&dishSchool, &rawImages)
	if err != nil {
		return nil, badRequest("NO_DISH", "菜品不存在或已下架")
	}
	if dishSchool != me.SchoolID {
		return nil, badRequest("NO_SCHOOL_MATCH", "只能评价自己学校的菜品")
	}
	now := nowMillis()
	var existingID string
	_ = c.App.db.QueryRow(c.Ctx, `SELECT id FROM dish_reviews WHERE dish_id = $1 AND uid = $2`,
		dishID, me.ID).Scan(&existingID)
	if existingID != "" {
		_, err = c.App.db.Exec(c.Ctx, `
			UPDATE dish_reviews SET score = $3, text = $4, images = $5, status = 'active', updated_at = $6
			WHERE id = $1 AND uid = $2
		`, existingID, me.ID, score, text, mustJSON(images), now)
	} else {
		_, err = c.App.db.Exec(c.Ctx, `
			INSERT INTO dish_reviews (id, dish_id, uid, score, text, images, status, created_at, updated_at)
			VALUES ($1,$2,$3,$4,$5,$6,'active',$7,$7)
		`, newID("dr"), dishID, me.ID, score, text, mustJSON(images), now)
	}
	if err != nil {
		return nil, err
	}
	// 菜品还没有封面时，用第一条带图点评的首图顶上。
	if len(decodeJSONList(rawImages)) == 0 && len(images) > 0 {
		_, _ = c.App.db.Exec(c.Ctx, `UPDATE dishes SET images = $2 WHERE id = $1`,
			dishID, mustJSON(images[:1]))
	}
	c.refreshDishAggregates(dishID)
	dish, err := c.loadDish(dishID)
	if err != nil {
		return nil, err
	}
	return map[string]any{"dish": dish}, nil
}

func (c *requestContext) actDishReviewList() (map[string]any, error) {
	dishID := strings.TrimSpace(stringArg(c.Body, "dishId"))
	if dishID == "" {
		return nil, badRequest("EMPTY", "缺少菜品")
	}
	reviews, err := c.queryReviews(dishID, int64Arg(c.Body, "before"), intArg(c.Body, "limit"))
	if err != nil {
		return nil, err
	}
	return map[string]any{"reviews": reviews}, nil
}

// actDishReport 举报菜品：累计 3 次自动转为待审，从列表隐藏。
func (c *requestContext) actDishReport() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	dishID := strings.TrimSpace(stringArg(c.Body, "dishId"))
	if dishID == "" {
		return nil, badRequest("EMPTY", "缺少菜品")
	}
	tag, err := c.App.db.Exec(c.Ctx, `
		UPDATE dishes SET report_count = report_count + 1 WHERE id = $1 AND deleted = FALSE
	`, dishID)
	if err != nil {
		return nil, err
	}
	if tag.RowsAffected() == 0 {
		return nil, badRequest("NO_DISH", "菜品不存在或已下架")
	}
	var count int
	_ = c.App.db.QueryRow(c.Ctx, `SELECT report_count FROM dishes WHERE id = $1`, dishID).Scan(&count)
	hidden := false
	if count >= dishAutoHideReports {
		_, _ = c.App.db.Exec(c.Ctx, `UPDATE dishes SET status = 'pending' WHERE id = $1`, dishID)
		hidden = true
	}
	_, _ = c.App.db.Exec(c.Ctx, `
		INSERT INTO reports (id, reporter_uid, target_type, target_id, reason, detail, status, created_at)
		VALUES ($1,$2,'dish',$3,$4,'',$5,$6)
	`, newID("rp"), me.ID, dishID, "dish_report",
		truncate(strings.TrimSpace(stringArg(c.Body, "reason")), 200), nowMillis())
	return map[string]any{"ok": true, "hidden": hidden, "reportCount": count}, nil
}
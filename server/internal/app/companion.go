package app

import (
	"encoding/json"
	"fmt"
	"strings"
	"time"
)

const (
	companionDailyLimit = 60
	companionWeekLimit  = 50
)

var companionShanghai = time.FixedZone("CST", 8*60*60)

var companionXPTable = map[string]int{
	"chat_first":   6,
	"chat":         3,
	"feedback_up":  6,
	"memory":       8,
	"daily_reward": 12,
}

var companionStyleSet = map[string]bool{
	"balanced": true, "concise": true, "detailed": true, "playful": true,
}

var companionThemeSet = map[string]bool{
	"violet": true, "blue": true, "coral": true, "mint": true,
}

type sharedCompanionRow struct {
	Name             string
	Style            string
	Theme            string
	Level            int
	XP               int
	TotalXP          int64
	Version          int64
	UpdatedAt        int64
	ProfileUpdatedAt int64
	UpdatedBy        string
}

func companionXPForNext(level int) int {
	if level < 1 {
		level = 1
	}
	return 30 + (level-1)*20
}

func companionStageOf(level int) int {
	switch {
	case level >= 10:
		return 5
	case level >= 7:
		return 4
	case level >= 5:
		return 3
	case level >= 3:
		return 2
	default:
		return 1
	}
}

func companionStageName(stage int) string {
	switch stage {
	case 5:
		return "星辉"
	case 4:
		return "星伴"
	case 3:
		return "星使"
	case 2:
		return "星灵"
	default:
		return "星芽"
	}
}

func normalizeCompanionLevel(level, xp int) (int, int) {
	if level < 1 {
		level = 1
	}
	if xp < 0 {
		xp = 0
	}
	for level < 30 && xp >= companionXPForNext(level) {
		xp -= companionXPForNext(level)
		level++
	}
	if level >= 30 && xp > companionXPForNext(30) {
		xp = companionXPForNext(30)
	}
	return level, xp
}

func companionDayKey(at int64) string {
	return time.UnixMilli(at).In(companionShanghai).Format("2006-01-02")
}

func companionWeekStart(at int64) int64 {
	t := time.UnixMilli(at).In(companionShanghai)
	weekday := int(t.Weekday())
	if weekday == 0 {
		weekday = 7
	}
	start := time.Date(t.Year(), t.Month(), t.Day(), 0, 0, 0, 0, companionShanghai).
		AddDate(0, 0, -(weekday - 1))
	return start.UnixMilli()
}

func (c *requestContext) loadSharedCompanion() (sharedCompanionRow, error) {
	var s sharedCompanionRow
	err := c.App.db.QueryRow(c.Ctx, `
		SELECT name, style, theme, level, xp, total_xp, version, updated_at, profile_updated_at, updated_by
		FROM shared_companion WHERE id = 'global'
	`).Scan(&s.Name, &s.Style, &s.Theme, &s.Level, &s.XP, &s.TotalXP,
		&s.Version, &s.UpdatedAt, &s.ProfileUpdatedAt, &s.UpdatedBy)
	return s, err
}

func (c *requestContext) companionToday(uid string) map[string]any {
	day := companionDayKey(nowMillis())
	var xp, count int
	_ = c.App.db.QueryRow(c.Ctx, `
		SELECT COALESCE(SUM(xp),0), COUNT(*) FROM companion_contributions
		WHERE uid = $1 AND day = $2
	`, uid, day).Scan(&xp, &count)
	return map[string]any{
		"xp": xp, "count": count, "limit": companionDailyLimit,
		"remaining": maxInt(companionDailyLimit-xp, 0),
	}
}

func (c *requestContext) companionLeaderboardRows(rangeKey string, limit int) []map[string]any {
	if limit <= 0 || limit > companionWeekLimit {
		limit = 10
	}
	now := nowMillis()
	query := `SELECT uid, SUM(xp) AS total FROM companion_contributions`
	args := []any{}
	switch rangeKey {
	case "day":
		query += ` WHERE day = $1 GROUP BY uid ORDER BY total DESC LIMIT $2`
		args = append(args, companionDayKey(now), limit)
	case "week":
		query += ` WHERE created_at >= $1 GROUP BY uid ORDER BY total DESC LIMIT $2`
		args = append(args, companionWeekStart(now), limit)
	default:
		query += ` GROUP BY uid ORDER BY total DESC LIMIT $1`
		args = append(args, limit)
	}
	rows, err := c.App.db.Query(c.Ctx, query, args...)
	if err != nil {
		return []map[string]any{}
	}
	defer rows.Close()

	uids := make([]string, 0, limit)
	xps := make([]int, 0, limit)
	for rows.Next() {
		var uid string
		var xp int
		if err := rows.Scan(&uid, &xp); err != nil {
			continue
		}
		uids = append(uids, uid)
		xps = append(xps, xp)
	}
	profiles := c.loadProfiles(uids)
	out := make([]map[string]any, 0, len(uids))
	for i, uid := range uids {
		p := profiles[uid]
		name := p.NickName
		if name == "" {
			name = "同学"
		}
		out = append(out, map[string]any{
			"uid": uid, "name": name, "avatar": p.AvatarURL,
			"avatarSeed": p.AvatarSeed, "xp": xps[i], "rank": i + 1,
		})
	}
	return out
}

func (c *requestContext) companionTopContributor(rangeKey string) map[string]any {
	list := c.companionLeaderboardRows(rangeKey, 1)
	if len(list) == 0 {
		return nil
	}
	return list[0]
}

func (c *requestContext) latestCompanionBroadcast() map[string]any {
	var id int64
	var level int
	var text string
	var createdAt int64
	err := c.App.db.QueryRow(c.Ctx, `
		SELECT id, level, text, created_at FROM companion_broadcasts
		WHERE created_at >= $1 ORDER BY id DESC LIMIT 1
	`, nowMillis()-7*24*60*60*1000).Scan(&id, &level, &text, &createdAt)
	if err != nil {
		return nil
	}
	return map[string]any{"id": id, "level": level, "text": text, "createdAt": createdAt}
}

func companionJSON(s sharedCompanionRow) map[string]any {
	stage := companionStageOf(s.Level)
	return map[string]any{
		"name": s.Name, "style": s.Style, "theme": s.Theme,
		"level": s.Level, "xp": s.XP, "totalXp": s.TotalXP,
		"stage": stage, "stageName": companionStageName(stage),
		"version": s.Version, "updatedAt": s.UpdatedAt,
	}
}

func (c *requestContext) companionProfilePermission(uid string, s sharedCompanionRow) (bool, string) {
	top := c.companionTopContributor("week")
	if top == nil {
		return false, "本周还没有人贡献，产生第一位周贡献第一后即可修改伙伴资料"
	}
	if stringValue(top["uid"]) != uid {
		return false, fmt.Sprintf("本周贡献第一（@%s）可以修改伙伴资料，去贡献吧",
			stringValue(top["name"]))
	}
	if s.ProfileUpdatedAt > 0 && nowMillis()-s.ProfileUpdatedAt < 24*60*60*1000 {
		return false, "24 小时内只能修改一次伙伴资料"
	}
	return true, ""
}

func (c *requestContext) actCompanionSharedGet() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	s, err := c.loadSharedCompanion()
	if err != nil {
		return nil, badRequest("COMPANION_UNAVAILABLE", "伙伴状态暂时不可用")
	}
	canEdit, hint := c.companionProfilePermission(me.ID, s)
	return map[string]any{
		"companion":       companionJSON(s),
		"meToday":         c.companionToday(me.ID),
		"leaderboard":     c.companionLeaderboardRows("day", 10),
		"topContributor":  c.companionTopContributor("week"),
		"canEditProfile":  canEdit,
		"profileEditHint": hint,
		"broadcast":       c.latestCompanionBroadcast(),
	}, nil
}

func (c *requestContext) actCompanionContribute() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	source := strings.TrimSpace(stringArg(c.Body, "source"))
	xp, ok := companionXPTable[source]
	if !ok {
		return nil, badRequest("BAD_ARG", "未知的贡献类型")
	}
	ref := strings.TrimSpace(stringArg(c.Body, "ref"))
	if len(ref) > 80 {
		ref = ref[:80]
	}
	if ref == "" {
		ref = fmt.Sprintf("%s:%d", source, nowMillis())
	}
	now := nowMillis()
	day := companionDayKey(now)

	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return nil, err
	}
	defer func() { _ = tx.Rollback(c.Ctx) }()

	var duplicate int
	_ = tx.QueryRow(c.Ctx, `
		SELECT COUNT(*) FROM companion_contributions
		WHERE uid = $1 AND source = $2 AND ref = $3 AND day = $4
	`, me.ID, source, ref, day).Scan(&duplicate)

	var recent int
	_ = tx.QueryRow(c.Ctx, `
		SELECT COUNT(*) FROM companion_contributions
		WHERE uid = $1 AND created_at > $2
	`, me.ID, now-60_000).Scan(&recent)
	if recent >= 30 {
		return nil, badRequest("RATE_LIMITED", "贡献太频繁了，稍后再试")
	}

	var todayXP int
	_ = tx.QueryRow(c.Ctx, `
		SELECT COALESCE(SUM(xp),0) FROM companion_contributions
		WHERE uid = $1 AND day = $2
	`, me.ID, day).Scan(&todayXP)
	applied := 0
	if duplicate == 0 {
		applied = xp
		if todayXP+applied > companionDailyLimit {
			applied = maxInt(companionDailyLimit-todayXP, 0)
		}
		if applied > 0 {
			if _, err := tx.Exec(c.Ctx, `
				INSERT INTO companion_contributions (uid, day, source, xp, ref, created_at)
				VALUES ($1,$2,$3,$4,$5,$6)
			`, me.ID, day, source, applied, ref, now); err != nil {
				return nil, err
			}
		}
	}

	var s sharedCompanionRow
	if err := tx.QueryRow(c.Ctx, `
		SELECT name, style, theme, level, xp, total_xp, version, updated_at, updated_by
		FROM shared_companion WHERE id = 'global' FOR UPDATE
	`).Scan(&s.Name, &s.Style, &s.Theme, &s.Level, &s.XP, &s.TotalXP,
		&s.Version, &s.UpdatedAt, &s.UpdatedBy); err != nil {
		return nil, err
	}
	oldLevel := s.Level
	s.XP += applied
	s.TotalXP += int64(applied)
	s.Level, s.XP = normalizeCompanionLevel(s.Level, s.XP)
	if applied > 0 {
		s.Version++
		s.UpdatedAt = now
		s.UpdatedBy = me.ID
		if _, err := tx.Exec(c.Ctx, `
			UPDATE shared_companion
			SET level = $1, xp = $2, total_xp = $3, version = $4, updated_at = $5, updated_by = $6
			WHERE id = 'global'
		`, s.Level, s.XP, s.TotalXP, s.Version, s.UpdatedAt, s.UpdatedBy); err != nil {
			return nil, err
		}
	}
	if s.Level > oldLevel {
		stage := companionStageOf(s.Level)
		top := c.companionTopContributor("week")
		text := fmt.Sprintf("伙伴升到 Lv.%d · %s！", s.Level, companionStageName(stage))
		if top != nil {
			text += fmt.Sprintf("本周贡献最多：@%s（+%d XP）",
				stringValue(top["name"]), intValue(top["xp"]))
		}
		if _, err := tx.Exec(c.Ctx, `
			INSERT INTO companion_broadcasts (level, text, created_at) VALUES ($1,$2,$3)
		`, s.Level, text, now); err != nil {
			return nil, err
		}
	}
	if err := tx.Commit(c.Ctx); err != nil {
		return nil, err
	}

	stage := companionStageOf(s.Level)
	return map[string]any{
		"accepted":       true,
		"applied":        applied,
		"duplicate":      duplicate > 0,
		"limitReached":   todayXP+applied >= companionDailyLimit,
		"leveledUp":      s.Level > oldLevel,
		"oldLevel":       oldLevel,
		"newLevel":       s.Level,
		"stage":          stage,
		"stageName":      companionStageName(stage),
		"companion":      companionJSON(s),
		"meToday":        c.companionToday(me.ID),
		"topContributor": c.companionTopContributor("week"),
		"broadcast":      c.latestCompanionBroadcast(),
	}, nil
}

func (c *requestContext) actCompanionProfileUpdate() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	name := strings.TrimSpace(stringArg(c.Body, "name"))
	style := strings.TrimSpace(stringArg(c.Body, "style"))
	theme := strings.TrimSpace(stringArg(c.Body, "theme"))
	if name == "" || len([]rune(name)) > 16 {
		return nil, badRequest("BAD_ARG", "伙伴名字需要 1–16 个字")
	}
	if !companionStyleSet[style] {
		return nil, badRequest("BAD_ARG", "未知的说话风格")
	}
	if !companionThemeSet[theme] {
		return nil, badRequest("BAD_ARG", "未知的外观主题")
	}

	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return nil, err
	}
	defer func() { _ = tx.Rollback(c.Ctx) }()

	var s sharedCompanionRow
	if err := tx.QueryRow(c.Ctx, `
		SELECT name, style, theme, level, xp, total_xp, version, updated_at, profile_updated_at, updated_by
		FROM shared_companion WHERE id = 'global' FOR UPDATE
	`).Scan(&s.Name, &s.Style, &s.Theme, &s.Level, &s.XP, &s.TotalXP,
		&s.Version, &s.UpdatedAt, &s.ProfileUpdatedAt, &s.UpdatedBy); err != nil {
		return nil, err
	}
	var topUID string
	_ = tx.QueryRow(c.Ctx, `
		SELECT uid FROM companion_contributions
		WHERE created_at >= $1 GROUP BY uid ORDER BY SUM(xp) DESC LIMIT 1
	`, companionWeekStart(nowMillis())).Scan(&topUID)
	if topUID == "" || topUID != me.ID {
		return nil, badRequest("FORBIDDEN", "本周贡献第一才能修改伙伴资料，去贡献吧")
	}
	now := nowMillis()
	if s.ProfileUpdatedAt > 0 && now-s.ProfileUpdatedAt < 24*60*60*1000 {
		return nil, badRequest("COOLDOWN", "24 小时内只能修改一次伙伴资料")
	}

	actor := me.NickName
	if actor == "" {
		actor = "同学"
	}
	s.Name = name
	s.Style = style
	s.Theme = theme
	s.Version++
	s.UpdatedAt = now
	s.ProfileUpdatedAt = now
	s.UpdatedBy = me.ID
	if _, err := tx.Exec(c.Ctx, `
		UPDATE shared_companion
		SET name = $1, style = $2, theme = $3, version = $4, updated_at = $5, profile_updated_at = $6, updated_by = $7
		WHERE id = 'global'
	`, s.Name, s.Style, s.Theme, s.Version, s.UpdatedAt, s.ProfileUpdatedAt, s.UpdatedBy); err != nil {
		return nil, err
	}
	text := fmt.Sprintf("@%s 把伙伴改名为「%s」", actor, s.Name)
	if _, err := tx.Exec(c.Ctx, `
		INSERT INTO companion_broadcasts (level, text, created_at) VALUES ($1,$2,$3)
	`, s.Level, text, now); err != nil {
		return nil, err
	}
	if err := tx.Commit(c.Ctx); err != nil {
		return nil, err
	}
	canEdit, hint := c.companionProfilePermission(me.ID, s)
	return map[string]any{
		"companion":       companionJSON(s),
		"meToday":         c.companionToday(me.ID),
		"leaderboard":     c.companionLeaderboardRows("day", 10),
		"topContributor":  c.companionTopContributor("week"),
		"canEditProfile":  canEdit,
		"profileEditHint": hint,
		"broadcast":       c.latestCompanionBroadcast(),
	}, nil
}

func (c *requestContext) actCompanionLeaderboard() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	rangeKey := strings.TrimSpace(stringArg(c.Body, "range"))
	if rangeKey == "" {
		rangeKey = "day"
	}
	limit := intValue(c.Body["limit"])
	if limit <= 0 || limit > companionWeekLimit {
		limit = 10
	}
	list := c.companionLeaderboardRows(rangeKey, limit)

	now := nowMillis()
	where := ``
	args := []any{me.ID}
	switch rangeKey {
	case "day":
		where = ` AND day = $2`
		args = append(args, companionDayKey(now))
	case "week":
		where = ` AND created_at >= $2`
		args = append(args, companionWeekStart(now))
	}
	var myXP int
	_ = c.App.db.QueryRow(c.Ctx,
		`SELECT COALESCE(SUM(xp),0) FROM companion_contributions WHERE uid = $1`+where,
		args...).Scan(&myXP)
	myRank := 0
	if myXP > 0 {
		rankQuery := fmt.Sprintf(`SELECT COUNT(*) FROM (
			SELECT uid, SUM(xp) AS total FROM companion_contributions WHERE 1=1%s
			GROUP BY uid) t WHERE t.total > $%d`, where, len(args)+1)
		rankArgs := append(append([]any{}, args...), myXP)
		_ = c.App.db.QueryRow(c.Ctx, rankQuery, rankArgs...).Scan(&myRank)
		myRank++
	}
	return map[string]any{
		"list": list,
		"me":   map[string]any{"rank": myRank, "xp": myXP},
	}, nil
}

// companionPrivateCompanionKeys 是客户端不允许再上传的公共字段。
var companionPrivateForbiddenKeys = []string{"level", "xp", "name", "style", "theme", "totalXp"}

func rejectCompanionPublicFields(raw []byte) error {
	if len(raw) == 0 {
		return nil
	}
	var obj map[string]json.RawMessage
	if err := json.Unmarshal(raw, &obj); err != nil {
		return badRequest("BAD_ARG", "伙伴数据格式错误")
	}
	for _, key := range companionPrivateForbiddenKeys {
		if _, exists := obj[key]; exists {
			return badRequest("BAD_ARG", "伙伴等级与公共资料只能由服务端结算")
		}
	}
	return nil
}

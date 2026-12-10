package app

import (
	"errors"
	"math"
	"strings"

	"github.com/jackc/pgx/v5"
)

func (c *requestContext) isFriend(uid, other string) bool {
	var exists bool
	_ = c.App.db.QueryRow(c.Ctx,
		`SELECT EXISTS(SELECT 1 FROM friendships WHERE user_a = LEAST($1,$2) AND user_b = GREATEST($1,$2))`,
		uid, other).Scan(&exists)
	return exists
}

func (c *requestContext) blockedEither(uid, other string) bool {
	var exists bool
	_ = c.App.db.QueryRow(c.Ctx, `
		SELECT EXISTS(SELECT 1 FROM blocks
		WHERE (user_id = $1 AND target_uid = $2) OR (user_id = $2 AND target_uid = $1))
	`, uid, other).Scan(&exists)
	return exists
}

func (c *requestContext) applyMeta(p *profile, viewer string) {
	if p == nil || viewer == "" {
		return
	}
	_ = c.App.db.QueryRow(c.Ctx, `
		SELECT remark, starred, chat_only, hide_timeline FROM friend_meta
		WHERE owner_uid = $1 AND peer_uid = $2
	`, viewer, p.ID).Scan(&p.Remark, &p.Starred, &p.ChatOnly, &p.HideTimeline)
}

func (c *requestContext) actUserSearch() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	keyword := strings.TrimSpace(stringArg(c.Body, "keyword"))
	if len(keyword) < 1 {
		return map[string]any{"users": []any{}}, nil
	}
	rows, err := c.App.db.Query(c.Ctx, `SELECT `+profileColumns+`
		FROM users u
		WHERE u.id <> $1 AND (u.account ILIKE $2 OR u.nick_name ILIKE $2 OR u.campus ILIKE $2)
			AND u.id <> 'u_ai_bot' AND LEFT(u.id, 6) <> 'u_bot_'
		ORDER BY u.last_seen_at DESC LIMIT 30`, me.ID, "%"+keyword+"%")
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []any{}
	for rows.Next() {
		p, err := scanProfile(rows)
		if err != nil {
			return nil, err
		}
		if c.blockedEither(me.ID, p.ID) {
			continue
		}
		c.applyMeta(&p, me.ID)
		out = append(out, map[string]any{
			"profile": p.publicJSON(),
			"friend":  c.isFriend(me.ID, p.ID),
		})
	}
	return map[string]any{"users": out}, nil
}

func (c *requestContext) actUserBlocks() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	rows, err := c.App.db.Query(c.Ctx, `SELECT `+profileColumns+`
		FROM blocks b JOIN users u ON u.id = b.target_uid
		WHERE b.user_id = $1 ORDER BY b.created_at DESC`, me.ID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []any{}
	for rows.Next() {
		p, err := scanProfile(rows)
		if err != nil {
			return nil, err
		}
		out = append(out, p.publicJSON())
	}
	return map[string]any{"users": out}, nil
}

func (c *requestContext) actUserBlock() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	target := strings.TrimSpace(stringArg(c.Body, "uid"))
	if target == "" || target == me.ID {
		return nil, badRequest("BAD_USER", "用户不存在")
	}
	if _, err := c.App.db.Exec(c.Ctx,
		`INSERT INTO blocks (user_id, target_uid, created_at) VALUES ($1,$2,$3)
		 ON CONFLICT DO NOTHING`, me.ID, target, nowMillis()); err != nil {
		return nil, err
	}
	_, _ = c.App.db.Exec(c.Ctx, `
		DELETE FROM friendships WHERE user_a = LEAST($1,$2) AND user_b = GREATEST($1,$2)`,
		me.ID, target)
	return map[string]any{}, nil
}

func (c *requestContext) actUserUnblock() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	target := strings.TrimSpace(stringArg(c.Body, "uid"))
	_, _ = c.App.db.Exec(c.Ctx, `DELETE FROM blocks WHERE user_id = $1 AND target_uid = $2`, me.ID, target)
	return map[string]any{}, nil
}

func (c *requestContext) actUserFollow() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	target := strings.TrimSpace(stringArg(c.Body, "uid"))
	if target == "" || target == me.ID {
		return nil, badRequest("BAD_USER", "用户不存在")
	}
	if boolArg(c.Body, "follow") {
		_, err = c.App.db.Exec(c.Ctx,
			`INSERT INTO user_follows (follower_uid, followee_uid, created_at) VALUES ($1,$2,$3)
			 ON CONFLICT DO NOTHING`, me.ID, target, nowMillis())
	} else {
		_, err = c.App.db.Exec(c.Ctx,
			`DELETE FROM user_follows WHERE follower_uid = $1 AND followee_uid = $2`, me.ID, target)
	}
	return map[string]any{}, err
}

func (c *requestContext) actUserFollowStats() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	target := strings.TrimSpace(stringArg(c.Body, "uid"))
	if target == "" {
		target = me.ID
	}
	var followers, following int
	var likesReceived int
	var isFollowing bool
	_ = c.App.db.QueryRow(c.Ctx, `SELECT COUNT(*) FROM user_follows WHERE followee_uid = $1`, target).Scan(&followers)
	_ = c.App.db.QueryRow(c.Ctx, `SELECT COUNT(*) FROM user_follows WHERE follower_uid = $1`, target).Scan(&following)
	_ = c.App.db.QueryRow(c.Ctx,
		`SELECT EXISTS(SELECT 1 FROM user_follows WHERE follower_uid = $1 AND followee_uid = $2)`,
		me.ID, target).Scan(&isFollowing)
	_ = c.App.db.QueryRow(c.Ctx,
		`SELECT COALESCE(SUM(like_count), 0) FROM posts WHERE author_uid = $1 AND deleted = FALSE`,
		target).Scan(&likesReceived)
	return map[string]any{
		"followers": followers, "following": following,
		"likesReceived": likesReceived, "isFollowing": isFollowing,
	}, nil
}

func (c *requestContext) actUserLocation() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	lat := floatArg(c.Body, "lat")
	lng := floatArg(c.Body, "lng")
	if lat == 0 || lng == 0 {
		return nil, badRequest("EMPTY", "缺少经纬度")
	}
	_, err = c.App.db.Exec(c.Ctx,
		`UPDATE users SET lat = $1, lng = $2, loc_at = $3 WHERE id = $4`,
		lat, lng, nowMillis(), me.ID)
	return map[string]any{"lat": lat, "lng": lng}, err
}

func (c *requestContext) actNearby() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	var myLat, myLng float64
	_ = c.App.db.QueryRow(c.Ctx,
		`SELECT lat, lng FROM users WHERE id = $1`, me.ID).Scan(&myLat, &myLng)
	limit := intArg(c.Body, "limit")
	if limit <= 0 || limit > 60 {
		limit = 30
	}
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT id, nick_name, avatar_seed, avatar_url, signature, lat, lng, loc_at
		FROM users WHERE id <> $1 AND lat <> 0 AND lng <> 0
		  AND loc_at > $2
		ORDER BY loc_at DESC LIMIT $3
	`, me.ID, nowMillis()-24*3600*1000, limit)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []any{}
	for rows.Next() {
		var uid, name, avatar, signature string
		var seed int
		var lat, lng float64
		var locAt int64
		if err := rows.Scan(&uid, &name, &seed, &avatar, &signature, &lat, &lng, &locAt); err != nil {
			return nil, err
		}
		if c.blockedEither(me.ID, uid) {
			continue
		}
		distance := -1
		if myLat != 0 && myLng != 0 {
			distance = int(math.Round(haversineMeters(myLat, myLng, lat, lng)/100) * 100)
		}
		out = append(out, map[string]any{
			"uid": uid, "nickName": name, "avatarSeed": seed, "avatarUrl": avatar,
			"signature": signature, "locAt": locAt, "distanceMeters": distance,
			"distanceLabel": distanceLabel(distance),
		})
	}
	return map[string]any{"users": out}, nil
}

func haversineMeters(lat1, lng1, lat2, lng2 float64) float64 {
	const earthRadius = 6371000.0
	rad := math.Pi / 180
	dLat := (lat2 - lat1) * rad
	dLng := (lng2 - lng1) * rad
	a := math.Sin(dLat/2)*math.Sin(dLat/2) +
		math.Cos(lat1*rad)*math.Cos(lat2*rad)*math.Sin(dLng/2)*math.Sin(dLng/2)
	return 2 * earthRadius * math.Atan2(math.Sqrt(a), math.Sqrt(1-a))
}

// 只返回粗粒度距离，避免把对方的精确坐标下发到客户端。
func distanceLabel(meters int) string {
	switch {
	case meters < 0:
		return "距离未知"
	case meters < 500:
		return "500m 以内"
	case meters < 1000:
		return "1km 以内"
	case meters < 3000:
		return "3km 以内"
	case meters < 10000:
		return "10km 以内"
	default:
		return "10km 以外"
	}
}

func (c *requestContext) actFriendList() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT `+profileColumns+`, f.created_at
		FROM friendships f
		JOIN users u ON u.id = CASE WHEN f.user_a = $1 THEN f.user_b ELSE f.user_a END
		WHERE f.user_a = $1 OR f.user_b = $1
		ORDER BY f.created_at DESC
	`, me.ID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []any{}
	for rows.Next() {
		var interests, privacy, badges []byte
		var p profile
		var since int64
		dest := append(profileScanDest(&p, &interests, &privacy, &badges), &since)
		if err := rows.Scan(dest...); err != nil {
			return nil, err
		}
		p.Interests = jsonStrings(interests)
		p.Badges = jsonStrings(badges)
		p.Privacy = normalizePrivacy(privacy)
		c.applyMeta(&p, me.ID)
		out = append(out, map[string]any{"profile": p.publicJSON(), "since": since})
	}
	return map[string]any{"friends": out}, nil
}

func (c *requestContext) friendRequests(box string) ([]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	query := `
		SELECT r.id, r.note, r.source, r.created_at, ` + profileColumns + `
		FROM friend_requests r
		JOIN users u ON u.id = CASE WHEN $1 = 'out' THEN r.to_uid ELSE r.from_uid END
		WHERE r.status = 'pending' AND CASE WHEN $1 = 'out' THEN r.from_uid = $2 ELSE r.to_uid = $2 END
		ORDER BY r.created_at DESC LIMIT 100`
	rows, err := c.App.db.Query(c.Ctx, query, box, me.ID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []any{}
	for rows.Next() {
		var id, note, source string
		var createdAt int64
		var p profile
		var interests, privacy, badges []byte
		dest := []any{&id, &note, &source, &createdAt}
		dest = append(dest, profileScanDest(&p, &interests, &privacy, &badges)...)
		if err := rows.Scan(dest...); err != nil {
			return nil, err
		}
		p.Interests = jsonStrings(interests)
		p.Badges = jsonStrings(badges)
		p.Privacy = normalizePrivacy(privacy)
		out = append(out, map[string]any{
			"id": id, "note": note, "source": source, "createdAt": createdAt, "profile": p.publicJSON(),
		})
	}
	return out, nil
}

func (c *requestContext) actFriendRequests() (map[string]any, error) {
	box := stringArg(c.Body, "box")
	if box != "out" {
		box = "in"
	}
	list, err := c.friendRequests(box)
	if err != nil {
		return nil, err
	}
	return map[string]any{"requests": list}, nil
}

func (c *requestContext) actFriendRequest() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	target := strings.TrimSpace(stringArg(c.Body, "toUid"))
	if target == "" || target == me.ID {
		return nil, badRequest("BAD_USER", "用户不存在")
	}
	if c.isFriend(me.ID, target) {
		return nil, badRequest("ALREADY_FRIEND", "你们已经是好友了")
	}
	if c.blockedEither(me.ID, target) {
		return nil, badRequest("BLOCKED", "无法添加该用户")
	}
	note := truncate(strings.TrimSpace(stringArg(c.Body, "note")), 80)
	source := truncate(strings.TrimSpace(stringArg(c.Body, "source")), 20)
	if source == "" {
		source = "search"
	}
	var otherUID, otherID string
	err = c.App.db.QueryRow(c.Ctx, `
		SELECT from_uid, id FROM friend_requests
		WHERE status = 'pending' AND from_uid = $1 AND to_uid = $2
	`, target, me.ID).Scan(&otherUID, &otherID)
	if err == nil {
		// 对方已经申请过：直接互相通过。
		return c.acceptFriendRequest(otherID, me.ID)
	}
	now := nowMillis()
	_, err = c.App.db.Exec(c.Ctx, `
		INSERT INTO friend_requests (id, from_uid, to_uid, note, source, status, created_at, updated_at)
		VALUES ($1,$2,$3,$4,$5,'pending',$6,$6)
		ON CONFLICT (from_uid, to_uid) WHERE status = 'pending'
		DO UPDATE SET note = EXCLUDED.note, source = EXCLUDED.source, updated_at = EXCLUDED.updated_at
	`, newID("fr"), me.ID, target, note, source, now)
	if err != nil {
		return nil, err
	}
	return map[string]any{}, nil
}

func (c *requestContext) acceptFriendRequest(requestID, uid string) (map[string]any, error) {
	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return nil, err
	}
	defer func() { _ = tx.Rollback(c.Ctx) }()
	var fromUID, toUID, status string
	err = tx.QueryRow(c.Ctx,
		`SELECT from_uid, to_uid, status FROM friend_requests WHERE id = $1`, requestID,
	).Scan(&fromUID, &toUID, &status)
	if err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			return nil, badRequest("NO_REQUEST", "好友申请不存在")
		}
		return nil, err
	}
	if toUID != uid || status != "pending" {
		return nil, badRequest("NO_REQUEST", "好友申请已处理")
	}
	now := nowMillis()
	if _, err := tx.Exec(c.Ctx,
		`UPDATE friend_requests SET status = 'accepted', updated_at = $1 WHERE id = $2`,
		now, requestID); err != nil {
		return nil, err
	}
	a, b := fromUID, toUID
	if a > b {
		a, b = b, a
	}
	if _, err := tx.Exec(c.Ctx,
		`INSERT INTO friendships (user_a, user_b, created_at) VALUES ($1,$2,$3) ON CONFLICT DO NOTHING`,
		a, b, now); err != nil {
		return nil, err
	}
	if err := tx.Commit(c.Ctx); err != nil {
		return nil, err
	}
	return map[string]any{"uid": fromUID}, nil
}

func (c *requestContext) actFriendAccept() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	return c.acceptFriendRequest(strings.TrimSpace(stringArg(c.Body, "requestId")), me.ID)
}

func (c *requestContext) actFriendReject() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	_, err = c.App.db.Exec(c.Ctx, `
		UPDATE friend_requests SET status = 'rejected', updated_at = $1
		WHERE id = $2 AND to_uid = $3 AND status = 'pending'
	`, nowMillis(), strings.TrimSpace(stringArg(c.Body, "requestId")), me.ID)
	return map[string]any{}, err
}

func (c *requestContext) actFriendRemove() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	target := strings.TrimSpace(stringArg(c.Body, "uid"))
	_, err = c.App.db.Exec(c.Ctx,
		`DELETE FROM friendships WHERE user_a = LEAST($1,$2) AND user_b = GREATEST($1,$2)`,
		me.ID, target)
	if err == nil {
		_, _ = c.App.db.Exec(c.Ctx,
			`DELETE FROM friend_meta WHERE (owner_uid = $1 AND peer_uid = $2) OR (owner_uid = $2 AND peer_uid = $1)`,
			me.ID, target)
	}
	return map[string]any{}, err
}

func (c *requestContext) actFriendRemark() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	target := strings.TrimSpace(stringArg(c.Body, "uid"))
	remark := truncate(strings.TrimSpace(stringArg(c.Body, "remark")), 30)
	_, err = c.App.db.Exec(c.Ctx, `
		INSERT INTO friend_meta (owner_uid, peer_uid, remark, updated_at) VALUES ($1,$2,$3,$4)
		ON CONFLICT (owner_uid, peer_uid) DO UPDATE SET remark = EXCLUDED.remark, updated_at = EXCLUDED.updated_at
	`, me.ID, target, remark, nowMillis())
	return map[string]any{}, err
}

func (c *requestContext) actFriendPermission() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	target := strings.TrimSpace(stringArg(c.Body, "uid"))
	_, err = c.App.db.Exec(c.Ctx, `
		INSERT INTO friend_meta (owner_uid, peer_uid, chat_only, hide_timeline, updated_at)
		VALUES ($1,$2,$3,$4,$5)
		ON CONFLICT (owner_uid, peer_uid)
		DO UPDATE SET chat_only = EXCLUDED.chat_only, hide_timeline = EXCLUDED.hide_timeline,
		              updated_at = EXCLUDED.updated_at
	`, me.ID, target, boolArg(c.Body, "chatOnly"), boolArg(c.Body, "hideTimeline"), nowMillis())
	return map[string]any{}, err
}

func (c *requestContext) actFriendStar() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	target := strings.TrimSpace(stringArg(c.Body, "uid"))
	_, err = c.App.db.Exec(c.Ctx, `
		INSERT INTO friend_meta (owner_uid, peer_uid, starred, updated_at) VALUES ($1,$2,$3,$4)
		ON CONFLICT (owner_uid, peer_uid) DO UPDATE SET starred = EXCLUDED.starred, updated_at = EXCLUDED.updated_at
	`, me.ID, target, boolArg(c.Body, "starred"), nowMillis())
	return map[string]any{}, err
}

func (c *requestContext) actFriendMutual() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	target := strings.TrimSpace(stringArg(c.Body, "uid"))
	rows, err := c.App.db.Query(c.Ctx, `SELECT `+profileColumns+`
		FROM users u WHERE u.id IN (
			SELECT CASE WHEN f.user_a = $1 THEN f.user_b ELSE f.user_a END
			FROM friendships f WHERE f.user_a = $1 OR f.user_b = $1
		) AND u.id IN (
			SELECT CASE WHEN f.user_a = $2 THEN f.user_b ELSE f.user_a END
			FROM friendships f WHERE f.user_a = $2 OR f.user_b = $2
		) AND u.id <> $1 LIMIT 50`, me.ID, target)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	users := []any{}
	for rows.Next() {
		p, err := scanProfile(rows)
		if err != nil {
			return nil, err
		}
		users = append(users, p.publicJSON())
	}
	return map[string]any{"count": len(users), "users": users}, nil
}

func (c *requestContext) actFriendSuggestions() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	limit := intArg(c.Body, "limit")
	if limit <= 0 || limit > 30 {
		limit = 10
	}
	rows, err := c.App.db.Query(c.Ctx, `SELECT `+profileColumns+`,
		(SELECT COUNT(*) FROM friendships f1
			WHERE (f1.user_a = u.id OR f1.user_b = u.id)
			  AND (f1.user_a IN (SELECT CASE WHEN user_a=$1 THEN user_b ELSE user_a END FROM friendships WHERE user_a=$1 OR user_b=$1)
			    OR f1.user_b IN (SELECT CASE WHEN user_a=$1 THEN user_b ELSE user_a END FROM friendships WHERE user_a=$1 OR user_b=$1))
		) AS mutual
		FROM users u
		WHERE u.id <> $1
		  AND NOT EXISTS(SELECT 1 FROM friendships f WHERE (f.user_a=$1 AND f.user_b=u.id) OR (f.user_b=$1 AND f.user_a=u.id))
		  AND NOT EXISTS(SELECT 1 FROM blocks b WHERE (b.user_id=$1 AND b.target_uid=u.id) OR (b.user_id=u.id AND b.target_uid=$1))
		ORDER BY (CASE WHEN u.campus <> '' AND u.campus = (SELECT campus FROM users WHERE id=$1) THEN 1 ELSE 0 END) DESC,
		         (CASE WHEN u.department <> '' AND u.department = (SELECT department FROM users WHERE id=$1) THEN 1 ELSE 0 END) DESC,
		         u.last_seen_at DESC
		LIMIT $2`, me.ID, limit*2)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []any{}
	for rows.Next() {
		var interests, privacy, badges []byte
		var p profile
		var mutual int
		dest := append(profileScanDest(&p, &interests, &privacy, &badges), &mutual)
		if err := rows.Scan(dest...); err != nil {
			return nil, err
		}
		p.Interests = jsonStrings(interests)
		p.Badges = jsonStrings(badges)
		p.Privacy = normalizePrivacy(privacy)
		reason := "校园里活跃的同学"
		score := 20
		if mutual > 0 {
			reason = "你们有共同好友"
			score += mutual * 10
		} else if p.Campus != "" {
			reason = "同校同学"
			score += 15
		}
		out = append(out, map[string]any{
			"profile": p.publicJSON(), "reason": reason, "mutualCount": mutual, "score": score,
		})
		if len(out) >= limit {
			break
		}
	}
	return map[string]any{"suggestions": out}, nil
}

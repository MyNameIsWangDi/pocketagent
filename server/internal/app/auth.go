package app

import (
	"context"
	"errors"
	"strconv"
	"strings"
	"time"
	"unicode/utf8"

	"github.com/jackc/pgx/v5"
)

func (a *App) authenticate(ctx context.Context, token string) (*authenticatedUser, error) {
	if token == "" {
		return nil, nil
	}
	var user authenticatedUser
	var bannedUntil int64
	err := a.db.QueryRow(ctx, `
		SELECT u.id, u.account, u.banned_until
		FROM sessions s JOIN users u ON u.id = s.user_id
		WHERE s.token_hash = $1 AND s.expires_at > $2
	`, hashToken(token), nowMillis()).Scan(&user.ID, &user.Account, &bannedUntil)
	if errors.Is(err, pgx.ErrNoRows) {
		return nil, nil
	}
	if err != nil {
		return nil, err
	}
	user.BannedUntil = bannedUntil
	_, _ = a.db.Exec(ctx, `UPDATE sessions SET last_seen_at = $1 WHERE token_hash = $2`,
		nowMillis(), hashToken(token))
	return &user, nil
}

func (c *requestContext) me() (*profile, error) {
	if c.User == nil {
		return nil, badRequest("NOT_LOGGED_IN", "请先登录")
	}
	row := c.App.db.QueryRow(c.Ctx, `SELECT `+profileColumns+` FROM users u WHERE u.id = $1`, c.User.ID)
	p, err := scanProfile(row)
	if err != nil {
		return nil, badRequest("NOT_LOGGED_IN", "登录已失效，请重新登录")
	}
	return &p, nil
}

func (c *requestContext) loadProfile(uid string) (profile, error) {
	row := c.App.db.QueryRow(c.Ctx, `SELECT `+profileColumns+` FROM users u WHERE u.id = $1`, uid)
	return scanProfile(row)
}

func (c *requestContext) loadProfiles(uids []string) map[string]profile {
	out := make(map[string]profile, len(uids))
	for _, uid := range uids {
		if uid == "" {
			continue
		}
		if _, exists := out[uid]; exists {
			continue
		}
		p, err := c.loadProfile(uid)
		if err == nil {
			out[uid] = p
		}
	}
	return out
}

func (c *requestContext) issueSession(uid string) (string, error) {
	token, err := randomToken()
	if err != nil {
		return "", err
	}
	now := nowMillis()
	expires := now + int64(c.App.cfg.SessionDays)*24*3600*1000
	_, err = c.App.db.Exec(c.Ctx, `
		INSERT INTO sessions (id, user_id, token_hash, created_at, expires_at, last_seen_at)
		VALUES ($1, $2, $3, $4, $5, $4)
	`, newID("sess"), uid, hashToken(token), now, expires)
	if err != nil {
		return "", err
	}
	return token, nil
}

func validAccount(account string) bool {
	if len(account) < 3 || len(account) > 40 {
		return false
	}
	for _, r := range account {
		if r >= 'a' && r <= 'z' || r >= 'A' && r <= 'Z' || r >= '0' && r <= '9' ||
			r == '_' || r == '-' || r == '.' || r == '@' {
			continue
		}
		return false
	}
	return true
}

func validPassword(password string) bool {
	return len(password) >= 6 && len(password) <= 72
}

func cleanNick(name string) string {
	name = strings.TrimSpace(name)
	if name == "" {
		suffix := strconv.FormatInt(nowMillis()%10000, 10)
		return "同学" + suffix
	}
	if utf8.RuneCountInString(name) > 20 {
		runes := []rune(name)
		name = string(runes[:20])
	}
	return name
}

func (c *requestContext) actSignup() (map[string]any, error) {
	account := strings.TrimSpace(stringArg(c.Body, "account"))
	password := stringArg(c.Body, "password")
	nick := cleanNick(stringArg(c.Body, "nickName"))
	if !validAccount(account) {
		return nil, badRequest("BAD_ACCOUNT", "账号需为 3-40 位字母、数字或 _-.@")
	}
	if !validPassword(password) {
		return nil, badRequest("BAD_PASSWORD", "密码至少 6 位")
	}
	var exists bool
	if err := c.App.db.QueryRow(c.Ctx,
		`SELECT EXISTS(SELECT 1 FROM users WHERE LOWER(account) = LOWER($1))`, account,
	).Scan(&exists); err != nil {
		return nil, err
	}
	if exists {
		return nil, badRequest("ACCOUNT_TAKEN", "这个账号已经被注册了")
	}
	hash, err := hashPassword(password)
	if err != nil {
		return nil, err
	}
	now := nowMillis()
	uid := newID("u")
	inviteCode := shortCode(6)
	_, err = c.App.db.Exec(c.Ctx, `
		INSERT INTO users (id, account, password_hash, nick_name, invite_code, created_at, updated_at, last_seen_at)
		VALUES ($1, $2, $3, $4, $5, $6, $6, $6)
	`, uid, account, hash, nick, inviteCode, now)
	if err != nil {
		return nil, err
	}
	invitedBy := strings.TrimSpace(stringArg(c.Body, "inviteCode"))
	if invitedBy != "" {
		var inviter string
		if err := c.App.db.QueryRow(c.Ctx,
			`SELECT id FROM users WHERE UPPER(invite_code) = UPPER($1) AND id <> $2`,
			invitedBy, uid,
		).Scan(&inviter); err == nil {
			_, _ = c.App.db.Exec(c.Ctx,
				`INSERT INTO invites (id, inviter_uid, invitee_uid, created_at) VALUES ($1,$2,$3,$4)
				 ON CONFLICT (invitee_uid) DO NOTHING`,
				newID("inv"), inviter, uid, now)
			_, _ = c.App.db.Exec(c.Ctx,
				`UPDATE users SET invited_by = $1 WHERE id = $2`, inviter, uid)
		}
	}
	c.User = &authenticatedUser{ID: uid, Account: account}
	token, err := c.issueSession(uid)
	if err != nil {
		return nil, err
	}
	p, err := c.loadProfile(uid)
	if err != nil {
		return nil, err
	}
	return map[string]any{"token": token, "profile": p.json(), "uid": uid}, nil
}

func (c *requestContext) actLogin() (map[string]any, error) {
	account := strings.TrimSpace(stringArg(c.Body, "account"))
	password := stringArg(c.Body, "password")
	if account == "" || password == "" {
		return nil, badRequest("EMPTY", "请输入账号和密码")
	}
	var uid, hash string
	var bannedUntil int64
	var banReason string
	err := c.App.db.QueryRow(c.Ctx, `
		SELECT id, password_hash, banned_until, ban_reason FROM users WHERE LOWER(account) = LOWER($1)
	`, account).Scan(&uid, &hash, &bannedUntil, &banReason)
	if errors.Is(err, pgx.ErrNoRows) || err == nil && !verifyPassword(hash, password) {
		time.Sleep(120 * time.Millisecond)
		return nil, badRequest("BAD_LOGIN", "账号或密码不正确")
	}
	if err != nil {
		return nil, err
	}
	if bannedUntil > nowMillis() {
		msg := banReason
		if msg == "" {
			msg = "账号已被封禁"
		}
		return nil, badRequest("BANNED", msg)
	}
	_, _ = c.App.db.Exec(c.Ctx, `UPDATE users SET last_seen_at = $1 WHERE id = $2`, nowMillis(), uid)
	c.User = &authenticatedUser{ID: uid, Account: account}
	token, err := c.issueSession(uid)
	if err != nil {
		return nil, err
	}
	p, err := c.loadProfile(uid)
	if err != nil {
		return nil, err
	}
	return map[string]any{"token": token, "profile": p.json(), "uid": uid}, nil
}

func (c *requestContext) actMe() (map[string]any, error) {
	p, err := c.me()
	if err != nil {
		return nil, err
	}
	_, _ = c.App.db.Exec(c.Ctx, `UPDATE users SET last_seen_at = $1 WHERE id = $2`, nowMillis(), p.ID)
	return map[string]any{"profile": p.json()}, nil
}

func (c *requestContext) actLogout() (map[string]any, error) {
	if c.Token != "" {
		_, _ = c.App.db.Exec(c.Ctx, `DELETE FROM sessions WHERE token_hash = $1`, hashToken(c.Token))
	}
	return map[string]any{}, nil
}

func (c *requestContext) actUpdateProfile() (map[string]any, error) {
	p, err := c.me()
	if err != nil {
		return nil, err
	}
	sets := []string{}
	args := []any{}
	add := func(column string, value any) {
		args = append(args, value)
		sets = append(sets, column+" = $"+itoa(len(args)))
	}
	if _, ok := c.Body["nickName"]; ok {
		add("nick_name", cleanNick(stringArg(c.Body, "nickName")))
	}
	if _, ok := c.Body["avatarSeed"]; ok {
		add("avatar_seed", intArg(c.Body, "avatarSeed"))
	}
	if _, ok := c.Body["signature"]; ok {
		add("signature", truncate(strings.TrimSpace(stringArg(c.Body, "signature")), 80))
	}
	if _, ok := c.Body["avatarUrl"]; ok {
		add("avatar_url", strings.TrimSpace(stringArg(c.Body, "avatarUrl")))
	}
	if _, ok := c.Body["campus"]; ok {
		add("campus", truncate(strings.TrimSpace(stringArg(c.Body, "campus")), 40))
	}
	if _, ok := c.Body["department"]; ok {
		add("department", truncate(strings.TrimSpace(stringArg(c.Body, "department")), 40))
	}
	if _, ok := c.Body["grade"]; ok {
		add("grade", truncate(strings.TrimSpace(stringArg(c.Body, "grade")), 20))
	}
	if _, ok := c.Body["interests"]; ok {
		values := stringListArg(c.Body, "interests")
		if len(values) > 12 {
			values = values[:12]
		}
		add("interests", mustJSON(values))
	}
	if _, ok := c.Body["nudgeSuffix"]; ok {
		add("nudge_suffix", truncate(strings.TrimSpace(stringArg(c.Body, "nudgeSuffix")), 30))
	}
	if _, ok := c.Body["mbti"]; ok {
		add("mbti", truncate(strings.ToUpper(strings.TrimSpace(stringArg(c.Body, "mbti"))), 8))
	}
	if _, ok := c.Body["socialManual"]; ok {
		add("social_manual", truncate(strings.TrimSpace(stringArg(c.Body, "socialManual")), 400))
	}
	if len(sets) == 0 {
		return map[string]any{"profile": p.json()}, nil
	}
	add("updated_at", nowMillis())
	args = append(args, p.ID)
	query := `UPDATE users SET ` + strings.Join(sets, ", ") + ` WHERE id = $` + itoa(len(args))
	if _, err := c.App.db.Exec(c.Ctx, query, args...); err != nil {
		return nil, err
	}
	next, err := c.loadProfile(p.ID)
	if err != nil {
		return nil, err
	}
	return map[string]any{"profile": next.json()}, nil
}

func (c *requestContext) actPrivacy() (map[string]any, error) {
	p, err := c.me()
	if err != nil {
		return nil, err
	}
	privacy := p.Privacy
	if privacy == nil {
		privacy = normalizePrivacy(nil)
	}
	if value, ok := c.Body["timelineVisibility"]; ok {
		privacy["timelineVisibility"] = stringValue(value)
	}
	if _, ok := c.Body["showOnlineStatus"]; ok {
		privacy["showOnlineStatus"] = boolArg(c.Body, "showOnlineStatus")
	}
	if _, ok := c.Body["readReceipts"]; ok {
		privacy["readReceipts"] = boolArg(c.Body, "readReceipts")
	}
	if value, ok := c.Body["whoCanAddMe"]; ok {
		privacy["whoCanAddMe"] = stringValue(value)
	}
	if value, ok := c.Body["whoCanDm"]; ok {
		privacy["whoCanDm"] = stringValue(value)
	}
	if _, ok := c.Body["hideVisits"]; ok {
		privacy["hideVisits"] = boolArg(c.Body, "hideVisits")
	}
	if _, ok := c.Body["blockedWords"]; ok {
		words := stringListArg(c.Body, "blockedWords")
		if len(words) > 50 {
			words = words[:50]
		}
		privacy["blockedWords"] = words
	}
	if _, err := c.App.db.Exec(c.Ctx,
		`UPDATE users SET privacy = $1, updated_at = $2 WHERE id = $3`,
		mustJSON(privacy), nowMillis(), p.ID,
	); err != nil {
		return nil, err
	}
	next, err := c.loadProfile(p.ID)
	if err != nil {
		return nil, err
	}
	return map[string]any{"profile": next.json()}, nil
}

func (c *requestContext) actChangePassword() (map[string]any, error) {
	p, err := c.me()
	if err != nil {
		return nil, err
	}
	oldPassword := stringArg(c.Body, "oldPassword")
	newPassword := stringArg(c.Body, "newPassword")
	if !validPassword(newPassword) {
		return nil, badRequest("BAD_PASSWORD", "新密码至少 6 位")
	}
	var hash string
	if err := c.App.db.QueryRow(c.Ctx, `SELECT password_hash FROM users WHERE id = $1`, p.ID).Scan(&hash); err != nil {
		return nil, err
	}
	if !verifyPassword(hash, oldPassword) {
		return nil, badRequest("BAD_PASSWORD", "原密码不正确")
	}
	next, err := hashPassword(newPassword)
	if err != nil {
		return nil, err
	}
	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return nil, err
	}
	if _, err := tx.Exec(c.Ctx, `UPDATE users SET password_hash = $1, updated_at = $2 WHERE id = $3`,
		next, nowMillis(), p.ID); err != nil {
		_ = tx.Rollback(c.Ctx)
		return nil, err
	}
	if _, err := tx.Exec(c.Ctx, `DELETE FROM sessions WHERE user_id = $1`, p.ID); err != nil {
		_ = tx.Rollback(c.Ctx)
		return nil, err
	}
	if err := tx.Commit(c.Ctx); err != nil {
		return nil, err
	}
	token, err := c.issueSession(p.ID)
	if err != nil {
		return nil, err
	}
	return map[string]any{"token": token}, nil
}

// actResetPassword 无短信通道时的账号找回。上线前应替换为短信 / 邮箱验证。
func (c *requestContext) actResetPassword() (map[string]any, error) {
	account := strings.TrimSpace(stringArg(c.Body, "account"))
	newPassword := stringArg(c.Body, "newPassword")
	if !validPassword(newPassword) {
		return nil, badRequest("BAD_PASSWORD", "新密码至少 6 位")
	}
	var uid string
	err := c.App.db.QueryRow(c.Ctx,
		`SELECT id FROM users WHERE LOWER(account) = LOWER($1)`, account).Scan(&uid)
	if err != nil {
		return nil, badRequest("NO_ACCOUNT", "没有找到这个账号")
	}
	hash, err := hashPassword(newPassword)
	if err != nil {
		return nil, err
	}
	if _, err := c.App.db.Exec(c.Ctx,
		`UPDATE users SET password_hash = $1, updated_at = $2 WHERE id = $3`,
		hash, nowMillis(), uid); err != nil {
		return nil, err
	}
	_, _ = c.App.db.Exec(c.Ctx, `DELETE FROM sessions WHERE user_id = $1`, uid)
	return map[string]any{}, nil
}

func (c *requestContext) actDeleteAccount() (map[string]any, error) {
	p, err := c.me()
	if err != nil {
		return nil, err
	}
	var hash string
	if err := c.App.db.QueryRow(c.Ctx, `SELECT password_hash FROM users WHERE id = $1`, p.ID).Scan(&hash); err != nil {
		return nil, err
	}
	if !verifyPassword(hash, stringArg(c.Body, "password")) {
		return nil, badRequest("BAD_PASSWORD", "密码不正确")
	}
	// 官方角色是全局资产，账号注销时先释放回角色库，避免 owner_uid 外键级联把角色删掉。
	now := nowMillis()
	if _, err := c.App.db.Exec(c.Ctx, `
		UPDATE bots
		SET owner_uid = $2, claim_status = 'available', claimed_at = 0,
		    available_at = $3, updated_at = $4
		WHERE owner_uid = $1 AND is_official = TRUE
	`, p.ID, systemBotOwnerUID, now+botReleaseCooldown.Milliseconds(), now); err != nil {
		return nil, err
	}
	for _, query := range []string{
		`DELETE FROM identity_verifications WHERE user_id = $1`,
		`DELETE FROM bot_threads WHERE peer_uid = $1`,
		`DELETE FROM bot_world_facts WHERE peer_uid = $1`,
		`DELETE FROM bot_memories WHERE peer_uid = $1`,
	} {
		if _, err := c.App.db.Exec(c.Ctx, query, p.ID); err != nil {
			return nil, err
		}
	}
	if _, err := c.App.db.Exec(c.Ctx, `DELETE FROM users WHERE id = $1`, p.ID); err != nil {
		return nil, err
	}
	return map[string]any{}, nil
}

func (c *requestContext) actAutoReply() (map[string]any, error) {
	p, err := c.me()
	if err != nil {
		return nil, err
	}
	enabled := boolArg(c.Body, "enabled")
	rule := truncate(strings.TrimSpace(stringArg(c.Body, "rule")), 120)
	if _, err := c.App.db.Exec(c.Ctx,
		`UPDATE users SET auto_reply_enabled = $1, auto_reply_rule = $2, updated_at = $3 WHERE id = $4`,
		enabled, rule, nowMillis(), p.ID); err != nil {
		return nil, err
	}
	next, err := c.loadProfile(p.ID)
	if err != nil {
		return nil, err
	}
	return map[string]any{"profile": next.json()}, nil
}

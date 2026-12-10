package app

import (
	"crypto/rand"
	"errors"
	"fmt"
	"math/big"
	"net"
	"net/smtp"
	"strings"
	"time"
)

const schoolRebindCooldownMs = int64(30 * 24 * 3600 * 1000)

func schoolJSON(id, name, shortName, city string, domains []string) map[string]any {
	if domains == nil {
		domains = []string{}
	}
	return map[string]any{
		"id": id, "name": name, "shortName": shortName, "city": city,
		"hasEmailDomains": len(domains) > 0,
	}
}

func (c *requestContext) schoolByID(id string) (name, shortName, city string, domains []string, err error) {
	var raw []byte
	err = c.App.db.QueryRow(c.Ctx, `
		SELECT name, short_name, city, domains FROM schools
		WHERE id = $1 AND status = 'active'
	`, id).Scan(&name, &shortName, &city, &raw)
	if err != nil {
		return "", "", "", nil, badRequest("NO_SCHOOL", "学校不存在或已下架")
	}
	return name, shortName, city, jsonStrings(raw), nil
}

func (c *requestContext) schoolNameByID(id string) string {
	if strings.TrimSpace(id) == "" {
		return ""
	}
	var name string
	_ = c.App.db.QueryRow(c.Ctx, `SELECT name FROM schools WHERE id = $1`, id).Scan(&name)
	return name
}

func (c *requestContext) actSchoolList() (map[string]any, error) {
	keyword := strings.TrimSpace(stringArg(c.Body, "keyword"))
	limit := intArg(c.Body, "limit")
	if limit <= 0 || limit > 200 {
		limit = 80
	}
	args := []any{}
	where := []string{"status = 'active'"}
	if keyword != "" {
		args = append(args, "%"+keyword+"%")
		where = append(where, "(name ILIKE $"+itoa(len(args))+" OR short_name ILIKE $"+itoa(len(args))+
			" OR city ILIKE $"+itoa(len(args))+")")
	}
	args = append(args, limit)
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT id, name, short_name, city, domains FROM schools
		WHERE `+strings.Join(where, " AND ")+`
		ORDER BY sort ASC, name ASC LIMIT $`+itoa(len(args)), args...)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []any{}
	for rows.Next() {
		var id, name, shortName, city string
		var raw []byte
		if err := rows.Scan(&id, &name, &shortName, &city, &raw); err != nil {
			return nil, err
		}
		out = append(out, schoolJSON(id, name, shortName, city, jsonStrings(raw)))
	}
	return map[string]any{"schools": out}, nil
}

func (c *requestContext) actSchoolBind() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	schoolID := strings.TrimSpace(stringArg(c.Body, "schoolId"))
	if schoolID == "" {
		return nil, badRequest("EMPTY", "请选择学校")
	}
	name, shortName, city, domains, err := c.schoolByID(schoolID)
	if err != nil {
		return nil, err
	}
	if me.SchoolID == schoolID {
		return map[string]any{
			"profile": me.json(),
			"school":  schoolJSON(schoolID, name, shortName, city, domains),
		}, nil
	}
	now := nowMillis()
	if me.SchoolBoundAt > 0 && now-me.SchoolBoundAt < schoolRebindCooldownMs {
		next := time.UnixMilli(me.SchoolBoundAt + schoolRebindCooldownMs).Format("2006-01-02")
		return nil, badRequest("NEED_COOLDOWN", "学校每 30 天只能修改一次，可在 "+next+" 后再改")
	}
	_, err = c.App.db.Exec(c.Ctx, `
		UPDATE users SET school_id = $1, school_verified = FALSE,
			identity_status = '', identity_verified = FALSE,
			school_bound_at = $2, updated_at = $2
		WHERE id = $3
	`, schoolID, now, me.ID)
	if err != nil {
		return nil, err
	}
	_, _ = c.App.db.Exec(c.Ctx, `
		UPDATE identity_verifications SET status = 'revoked', updated_at = $1
		WHERE user_id = $2 AND status IN ('pending', 'approved')
	`, now, me.ID)
	next, err := c.loadProfile(me.ID)
	if err != nil {
		return nil, err
	}
	return map[string]any{
		"profile": next.json(),
		"school":  schoolJSON(schoolID, name, shortName, city, domains),
	}, nil
}

func (c *requestContext) actSchoolUnbind() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	now := nowMillis()
	_, err = c.App.db.Exec(c.Ctx, `
		UPDATE users SET school_id = '', school_verified = FALSE,
			identity_status = '', identity_verified = FALSE,
			school_bound_at = $1, updated_at = $1
		WHERE id = $2
	`, now, me.ID)
	if err != nil {
		return nil, err
	}
	_, _ = c.App.db.Exec(c.Ctx, `
		UPDATE identity_verifications SET status = 'revoked', updated_at = $1
		WHERE user_id = $2 AND status IN ('pending', 'approved')
	`, now, me.ID)
	next, err := c.loadProfile(me.ID)
	if err != nil {
		return nil, err
	}
	return map[string]any{"profile": next.json()}, nil
}

func emailMatchesDomains(email string, domains []string) bool {
	at := strings.LastIndex(email, "@")
	if at <= 0 || at == len(email)-1 {
		return false
	}
	domain := strings.ToLower(strings.TrimSpace(email[at+1:]))
	for _, item := range domains {
		d := strings.TrimPrefix(strings.ToLower(strings.TrimSpace(item)), "@")
		if d == "" {
			continue
		}
		if domain == d || strings.HasSuffix(domain, "."+d) {
			return true
		}
	}
	return false
}

func randomSchoolCode() (string, error) {
	n, err := rand.Int(rand.Reader, big.NewInt(1000000))
	if err != nil {
		return "", err
	}
	return fmt.Sprintf("%06d", n.Int64()), nil
}

func (a *App) sendSchoolVerifyMail(to, code, schoolName string) error {
	if a.cfg.SMTPHost == "" || a.cfg.SMTPUser == "" || a.cfg.SMTPPass == "" || a.cfg.SMTPFrom == "" {
		return errors.New("mail not configured")
	}
	addr := net.JoinHostPort(a.cfg.SMTPHost, a.cfg.SMTPPort)
	auth := smtp.PlainAuth("", a.cfg.SMTPUser, a.cfg.SMTPPass, a.cfg.SMTPHost)
	body := "你的校园认证验证码是：" + code + "\r\n\r\n" +
		"学校：" + schoolName + "\r\n" +
		"验证码 10 分钟内有效。若非本人操作请忽略。\r\n"
	msg := []byte("To: " + to + "\r\n" +
		"From: " + a.cfg.SMTPFrom + "\r\n" +
		"Subject: PocketAgent 校园认证\r\n" +
		"MIME-Version: 1.0\r\n" +
		"Content-Type: text/plain; charset=UTF-8\r\n\r\n" + body)
	return smtp.SendMail(addr, auth, a.cfg.SMTPFrom, []string{to}, msg)
}

func (c *requestContext) actSchoolVerifySend() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	if me.SchoolID == "" {
		return nil, badRequest("NEED_SCHOOL", "请先绑定学校")
	}
	email := strings.ToLower(strings.TrimSpace(stringArg(c.Body, "email")))
	name, _, _, domains, err := c.schoolByID(me.SchoolID)
	if err != nil {
		return nil, err
	}
	if len(domains) == 0 {
		return nil, badRequest("NO_DOMAIN", "该校暂未配置邮箱认证，请联系管理员人工审核")
	}
	if !emailMatchesDomains(email, domains) {
		return nil, badRequest("EMAIL_DOMAIN", "请使用该学校的 edu 邮箱")
	}
	code, err := randomSchoolCode()
	if err != nil {
		return nil, err
	}
	now := nowMillis()
	_, _ = c.App.db.Exec(c.Ctx,
		`UPDATE school_verify_codes SET used_at = $1 WHERE user_id = $2 AND used_at = 0`,
		now, me.ID)
	codeID := newID("svc")
	_, err = c.App.db.Exec(c.Ctx, `
		INSERT INTO school_verify_codes (id, user_id, email, code_hash, expires_at, used_at, created_at)
		VALUES ($1,$2,$3,$4,$5,0,$6)
	`, codeID, me.ID, email, hashToken(code), now+10*60*1000, now)
	if err != nil {
		return nil, err
	}
	if err := c.App.sendSchoolVerifyMail(email, code, name); err != nil {
		_, _ = c.App.db.Exec(c.Ctx, `DELETE FROM school_verify_codes WHERE id = $1`, codeID)
		if err.Error() == "mail not configured" {
			return nil, badRequest("MAIL_NOT_CONFIGURED", "邮箱服务未配置，请联系管理员人工审核")
		}
		return nil, badRequest("MAIL_FAILED", "验证码邮件发送失败，请稍后重试或联系管理员")
	}
	return map[string]any{"sent": true, "message": "验证码已发送到学校邮箱"}, nil
}

func (c *requestContext) actSchoolVerifyConfirm() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	code := strings.TrimSpace(stringArg(c.Body, "code"))
	if code == "" {
		return nil, badRequest("EMPTY", "请输入验证码")
	}
	var id, hash string
	err = c.App.db.QueryRow(c.Ctx, `
		SELECT id, code_hash FROM school_verify_codes
		WHERE user_id = $1 AND used_at = 0 AND expires_at > $2
		ORDER BY created_at DESC LIMIT 1
	`, me.ID, nowMillis()).Scan(&id, &hash)
	if err != nil || hash != hashToken(code) {
		return nil, badRequest("BAD_CODE", "验证码不正确或已过期")
	}
	now := nowMillis()
	if _, err := c.App.db.Exec(c.Ctx,
		`UPDATE school_verify_codes SET used_at = $1 WHERE id = $2`, now, id); err != nil {
		return nil, err
	}
	if _, err := c.App.db.Exec(c.Ctx,
		`UPDATE users SET school_verified = TRUE, updated_at = $1 WHERE id = $2`, now, me.ID); err != nil {
		return nil, err
	}
	next, err := c.loadProfile(me.ID)
	if err != nil {
		return nil, err
	}
	return map[string]any{"profile": next.json(), "verified": true}, nil
}

func (c *requestContext) actSchoolRequest() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	name := truncate(strings.TrimSpace(stringArg(c.Body, "name")), 60)
	if name == "" {
		return nil, badRequest("EMPTY", "请填写学校名称")
	}
	var exists bool
	_ = c.App.db.QueryRow(c.Ctx, `
		SELECT EXISTS(SELECT 1 FROM school_requests
			WHERE status = 'pending' AND LOWER(name) = LOWER($1))
	`, name).Scan(&exists)
	if exists {
		return nil, badRequest("DUPLICATE", "这所学校已经在审核队列里了")
	}
	id := newID("sreq")
	_, err = c.App.db.Exec(c.Ctx, `
		INSERT INTO school_requests (id, requester_uid, name, city, note, status, created_at)
		VALUES ($1,$2,$3,$4,$5,'pending',$6)
	`, id, me.ID, name, truncate(strings.TrimSpace(stringArg(c.Body, "city")), 30),
		truncate(strings.TrimSpace(stringArg(c.Body, "note")), 200), nowMillis())
	if err != nil {
		return nil, err
	}
	return map[string]any{"id": id, "message": "已提交，等待管理员审核"}, nil
}

func (c *requestContext) actAdminSchoolRequests() (map[string]any, error) {
	if !c.isAdmin() {
		return nil, badRequest("FORBIDDEN", "需要管理员权限")
	}
	status := strings.TrimSpace(stringArg(c.Body, "status"))
	args := []any{}
	where := []string{"1=1"}
	if status != "" && status != "all" {
		args = append(args, status)
		where = append(where, "r.status = $"+itoa(len(args)))
	}
	args = append(args, 100)
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT r.id, r.requester_uid, r.name, r.city, r.note, r.status, r.created_at,
		       COALESCE(u.nick_name,'')
		FROM school_requests r LEFT JOIN users u ON u.id = r.requester_uid
		WHERE `+strings.Join(where, " AND ")+`
		ORDER BY r.created_at DESC LIMIT $`+itoa(len(args)), args...)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []any{}
	for rows.Next() {
		var id, uid, name, city, note, st, nick string
		var createdAt int64
		if err := rows.Scan(&id, &uid, &name, &city, &note, &st, &createdAt, &nick); err != nil {
			return nil, err
		}
		out = append(out, map[string]any{
			"id": id, "requesterUid": uid, "requesterName": nick,
			"name": name, "city": city, "note": note, "status": st, "createdAt": createdAt,
		})
	}
	return map[string]any{"requests": out}, nil
}

func (c *requestContext) actAdminSchoolRequestResolve() (map[string]any, error) {
	if !c.isAdmin() {
		return nil, badRequest("FORBIDDEN", "需要管理员权限")
	}
	id := strings.TrimSpace(stringArg(c.Body, "requestId"))
	approve := boolArg(c.Body, "approve")
	var name, city, status string
	if err := c.App.db.QueryRow(c.Ctx,
		`SELECT name, city, status FROM school_requests WHERE id = $1`, id,
	).Scan(&name, &city, &status); err != nil {
		return nil, badRequest("NO_REQUEST", "申请不存在")
	}
	if status != "pending" {
		return nil, badRequest("RESOLVED", "这条申请已经处理过了")
	}
	now := nowMillis()
	schoolID := ""
	if approve {
		var exists bool
		_ = c.App.db.QueryRow(c.Ctx,
			`SELECT EXISTS(SELECT 1 FROM schools WHERE LOWER(name) = LOWER($1))`, name).Scan(&exists)
		if !exists {
			schoolID = newID("sch")
			if _, err := c.App.db.Exec(c.Ctx, `
				INSERT INTO schools (id, name, short_name, city, domains, status, sort, created_at)
				VALUES ($1,$2,'',$3,'[]'::jsonb,'active',999,$4)
			`, schoolID, name, city, now); err != nil {
				return nil, err
			}
		}
	}
	nextStatus := "rejected"
	if approve {
		nextStatus = "approved"
	}
	_, err := c.App.db.Exec(c.Ctx, `
		UPDATE school_requests SET status = $1, resolved_at = $2, resolved_by = $3
		WHERE id = $4
	`, nextStatus, now, c.User.ID, id)
	if err != nil {
		return nil, err
	}
	return map[string]any{"ok": true, "schoolId": schoolID}, nil
}

func (c *requestContext) actAdminSchoolVerify() (map[string]any, error) {
	if !c.isAdmin() {
		return nil, badRequest("FORBIDDEN", "需要管理员权限")
	}
	uid := strings.TrimSpace(stringArg(c.Body, "uid"))
	verified := boolArg(c.Body, "verified")
	tag, err := c.App.db.Exec(c.Ctx, `
		UPDATE users SET school_verified = $1, updated_at = $2
		WHERE id = $3 AND school_id <> ''
	`, verified, nowMillis(), uid)
	if err != nil {
		return nil, err
	}
	if tag.RowsAffected() == 0 {
		return nil, badRequest("NO_USER", "用户不存在或尚未绑定学校")
	}
	return map[string]any{"ok": true}, nil
}

package app

import (
	"context"
	"crypto/subtle"
	"embed"
	"encoding/json"
	"errors"
	"io/fs"
	"log/slog"
	"net/http"
	"os"
	"path"
	"path/filepath"
	"strconv"
	"strings"
	"time"

	"github.com/go-chi/chi/v5"
	"github.com/jackc/pgx/v5"
)

//go:embed adminweb
var adminWebFS embed.FS

// adminSession 是后台接口的调用者身份，只保留展示需要的字段。
type adminSession struct {
	ID      string
	Account string
	Nick    string
}

type adminHandler func(http.ResponseWriter, *http.Request, adminSession)

// mountAdmin 把后台页面与接口挂到主路由的 /admin 下，和业务接口同源同库。
func (a *App) mountAdmin(r chi.Router) {
	r.Route("/admin", func(r chi.Router) {
		r.Route("/api", func(api chi.Router) {
			api.Post("/bootstrap", a.adminBootstrap)
			api.Post("/login", a.adminLogin)
			api.Post("/logout", a.adminRequire(a.adminLogout))
			api.Get("/me", a.adminRequire(a.adminMe))
			api.Get("/media/{id}", a.adminRequire(a.adminMedia))
			api.Get("/overview", a.adminRequire(a.adminOverview))
			api.Get("/users", a.adminRequire(a.adminUsers))
			api.Post("/users/{id}/ban", a.adminRequire(a.adminBanUser))
			api.Post("/users/{id}/unban", a.adminRequire(a.adminUnbanUser))
			api.Get("/posts", a.adminRequire(a.adminPosts))
			api.Post("/posts/{id}/action", a.adminRequire(a.adminPostAction))
			api.Get("/reports", a.adminRequire(a.adminReports))
			api.Post("/reports/{id}/handle", a.adminRequire(a.adminHandleReport))
			api.Get("/identity", a.adminRequire(a.adminIdentity))
			api.Post("/identity/{id}/review", a.adminRequire(a.adminReviewIdentity))
			api.Get("/school-requests", a.adminRequire(a.adminSchoolRequests))
			api.Post("/school-requests/{id}/resolve", a.adminRequire(a.adminResolveSchoolRequest))
			api.Get("/canteen/dishes", a.adminRequire(a.adminDishes))
			api.Post("/canteen/dishes/{id}/status", a.adminRequire(a.adminDishStatus))
			api.Get("/market/items", a.adminRequire(a.adminMarketItems))
			api.Post("/market/items/{id}/status", a.adminRequire(a.adminMarketStatus))
			api.Get("/announcements", a.adminRequire(a.adminAnnouncements))
			api.Post("/announcements", a.adminRequire(a.adminCreateAnnouncement))
			api.Get("/feedback", a.adminRequire(a.adminFeedback))
			api.Get("/audit", a.adminRequire(a.adminAudit))
			api.Get("/usage", a.adminRequire(a.adminUsage))
			a.mountAiAdmin(api)
		})
		r.Get("/*", a.adminAsset)
	})
}

// ---------------------------------------------------------------- 鉴权

const adminCookieName = "pa_admin"

func (a *App) adminRequire(next adminHandler) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		token := ""
		if cookie, err := r.Cookie(adminCookieName); err == nil {
			token = strings.TrimSpace(cookie.Value)
		}
		if token == "" {
			if header := r.Header.Get("Authorization"); strings.HasPrefix(header, "Bearer ") {
				token = strings.TrimSpace(strings.TrimPrefix(header, "Bearer "))
			}
		}
		if token == "" {
			writeAPIError(w, http.StatusUnauthorized, "NOT_LOGGED_IN", "请先登录后台")
			return
		}
		user, err := a.authenticate(r.Context(), token)
		if err != nil {
			slogAdmin("authenticate", err)
			writeAPIError(w, http.StatusInternalServerError, "SERVER", "服务暂时不可用")
			return
		}
		if user == nil {
			writeAPIError(w, http.StatusUnauthorized, "NOT_LOGGED_IN", "登录已失效，请重新登录")
			return
		}
		var isAdmin bool
		var nick string
		if err := a.db.QueryRow(r.Context(),
			`SELECT is_admin, nick_name FROM users WHERE id = $1`, user.ID,
		).Scan(&isAdmin, &nick); err != nil {
			if errors.Is(err, pgx.ErrNoRows) {
				writeAPIError(w, http.StatusUnauthorized, "NOT_LOGGED_IN", "登录已失效，请重新登录")
				return
			}
			slogAdmin("load admin", err)
			writeAPIError(w, http.StatusInternalServerError, "SERVER", "服务暂时不可用")
			return
		}
		if !isAdmin {
			writeAPIError(w, http.StatusForbidden, "NO_ACCESS", "这个账号没有后台权限")
			return
		}
		next(w, r, adminSession{ID: user.ID, Account: user.Account, Nick: nick})
	}
}

func (a *App) adminLogin(w http.ResponseWriter, r *http.Request) {
	body, ok := readAdminBody(w, r)
	if !ok {
		return
	}
	ctx := &requestContext{App: a, Ctx: r.Context(), Body: body, Remote: r.RemoteAddr}
	result, err := ctx.actLogin()
	if err != nil {
		var ae *apiError
		if errors.As(err, &ae) {
			writeAPIError(w, http.StatusUnauthorized, ae.Reason, ae.Message)
			return
		}
		slogAdmin("admin login", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "服务暂时不可用")
		return
	}
	token, _ := result["token"].(string)
	uid, _ := result["uid"].(string)
	var isAdmin bool
	var nick string
	_ = a.db.QueryRow(r.Context(), `SELECT is_admin, nick_name FROM users WHERE id = $1`, uid).Scan(&isAdmin, &nick)
	if !isAdmin {
		// 非管理员不留会话，避免拿到一枚能调业务接口的普通 token。
		if token != "" {
			_, _ = a.db.Exec(r.Context(), `DELETE FROM sessions WHERE token_hash = $1`, hashToken(token))
		}
		writeAPIError(w, http.StatusForbidden, "NO_ACCESS", "这个账号没有后台权限")
		return
	}
	adminSetCookie(w, token, a.cfg.SessionDays)
	writeJSON(w, http.StatusOK, map[string]any{
		"ok":      true,
		"token":   token,
		"uid":     uid,
		"account": result["profile"],
		"nick":    nick,
	})
}

func adminSetCookie(w http.ResponseWriter, token string, sessionDays int) {
	http.SetCookie(w, &http.Cookie{
		Name:     adminCookieName,
		Value:    token,
		Path:     "/admin",
		HttpOnly: true,
		SameSite: http.SameSiteLaxMode,
		MaxAge:   sessionDays * 24 * 3600,
	})
}

// adminBootstrap 只在系统还没有管理员时开放，用环境变量里的开通码给已有账号提权。
// 开通码不落库，开通成功后即使开通码泄漏也无法再次使用。
func (a *App) adminBootstrap(w http.ResponseWriter, r *http.Request) {
	code := strings.TrimSpace(a.cfg.AdminBootstrapCode)
	if code == "" {
		writeAPIError(w, http.StatusServiceUnavailable, "BOOTSTRAP_DISABLED", "未配置后台开通码")
		return
	}
	body, ok := readAdminBody(w, r)
	if !ok {
		return
	}
	supplied := strings.TrimSpace(stringArg(body, "code"))
	if subtle.ConstantTimeCompare([]byte(supplied), []byte(code)) != 1 {
		writeAPIError(w, http.StatusForbidden, "BAD_BOOTSTRAP_CODE", "后台开通码不正确")
		return
	}

	var admins int
	if err := a.db.QueryRow(r.Context(), `SELECT COUNT(*) FROM users WHERE is_admin = TRUE`).Scan(&admins); err != nil {
		slogAdmin("bootstrap count admins", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "服务暂时不可用")
		return
	}
	if admins > 0 {
		writeAPIError(w, http.StatusConflict, "BOOTSTRAP_DONE", "后台已经开通过，请直接登录")
		return
	}

	ctx := &requestContext{App: a, Ctx: r.Context(), Body: body, Remote: r.RemoteAddr}
	result, err := ctx.actLogin()
	if err != nil {
		var ae *apiError
		if errors.As(err, &ae) {
			writeAPIError(w, http.StatusUnauthorized, ae.Reason, ae.Message)
			return
		}
		slogAdmin("bootstrap login", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "服务暂时不可用")
		return
	}
	token, _ := result["token"].(string)
	uid, _ := result["uid"].(string)
	if token == "" || uid == "" {
		writeAPIError(w, http.StatusUnauthorized, "NOT_LOGGED_IN", "账号或密码错误")
		return
	}
	var nick string
	tag, err := a.db.Exec(r.Context(),
		`UPDATE users SET is_admin = TRUE, updated_at = $1 WHERE id = $2 AND is_admin = FALSE`,
		nowMillis(), uid)
	if err != nil {
		_, _ = a.db.Exec(r.Context(), `DELETE FROM sessions WHERE token_hash = $1`, hashToken(token))
		slogAdmin("bootstrap promote", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "开通失败")
		return
	}
	if tag.RowsAffected() == 0 {
		_, _ = a.db.Exec(r.Context(), `DELETE FROM sessions WHERE token_hash = $1`, hashToken(token))
		writeAPIError(w, http.StatusConflict, "BOOTSTRAP_DONE", "后台已经开通过，请直接登录")
		return
	}
	_ = a.db.QueryRow(r.Context(), `SELECT nick_name FROM users WHERE id = $1`, uid).Scan(&nick)
	adminSetCookie(w, token, a.cfg.SessionDays)
	a.adminWriteAudit(r.Context(), adminSession{ID: uid, Account: stringArg(body, "account"), Nick: nick},
		"admin.bootstrap", "user", uid, nil)
	writeJSON(w, http.StatusOK, map[string]any{
		"ok":      true,
		"token":   token,
		"uid":     uid,
		"account": result["profile"],
		"nick":    nick,
	})
}

func (a *App) adminLogout(w http.ResponseWriter, r *http.Request, s adminSession) {
	if cookie, err := r.Cookie(adminCookieName); err == nil && cookie.Value != "" {
		_, _ = a.db.Exec(r.Context(), `DELETE FROM sessions WHERE token_hash = $1`, hashToken(cookie.Value))
	}
	http.SetCookie(w, &http.Cookie{
		Name:     adminCookieName,
		Value:    "",
		Path:     "/admin",
		HttpOnly: true,
		MaxAge:   -1,
	})
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

func (a *App) adminMe(w http.ResponseWriter, r *http.Request, s adminSession) {
	writeJSON(w, http.StatusOK, map[string]any{
		"ok":      true,
		"id":      s.ID,
		"account": s.Account,
		"nick":    s.Nick,
	})
}

// adminMedia 让管理员在后台内查看认证证件等私密媒体，不暴露公开直链。
func (a *App) adminMedia(w http.ResponseWriter, r *http.Request, s adminSession) {
	id := strings.TrimSpace(chi.URLParam(r, "id"))
	if id == "" || strings.Contains(id, "..") {
		http.NotFound(w, r)
		return
	}
	var stored, ext, mime string
	if err := a.db.QueryRow(r.Context(),
		`SELECT path, ext, mime FROM media_files WHERE id = $1`, id,
	).Scan(&stored, &ext, &mime); err != nil {
		http.NotFound(w, r)
		return
	}
	name := filepath.Base(stored)
	if name == "" || name == "." || name == string(filepath.Separator) || strings.Contains(name, "..") {
		http.NotFound(w, r)
		return
	}
	file, err := os.Open(filepath.Join(a.cfg.MediaDir, name))
	if err != nil {
		http.NotFound(w, r)
		return
	}
	defer file.Close()
	info, err := file.Stat()
	if err != nil || info.IsDir() {
		http.NotFound(w, r)
		return
	}
	contentType := mediaContentTypes[strings.ToLower(strings.TrimPrefix(ext, "."))]
	if contentType == "" {
		contentType = mime
	}
	if contentType == "" {
		contentType = "application/octet-stream"
	}
	w.Header().Set("Content-Type", contentType)
	w.Header().Set("X-Content-Type-Options", "nosniff")
	w.Header().Set("Cache-Control", "private, no-store")
	w.Header().Set("Content-Disposition", "inline")
	http.ServeContent(w, r, name, info.ModTime(), file)
}

// ---------------------------------------------------------------- 静态资源

var adminAssetTypes = map[string]string{
	".html": "text/html; charset=utf-8",
	".css":  "text/css; charset=utf-8",
	".js":   "application/javascript; charset=utf-8",
	".svg":  "image/svg+xml",
	".png":  "image/png",
	".ico":  "image/x-icon",
}

func (a *App) adminAsset(w http.ResponseWriter, r *http.Request) {
	sub, err := fs.Sub(adminWebFS, "adminweb")
	if err != nil {
		http.NotFound(w, r)
		return
	}
	rel := strings.TrimPrefix(r.URL.Path, "/admin")
	rel = strings.TrimPrefix(rel, "/")
	if rel == "" {
		rel = "index.html"
	}
	clean := path.Clean(rel)
	if strings.HasPrefix(clean, "..") {
		http.NotFound(w, r)
		return
	}
	data, err := fs.ReadFile(sub, clean)
	if err != nil {
		// 深链接统一回落到单页入口。
		data, err = fs.ReadFile(sub, "index.html")
		if err != nil {
			http.NotFound(w, r)
			return
		}
		clean = "index.html"
	}
	contentType := adminAssetTypes[strings.ToLower(path.Ext(clean))]
	if contentType == "" {
		contentType = "application/octet-stream"
	}
	w.Header().Set("Content-Type", contentType)
	w.Header().Set("X-Content-Type-Options", "nosniff")
	if clean == "index.html" {
		w.Header().Set("Cache-Control", "no-store")
	} else {
		w.Header().Set("Cache-Control", "public, max-age=300")
	}
	_, _ = w.Write(data)
}

// ---------------------------------------------------------------- 工具

func readAdminBody(w http.ResponseWriter, r *http.Request) (map[string]any, bool) {
	body := map[string]any{}
	dec := json.NewDecoder(http.MaxBytesReader(w, r.Body, 1<<20))
	dec.UseNumber()
	if err := dec.Decode(&body); err != nil {
		// 允许空请求体，例如仅靠路径参数的动作。
		if errors.Is(err, context.Canceled) {
			writeAPIError(w, http.StatusBadRequest, "BAD_JSON", "请求体不是合法 JSON")
			return nil, false
		}
		body = map[string]any{}
	}
	return body, true
}

func (a *App) adminWriteAudit(ctx context.Context, s adminSession, action, targetType, targetID string, detail map[string]any) {
	if detail == nil {
		detail = map[string]any{}
	}
	if _, err := a.db.Exec(ctx, `
		INSERT INTO admin_audit_logs (id, admin_uid, action, target_type, target_id, detail, created_at)
		VALUES ($1, $2, $3, $4, $5, $6, $7)
	`, newID("aud"), s.ID, action, targetType, targetID, string(mustJSON(detail)), nowMillis()); err != nil {
		slogAdmin("audit "+action, err)
	}
}

func pageArgs(r *http.Request) (int, int, int) {
	page, _ := strconv.Atoi(r.URL.Query().Get("page"))
	if page < 1 {
		page = 1
	}
	size, _ := strconv.Atoi(r.URL.Query().Get("size"))
	if size <= 0 || size > 100 {
		size = 20
	}
	return page, size, (page - 1) * size
}

func dayKey(millis int64) string {
	return time.UnixMilli(millis).Format("2006-01-02")
}

// ---------------------------------------------------------------- 概览

func (a *App) adminOverview(w http.ResponseWriter, r *http.Request, s adminSession) {
	ctx := r.Context()
	now := nowMillis()
	todayStart := time.Now().Truncate(24 * time.Hour).UnixMilli()
	dayAgo := now - 24*3600*1000
	weekAgo := now - 7*24*3600*1000

	var usersTotal, usersToday, usersWeek int
	var postsTotal, postsToday, postsPending int
	var commentsTotal int
	var reportsOpen, identityPending, schoolPending int
	var canteens, dishes, reviews int
	var mediaFiles int
	var mediaBytes, aiToday int64

	err := a.db.QueryRow(ctx, `
		SELECT
			(SELECT COUNT(*) FROM users),
			(SELECT COUNT(*) FROM users WHERE created_at >= $1),
			(SELECT COUNT(*) FROM users WHERE created_at >= $2),
			(SELECT COUNT(*) FROM posts WHERE deleted = FALSE),
			(SELECT COUNT(*) FROM posts WHERE deleted = FALSE AND created_at >= $1),
			(SELECT COUNT(*) FROM posts WHERE deleted = FALSE AND review_status = 'pending'),
			(SELECT COUNT(*) FROM comments WHERE deleted = FALSE),
			(SELECT COUNT(*) FROM reports WHERE status = 'open'),
			(SELECT COUNT(*) FROM identity_verifications WHERE status = 'pending'),
			(SELECT COUNT(*) FROM school_requests WHERE status = 'pending'),
			(SELECT COUNT(*) FROM canteens WHERE deleted = FALSE),
			(SELECT COUNT(*) FROM dishes WHERE deleted = FALSE),
			(SELECT COUNT(*) FROM dish_reviews),
			(SELECT COUNT(*) FROM media_files),
			(SELECT COALESCE(SUM(size_bytes), 0) FROM media_files),
			(SELECT COALESCE(SUM(count), 0) FROM ai_usage WHERE day = $3)
	`, todayStart, weekAgo, dayKey(now)).Scan(
		&usersTotal, &usersToday, &usersWeek,
		&postsTotal, &postsToday, &postsPending,
		&commentsTotal,
		&reportsOpen, &identityPending, &schoolPending,
		&canteens, &dishes, &reviews,
		&mediaFiles, &mediaBytes, &aiToday,
	)
	if err != nil {
		slogAdmin("overview", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "统计失败")
		return
	}

	series := a.adminSeries(ctx, dayAgo)

	writeJSON(w, http.StatusOK, map[string]any{
		"ok": true,
		"counters": map[string]any{
			"usersTotal":      usersTotal,
			"usersToday":      usersToday,
			"usersWeek":       usersWeek,
			"postsTotal":      postsTotal,
			"postsToday":      postsToday,
			"postsPending":    postsPending,
			"commentsTotal":   commentsTotal,
			"reportsOpen":     reportsOpen,
			"identityPending": identityPending,
			"schoolPending":   schoolPending,
			"canteens":        canteens,
			"dishes":          dishes,
			"reviews":         reviews,
			"mediaFiles":      mediaFiles,
			"mediaBytes":      mediaBytes,
			"aiToday":         aiToday,
		},
		"series": series,
		"now":    now,
	})
}

// adminSeries 返回最近 7 天（含今天）的新增用户 / 帖子 / 举报数，缺的天补 0。
func (a *App) adminSeries(ctx context.Context, since int64) []map[string]any {
	type bucket struct {
		users, posts, reports int
	}
	counts := map[string]*bucket{}
	load := func(query string, assign func(*bucket, int)) error {
		rows, err := a.db.Query(ctx, query, since)
		if err != nil {
			return err
		}
		defer rows.Close()
		for rows.Next() {
			var day string
			var n int
			if err := rows.Scan(&day, &n); err != nil {
				return err
			}
			b, ok := counts[day]
			if !ok {
				b = &bucket{}
				counts[day] = b
			}
			assign(b, n)
		}
		return rows.Err()
	}
	dayExpr := `to_char(to_timestamp(created_at / 1000.0), 'YYYY-MM-DD')`
	if err := load(`SELECT `+dayExpr+` AS day, COUNT(*) FROM users WHERE created_at >= $1 GROUP BY day`, func(b *bucket, n int) { b.users = n }); err != nil {
		slogAdmin("series users", err)
	}
	if err := load(`SELECT `+dayExpr+` AS day, COUNT(*) FROM posts WHERE created_at >= $1 GROUP BY day`, func(b *bucket, n int) { b.posts = n }); err != nil {
		slogAdmin("series posts", err)
	}
	if err := load(`SELECT `+dayExpr+` AS day, COUNT(*) FROM reports WHERE created_at >= $1 GROUP BY day`, func(b *bucket, n int) { b.reports = n }); err != nil {
		slogAdmin("series reports", err)
	}

	out := make([]map[string]any, 0, 7)
	base := time.Now().AddDate(0, 0, -6)
	for i := 0; i < 7; i++ {
		day := base.AddDate(0, 0, i).Format("2006-01-02")
		b := counts[day]
		if b == nil {
			b = &bucket{}
		}
		out = append(out, map[string]any{
			"day":     day[5:],
			"users":   b.users,
			"posts":   b.posts,
			"reports": b.reports,
		})
	}
	return out
}

// ---------------------------------------------------------------- 用户

func (a *App) adminUsers(w http.ResponseWriter, r *http.Request, s adminSession) {
	page, size, offset := pageArgs(r)
	q := strings.TrimSpace(r.URL.Query().Get("q"))
	filter := strings.TrimSpace(r.URL.Query().Get("filter"))
	if filter == "" {
		filter = "all"
	}
	now := nowMillis()

	rows, err := a.db.Query(r.Context(), `
		SELECT u.id, u.account, u.nick_name, u.credit_score, u.banned_until, u.is_admin,
		       COALESCE(u.ban_reason, ''), COALESCE(s.name, ''), u.identity_status, u.identity_verified,
		       u.created_at, u.last_seen_at
		FROM users u
		LEFT JOIN schools s ON s.id = u.school_id
		WHERE ($1 = '' OR u.account ILIKE '%' || $1 || '%' OR u.nick_name ILIKE '%' || $1 || '%' OR u.id = $1)
		  AND (
		    $2 = 'all'
		    OR ($2 = 'banned' AND u.banned_until > $3)
		    OR ($2 = 'admin' AND u.is_admin)
		    OR ($2 = 'unverified' AND u.identity_verified = FALSE)
		  )
		ORDER BY u.created_at DESC
		LIMIT $4 OFFSET $5
	`, q, filter, now, size, offset)
	if err != nil {
		slogAdmin("users", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "查询用户失败")
		return
	}
	defer rows.Close()

	items := []map[string]any{}
	for rows.Next() {
		var id, account, nick, banReason, school, identityStatus string
		var credit int
		var bannedUntil, createdAt, lastSeen int64
		var isAdmin, identityVerified bool
		if err := rows.Scan(&id, &account, &nick, &credit, &bannedUntil, &isAdmin,
			&banReason, &school, &identityStatus, &identityVerified, &createdAt, &lastSeen); err != nil {
			slogAdmin("scan users", err)
			break
		}
		items = append(items, map[string]any{
			"id":               id,
			"account":          account,
			"nickName":         nick,
			"creditScore":      credit,
			"bannedUntil":      bannedUntil,
			"banned":           bannedUntil > now,
			"banReason":        banReason,
			"isAdmin":          isAdmin,
			"school":           school,
			"identityStatus":   identityStatus,
			"identityVerified": identityVerified,
			"createdAt":        createdAt,
			"lastSeenAt":       lastSeen,
		})
	}

	var total int
	_ = a.db.QueryRow(r.Context(), `
		SELECT COUNT(*) FROM users u
		WHERE ($1 = '' OR u.account ILIKE '%' || $1 || '%' OR u.nick_name ILIKE '%' || $1 || '%' OR u.id = $1)
		  AND (
		    $2 = 'all'
		    OR ($2 = 'banned' AND u.banned_until > $3)
		    OR ($2 = 'admin' AND u.is_admin)
		    OR ($2 = 'unverified' AND u.identity_verified = FALSE)
		  )
	`, q, filter, now).Scan(&total)

	writeJSON(w, http.StatusOK, map[string]any{
		"ok": true, "items": items, "total": total, "page": page, "size": size,
	})
}

func (a *App) adminBanUser(w http.ResponseWriter, r *http.Request, s adminSession) {
	body, ok := readAdminBody(w, r)
	if !ok {
		return
	}
	id := chi.URLParam(r, "id")
	days := int64Arg(body, "days")
	if days <= 0 {
		days = 7
	}
	if days > 3650 {
		days = 3650
	}
	reason := truncate(strings.TrimSpace(stringArg(body, "reason")), 200)
	until := nowMillis() + days*24*3600*1000
	tag, err := a.db.Exec(r.Context(),
		`UPDATE users SET banned_until = $1, ban_reason = $2, updated_at = $3 WHERE id = $4`,
		until, reason, nowMillis(), id)
	if err != nil {
		slogAdmin("ban user", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "封禁失败")
		return
	}
	if tag.RowsAffected() == 0 {
		writeAPIError(w, http.StatusNotFound, "NOT_FOUND", "用户不存在")
		return
	}
	// 封禁同时踢掉该用户的全部会话。
	_, _ = a.db.Exec(r.Context(), `DELETE FROM sessions WHERE user_id = $1`, id)
	a.adminWriteAudit(r.Context(), s, "user.ban", "user", id, map[string]any{"days": days, "reason": reason})
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "bannedUntil": until})
}

func (a *App) adminUnbanUser(w http.ResponseWriter, r *http.Request, s adminSession) {
	id := chi.URLParam(r, "id")
	tag, err := a.db.Exec(r.Context(),
		`UPDATE users SET banned_until = 0, ban_reason = '', updated_at = $1 WHERE id = $2`,
		nowMillis(), id)
	if err != nil {
		slogAdmin("unban user", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "解封失败")
		return
	}
	if tag.RowsAffected() == 0 {
		writeAPIError(w, http.StatusNotFound, "NOT_FOUND", "用户不存在")
		return
	}
	a.adminWriteAudit(r.Context(), s, "user.unban", "user", id, nil)
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

// ---------------------------------------------------------------- 内容

func (a *App) adminPosts(w http.ResponseWriter, r *http.Request, s adminSession) {
	page, size, offset := pageArgs(r)
	q := strings.TrimSpace(r.URL.Query().Get("q"))
	status := strings.TrimSpace(r.URL.Query().Get("status"))
	if status == "" {
		status = "all"
	}

	rows, err := a.db.Query(r.Context(), `
		SELECT p.id, p.author_uid, COALESCE(u.nick_name, ''), p.text, p.category,
		       p.review_status, p.review_reason, p.pinned, p.featured, p.deleted,
		       p.like_count, p.comment_count, p.created_at,
		       COALESCE(jsonb_array_length(p.images), 0)
		FROM posts p
		LEFT JOIN users u ON u.id = p.author_uid
		WHERE ($1 = '' OR p.text ILIKE '%' || $1 || '%' OR p.id = $1)
		  AND (
		    $2 = 'all'
		    OR ($2 = 'pending' AND p.review_status = 'pending')
		    OR ($2 = 'removed' AND (p.deleted = TRUE OR p.review_status = 'rejected'))
		    OR ($2 = 'pinned' AND p.pinned = TRUE)
		    OR ($2 = 'featured' AND p.featured = TRUE)
		  )
		ORDER BY p.created_at DESC
		LIMIT $3 OFFSET $4
	`, q, status, size, offset)
	if err != nil {
		slogAdmin("posts", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "查询内容失败")
		return
	}
	defer rows.Close()

	items := []map[string]any{}
	for rows.Next() {
		var id, author, nick, text, category, reviewStatus, reviewReason string
		var pinned, featured, deleted bool
		var likes, comments, images int
		var createdAt int64
		if err := rows.Scan(&id, &author, &nick, &text, &category, &reviewStatus, &reviewReason,
			&pinned, &featured, &deleted, &likes, &comments, &createdAt, &images); err != nil {
			slogAdmin("scan posts", err)
			break
		}
		items = append(items, map[string]any{
			"id":           id,
			"authorUid":    author,
			"authorName":   nick,
			"text":         truncate(text, 220),
			"category":     category,
			"reviewStatus": reviewStatus,
			"reviewReason": reviewReason,
			"pinned":       pinned,
			"featured":     featured,
			"deleted":      deleted,
			"likeCount":    likes,
			"commentCount": comments,
			"imageCount":   images,
			"createdAt":    createdAt,
		})
	}

	var total int
	_ = a.db.QueryRow(r.Context(), `
		SELECT COUNT(*) FROM posts p
		WHERE ($1 = '' OR p.text ILIKE '%' || $1 || '%' OR p.id = $1)
		  AND (
		    $2 = 'all'
		    OR ($2 = 'pending' AND p.review_status = 'pending')
		    OR ($2 = 'removed' AND (p.deleted = TRUE OR p.review_status = 'rejected'))
		    OR ($2 = 'pinned' AND p.pinned = TRUE)
		    OR ($2 = 'featured' AND p.featured = TRUE)
		  )
	`, q, status).Scan(&total)

	writeJSON(w, http.StatusOK, map[string]any{
		"ok": true, "items": items, "total": total, "page": page, "size": size,
	})
}

func (a *App) adminPostAction(w http.ResponseWriter, r *http.Request, s adminSession) {
	body, ok := readAdminBody(w, r)
	if !ok {
		return
	}
	id := chi.URLParam(r, "id")
	action := strings.TrimSpace(stringArg(body, "action"))
	reason := truncate(strings.TrimSpace(stringArg(body, "reason")), 200)
	now := nowMillis()

	var query string
	switch action {
	case "approve":
		query = `UPDATE posts SET review_status = 'approved', review_reason = '', updated_at = $1 WHERE id = $2`
	case "reject":
		query = `UPDATE posts SET review_status = 'rejected', review_reason = $1, updated_at = $3 WHERE id = $2`
	case "delete":
		query = `UPDATE posts SET deleted = TRUE, review_reason = $1, updated_at = $3 WHERE id = $2`
	case "restore":
		query = `UPDATE posts SET deleted = FALSE, review_status = 'approved', review_reason = '', updated_at = $1 WHERE id = $2`
	case "pin":
		query = `UPDATE posts SET pinned = TRUE, updated_at = $1 WHERE id = $2`
	case "unpin":
		query = `UPDATE posts SET pinned = FALSE, updated_at = $1 WHERE id = $2`
	case "feature":
		query = `UPDATE posts SET featured = TRUE, updated_at = $1 WHERE id = $2`
	case "unfeature":
		query = `UPDATE posts SET featured = FALSE, updated_at = $1 WHERE id = $2`
	default:
		writeAPIError(w, http.StatusBadRequest, "BAD_ACTION", "不支持的操作")
		return
	}

	var tag interface{ RowsAffected() int64 }
	var err error
	if action == "reject" || action == "delete" {
		tag, err = a.db.Exec(r.Context(), query, reason, id, now)
	} else {
		tag, err = a.db.Exec(r.Context(), query, now, id)
	}
	if err != nil {
		slogAdmin("post action", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "操作失败")
		return
	}
	if tag.RowsAffected() == 0 {
		writeAPIError(w, http.StatusNotFound, "NOT_FOUND", "内容不存在")
		return
	}
	a.adminWriteAudit(r.Context(), s, "post."+action, "post", id, map[string]any{"reason": reason})
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

// ---------------------------------------------------------------- 举报

func (a *App) adminReports(w http.ResponseWriter, r *http.Request, s adminSession) {
	page, size, offset := pageArgs(r)
	status := strings.TrimSpace(r.URL.Query().Get("status"))
	if status == "" {
		status = "open"
	}
	targetType := strings.TrimSpace(r.URL.Query().Get("type"))

	rows, err := a.db.Query(r.Context(), `
		SELECT r.id, r.target_type, r.target_id, r.target_uid, r.reason, r.detail,
		       r.status, r.handling, r.created_at, COALESCE(u.nick_name, '')
		FROM reports r
		LEFT JOIN users u ON u.id = r.reporter_uid
		WHERE ($1 = 'all' OR r.status = $1)
		  AND ($2 = '' OR r.target_type = $2)
		ORDER BY r.created_at DESC
		LIMIT $3 OFFSET $4
	`, status, targetType, size, offset)
	if err != nil {
		slogAdmin("reports", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "查询举报失败")
		return
	}
	defer rows.Close()

	items := []map[string]any{}
	for rows.Next() {
		var id, targetTypeValue, targetID, targetUID, reason, detail, statusValue, handling, reporter string
		var createdAt int64
		if err := rows.Scan(&id, &targetTypeValue, &targetID, &targetUID, &reason, &detail,
			&statusValue, &handling, &createdAt, &reporter); err != nil {
			slogAdmin("scan reports", err)
			break
		}
		items = append(items, map[string]any{
			"id":         id,
			"targetType": targetTypeValue,
			"targetId":   targetID,
			"targetUid":  targetUID,
			"reason":     reason,
			"detail":     truncate(detail, 200),
			"status":     statusValue,
			"handling":   handling,
			"reporter":   reporter,
			"createdAt":  createdAt,
		})
	}

	var total int
	_ = a.db.QueryRow(r.Context(), `
		SELECT COUNT(*) FROM reports
		WHERE ($1 = 'all' OR status = $1) AND ($2 = '' OR target_type = $2)
	`, status, targetType).Scan(&total)

	writeJSON(w, http.StatusOK, map[string]any{
		"ok": true, "items": items, "total": total, "page": page, "size": size,
	})
}

func (a *App) adminHandleReport(w http.ResponseWriter, r *http.Request, s adminSession) {
	body, ok := readAdminBody(w, r)
	if !ok {
		return
	}
	id := chi.URLParam(r, "id")
	action := strings.TrimSpace(stringArg(body, "action"))
	if action == "" {
		action = "resolve"
	}
	note := truncate(strings.TrimSpace(stringArg(body, "note")), 200)
	takeDown := boolArg(body, "takeDown")
	now := nowMillis()

	var targetType, targetID string
	if err := a.db.QueryRow(r.Context(),
		`SELECT target_type, target_id FROM reports WHERE id = $1`, id,
	).Scan(&targetType, &targetID); err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			writeAPIError(w, http.StatusNotFound, "NOT_FOUND", "举报不存在")
			return
		}
		slogAdmin("load report", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "查询失败")
		return
	}

	status := "resolved"
	if action == "dismiss" {
		status = "dismissed"
	}
	if _, err := a.db.Exec(r.Context(), `
		UPDATE reports SET status = $1, handling = $2, handled_at = $3 WHERE id = $4
	`, status, note, now, id); err != nil {
		slogAdmin("handle report", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "处理失败")
		return
	}

	if takeDown && targetID != "" {
		switch targetType {
		case "post":
			_, _ = a.db.Exec(r.Context(),
				`UPDATE posts SET deleted = TRUE, review_reason = $1, updated_at = $2 WHERE id = $3`,
				note, now, targetID)
		case "comment":
			_, _ = a.db.Exec(r.Context(),
				`UPDATE comments SET deleted = TRUE WHERE id = $1`, targetID)
		case "dish":
			_, _ = a.db.Exec(r.Context(),
				`UPDATE dishes SET status = 'hidden' WHERE id = $1`, targetID)
		case "group":
			_, _ = a.db.Exec(r.Context(),
				`UPDATE conversations SET discoverable = FALSE, updated_at = $1 WHERE id = $2`,
				now, targetID)
		}
	}

	a.adminWriteAudit(r.Context(), s, "report."+status, targetType, targetID,
		map[string]any{"reportId": id, "note": note, "takeDown": takeDown})
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

// ---------------------------------------------------------------- 认证审核

func (a *App) adminIdentity(w http.ResponseWriter, r *http.Request, s adminSession) {
	page, size, offset := pageArgs(r)
	status := strings.TrimSpace(r.URL.Query().Get("status"))
	if status == "" {
		status = "pending"
	}

	rows, err := a.db.Query(r.Context(), `
		SELECT v.id, v.user_id, COALESCE(u.nick_name, ''), COALESCE(u.account, ''),
		       v.school_id, COALESCE(sc.name, ''), v.real_name, v.student_no, v.department,
		       v.campus_role, v.enroll_year, v.photo_file_id, v.status, v.review_reason, v.created_at
		FROM identity_verifications v
		LEFT JOIN users u ON u.id = v.user_id
		LEFT JOIN schools sc ON sc.id = v.school_id
		WHERE ($1 = 'all' OR v.status = $1)
		ORDER BY v.created_at DESC
		LIMIT $2 OFFSET $3
	`, status, size, offset)
	if err != nil {
		slogAdmin("identity", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "查询认证失败")
		return
	}
	defer rows.Close()

	items := []map[string]any{}
	for rows.Next() {
		var id, userID, nick, account, schoolID, schoolName, realName, studentNo, department, role, photo, statusValue, reason string
		var enrollYear int
		var createdAt int64
		if err := rows.Scan(&id, &userID, &nick, &account, &schoolID, &schoolName, &realName,
			&studentNo, &department, &role, &enrollYear, &photo, &statusValue, &reason, &createdAt); err != nil {
			slogAdmin("scan identity", err)
			break
		}
		photoURL := ""
		if photo != "" {
			if mediaID := mediaIDFromURL(photo); mediaID != "" {
				photoURL = "/admin/api/media/" + mediaID
			}
		}
		items = append(items, map[string]any{
			"id":          id,
			"userId":      userID,
			"nickName":    nick,
			"account":     account,
			"schoolName":  schoolName,
			"realName":    realName,
			"studentNo":   studentNo,
			"department":  department,
			"campusRole":  role,
			"enrollYear":  enrollYear,
			"photoFileId": photo,
			"photoUrl":    photoURL,
			"status":      statusValue,
			"reason":      reason,
			"createdAt":   createdAt,
		})
	}

	writeJSON(w, http.StatusOK, map[string]any{
		"ok": true, "items": items, "page": page, "size": size,
	})
}

func (a *App) adminReviewIdentity(w http.ResponseWriter, r *http.Request, s adminSession) {
	body, ok := readAdminBody(w, r)
	if !ok {
		return
	}
	id := chi.URLParam(r, "id")
	approve := boolArg(body, "approve")
	reason := truncate(strings.TrimSpace(stringArg(body, "reason")), 200)
	now := nowMillis()

	var userID, schoolID, studentNo, department, currentStatus string
	if err := a.db.QueryRow(r.Context(),
		`SELECT user_id, school_id, student_no, department, status
		 FROM identity_verifications WHERE id = $1`, id,
	).Scan(&userID, &schoolID, &studentNo, &department, &currentStatus); err != nil {
		writeAPIError(w, http.StatusNotFound, "NOT_FOUND", "记录不存在")
		return
	}
	if currentStatus != "pending" {
		writeAPIError(w, http.StatusBadRequest, "DONE", "这条认证已经处理过了")
		return
	}
	if approve {
		var duplicate bool
		_ = a.db.QueryRow(r.Context(), `
			SELECT EXISTS(
				SELECT 1 FROM identity_verifications
				WHERE school_id = $1 AND LOWER(student_no) = LOWER($2)
				  AND status = 'approved' AND id <> $3
			)
		`, schoolID, studentNo, id).Scan(&duplicate)
		if duplicate {
			writeAPIError(w, http.StatusConflict, "DUPLICATE_ID", "该证件已被其他账号认证")
			return
		}
	}

	status := "rejected"
	if approve {
		status = "approved"
	}

	tx, err := a.db.Begin(r.Context())
	if err != nil {
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "操作失败")
		return
	}
	defer func() { _ = tx.Rollback(r.Context()) }()

	if _, err := tx.Exec(r.Context(), `
		UPDATE identity_verifications
		SET status = $1, review_reason = $2, reviewed_by = $3, reviewed_at = $4, updated_at = $4
		WHERE id = $5
	`, status, reason, s.ID, now, id); err != nil {
		slogAdmin("review identity", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "审核失败")
		return
	}
	if approve {
		if _, err := tx.Exec(r.Context(), `
			UPDATE users
			SET identity_status = 'approved', identity_verified = TRUE, school_verified = TRUE,
			    department = CASE WHEN department = '' THEN $1 ELSE department END,
			    updated_at = $2
			WHERE id = $3
		`, department, now, userID); err != nil {
			slogAdmin("review identity user", err)
			writeAPIError(w, http.StatusInternalServerError, "SERVER", "审核失败")
			return
		}
	} else {
		if _, err := tx.Exec(r.Context(), `
			UPDATE users
			SET identity_status = 'rejected', identity_verified = FALSE,
			    school_verified = FALSE, updated_at = $1
			WHERE id = $2
		`, now, userID); err != nil {
			slogAdmin("review identity user", err)
			writeAPIError(w, http.StatusInternalServerError, "SERVER", "审核失败")
			return
		}
	}
	if err := tx.Commit(r.Context()); err != nil {
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "审核失败")
		return
	}

	a.adminWriteAudit(r.Context(), s, "identity."+status, "identity", id,
		map[string]any{"userId": userID, "reason": reason})
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

// ---------------------------------------------------------------- 学校申请

func (a *App) adminSchoolRequests(w http.ResponseWriter, r *http.Request, s adminSession) {
	page, size, offset := pageArgs(r)
	status := strings.TrimSpace(r.URL.Query().Get("status"))
	if status == "" {
		status = "pending"
	}

	rows, err := a.db.Query(r.Context(), `
		SELECT q.id, q.requester_uid, COALESCE(u.nick_name, ''), q.name, q.city, q.note,
		       q.status, q.created_at
		FROM school_requests q
		LEFT JOIN users u ON u.id = q.requester_uid
		WHERE ($1 = 'all' OR q.status = $1)
		ORDER BY q.created_at DESC
		LIMIT $2 OFFSET $3
	`, status, size, offset)
	if err != nil {
		slogAdmin("school requests", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "查询失败")
		return
	}
	defer rows.Close()

	items := []map[string]any{}
	for rows.Next() {
		var id, requester, nick, name, city, note, statusValue string
		var createdAt int64
		if err := rows.Scan(&id, &requester, &nick, &name, &city, &note, &statusValue, &createdAt); err != nil {
			slogAdmin("scan school requests", err)
			break
		}
		items = append(items, map[string]any{
			"id":         id,
			"requester":  requester,
			"nickName":   nick,
			"name":       name,
			"city":       city,
			"note":       note,
			"status":     statusValue,
			"createdAt":  createdAt,
		})
	}

	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "items": items, "page": page, "size": size})
}

func (a *App) adminResolveSchoolRequest(w http.ResponseWriter, r *http.Request, s adminSession) {
	body, ok := readAdminBody(w, r)
	if !ok {
		return
	}
	id := chi.URLParam(r, "id")
	approve := boolArg(body, "approve")
	note := truncate(strings.TrimSpace(stringArg(body, "note")), 200)
	now := nowMillis()

	var name, city, status string
	if err := a.db.QueryRow(r.Context(),
		`SELECT name, city, status FROM school_requests WHERE id = $1`, id,
	).Scan(&name, &city, &status); err != nil {
		writeAPIError(w, http.StatusNotFound, "NOT_FOUND", "申请不存在")
		return
	}
	if status != "pending" {
		writeAPIError(w, http.StatusBadRequest, "DONE", "这条申请已经处理过了")
		return
	}

	tx, err := a.db.Begin(r.Context())
	if err != nil {
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "操作失败")
		return
	}
	defer func() { _ = tx.Rollback(r.Context()) }()

	newStatus := "rejected"
	if approve {
		newStatus = "approved"
		if _, err := tx.Exec(r.Context(), `
			INSERT INTO schools (id, name, short_name, city, domains, status, sort, created_at)
			VALUES ($1, $2, '', $3, '[]'::jsonb, 'active', 0, $4)
			ON CONFLICT DO NOTHING
		`, newID("school"), name, city, now); err != nil {
			slogAdmin("create school", err)
			writeAPIError(w, http.StatusInternalServerError, "SERVER", "创建学校失败")
			return
		}
	}
	if _, err := tx.Exec(r.Context(), `
		UPDATE school_requests SET status = $1, resolved_at = $2, resolved_by = $3 WHERE id = $4
	`, newStatus, now, s.ID, id); err != nil {
		slogAdmin("resolve school request", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "处理失败")
		return
	}
	if err := tx.Commit(r.Context()); err != nil {
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "处理失败")
		return
	}

	a.adminWriteAudit(r.Context(), s, "school_request."+newStatus, "school_request", id,
		map[string]any{"name": name, "note": note})
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

// ---------------------------------------------------------------- 食堂

func (a *App) adminDishes(w http.ResponseWriter, r *http.Request, s adminSession) {
	page, size, offset := pageArgs(r)
	q := strings.TrimSpace(r.URL.Query().Get("q"))
	status := strings.TrimSpace(r.URL.Query().Get("status"))
	if status == "" {
		status = "all"
	}

	rows, err := a.db.Query(r.Context(), `
		SELECT d.id, d.name, COALESCE(c.name, ''), d.floor, d.stall, d.price_cents,
		       d.rating_sum, d.rating_count, d.photo_count, d.report_count,
		       d.status, d.deleted, d.created_at
		FROM dishes d
		LEFT JOIN canteens c ON c.id = d.canteen_id
		WHERE ($1 = '' OR d.name ILIKE '%' || $1 || '%')
		  AND ($2 = 'all' OR d.status = $2)
		ORDER BY d.created_at DESC
		LIMIT $3 OFFSET $4
	`, q, status, size, offset)
	if err != nil {
		slogAdmin("dishes", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "查询菜品失败")
		return
	}
	defer rows.Close()

	items := []map[string]any{}
	for rows.Next() {
		var id, name, canteen, floor, stall, statusValue string
		var priceCents, ratingSum int64
		var ratingCount, photoCount, reportCount int
		var deleted bool
		var createdAt int64
		if err := rows.Scan(&id, &name, &canteen, &floor, &stall, &priceCents,
			&ratingSum, &ratingCount, &photoCount, &reportCount,
			&statusValue, &deleted, &createdAt); err != nil {
			slogAdmin("scan dishes", err)
			break
		}
		items = append(items, map[string]any{
			"id":          id,
			"name":        name,
			"canteen":     canteen,
			"floor":       floor,
			"stall":       stall,
			"priceCents":  priceCents,
			"ratingSum":   ratingSum,
			"ratingCount": ratingCount,
			"photoCount":  photoCount,
			"reportCount": reportCount,
			"status":      statusValue,
			"deleted":     deleted,
			"createdAt":   createdAt,
		})
	}

	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "items": items, "page": page, "size": size})
}

func (a *App) adminDishStatus(w http.ResponseWriter, r *http.Request, s adminSession) {
	body, ok := readAdminBody(w, r)
	if !ok {
		return
	}
	id := chi.URLParam(r, "id")
	status := strings.TrimSpace(stringArg(body, "status"))
	if status != "active" && status != "hidden" && status != "deleted" {
		writeAPIError(w, http.StatusBadRequest, "BAD_STATUS", "状态不合法")
		return
	}
	tag, err := a.db.Exec(r.Context(), `
		UPDATE dishes SET status = $1, deleted = $2 WHERE id = $3
	`, status, status == "deleted", id)
	if err != nil {
		slogAdmin("dish status", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "操作失败")
		return
	}
	if tag.RowsAffected() == 0 {
		writeAPIError(w, http.StatusNotFound, "NOT_FOUND", "菜品不存在")
		return
	}
	a.adminWriteAudit(r.Context(), s, "dish."+status, "dish", id, nil)
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

// ---------------------------------------------------------------- 集市

func (a *App) adminMarketItems(w http.ResponseWriter, r *http.Request, s adminSession) {
	page, size, offset := pageArgs(r)
	q := strings.TrimSpace(r.URL.Query().Get("q"))
	status := strings.TrimSpace(r.URL.Query().Get("status"))
	if status == "" {
		status = "all"
	}

	rows, err := a.db.Query(r.Context(), `
		SELECT m.id, m.seller_uid, COALESCE(u.nick_name, ''), m.title, m.price_cents,
		       m.category, m.condition, m.status, m.deleted, m.created_at
		FROM market_items m
		LEFT JOIN users u ON u.id = m.seller_uid
		WHERE ($1 = '' OR m.title ILIKE '%' || $1 || '%')
		  AND ($2 = 'all' OR m.status = $2)
		ORDER BY m.created_at DESC
		LIMIT $3 OFFSET $4
	`, q, status, size, offset)
	if err != nil {
		slogAdmin("market", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "查询商品失败")
		return
	}
	defer rows.Close()

	items := []map[string]any{}
	for rows.Next() {
		var id, seller, nick, title, category, condition, statusValue string
		var priceCents int64
		var deleted bool
		var createdAt int64
		if err := rows.Scan(&id, &seller, &nick, &title, &priceCents, &category,
			&condition, &statusValue, &deleted, &createdAt); err != nil {
			slogAdmin("scan market", err)
			break
		}
		items = append(items, map[string]any{
			"id":        id,
			"seller":    seller,
			"nickName":  nick,
			"title":     title,
			"priceCents": priceCents,
			"category":  category,
			"condition": condition,
			"status":    statusValue,
			"deleted":   deleted,
			"createdAt": createdAt,
		})
	}

	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "items": items, "page": page, "size": size})
}

func (a *App) adminMarketStatus(w http.ResponseWriter, r *http.Request, s adminSession) {
	body, ok := readAdminBody(w, r)
	if !ok {
		return
	}
	id := chi.URLParam(r, "id")
	status := strings.TrimSpace(stringArg(body, "status"))
	if status != "active" && status != "removed" {
		writeAPIError(w, http.StatusBadRequest, "BAD_STATUS", "状态不合法")
		return
	}
	tag, err := a.db.Exec(r.Context(), `
		UPDATE market_items SET status = $1, deleted = $2, updated_at = $3 WHERE id = $4
	`, status, status == "removed", nowMillis(), id)
	if err != nil {
		slogAdmin("market status", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "操作失败")
		return
	}
	if tag.RowsAffected() == 0 {
		writeAPIError(w, http.StatusNotFound, "NOT_FOUND", "商品不存在")
		return
	}
	a.adminWriteAudit(r.Context(), s, "market."+status, "market", id, nil)
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

// ---------------------------------------------------------------- 公告 / 反馈

func (a *App) adminAnnouncements(w http.ResponseWriter, r *http.Request, s adminSession) {
	rows, err := a.db.Query(r.Context(), `
		SELECT id, text, active, created_at FROM announcements ORDER BY created_at DESC LIMIT 40
	`)
	if err != nil {
		slogAdmin("announcements", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "查询失败")
		return
	}
	defer rows.Close()

	items := []map[string]any{}
	for rows.Next() {
		var id, text string
		var active bool
		var createdAt int64
		if err := rows.Scan(&id, &text, &active, &createdAt); err != nil {
			break
		}
		items = append(items, map[string]any{
			"id": id, "text": text, "active": active, "createdAt": createdAt,
		})
	}
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "items": items})
}

func (a *App) adminCreateAnnouncement(w http.ResponseWriter, r *http.Request, s adminSession) {
	body, ok := readAdminBody(w, r)
	if !ok {
		return
	}
	text := truncate(strings.TrimSpace(stringArg(body, "text")), 200)
	if text == "" {
		writeAPIError(w, http.StatusBadRequest, "EMPTY", "公告内容不能为空")
		return
	}
	id := newID("ann")
	now := nowMillis()
	idle := boolArg(body, "active")
	if _, err := a.db.Exec(r.Context(), `
		INSERT INTO announcements (id, text, created_at, active) VALUES ($1, $2, $3, $4)
	`, id, text, now, idle); err != nil {
		slogAdmin("create announcement", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "发布失败")
		return
	}
	a.adminWriteAudit(r.Context(), s, "announcement.create", "announcement", id, map[string]any{"text": text})
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "id": id})
}

func (a *App) adminFeedback(w http.ResponseWriter, r *http.Request, s adminSession) {
	page, size, offset := pageArgs(r)
	rows, err := a.db.Query(r.Context(), `
		SELECT id, user_id, content, contact, created_at
		FROM feedback ORDER BY created_at DESC LIMIT $1 OFFSET $2
	`, size, offset)
	if err != nil {
		slogAdmin("feedback", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "查询失败")
		return
	}
	defer rows.Close()

	items := []map[string]any{}
	for rows.Next() {
		var id, userID, content, contact string
		var createdAt int64
		if err := rows.Scan(&id, &userID, &content, &contact, &createdAt); err != nil {
			break
		}
		items = append(items, map[string]any{
			"id": id, "userId": userID, "content": truncate(content, 300),
			"contact": contact, "createdAt": createdAt,
		})
	}
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "items": items, "page": page, "size": size})
}

// ---------------------------------------------------------------- 审计 / 用量

func (a *App) adminAudit(w http.ResponseWriter, r *http.Request, s adminSession) {
	page, size, offset := pageArgs(r)
	rows, err := a.db.Query(r.Context(), `
		SELECT l.id, l.admin_uid, COALESCE(u.nick_name, ''), l.action, l.target_type,
		       l.target_id, l.detail::text, l.created_at
		FROM admin_audit_logs l
		LEFT JOIN users u ON u.id = l.admin_uid
		ORDER BY l.created_at DESC
		LIMIT $1 OFFSET $2
	`, size, offset)
	if err != nil {
		slogAdmin("audit", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "查询日志失败")
		return
	}
	defer rows.Close()

	items := []map[string]any{}
	for rows.Next() {
		var id, adminUID, nick, action, targetType, targetID, detail string
		var createdAt int64
		if err := rows.Scan(&id, &adminUID, &nick, &action, &targetType, &targetID, &detail, &createdAt); err != nil {
			break
		}
		items = append(items, map[string]any{
			"id": id, "adminUid": adminUID, "adminName": nick, "action": action,
			"targetType": targetType, "targetId": targetID, "detail": truncate(detail, 300),
			"createdAt": createdAt,
		})
	}
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "items": items, "page": page, "size": size})
}

func (a *App) adminUsage(w http.ResponseWriter, r *http.Request, s adminSession) {
	ctx := r.Context()
	var mediaFiles int
	var mediaBytes int64
	var sessions int
	var aiToday int64
	var aiWeek int64
	if err := a.db.QueryRow(ctx, `
		SELECT
			(SELECT COUNT(*) FROM media_files),
			(SELECT COALESCE(SUM(size_bytes), 0) FROM media_files),
			(SELECT COUNT(*) FROM sessions WHERE expires_at > $1),
			(SELECT COALESCE(SUM(count), 0) FROM ai_usage WHERE day = $2),
			(SELECT COALESCE(SUM(count), 0) FROM ai_usage WHERE day >= $3)
	`, nowMillis(), dayKey(nowMillis()), dayKey(nowMillis()-7*24*3600*1000)).Scan(
		&mediaFiles, &mediaBytes, &sessions, &aiToday, &aiWeek,
	); err != nil {
		slogAdmin("usage", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "统计失败")
		return
	}

	rows, err := a.db.Query(ctx, `
		SELECT day, SUM(count) FROM ai_usage
		WHERE day >= $1
		GROUP BY day ORDER BY day
	`, dayKey(nowMillis()-14*24*3600*1000))
	aiSeries := []map[string]any{}
	if err == nil {
		defer rows.Close()
		for rows.Next() {
			var day string
			var count int64
			if err := rows.Scan(&day, &count); err != nil {
				break
			}
			aiSeries = append(aiSeries, map[string]any{"day": day[5:], "count": count})
		}
	}

	type tableCount struct {
		Name  string `json:"name"`
		Count int64  `json:"count"`
	}
	tables := []tableCount{}
	for _, name := range []string{"users", "posts", "comments", "messages", "reports", "dishes"} {
		var n int64
		if err := a.db.QueryRow(ctx, `SELECT COUNT(*) FROM `+name).Scan(&n); err == nil {
			tables = append(tables, tableCount{Name: name, Count: n})
		}
	}

	writeJSON(w, http.StatusOK, map[string]any{
		"ok":         true,
		"mediaFiles": mediaFiles,
		"mediaBytes": mediaBytes,
		"sessions":   sessions,
		"aiToday":    aiToday,
		"aiWeek":     aiWeek,
		"aiSeries":   aiSeries,
		"tables":     tables,
	})
}

func slogAdmin(where string, err error) {
	// 后台自身的报错统一打在这里，避免污染业务日志。
	slog.Error("admin "+where, "error", err)
}

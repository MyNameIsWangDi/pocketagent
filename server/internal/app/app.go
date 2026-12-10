package app

import (
	"context"
	"crypto/hmac"
	"crypto/rand"
	"crypto/sha256"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"log/slog"
	"net/http"
	"os"
	"path/filepath"
	"strconv"
	"strings"
	"sync"
	"time"

	"github.com/go-chi/chi/v5"
	"github.com/go-chi/chi/v5/middleware"
	"github.com/jackc/pgx/v5/pgxpool"
)

type App struct {
	db     *pgxpool.Pool
	cfg    Config
	router http.Handler
}

type apiError struct {
	Reason  string `json:"reason"`
	Message string `json:"message"`
}

func (e *apiError) Error() string {
	return e.Reason + ": " + e.Message
}

type authenticatedUser struct {
	ID          string
	Account     string
	BannedUntil int64
}

func New(ctx context.Context, cfg Config) (*App, error) {
	poolCfg, err := pgxpool.ParseConfig(cfg.DatabaseURL)
	if err != nil {
		return nil, fmt.Errorf("parse database url: %w", err)
	}
	poolCfg.MaxConns = 12
	poolCfg.MinConns = 2
	poolCfg.MaxConnLifetime = 30 * time.Minute
	poolCfg.MaxConnIdleTime = 5 * time.Minute

	pool, err := pgxpool.NewWithConfig(ctx, poolCfg)
	if err != nil {
		return nil, fmt.Errorf("connect database: %w", err)
	}
	pingCtx, cancel := context.WithTimeout(ctx, 8*time.Second)
	defer cancel()
	if err := pool.Ping(pingCtx); err != nil {
		pool.Close()
		return nil, fmt.Errorf("ping database: %w", err)
	}

	a := &App{db: pool, cfg: cfg}
	r := chi.NewRouter()
	r.Use(middleware.RequestID)
	r.Use(middleware.RealIP)
	r.Use(middleware.Recoverer)
	r.Get("/healthz", a.health)
	r.Get("/media/{name}", a.serveMedia)
	r.Put("/media/upload/{id}", a.receiveMedia)
	// AI 网关要推 SSE，不能套 45 秒的整体超时；超时由每条路由自己的 TimeoutMS 控制。
	r.Post("/ai/chat", a.handleAiChat)
	r.Options("/ai/chat", a.preflight)
	r.Group(func(gr chi.Router) {
		gr.Use(middleware.Timeout(45 * time.Second))
		gr.Post("/social", a.handleSocial)
		gr.Options("/social", a.preflight)
		a.mountAdmin(gr)
	})
	a.router = r
	return a, nil
}

func (a *App) DB() *pgxpool.Pool {
	return a.db
}

func (a *App) Router() http.Handler {
	return a.router
}

func (a *App) Close() {
	a.db.Close()
}

func (a *App) health(w http.ResponseWriter, r *http.Request) {
	writeJSON(w, http.StatusOK, map[string]any{
		"ok":     true,
		"status": "ok",
		"time":   time.Now().UnixMilli(),
	})
}

func (a *App) preflight(w http.ResponseWriter, r *http.Request) {
	w.Header().Set("Access-Control-Allow-Origin", "*")
	w.Header().Set("Access-Control-Allow-Headers", "Content-Type, Accept, Authorization")
	w.Header().Set("Access-Control-Allow-Methods", "POST, OPTIONS")
	w.WriteHeader(http.StatusNoContent)
}

func (a *App) handleSocial(w http.ResponseWriter, r *http.Request) {
	w.Header().Set("Access-Control-Allow-Origin", "*")
	w.Header().Set("Content-Type", "application/json; charset=utf-8")

	body := make(map[string]any)
	dec := json.NewDecoder(http.MaxBytesReader(w, r.Body, 2<<20))
	dec.UseNumber()
	if err := dec.Decode(&body); err != nil {
		writeAPIError(w, http.StatusBadRequest, "BAD_JSON", "请求体不是合法 JSON")
		return
	}

	action := strings.TrimSpace(stringArg(body, "action"))
	if action == "" {
		writeAPIError(w, http.StatusBadRequest, "BAD_ACTION", "缺少 action")
		return
	}

	token := strings.TrimSpace(stringArg(body, "token"))
	user, authErr := a.authenticate(r.Context(), token)
	if authErr != nil && requiresAuth(action) {
		writeAPIError(w, http.StatusUnauthorized, "NOT_LOGGED_IN", "登录已失效，请重新登录")
		return
	}

	ctx := &requestContext{
		App:    a,
		Ctx:    r.Context(),
		User:   user,
		Body:   body,
		Token:  token,
		Remote: r.RemoteAddr,
	}

	result, err := ctx.dispatch(r.Context(), action)
	if err != nil {
		var ae *apiError
		if errors.As(err, &ae) {
			writeAPIError(w, http.StatusOK, ae.Reason, ae.Message)
			return
		}
		slog.Error("action failed", "action", action, "error", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "服务暂时不可用")
		return
	}
	if result == nil {
		result = map[string]any{}
	}
	result["ok"] = true
	if _, exists := result["serverTime"]; !exists {
		result["serverTime"] = time.Now().UnixMilli()
	}
	writeJSON(w, http.StatusOK, result)
}

func (a *App) serveMedia(w http.ResponseWriter, r *http.Request) {
	name := filepath.Base(chi.URLParam(r, "name"))
	if name == "" || strings.Contains(name, "..") {
		http.NotFound(w, r)
		return
	}
	for _, ch := range name {
		if !(ch >= 'a' && ch <= 'z' || ch >= 'A' && ch <= 'Z' || ch >= '0' && ch <= '9' || ch == '.' || ch == '_' || ch == '-') {
			http.NotFound(w, r)
			return
		}
	}
	// 私聊 / 群聊里的媒体只能用带过期签名的临时地址访问；
	// 头像、广场图片等公开媒体继续用稳定地址，避免破坏现有分享与缓存。
	if a.mediaIsPrivate(r.Context(), strings.TrimSuffix(name, filepath.Ext(name))) {
		exp, _ := strconv.ParseInt(r.URL.Query().Get("exp"), 10, 64)
		sig := r.URL.Query().Get("sig")
		if exp <= time.Now().Unix() || !hmac.Equal([]byte(sig), []byte(a.mediaSignature(name, exp))) {
			http.Error(w, "forbidden", http.StatusForbidden)
			return
		}
	}
	path := filepath.Join(a.cfg.MediaDir, name)
	file, err := os.Open(path)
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
	// 只对白名单里的图片 / 音视频 / 纯文本按原类型内联返回；
	// 其它扩展（html、svg、js 等）一律强制下载，避免同源脚本执行。
	ext := strings.ToLower(strings.TrimPrefix(filepath.Ext(name), "."))
	w.Header().Set("X-Content-Type-Options", "nosniff")
	if contentType, ok := mediaContentTypes[ext]; ok {
		w.Header().Set("Content-Type", contentType)
		w.Header().Set("Content-Security-Policy", "default-src 'none'; sandbox")
	} else {
		w.Header().Set("Content-Type", "application/octet-stream")
		w.Header().Set("Content-Disposition", "attachment; filename=\""+name+"\"")
	}
	w.Header().Set("Cache-Control", "public, max-age=604800")
	http.ServeContent(w, r, name, info.ModTime(), file)
}

var mediaPrivateCache sync.Map // media id -> bool

func (a *App) mediaIsPrivate(ctx context.Context, mediaID string) bool {
	if mediaID == "" {
		return false
	}
	if cached, ok := mediaPrivateCache.Load(mediaID); ok {
		return cached.(bool)
	}
	var visibility string
	err := a.db.QueryRow(ctx, `SELECT visibility FROM media_files WHERE id = $1`, mediaID).Scan(&visibility)
	private := err == nil && visibility == "private"
	// 只缓存私密结果：公开媒体可能在发送到聊天后变成私密，
	// 缓存 false 会让它绕过签名校验。
	if private {
		mediaPrivateCache.Store(mediaID, true)
	}
	return private
}

// mediaSignature 用服务端密钥给「文件名 + 过期时间」签名，URL 一旦过期立即失效。
func (a *App) mediaSignature(name string, exp int64) string {
	key := a.cfg.MediaSignKey
	if key == "" {
		key = fallbackMediaSignKey()
	}
	mac := hmac.New(sha256.New, []byte(key))
	mac.Write([]byte(name))
	mac.Write([]byte(":"))
	mac.Write([]byte(strconv.FormatInt(exp, 10)))
	return hex.EncodeToString(mac.Sum(nil))
}

var (
	fallbackKeyOnce sync.Once
	fallbackKey     string
)

// 没配置 MEDIA_SIGN_KEY 时用进程内随机密钥兜底：私密媒体仍然可用，
// 只是服务重启后旧链接失效，客户端会重新取一次签名地址。
func fallbackMediaSignKey() string {
	fallbackKeyOnce.Do(func() {
		raw := make([]byte, 32)
		if _, err := rand.Read(raw); err != nil {
			fallbackKey = "pocketagent-media-fallback"
			return
		}
		fallbackKey = hex.EncodeToString(raw)
	})
	return fallbackKey
}

var mediaContentTypes = map[string]string{
	"jpg":  "image/jpeg",
	"jpeg": "image/jpeg",
	"png":  "image/png",
	"gif":  "image/gif",
	"webp": "image/webp",
	"bmp":  "image/bmp",
	"heic": "image/heic",
	"heif": "image/heif",
	"mp4":  "video/mp4",
	"m4v":  "video/x-m4v",
	"webm": "video/webm",
	"mov":  "video/quicktime",
	"mp3":  "audio/mpeg",
	"m4a":  "audio/mp4",
	"aac":  "audio/aac",
	"wav":  "audio/wav",
	"ogg":  "audio/ogg",
	"amr":  "audio/amr",
	"txt":  "text/plain; charset=utf-8",
}

func (a *App) receiveMedia(w http.ResponseWriter, r *http.Request) {
	id := filepath.Base(chi.URLParam(r, "id"))
	if id == "" || strings.Contains(id, "..") {
		http.Error(w, "bad id", http.StatusBadRequest)
		return
	}
	var owner, kind, mime, ext, uploadToken string
	err := a.db.QueryRow(r.Context(),
		`SELECT owner_uid, kind, mime, ext, upload_token FROM media_files WHERE id = $1`, id,
	).Scan(&owner, &kind, &mime, &ext, &uploadToken)
	if err != nil {
		http.Error(w, "not found", http.StatusNotFound)
		return
	}
	if uploadToken == "" || r.URL.Query().Get("token") != uploadToken {
		http.Error(w, "forbidden", http.StatusForbidden)
		return
	}
	if err := os.MkdirAll(a.cfg.MediaDir, 0o755); err != nil {
		http.Error(w, "storage", http.StatusInternalServerError)
		return
	}
	path := filepath.Join(a.cfg.MediaDir, id+"."+ext)
	file, err := os.Create(path)
	if err != nil {
		http.Error(w, "storage", http.StatusInternalServerError)
		return
	}
	defer file.Close()
	written, err := file.ReadFrom(r.Body)
	if err != nil {
		_ = os.Remove(path)
		http.Error(w, "write", http.StatusInternalServerError)
		return
	}
	if _, err := a.db.Exec(r.Context(),
		`UPDATE media_files SET path = $1, size_bytes = $2 WHERE id = $3`,
		path, written, id,
	); err != nil {
		http.Error(w, "db", http.StatusInternalServerError)
		return
	}
	w.WriteHeader(http.StatusOK)
	_, _ = w.Write([]byte(`{"ok":true}`))
}

func requiresAuth(action string) bool {
	switch action {
	case "auth.signup", "auth.register", "auth.login", "auth.rekey":
		return false
	default:
		return true
	}
}

func writeJSON(w http.ResponseWriter, status int, value any) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(value)
}

func writeAPIError(w http.ResponseWriter, status int, reason, message string) {
	writeJSON(w, status, map[string]any{
		"ok":      false,
		"reason":  reason,
		"message": message,
	})
}

func badRequest(reason, message string) error {
	return &apiError{Reason: reason, Message: message}
}


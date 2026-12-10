package app

import (
	"bufio"
	"bytes"
	"context"
	"encoding/json"
	"errors"
	"io"
	"log/slog"
	"net/http"
	"strconv"
	"strings"
	"time"

	"github.com/jackc/pgx/v5"
)

// AI 统一网关：所有 AI 调用都应该走这里，密钥只存在服务端，
// 每次调用落 ai_call_logs 明细并累加 ai_usage_daily，供端上与后台出图。
//
// 客户端有两种模式：
//  1. 平台模式：POST /ai/chat，服务端选模型、注入密钥、转发并计量；
//  2. 自带密钥：端上直连第三方后调 action=ai.report 上报 token（estimated=true）。

var aiFeatures = []struct {
	Code  string
	Label string
}{
	{"chat", "AI 对话"},
	{"bot_reply", "机器人回复"},
	{"title", "标题生成"},
	{"summary", "会话摘要"},
	{"translate", "翻译"},
	{"memory", "记忆整理"},
	{"mini_app", "小程序生成"},
	{"moderation", "内容审核"},
	{"image_prompt", "图像提示词"},
	{"asr", "语音转写"},
	{"other", "其他"},
}

func aiFeatureLabel(code string) string {
	for _, f := range aiFeatures {
		if f.Code == code {
			return f.Label
		}
	}
	return code
}

func aiFeatureValid(code string) bool {
	for _, f := range aiFeatures {
		if f.Code == code {
			return true
		}
	}
	return false
}

// ---------------------------------------------------------------- 记录与汇总

type aiUsageDelta struct {
	UserID    string
	Feature   string
	Provider  string
	Model     string
	TokensIn  int
	TokensOut int
	CacheRead int
	Cost      float64
	LatencyMS int
	Status    string
	ErrCode   string
	Stream    bool
	Estimated bool
	KeySource string
	Meta      map[string]any
}

// recordAiUsage 写一条明细，并把当天聚合 upsert 进去。
// 汇总只查 ai_usage_daily，任何统计都不要去扫明细表。
func (a *App) recordAiUsage(ctx context.Context, d aiUsageDelta) {
	if d.Feature == "" || !aiFeatureValid(d.Feature) {
		d.Feature = "other"
	}
	if d.Status == "" {
		d.Status = "ok"
	}
	if d.KeySource == "" {
		d.KeySource = "platform"
	}
	if d.Cost == 0 {
		in, out, cache := a.aiPrice(ctx, d.Provider, d.Model)
		d.Cost = float64(d.TokensIn)/1e6*in +
			float64(d.TokensOut)/1e6*out +
			float64(d.CacheRead)/1e6*cache
	}
	now := nowMillis()
	day := dateKey(now)
	meta := map[string]any{}
	for k, v := range d.Meta {
		meta[k] = v
	}

	if _, err := a.db.Exec(ctx, `
		INSERT INTO ai_call_logs (
			id, created_at, day, user_id, feature, provider, model,
			tokens_in, tokens_out, tokens_cache_read, cost, latency_ms,
			status, err_code, stream, estimated, key_source, req_id, meta
		) VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19)
	`,
		newID("aicl"), now, day, d.UserID, d.Feature, d.Provider, d.Model,
		d.TokensIn, d.TokensOut, d.CacheRead, d.Cost, d.LatencyMS,
		d.Status, d.ErrCode, d.Stream, d.Estimated, d.KeySource,
		stringArg(meta, "reqId"), string(mustJSON(meta)),
	); err != nil {
		slog.Error("ai call log", "err", err)
	}

	errors := 0
	if d.Status != "ok" {
		errors = 1
	}
	if _, err := a.db.Exec(ctx, `
		INSERT INTO ai_usage_daily (
			day, user_id, feature, model, calls, tokens_in, tokens_out,
			tokens_cache_read, cost, errors, updated_at
		) VALUES ($1,$2,$3,$4,1,$5,$6,$7,$8,$9,$10)
		ON CONFLICT (day, user_id, feature, model) DO UPDATE SET
			calls = ai_usage_daily.calls + 1,
			tokens_in = ai_usage_daily.tokens_in + EXCLUDED.tokens_in,
			tokens_out = ai_usage_daily.tokens_out + EXCLUDED.tokens_out,
			tokens_cache_read = ai_usage_daily.tokens_cache_read + EXCLUDED.tokens_cache_read,
			cost = ai_usage_daily.cost + EXCLUDED.cost,
			errors = ai_usage_daily.errors + EXCLUDED.errors,
			updated_at = EXCLUDED.updated_at
	`, day, d.UserID, d.Feature, d.Model, d.TokensIn, d.TokensOut,
		d.CacheRead, d.Cost, errors, now,
	); err != nil {
		slog.Error("ai usage rollup", "err", err)
	}
}

// aiPrice 返回该模型「每百万 token」的三档单价，找不到就按 0 算。
func (a *App) aiPrice(ctx context.Context, provider, model string) (float64, float64, float64) {
	if model == "" {
		return 0, 0, 0
	}
	var in, out, cache float64
	err := a.db.QueryRow(ctx, `
		SELECT m.price_in, m.price_out, m.price_cache_in
		FROM ai_models m JOIN ai_providers p ON p.id = m.provider_id
		WHERE m.model = $1 AND ($2 = '' OR p.name = $2)
		ORDER BY m.effective_from DESC LIMIT 1
	`, model, provider).Scan(&in, &out, &cache)
	if err != nil && !errors.Is(err, pgx.ErrNoRows) {
		slog.Error("ai price", "err", err)
	}
	return in, out, cache
}

// estimateTokens 是供应商不回 usage 时的兜底估算：中日韩字符按 1 字 ≈ 1 token，
// 其余按 4 字符 ≈ 1 token。结果一律标 estimated=true，不要当准确值展示。
func estimateTokens(text string) int {
	cjk, other := 0, 0
	for _, r := range text {
		if r >= 0x2E80 {
			cjk++
		} else {
			other++
		}
	}
	return cjk + (other+3)/4
}

// ---------------------------------------------------------------- 配置读取

type aiRoute struct {
	Feature     string
	Priority    int
	ModelID     string
	ProviderID  string
	Provider    string
	Kind        string
	BaseURL     string
	APIKey      string
	TimeoutMS   int
	Model       string
	DisplayName string
	PriceIn     float64
	PriceOut    float64
	PriceCache  float64
	Temperature float64
	MaxTokens   int
}

func (a *App) aiRoutesFor(ctx context.Context, feature string) ([]aiRoute, error) {
	rows, err := a.db.Query(ctx, `
		SELECT r.feature, r.priority, m.id, p.id, p.name, p.kind, p.base_url, p.api_key,
		       p.timeout_ms, m.model, m.display_name, m.price_in, m.price_out,
		       m.price_cache_in, r.temperature, r.max_tokens
		FROM ai_routes r
		JOIN ai_models m ON m.id = r.model_id
		JOIN ai_providers p ON p.id = m.provider_id
		WHERE r.feature = $1 AND r.enabled AND m.enabled AND p.enabled
		ORDER BY r.priority ASC
	`, feature)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	list := []aiRoute{}
	for rows.Next() {
		var rt aiRoute
		if err := rows.Scan(&rt.Feature, &rt.Priority, &rt.ModelID, &rt.ProviderID,
			&rt.Provider, &rt.Kind, &rt.BaseURL, &rt.APIKey, &rt.TimeoutMS,
			&rt.Model, &rt.DisplayName, &rt.PriceIn, &rt.PriceOut, &rt.PriceCache,
			&rt.Temperature, &rt.MaxTokens); err != nil {
			return nil, err
		}
		if rt.TimeoutMS <= 0 {
			rt.TimeoutMS = 120000
		}
		list = append(list, rt)
	}
	return list, rows.Err()
}

// aiBudgetExceeded 检查用户当日与全站当日预算，超了就不再烧钱。
func (a *App) aiBudgetExceeded(ctx context.Context, uid string) (bool, string) {
	day := dateKey(nowMillis())
	rows, err := a.db.Query(ctx, `
		SELECT scope, target, limit_tokens, limit_cost, enabled FROM ai_budgets WHERE enabled
	`)
	if err != nil {
		return false, ""
	}
	defer rows.Close()
	type budget struct {
		scope, target           string
		limitTokens             int64
		limitCost               float64
	}
	budgets := []budget{}
	for rows.Next() {
		var b budget
		var enabled bool
		if err := rows.Scan(&b.scope, &b.target, &b.limitTokens, &b.limitCost, &enabled); err != nil {
			return false, ""
		}
		budgets = append(budgets, b)
	}
	for _, b := range budgets {
		if b.scope != "global" && b.scope != "user" {
			continue
		}
		if b.scope == "user" && b.target != "" && b.target != uid {
			continue
		}
		var tokens int64
		var cost float64
		q := `SELECT COALESCE(SUM(tokens_in + tokens_out), 0), COALESCE(SUM(cost), 0)
		      FROM ai_usage_daily WHERE day = $1`
		args := []any{day}
		if b.scope == "user" {
			q += ` AND user_id = $2`
			args = append(args, uid)
		}
		if err := a.db.QueryRow(ctx, q, args...).Scan(&tokens, &cost); err != nil {
			continue
		}
		if b.limitTokens > 0 && tokens >= b.limitTokens {
			return true, "今日 Token 额度已用完"
		}
		if b.limitCost > 0 && cost >= b.limitCost {
			return true, "今日费用预算已用完"
		}
	}
	return false, ""
}

// ---------------------------------------------------------------- 网关转发

func (a *App) handleAiChat(w http.ResponseWriter, r *http.Request) {
	body := make(map[string]any)
	dec := json.NewDecoder(http.MaxBytesReader(w, r.Body, 8<<20))
	dec.UseNumber()
	if err := dec.Decode(&body); err != nil {
		writeAPIError(w, http.StatusBadRequest, "BAD_JSON", "请求体不是合法 JSON")
		return
	}

	token := ""
	if header := r.Header.Get("Authorization"); strings.HasPrefix(header, "Bearer ") {
		token = strings.TrimSpace(strings.TrimPrefix(header, "Bearer "))
	}
	if token == "" {
		token = strings.TrimSpace(stringArg(body, "token"))
	}
	user, err := a.authenticate(r.Context(), token)
	if err != nil {
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "服务暂时不可用")
		return
	}
	if user == nil {
		writeAPIError(w, http.StatusUnauthorized, "NOT_LOGGED_IN", "请先登录")
		return
	}

	feature := strings.TrimSpace(stringArg(body, "feature"))
	if feature == "" {
		feature = "chat"
	}
	if !aiFeatureValid(feature) {
		feature = "other"
	}

	if exceeded, msg := a.aiBudgetExceeded(r.Context(), user.ID); exceeded {
		writeAPIError(w, http.StatusTooManyRequests, "AI_QUOTA", msg)
		return
	}

	routes, err := a.aiRoutesFor(r.Context(), feature)
	if err != nil {
		slog.Error("ai routes", "err", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "模型配置读取失败")
		return
	}
	if len(routes) == 0 {
		writeAPIError(w, http.StatusServiceUnavailable, "AI_NOT_CONFIGURED",
			"这个功能还没有配置模型，请到后台「AI 配置」里挂一条路由")
		return
	}

	var lastErr string
	for _, rt := range routes {
		if rt.APIKey == "" {
			lastErr = "供应商未填密钥"
			continue
		}
		ok, status, errText := a.proxyAiChat(w, r, body, rt, user.ID, feature)
		if ok {
			return
		}
		lastErr = errText
		slog.Warn("ai route failed", "provider", rt.Provider, "model", rt.Model, "status", status, "err", errText)
	}
	writeAPIError(w, http.StatusBadGateway, "AI_UPSTREAM", "所有模型都没调通："+lastErr)
}

// proxyAiChat 把请求转给某个供应商；只要已经开始往客户端写数据就不再有返回值的机会。
func (a *App) proxyAiChat(
	w http.ResponseWriter,
	r *http.Request,
	body map[string]any,
	rt aiRoute,
	uid, feature string,
) (bool, int, string) {
	payload := map[string]any{}
	for k, v := range body {
		switch k {
		case "token", "feature", "apiKey", "baseUrl":
			continue
		}
		payload[k] = v
	}
	payload["model"] = rt.Model
	if _, ok := payload["temperature"]; !ok && rt.Temperature > 0 {
		payload["temperature"] = rt.Temperature
	}
	if _, ok := payload["max_tokens"]; !ok && rt.MaxTokens > 0 {
		payload["max_tokens"] = rt.MaxTokens
	}
	stream, _ := payload["stream"].(bool)
	if stream {
		payload["stream_options"] = map[string]any{"include_usage": true}
	}
	raw, _ := json.Marshal(payload)

	endpoint := strings.TrimRight(rt.BaseURL, "/")
	if !strings.HasSuffix(endpoint, "/chat/completions") {
		endpoint += "/chat/completions"
	}
	ctx, cancel := context.WithTimeout(r.Context(), time.Duration(rt.TimeoutMS)*time.Millisecond)
	defer cancel()

	req, err := http.NewRequestWithContext(ctx, http.MethodPost, endpoint, bytes.NewReader(raw))
	if err != nil {
		return false, 0, err.Error()
	}
	req.Header.Set("Content-Type", "application/json")
	req.Header.Set("Authorization", "Bearer "+rt.APIKey)
	if stream {
		req.Header.Set("Accept", "text/event-stream")
	}

	started := time.Now()
	resp, err := http.DefaultClient.Do(req)
	if err != nil {
		a.recordAiUsage(r.Context(), aiUsageDelta{
			UserID: uid, Feature: feature, Provider: rt.Provider, Model: rt.Model,
			Status: "error", ErrCode: "network", Stream: stream,
			LatencyMS: int(time.Since(started).Milliseconds()),
			Estimated: true, Meta: map[string]any{"error": err.Error()},
		})
		return false, 0, err.Error()
	}
	defer resp.Body.Close()

	if resp.StatusCode >= 400 {
		errBody, _ := io.ReadAll(io.LimitReader(resp.Body, 2048))
		a.recordAiUsage(r.Context(), aiUsageDelta{
			UserID: uid, Feature: feature, Provider: rt.Provider, Model: rt.Model,
			Status: "error", ErrCode: "http_" + strconv.Itoa(resp.StatusCode), Stream: stream,
			LatencyMS: int(time.Since(started).Milliseconds()),
			Estimated: true, Meta: map[string]any{"error": strings.TrimSpace(string(errBody))},
		})
		return false, resp.StatusCode, strings.TrimSpace(string(errBody))
	}

	if stream {
		w.Header().Set("Content-Type", "text/event-stream; charset=utf-8")
		w.Header().Set("Cache-Control", "no-cache")
		w.Header().Set("X-Accel-Buffering", "no")
		w.WriteHeader(http.StatusOK)
		flusher, _ := w.(http.Flusher)

		in, out, cache := 0, 0, 0
		var textBuf strings.Builder
		reader := bufio.NewReaderSize(resp.Body, 32<<10)
		for {
			line, readErr := reader.ReadString('\n')
			if line != "" {
				if strings.HasPrefix(line, "data:") {
					data := strings.TrimSpace(strings.TrimPrefix(line, "data:"))
					if data != "[DONE]" {
						if u := parseAiUsage([]byte(data)); u != nil {
							in, out, cache = u.in, u.out, u.cache
						} else {
							textBuf.WriteString(parseAiDeltaText([]byte(data)))
						}
					}
				}
				if _, wErr := io.WriteString(w, line); wErr != nil {
					break
				}
				if flusher != nil {
					flusher.Flush()
				}
			}
			if readErr != nil {
				break
			}
		}

		estimated := in == 0 && out == 0
		if estimated {
			out = estimateTokens(textBuf.String())
		}
		a.recordAiUsage(r.Context(), aiUsageDelta{
			UserID: uid, Feature: feature, Provider: rt.Provider, Model: rt.Model,
			TokensIn: in, TokensOut: out, CacheRead: cache, Stream: true,
			LatencyMS: int(time.Since(started).Milliseconds()), Estimated: estimated,
			Status: "ok",
		})
		return true, 0, ""
	}

	respBody, _ := io.ReadAll(io.LimitReader(resp.Body, 8<<20))
	u := parseAiUsage(respBody)
	in, out, cache := 0, 0, 0
	estimated := true
	if u != nil {
		in, out, cache = u.in, u.out, u.cache
		estimated = false
	} else {
		out = estimateTokens(string(respBody))
	}
	a.recordAiUsage(r.Context(), aiUsageDelta{
		UserID: uid, Feature: feature, Provider: rt.Provider, Model: rt.Model,
		TokensIn: in, TokensOut: out, CacheRead: cache,
		LatencyMS: int(time.Since(started).Milliseconds()), Estimated: estimated,
		Status: "ok",
	})
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.WriteHeader(http.StatusOK)
	_, _ = w.Write(respBody)
	return true, 0, ""
}

type aiUsageCount struct {
	in, out, cache int
}

// parseAiUsage 从任意一段 OpenAI 兼容 JSON 里挖 usage；流式和普通响应都用它。
func parseAiUsage(raw []byte) *aiUsageCount {
	var probe struct {
		Usage *struct {
			PromptTokens        int `json:"prompt_tokens"`
			CompletionTokens    int `json:"completion_tokens"`
			PromptTokensDetails *struct {
				CachedTokens int `json:"cached_tokens"`
			} `json:"prompt_tokens_details"`
		} `json:"usage"`
	}
	if err := json.Unmarshal(raw, &probe); err != nil {
		return nil
	}
	if probe.Usage == nil {
		return nil
	}
	if probe.Usage.PromptTokens == 0 && probe.Usage.CompletionTokens == 0 {
		return nil
	}
	u := &aiUsageCount{in: probe.Usage.PromptTokens, out: probe.Usage.CompletionTokens}
	if probe.Usage.PromptTokensDetails != nil {
		u.cache = probe.Usage.PromptTokensDetails.CachedTokens
	}
	return u
}

func parseAiDeltaText(raw []byte) string {
	var probe struct {
		Choices []struct {
			Delta struct {
				Content string `json:"content"`
			} `json:"delta"`
		} `json:"choices"`
	}
	if err := json.Unmarshal(raw, &probe); err != nil {
		return ""
	}
	var b strings.Builder
	for _, c := range probe.Choices {
		b.WriteString(c.Delta.Content)
	}
	return b.String()
}

// ---------------------------------------------------------------- 业务接口

// actAiConfig 下发功能目录与当前模型，端上据此决定「哪块用哪个 API」。
// 只回显模型名和供应商名，密钥永远不出服务端。
func (c *requestContext) actAiConfig() (map[string]any, error) {
	if c.User == nil {
		return nil, badRequest("NOT_LOGGED_IN", "请先登录")
	}
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT r.feature, r.priority, m.model, COALESCE(NULLIF(m.display_name,''), m.model),
		       p.name, r.enabled
		FROM ai_routes r
		JOIN ai_models m ON m.id = r.model_id
		JOIN ai_providers p ON p.id = m.provider_id
		ORDER BY r.feature, r.priority
	`)
	if err != nil {
		return nil, err
	}
	defer rows.Close()

	type routeView struct {
		Priority    int    `json:"priority"`
		Model       string `json:"model"`
		DisplayName string `json:"displayName"`
		Provider    string `json:"provider"`
		Enabled     bool   `json:"enabled"`
	}
	routes := map[string][]routeView{}
	for rows.Next() {
		var feature, model, display, provider string
		var priority int
		var enabled bool
		if err := rows.Scan(&feature, &priority, &model, &display, &provider, &enabled); err != nil {
			return nil, err
		}
		routes[feature] = append(routes[feature], routeView{
			Priority: priority, Model: model, DisplayName: display,
			Provider: provider, Enabled: enabled,
		})
	}

	features := make([]map[string]any, 0, len(aiFeatures))
	for _, f := range aiFeatures {
		item := map[string]any{"feature": f.Code, "label": f.Label, "routes": []routeView{}}
		if list, ok := routes[f.Code]; ok {
			item["routes"] = list
		}
		features = append(features, item)
	}
	return map[string]any{
		"ok":       true,
		"features": features,
		// 平台模式：端上不再需要填密钥，直接 POST /ai/chat
		"gateway": map[string]any{"enabled": true, "path": "/ai/chat"},
	}, nil
}

// actAiReport 用于端上自带密钥直连后的补记，token 以客户端上报为准并标 estimated。
func (c *requestContext) actAiReport() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	feature := strings.TrimSpace(stringArg(c.Body, "feature"))
	tokensIn := intArg(c.Body, "tokensIn")
	tokensOut := intArg(c.Body, "tokensOut")
	if tokensIn < 0 {
		tokensIn = 0
	}
	if tokensOut < 0 {
		tokensOut = 0
	}
	if tokensIn == 0 && tokensOut == 0 {
		// 空记录没意义，直接吞掉，避免端上重试把表刷爆。
		return map[string]any{"ok": true, "ignored": true}, nil
	}
	if tokensIn > 2_000_000 || tokensOut > 2_000_000 {
		return nil, badRequest("BAD_USAGE", "token 数明显不合理")
	}
	c.App.recordAiUsage(c.Ctx, aiUsageDelta{
		UserID:    me.ID,
		Feature:   feature,
		Provider:  truncate(strings.TrimSpace(stringArg(c.Body, "provider")), 60),
		Model:     truncate(strings.TrimSpace(stringArg(c.Body, "model")), 80),
		TokensIn:  tokensIn,
		TokensOut: tokensOut,
		CacheRead: intArg(c.Body, "cacheRead"),
		LatencyMS: intArg(c.Body, "latencyMs"),
		Status:    strings.TrimSpace(stringArg(c.Body, "status")),
		Estimated: true,
		KeySource: "user",
		Meta:      map[string]any{"clientTs": int64Arg(c.Body, "clientTs")},
	})
	return map[string]any{"ok": true}, nil
}

// actAiUsage 是端上「用量」页的数据源：今日/本月/累计 + 每日柱 + 按功能/模型拆分。
func (c *requestContext) actAiUsage() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	days := intArg(c.Body, "days")
	if days <= 0 {
		days = 7
	}
	if days > 90 {
		days = 90
	}
	now := nowMillis()
	today := dateKey(now)
	since := time.UnixMilli(now).AddDate(0, 0, -(days - 1)).Format("2006-01-02")
	month := time.UnixMilli(now).Format("2006-01")

	var todayTokens, monthTokens, totalTokens int64
	var todayCost, monthCost, totalCost float64
	var todayCalls, monthCalls, totalCalls int64
	err = c.App.db.QueryRow(c.Ctx, `
		SELECT
			COALESCE(SUM(tokens_in + tokens_out) FILTER (WHERE day = $2), 0),
			COALESCE(SUM(cost) FILTER (WHERE day = $2), 0),
			COALESCE(SUM(calls) FILTER (WHERE day = $2), 0),
			COALESCE(SUM(tokens_in + tokens_out) FILTER (WHERE to_char(day,'YYYY-MM') = $3), 0),
			COALESCE(SUM(cost) FILTER (WHERE to_char(day,'YYYY-MM') = $3), 0),
			COALESCE(SUM(calls) FILTER (WHERE to_char(day,'YYYY-MM') = $3), 0),
			COALESCE(SUM(tokens_in + tokens_out), 0),
			COALESCE(SUM(cost), 0),
			COALESCE(SUM(calls), 0)
		FROM ai_usage_daily WHERE user_id = $1
	`, me.ID, today, month).Scan(
		&todayTokens, &todayCost, &todayCalls,
		&monthTokens, &monthCost, &monthCalls,
		&totalTokens, &totalCost, &totalCalls,
	)
	if err != nil && !errors.Is(err, pgx.ErrNoRows) {
		return nil, err
	}

	series := []map[string]any{}
	if rows, err := c.App.db.Query(c.Ctx, `
		SELECT to_char(day,'MM-DD'), SUM(tokens_in + tokens_out), SUM(calls), SUM(cost)
		FROM ai_usage_daily
		WHERE user_id = $1 AND day >= $2
		GROUP BY day ORDER BY day
	`, me.ID, since); err == nil {
		defer rows.Close()
		for rows.Next() {
			var label string
			var tokens, calls int64
			var cost float64
			if err := rows.Scan(&label, &tokens, &calls, &cost); err != nil {
				break
			}
			series = append(series, map[string]any{
				"day": label, "tokens": tokens, "calls": calls, "cost": cost,
			})
		}
	}

	byFeature := []map[string]any{}
	if rows, err := c.App.db.Query(c.Ctx, `
		SELECT feature, SUM(tokens_in + tokens_out), SUM(calls), SUM(cost)
		FROM ai_usage_daily
		WHERE user_id = $1 AND day >= $2
		GROUP BY feature ORDER BY SUM(tokens_in + tokens_out) DESC
	`, me.ID, since); err == nil {
		defer rows.Close()
		for rows.Next() {
			var feature string
			var tokens, calls int64
			var cost float64
			if err := rows.Scan(&feature, &tokens, &calls, &cost); err != nil {
				break
			}
			byFeature = append(byFeature, map[string]any{
				"feature": feature, "label": aiFeatureLabel(feature),
				"tokens": tokens, "calls": calls, "cost": cost,
			})
		}
	}

	byModel := []map[string]any{}
	if rows, err := c.App.db.Query(c.Ctx, `
		SELECT model, SUM(tokens_in + tokens_out), SUM(calls), SUM(cost)
		FROM ai_usage_daily
		WHERE user_id = $1 AND day >= $2
		GROUP BY model ORDER BY SUM(tokens_in + tokens_out) DESC
	`, me.ID, since); err == nil {
		defer rows.Close()
		for rows.Next() {
			var model string
			var tokens, calls int64
			var cost float64
			if err := rows.Scan(&model, &tokens, &calls, &cost); err != nil {
				break
			}
			byModel = append(byModel, map[string]any{
				"model": model, "tokens": tokens, "calls": calls, "cost": cost,
			})
		}
	}

	logs := []map[string]any{}
	if rows, err := c.App.db.Query(c.Ctx, `
		SELECT created_at, feature, provider, model, tokens_in, tokens_out,
		       cost, latency_ms, status, estimated, key_source
		FROM ai_call_logs WHERE user_id = $1
		ORDER BY created_at DESC LIMIT 50
	`, me.ID); err == nil {
		defer rows.Close()
		for rows.Next() {
			var ts int64
			var feature, provider, model, status, keySource string
			var in, out, latency int
			var cost float64
			var estimated bool
			if err := rows.Scan(&ts, &feature, &provider, &model, &in, &out,
				&cost, &latency, &status, &estimated, &keySource); err != nil {
				break
			}
			logs = append(logs, map[string]any{
				"ts": ts, "feature": feature, "label": aiFeatureLabel(feature),
				"provider": provider, "model": model, "tokensIn": in, "tokensOut": out,
				"cost": cost, "latencyMs": latency, "status": status,
				"estimated": estimated, "keySource": keySource,
			})
		}
	}

	return map[string]any{
		"ok": true,
		"today": map[string]any{"tokens": todayTokens, "cost": todayCost, "calls": todayCalls},
		"month": map[string]any{"tokens": monthTokens, "cost": monthCost, "calls": monthCalls},
		"total": map[string]any{"tokens": totalTokens, "cost": totalCost, "calls": totalCalls},
		"series":    series,
		"byFeature": byFeature,
		"byModel":   byModel,
		"logs":      logs,
	}, nil
}
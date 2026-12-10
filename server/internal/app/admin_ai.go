package app

import (
	"context"
	"encoding/json"
	"io"
	"log/slog"
	"net/http"
	"strings"
	"time"

	"github.com/go-chi/chi/v5"
)

// 后台「AI 配置 / AI 用量」：供应商、模型与单价、功能路由、预算、统计。

func (a *App) mountAiAdmin(api chi.Router) {
	api.Get("/ai/overview", a.adminRequire(a.adminAiOverview))
	api.Get("/ai/providers", a.adminRequire(a.adminAiProviders))
	api.Post("/ai/providers", a.adminRequire(a.adminAiSaveProvider))
	api.Post("/ai/providers/{id}/toggle", a.adminRequire(a.adminAiToggleProvider))
	api.Delete("/ai/providers/{id}", a.adminRequire(a.adminAiDeleteProvider))
	api.Get("/ai/models", a.adminRequire(a.adminAiModels))
	api.Post("/ai/models", a.adminRequire(a.adminAiSaveModel))
	api.Post("/ai/models/{id}/toggle", a.adminRequire(a.adminAiToggleModel))
	api.Delete("/ai/models/{id}", a.adminRequire(a.adminAiDeleteModel))
	api.Get("/ai/routes", a.adminRequire(a.adminAiRoutes))
	api.Post("/ai/routes", a.adminRequire(a.adminAiSaveRoutes))
	api.Get("/ai/budgets", a.adminRequire(a.adminAiBudgets))
	api.Post("/ai/budgets", a.adminRequire(a.adminAiSaveBudget))
	api.Post("/ai/test", a.adminRequire(a.adminAiTestProvider))
	api.Get("/ai/logs", a.adminRequire(a.adminAiLogs))
}

func (a *App) adminAiOverview(w http.ResponseWriter, r *http.Request, s adminSession) {
	ctx := r.Context()
	day := dateKey(nowMillis())
	week := dateKey(nowMillis() - 6*24*3600*1000)
	month := time.Now().AddDate(0, 0, -29).Format("2006-01-02")

	var todayTokens, weekTokens, monthTokens, todayCalls, monthCalls int64
	var todayCost, monthCost float64
	var estimatedCalls, totalCalls int64
	if err := a.db.QueryRow(ctx, `
		SELECT
			COALESCE(SUM(CASE WHEN day = $1 THEN tokens_in + tokens_out END), 0),
			COALESCE(SUM(CASE WHEN day >= $2 THEN tokens_in + tokens_out END), 0),
			COALESCE(SUM(tokens_in + tokens_out), 0),
			COALESCE(SUM(CASE WHEN day = $1 THEN calls END), 0),
			COALESCE(SUM(calls), 0),
			COALESCE(SUM(CASE WHEN day = $1 THEN cost END), 0),
			COALESCE(SUM(cost), 0)
		FROM ai_usage_daily WHERE day >= $3
	`, day, week, month).Scan(&todayTokens, &weekTokens, &monthTokens,
		&todayCalls, &monthCalls, &todayCost, &monthCost); err != nil {
		slog.Error("ai overview", "err", err)
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "统计失败")
		return
	}
	_ = a.db.QueryRow(ctx, `
		SELECT COALESCE(SUM(CASE WHEN estimated THEN 1 ELSE 0 END), 0), COUNT(*)
		FROM ai_call_logs WHERE created_at >= $1
	`, nowMillis()-30*24*3600*1000).Scan(&estimatedCalls, &totalCalls)

	series := []map[string]any{}
	if rows, err := a.db.Query(ctx, `
		SELECT to_char(day,'MM-DD'), SUM(tokens_in + tokens_out), SUM(calls), SUM(cost)
		FROM ai_usage_daily WHERE day >= $1
		GROUP BY day ORDER BY day
	`, month); err == nil {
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
	if rows, err := a.db.Query(ctx, `
		SELECT feature, SUM(tokens_in + tokens_out), SUM(calls), SUM(cost)
		FROM ai_usage_daily WHERE day >= $1
		GROUP BY feature ORDER BY SUM(tokens_in + tokens_out) DESC
	`, month); err == nil {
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
	if rows, err := a.db.Query(ctx, `
		SELECT model, SUM(tokens_in + tokens_out), SUM(calls), SUM(cost)
		FROM ai_usage_daily WHERE day >= $1 AND model <> ''
		GROUP BY model ORDER BY SUM(tokens_in + tokens_out) DESC LIMIT 20
	`, month); err == nil {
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

	topUsers := []map[string]any{}
	if rows, err := a.db.Query(ctx, `
		SELECT u.user_id, COALESCE(us.nick_name, u.user_id),
		       SUM(u.tokens_in + u.tokens_out), SUM(u.calls), SUM(u.cost)
		FROM ai_usage_daily u
		LEFT JOIN users us ON us.id = u.user_id
		WHERE u.day >= $1
		GROUP BY u.user_id, us.nick_name
		ORDER BY SUM(u.tokens_in + u.tokens_out) DESC LIMIT 10
	`, month); err == nil {
		defer rows.Close()
		for rows.Next() {
			var uid, nick string
			var tokens, calls int64
			var cost float64
			if err := rows.Scan(&uid, &nick, &tokens, &calls, &cost); err != nil {
				break
			}
			topUsers = append(topUsers, map[string]any{
				"uid": uid, "nick": nick, "tokens": tokens, "calls": calls, "cost": cost,
			})
		}
	}

	writeJSON(w, http.StatusOK, map[string]any{
		"ok": true,
		"today": map[string]any{"tokens": todayTokens, "calls": todayCalls, "cost": todayCost},
		"week":  map[string]any{"tokens": weekTokens},
		"month": map[string]any{"tokens": monthTokens, "calls": monthCalls, "cost": monthCost},
		"estimatedRatio": func() float64 {
			if totalCalls == 0 {
				return 0
			}
			return float64(estimatedCalls) / float64(totalCalls)
		}(),
		"series":    series,
		"byFeature": byFeature,
		"byModel":   byModel,
		"topUsers":  topUsers,
	})
}

func (a *App) adminAiLogs(w http.ResponseWriter, r *http.Request, s adminSession) {
	page, size, offset := pageArgs(r)
	feature := strings.TrimSpace(r.URL.Query().Get("feature"))
	rows, err := a.db.Query(r.Context(), `
		SELECT id, created_at, user_id, feature, provider, model, tokens_in, tokens_out,
		       cost, latency_ms, status, estimated, key_source
		FROM ai_call_logs
		WHERE ($1 = '' OR feature = $1)
		ORDER BY created_at DESC LIMIT $2 OFFSET $3
	`, feature, size, offset)
	if err != nil {
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "查询失败")
		return
	}
	defer rows.Close()
	items := []map[string]any{}
	for rows.Next() {
		var id, uid, feat, provider, model, status, keySource string
		var ts int64
		var in, out, latency int
		var cost float64
		var estimated bool
		if err := rows.Scan(&id, &ts, &uid, &feat, &provider, &model, &in, &out,
			&cost, &latency, &status, &estimated, &keySource); err != nil {
			break
		}
		items = append(items, map[string]any{
			"id": id, "ts": ts, "uid": uid, "feature": feat, "label": aiFeatureLabel(feat),
			"provider": provider, "model": model, "tokensIn": in, "tokensOut": out,
			"cost": cost, "latencyMs": latency, "status": status,
			"estimated": estimated, "keySource": keySource,
		})
	}
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "items": items, "page": page, "size": size})
}

// ---------------------------------------------------------------- 供应商

func (a *App) adminAiProviders(w http.ResponseWriter, r *http.Request, s adminSession) {
	rows, err := a.db.Query(r.Context(), `
		SELECT id, name, kind, base_url, enabled, timeout_ms, note, updated_at,
		       CASE WHEN api_key = '' THEN FALSE ELSE TRUE END
		FROM ai_providers ORDER BY created_at
	`)
	if err != nil {
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "查询失败")
		return
	}
	defer rows.Close()
	items := []map[string]any{}
	for rows.Next() {
		var id, name, kind, baseURL, note string
		var enabled, hasKey bool
		var timeout int
		var updated int64
		if err := rows.Scan(&id, &name, &kind, &baseURL, &enabled, &timeout, &note, &updated, &hasKey); err != nil {
			break
		}
		items = append(items, map[string]any{
			"id": id, "name": name, "kind": kind, "baseUrl": baseURL,
			"enabled": enabled, "timeoutMs": timeout, "note": note,
			"updatedAt": updated, "hasKey": hasKey,
		})
	}
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "items": items})
}

func (a *App) adminAiSaveProvider(w http.ResponseWriter, r *http.Request, s adminSession) {
	body, ok := readAdminBody(w, r)
	if !ok {
		return
	}
	id := strings.TrimSpace(stringArg(body, "id"))
	name := strings.TrimSpace(stringArg(body, "name"))
	baseURL := strings.TrimRight(strings.TrimSpace(stringArg(body, "baseUrl")), "/")
	if name == "" || baseURL == "" {
		writeAPIError(w, http.StatusBadRequest, "BAD_INPUT", "名称和 Base URL 必填")
		return
	}
	kind := strings.TrimSpace(stringArg(body, "kind"))
	if kind == "" {
		kind = "openai"
	}
	timeout := intArg(body, "timeoutMs")
	if timeout <= 0 {
		timeout = 120000
	}
	note := strings.TrimSpace(stringArg(body, "note"))
	key := strings.TrimSpace(stringArg(body, "apiKey"))
	now := nowMillis()

	if id == "" {
		id = newID("aip")
		if _, err := a.db.Exec(r.Context(), `
			INSERT INTO ai_providers (id, name, kind, base_url, api_key, enabled, timeout_ms, note, created_at, updated_at)
			VALUES ($1,$2,$3,$4,$5,TRUE,$6,$7,$8,$8)
		`, id, name, kind, baseURL, key, timeout, note, now); err != nil {
			writeAPIError(w, http.StatusInternalServerError, "SERVER", "保存失败："+err.Error())
			return
		}
	} else {
		// 密钥留空表示「不修改」，避免后台每次保存都要重填。
		if _, err := a.db.Exec(r.Context(), `
			UPDATE ai_providers SET name = $2, kind = $3, base_url = $4,
				api_key = CASE WHEN $5 = '' THEN api_key ELSE $5 END,
				timeout_ms = $6, note = $7, updated_at = $8
			WHERE id = $1
		`, id, name, kind, baseURL, key, timeout, note, now); err != nil {
			writeAPIError(w, http.StatusInternalServerError, "SERVER", "保存失败")
			return
		}
	}
	a.adminWriteAudit(r.Context(), s, "ai.provider.save", "ai_provider", id,
		map[string]any{"name": name, "baseUrl": baseURL})
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "id": id})
}

func (a *App) adminAiToggleProvider(w http.ResponseWriter, r *http.Request, s adminSession) {
	id := chi.URLParam(r, "id")
	if _, err := a.db.Exec(r.Context(),
		`UPDATE ai_providers SET enabled = NOT enabled, updated_at = $2 WHERE id = $1`,
		id, nowMillis()); err != nil {
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "操作失败")
		return
	}
	a.adminWriteAudit(r.Context(), s, "ai.provider.toggle", "ai_provider", id, nil)
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

func (a *App) adminAiDeleteProvider(w http.ResponseWriter, r *http.Request, s adminSession) {
	id := chi.URLParam(r, "id")
	if _, err := a.db.Exec(r.Context(), `DELETE FROM ai_providers WHERE id = $1`, id); err != nil {
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "删除失败：模型或路由仍在引用")
		return
	}
	a.adminWriteAudit(r.Context(), s, "ai.provider.delete", "ai_provider", id, nil)
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

// ---------------------------------------------------------------- 模型

func (a *App) adminAiModels(w http.ResponseWriter, r *http.Request, s adminSession) {
	rows, err := a.db.Query(r.Context(), `
		SELECT m.id, m.provider_id, p.name, m.model, m.display_name,
		       m.price_in, m.price_out, m.price_cache_in, m.currency, m.enabled, m.updated_at
		FROM ai_models m JOIN ai_providers p ON p.id = m.provider_id
		ORDER BY p.name, m.model
	`)
	if err != nil {
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "查询失败")
		return
	}
	defer rows.Close()
	items := []map[string]any{}
	for rows.Next() {
		var id, providerID, providerName, model, display, currency string
		var priceIn, priceOut, priceCache float64
		var enabled bool
		var updated int64
		if err := rows.Scan(&id, &providerID, &providerName, &model, &display,
			&priceIn, &priceOut, &priceCache, &currency, &enabled, &updated); err != nil {
			break
		}
		items = append(items, map[string]any{
			"id": id, "providerId": providerID, "provider": providerName,
			"model": model, "displayName": display, "priceIn": priceIn,
			"priceOut": priceOut, "priceCacheIn": priceCache, "currency": currency,
			"enabled": enabled, "updatedAt": updated,
		})
	}
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "items": items})
}

func (a *App) adminAiSaveModel(w http.ResponseWriter, r *http.Request, s adminSession) {
	body, ok := readAdminBody(w, r)
	if !ok {
		return
	}
	id := strings.TrimSpace(stringArg(body, "id"))
	providerID := strings.TrimSpace(stringArg(body, "providerId"))
	model := strings.TrimSpace(stringArg(body, "model"))
	if providerID == "" || model == "" {
		writeAPIError(w, http.StatusBadRequest, "BAD_INPUT", "供应商与模型名必填")
		return
	}
	display := strings.TrimSpace(stringArg(body, "displayName"))
	priceIn := floatArg(body, "priceIn")
	priceOut := floatArg(body, "priceOut")
	priceCache := floatArg(body, "priceCacheIn")
	currency := strings.TrimSpace(stringArg(body, "currency"))
	if currency == "" {
		currency = "CNY"
	}
	now := nowMillis()
	if id == "" {
		id = newID("aim")
		if _, err := a.db.Exec(r.Context(), `
			INSERT INTO ai_models (id, provider_id, model, display_name, price_in, price_out,
				price_cache_in, currency, effective_from, enabled, created_at, updated_at)
			VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,TRUE,$9,$9)
		`, id, providerID, model, display, priceIn, priceOut, priceCache, currency, now); err != nil {
			writeAPIError(w, http.StatusInternalServerError, "SERVER", "保存失败："+err.Error())
			return
		}
	} else {
		// 价格变更同时刷新 effective_from，历史费用已经固化为 cost，不受影响。
		if _, err := a.db.Exec(r.Context(), `
			UPDATE ai_models SET provider_id = $2, model = $3, display_name = $4,
				price_in = $5, price_out = $6, price_cache_in = $7, currency = $8,
				effective_from = $9, updated_at = $9
			WHERE id = $1
		`, id, providerID, model, display, priceIn, priceOut, priceCache, currency, now); err != nil {
			writeAPIError(w, http.StatusInternalServerError, "SERVER", "保存失败："+err.Error())
			return
		}
	}
	a.adminWriteAudit(r.Context(), s, "ai.model.save", "ai_model", id,
		map[string]any{"model": model, "priceIn": priceIn, "priceOut": priceOut})
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "id": id})
}

func (a *App) adminAiToggleModel(w http.ResponseWriter, r *http.Request, s adminSession) {
	id := chi.URLParam(r, "id")
	if _, err := a.db.Exec(r.Context(),
		`UPDATE ai_models SET enabled = NOT enabled, updated_at = $2 WHERE id = $1`,
		id, nowMillis()); err != nil {
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "操作失败")
		return
	}
	a.adminWriteAudit(r.Context(), s, "ai.model.toggle", "ai_model", id, nil)
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

func (a *App) adminAiDeleteModel(w http.ResponseWriter, r *http.Request, s adminSession) {
	id := chi.URLParam(r, "id")
	if _, err := a.db.Exec(r.Context(), `DELETE FROM ai_models WHERE id = $1`, id); err != nil {
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "删除失败：路由仍在引用")
		return
	}
	a.adminWriteAudit(r.Context(), s, "ai.model.delete", "ai_model", id, nil)
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

// ---------------------------------------------------------------- 路由

func (a *App) adminAiRoutes(w http.ResponseWriter, r *http.Request, s adminSession) {
	rows, err := a.db.Query(r.Context(), `
		SELECT r.feature, r.priority, m.id, m.model, COALESCE(NULLIF(m.display_name,''), m.model),
		       p.name, r.temperature, r.max_tokens, r.enabled
		FROM ai_routes r
		JOIN ai_models m ON m.id = r.model_id
		JOIN ai_providers p ON p.id = m.provider_id
		ORDER BY r.feature, r.priority
	`)
	if err != nil {
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "查询失败")
		return
	}
	defer rows.Close()

	grouped := map[string][]map[string]any{}
	for rows.Next() {
		var feature, modelID, model, display, provider string
		var priority int
		var temperature float64
		var maxTokens int
		var enabled bool
		if err := rows.Scan(&feature, &priority, &modelID, &model, &display,
			&provider, &temperature, &maxTokens, &enabled); err != nil {
			break
		}
		grouped[feature] = append(grouped[feature], map[string]any{
			"priority": priority, "modelId": modelID, "model": model,
			"displayName": display, "provider": provider,
			"temperature": temperature, "maxTokens": maxTokens, "enabled": enabled,
		})
	}

	features := []map[string]any{}
	for _, f := range aiFeatures {
		features = append(features, map[string]any{
			"feature": f.Code, "label": f.Label, "chain": grouped[f.Code],
		})
	}
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "features": features})
}

func (a *App) adminAiSaveRoutes(w http.ResponseWriter, r *http.Request, s adminSession) {
	body, ok := readAdminBody(w, r)
	if !ok {
		return
	}
	feature := strings.TrimSpace(stringArg(body, "feature"))
	if !aiFeatureValid(feature) {
		writeAPIError(w, http.StatusBadRequest, "BAD_FEATURE", "未知功能位")
		return
	}
	raw, _ := json.Marshal(body["chain"])
	var chain []struct {
		ModelID     string  `json:"modelId"`
		Temperature float64 `json:"temperature"`
		MaxTokens   int     `json:"maxTokens"`
	}
	if err := json.Unmarshal(raw, &chain); err != nil {
		writeAPIError(w, http.StatusBadRequest, "BAD_CHAIN", "chain 格式不对")
		return
	}

	tx, err := a.db.Begin(r.Context())
	if err != nil {
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "保存失败")
		return
	}
	defer tx.Rollback(r.Context())
	if _, err := tx.Exec(r.Context(), `DELETE FROM ai_routes WHERE feature = $1`, feature); err != nil {
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "保存失败")
		return
	}
	for i, item := range chain {
		if strings.TrimSpace(item.ModelID) == "" {
			continue
		}
		if _, err := tx.Exec(r.Context(), `
			INSERT INTO ai_routes (feature, priority, model_id, temperature, max_tokens, enabled, updated_at)
			VALUES ($1,$2,$3,$4,$5,TRUE,$6)
		`, feature, i, item.ModelID, item.Temperature, item.MaxTokens, nowMillis()); err != nil {
			writeAPIError(w, http.StatusInternalServerError, "SERVER", "保存失败："+err.Error())
			return
		}
	}
	if err := tx.Commit(r.Context()); err != nil {
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "保存失败")
		return
	}
	a.adminWriteAudit(r.Context(), s, "ai.routes.save", "ai_route", feature,
		map[string]any{"count": len(chain)})
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

// ---------------------------------------------------------------- 预算

func (a *App) adminAiBudgets(w http.ResponseWriter, r *http.Request, s adminSession) {
	rows, err := a.db.Query(r.Context(), `
		SELECT id, scope, target, period, limit_tokens, limit_cost, alert_at, enabled
		FROM ai_budgets ORDER BY scope, target
	`)
	if err != nil {
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "查询失败")
		return
	}
	defer rows.Close()
	items := []map[string]any{}
	for rows.Next() {
		var id, scope, target, period string
		var limitTokens int64
		var limitCost, alertAt float64
		var enabled bool
		if err := rows.Scan(&id, &scope, &target, &period, &limitTokens, &limitCost,
			&alertAt, &enabled); err != nil {
			break
		}
		items = append(items, map[string]any{
			"id": id, "scope": scope, "target": target, "period": period,
			"limitTokens": limitTokens, "limitCost": limitCost,
			"alertAt": alertAt, "enabled": enabled,
		})
	}
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "items": items})
}

func (a *App) adminAiSaveBudget(w http.ResponseWriter, r *http.Request, s adminSession) {
	body, ok := readAdminBody(w, r)
	if !ok {
		return
	}
	id := strings.TrimSpace(stringArg(body, "id"))
	if id == "" {
		id = newID("aib")
	}
	scope := strings.TrimSpace(stringArg(body, "scope"))
	if scope == "" {
		scope = "global"
	}
	period := strings.TrimSpace(stringArg(body, "period"))
	if period == "" {
		period = "day"
	}
	if _, err := a.db.Exec(r.Context(), `
		INSERT INTO ai_budgets (id, scope, target, period, limit_tokens, limit_cost, alert_at, enabled, updated_at)
		VALUES ($1,$2,$3,$4,$5,$6,$7,TRUE,$8)
		ON CONFLICT (id) DO UPDATE SET
			scope = EXCLUDED.scope, target = EXCLUDED.target, period = EXCLUDED.period,
			limit_tokens = EXCLUDED.limit_tokens, limit_cost = EXCLUDED.limit_cost,
			alert_at = EXCLUDED.alert_at, updated_at = EXCLUDED.updated_at
	`, id, scope, strings.TrimSpace(stringArg(body, "target")), period,
		int64Arg(body, "limitTokens"), floatArg(body, "limitCost"),
		floatArg(body, "alertAt"), nowMillis()); err != nil {
		writeAPIError(w, http.StatusInternalServerError, "SERVER", "保存失败")
		return
	}
	a.adminWriteAudit(r.Context(), s, "ai.budget.save", "ai_budget", id,
		map[string]any{"scope": scope, "period": period})
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "id": id})
}

// adminAiTestProvider 用最小请求探一次连通性，失败原因原样回显，方便判断是密钥还是地址错了。
func (a *App) adminAiTestProvider(w http.ResponseWriter, r *http.Request, s adminSession) {
	body, ok := readAdminBody(w, r)
	if !ok {
		return
	}
	id := strings.TrimSpace(stringArg(body, "id"))
	var baseURL, apiKey string
	if err := a.db.QueryRow(r.Context(),
		`SELECT base_url, api_key FROM ai_providers WHERE id = $1`, id).Scan(&baseURL, &apiKey); err != nil {
		writeAPIError(w, http.StatusNotFound, "NOT_FOUND", "供应商不存在")
		return
	}
	if apiKey == "" {
		writeAPIError(w, http.StatusBadRequest, "NO_KEY", "这个供应商还没填密钥")
		return
	}
	ctx, cancel := context.WithTimeout(r.Context(), 12*time.Second)
	defer cancel()
	url := strings.TrimRight(baseURL, "/")
	if !strings.HasSuffix(url, "/models") {
		url += "/models"
	}
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, url, nil)
	if err != nil {
		writeAPIError(w, http.StatusBadRequest, "BAD_URL", err.Error())
		return
	}
	req.Header.Set("Authorization", "Bearer "+apiKey)
	resp, err := http.DefaultClient.Do(req)
	if err != nil {
		writeJSON(w, http.StatusOK, map[string]any{"ok": false, "error": err.Error()})
		return
	}
	defer resp.Body.Close()
	raw, _ := io.ReadAll(io.LimitReader(resp.Body, 2048))
	if resp.StatusCode >= 400 {
		writeJSON(w, http.StatusOK, map[string]any{
			"ok": false, "status": resp.StatusCode, "error": strings.TrimSpace(string(raw)),
		})
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "status": resp.StatusCode})
}
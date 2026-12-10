-- AI 统一网关：供应商 / 模型与价格 / 功能路由 / 调用明细 / 按天汇总 / 预算

CREATE TABLE IF NOT EXISTS ai_providers (
    id          TEXT PRIMARY KEY,
    name        TEXT NOT NULL UNIQUE,
    kind        TEXT NOT NULL DEFAULT 'openai',
    base_url    TEXT NOT NULL,
    api_key     TEXT NOT NULL DEFAULT '',
    enabled     BOOLEAN NOT NULL DEFAULT TRUE,
    timeout_ms  INTEGER NOT NULL DEFAULT 120000,
    note        TEXT NOT NULL DEFAULT '',
    created_at  BIGINT NOT NULL DEFAULT 0,
    updated_at  BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS ai_models (
    id             TEXT PRIMARY KEY,
    provider_id    TEXT NOT NULL REFERENCES ai_providers(id) ON DELETE CASCADE,
    model          TEXT NOT NULL,
    display_name   TEXT NOT NULL DEFAULT '',
    -- 单价按「每百万 token」记，货币默认人民币
    price_in       DOUBLE PRECISION NOT NULL DEFAULT 0,
    price_out      DOUBLE PRECISION NOT NULL DEFAULT 0,
    price_cache_in DOUBLE PRECISION NOT NULL DEFAULT 0,
    currency       TEXT NOT NULL DEFAULT 'CNY',
    effective_from BIGINT NOT NULL DEFAULT 0,
    enabled        BOOLEAN NOT NULL DEFAULT TRUE,
    created_at     BIGINT NOT NULL DEFAULT 0,
    updated_at     BIGINT NOT NULL DEFAULT 0,
    UNIQUE (provider_id, model)
);

-- 一个功能可以挂多条，priority 小的先试，失败自动降级到下一条
CREATE TABLE IF NOT EXISTS ai_routes (
    feature     TEXT NOT NULL,
    priority    INTEGER NOT NULL DEFAULT 0,
    model_id    TEXT NOT NULL REFERENCES ai_models(id) ON DELETE CASCADE,
    temperature DOUBLE PRECISION NOT NULL DEFAULT 0.7,
    max_tokens  INTEGER NOT NULL DEFAULT 0,
    enabled     BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at  BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (feature, priority)
);

CREATE TABLE IF NOT EXISTS ai_call_logs (
    id               TEXT PRIMARY KEY,
    created_at       BIGINT NOT NULL,
    day              DATE NOT NULL,
    user_id          TEXT NOT NULL DEFAULT '',
    feature          TEXT NOT NULL DEFAULT '',
    provider         TEXT NOT NULL DEFAULT '',
    model            TEXT NOT NULL DEFAULT '',
    tokens_in        INTEGER NOT NULL DEFAULT 0,
    tokens_out       INTEGER NOT NULL DEFAULT 0,
    tokens_cache_read INTEGER NOT NULL DEFAULT 0,
    cost             DOUBLE PRECISION NOT NULL DEFAULT 0,
    latency_ms       INTEGER NOT NULL DEFAULT 0,
    status           TEXT NOT NULL DEFAULT 'ok',
    err_code         TEXT NOT NULL DEFAULT '',
    stream           BOOLEAN NOT NULL DEFAULT FALSE,
    estimated        BOOLEAN NOT NULL DEFAULT FALSE,
    key_source       TEXT NOT NULL DEFAULT 'platform',
    req_id           TEXT NOT NULL DEFAULT '',
    meta             JSONB NOT NULL DEFAULT '{}'::jsonb
);

CREATE INDEX IF NOT EXISTS idx_ai_call_logs_created ON ai_call_logs (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_ai_call_logs_user ON ai_call_logs (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_ai_call_logs_feature ON ai_call_logs (feature, created_at DESC);

CREATE TABLE IF NOT EXISTS ai_usage_daily (
    day               DATE NOT NULL,
    user_id           TEXT NOT NULL DEFAULT '',
    feature           TEXT NOT NULL DEFAULT '',
    model             TEXT NOT NULL DEFAULT '',
    calls             BIGINT NOT NULL DEFAULT 0,
    tokens_in         BIGINT NOT NULL DEFAULT 0,
    tokens_out        BIGINT NOT NULL DEFAULT 0,
    tokens_cache_read BIGINT NOT NULL DEFAULT 0,
    cost              DOUBLE PRECISION NOT NULL DEFAULT 0,
    errors            BIGINT NOT NULL DEFAULT 0,
    updated_at        BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (day, user_id, feature, model)
);

CREATE INDEX IF NOT EXISTS idx_ai_usage_daily_day ON ai_usage_daily (day DESC);

CREATE TABLE IF NOT EXISTS ai_budgets (
    id          TEXT PRIMARY KEY,
    scope       TEXT NOT NULL DEFAULT 'global',
    target      TEXT NOT NULL DEFAULT '',
    period      TEXT NOT NULL DEFAULT 'day',
    limit_tokens BIGINT NOT NULL DEFAULT 0,
    limit_cost  DOUBLE PRECISION NOT NULL DEFAULT 0,
    alert_at    DOUBLE PRECISION NOT NULL DEFAULT 0.8,
    enabled     BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at  BIGINT NOT NULL DEFAULT 0
);
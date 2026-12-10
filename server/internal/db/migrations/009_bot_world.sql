-- 伴侣机器人的“平行世界”：稳定世界档案 + 每天的生活快照 + 短期事实账本
ALTER TABLE bots ADD COLUMN IF NOT EXISTS world_profile JSONB NOT NULL DEFAULT '{}'::jsonb;
ALTER TABLE bots ADD COLUMN IF NOT EXISTS world_version INTEGER NOT NULL DEFAULT 0;

CREATE TABLE IF NOT EXISTS bot_world_days (
    bot_id       TEXT NOT NULL REFERENCES bots(id) ON DELETE CASCADE,
    day          TEXT NOT NULL,
    weather      TEXT NOT NULL DEFAULT '',
    temperature  INTEGER NOT NULL DEFAULT 20,
    outfit       JSONB NOT NULL DEFAULT '{}'::jsonb,
    carry        JSONB NOT NULL DEFAULT '[]'::jsonb,
    mood         TEXT NOT NULL DEFAULT '',
    energy       INTEGER NOT NULL DEFAULT 70,
    events       JSONB NOT NULL DEFAULT '[]'::jsonb,
    moments      JSONB NOT NULL DEFAULT '[]'::jsonb,
    source       TEXT NOT NULL DEFAULT 'generated',
    created_at   BIGINT NOT NULL,
    updated_at   BIGINT NOT NULL,
    PRIMARY KEY (bot_id, day)
);

CREATE TABLE IF NOT EXISTS bot_world_facts (
    bot_id      TEXT NOT NULL REFERENCES bots(id) ON DELETE CASCADE,
    peer_uid    TEXT NOT NULL DEFAULT '',
    fact_key    TEXT NOT NULL,
    fact_value  TEXT NOT NULL,
    expires_at  BIGINT NOT NULL DEFAULT 0,
    updated_at  BIGINT NOT NULL,
    PRIMARY KEY (bot_id, peer_uid, fact_key)
);

CREATE INDEX IF NOT EXISTS idx_bot_world_facts_expire
    ON bot_world_facts (bot_id, peer_uid, expires_at);

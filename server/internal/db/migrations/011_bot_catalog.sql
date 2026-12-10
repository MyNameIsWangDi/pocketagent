-- 官方角色库：每个角色全局唯一，只能被一个用户领养
ALTER TABLE bots ADD COLUMN IF NOT EXISTS claimed_at BIGINT NOT NULL DEFAULT 0;
ALTER TABLE bots ADD COLUMN IF NOT EXISTS claim_status TEXT NOT NULL DEFAULT 'claimed';
ALTER TABLE bots ADD COLUMN IF NOT EXISTS tagline TEXT NOT NULL DEFAULT '';
ALTER TABLE bots ADD COLUMN IF NOT EXISTS category TEXT NOT NULL DEFAULT '';
ALTER TABLE bots ADD COLUMN IF NOT EXISTS sort_order INTEGER NOT NULL DEFAULT 100;
ALTER TABLE bots ADD COLUMN IF NOT EXISTS is_official BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE bots ADD COLUMN IF NOT EXISTS pack_key TEXT NOT NULL DEFAULT '';
ALTER TABLE bots ADD COLUMN IF NOT EXISTS remark TEXT NOT NULL DEFAULT '';
ALTER TABLE bots ADD COLUMN IF NOT EXISTS available_at BIGINT NOT NULL DEFAULT 0;

CREATE TABLE IF NOT EXISTS bot_claim_events (
    id         TEXT PRIMARY KEY,
    bot_id     TEXT NOT NULL,
    uid        TEXT NOT NULL DEFAULT '',
    action     TEXT NOT NULL,
    reason     TEXT NOT NULL DEFAULT '',
    created_at BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_bot_claim_events_bot
    ON bot_claim_events (bot_id, created_at DESC);

CREATE TABLE IF NOT EXISTS bot_relations (
    from_bot_id  TEXT NOT NULL REFERENCES bots(id) ON DELETE CASCADE,
    to_bot_id    TEXT NOT NULL REFERENCES bots(id) ON DELETE CASCADE,
    relation     TEXT NOT NULL DEFAULT 'friend',
    closeness    INTEGER NOT NULL DEFAULT 50,
    notes        TEXT NOT NULL DEFAULT '',
    source       TEXT NOT NULL DEFAULT 'pack',
    created_at   BIGINT NOT NULL,
    updated_at   BIGINT NOT NULL,
    PRIMARY KEY (from_bot_id, to_bot_id)
);

CREATE INDEX IF NOT EXISTS idx_bot_relations_to
    ON bot_relations (to_bot_id, relation);

CREATE TABLE IF NOT EXISTS bot_packs (
    pack_id    TEXT PRIMARY KEY,
    version    INTEGER NOT NULL DEFAULT 0,
    checksum   TEXT NOT NULL DEFAULT '',
    applied_at BIGINT NOT NULL
);

-- 官方角色未领养时的占位账号
INSERT INTO users (id, account, password_hash, nick_name, avatar_seed, signature, created_at, updated_at)
VALUES ('u_system', 'system', '!', '青屿', 0, '官方角色库', 0, 0)
ON CONFLICT (id) DO NOTHING;

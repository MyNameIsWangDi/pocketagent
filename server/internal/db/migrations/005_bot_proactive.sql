-- 机器人人格扩展：陪伴型 / 分身型、语气、主动程度、作息
ALTER TABLE bots ADD COLUMN IF NOT EXISTS kind TEXT NOT NULL DEFAULT 'twin';
ALTER TABLE bots ADD COLUMN IF NOT EXISTS tone TEXT NOT NULL DEFAULT '';
ALTER TABLE bots ADD COLUMN IF NOT EXISTS interests JSONB NOT NULL DEFAULT '[]'::jsonb;
ALTER TABLE bots ADD COLUMN IF NOT EXISTS proactivity TEXT NOT NULL DEFAULT 'normal';
ALTER TABLE bots ADD COLUMN IF NOT EXISTS daily_limit INTEGER NOT NULL DEFAULT 3;
ALTER TABLE bots ADD COLUMN IF NOT EXISTS wake_at INTEGER NOT NULL DEFAULT 480;
ALTER TABLE bots ADD COLUMN IF NOT EXISTS sleep_at INTEGER NOT NULL DEFAULT 1410;
ALTER TABLE bots ADD COLUMN IF NOT EXISTS next_proactive_at BIGINT NOT NULL DEFAULT 0;

-- 每个机器人 × 每个聊天对象的独立记忆
CREATE TABLE IF NOT EXISTS bot_memories (
    id          TEXT PRIMARY KEY,
    bot_id      TEXT NOT NULL REFERENCES bots(id) ON DELETE CASCADE,
    owner_uid   TEXT NOT NULL,
    peer_uid    TEXT NOT NULL,
    mem_key     TEXT NOT NULL,
    content     TEXT NOT NULL,
    weight      INTEGER NOT NULL DEFAULT 1,
    source      TEXT NOT NULL DEFAULT 'chat',
    created_at  BIGINT NOT NULL,
    updated_at  BIGINT NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_bot_memories_key
    ON bot_memories (bot_id, peer_uid, mem_key);
CREATE INDEX IF NOT EXISTS idx_bot_memories_peer
    ON bot_memories (bot_id, peer_uid, updated_at DESC);

-- 机器人 × 聊天对象的关系状态与主动消息节奏
CREATE TABLE IF NOT EXISTS bot_threads (
    bot_id            TEXT NOT NULL REFERENCES bots(id) ON DELETE CASCADE,
    peer_uid          TEXT NOT NULL,
    conv_id           TEXT NOT NULL DEFAULT '',
    relation_stage    TEXT NOT NULL DEFAULT 'new',
    proactive_day     TEXT NOT NULL DEFAULT '',
    proactive_count   INTEGER NOT NULL DEFAULT 0,
    last_proactive_at BIGINT NOT NULL DEFAULT 0,
    last_user_at      BIGINT NOT NULL DEFAULT 0,
    muted             BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at        BIGINT NOT NULL,
    PRIMARY KEY (bot_id, peer_uid)
);

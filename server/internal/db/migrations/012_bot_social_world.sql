-- 机器人之间的关系记忆与共享世界事件
CREATE TABLE IF NOT EXISTS bot_relation_memories (
    id           TEXT PRIMARY KEY,
    bot_id       TEXT NOT NULL REFERENCES bots(id) ON DELETE CASCADE,
    peer_bot_id  TEXT NOT NULL REFERENCES bots(id) ON DELETE CASCADE,
    content      TEXT NOT NULL,
    memory_day   TEXT NOT NULL DEFAULT '',
    source       TEXT NOT NULL DEFAULT 'pack',
    created_at   BIGINT NOT NULL,
    updated_at   BIGINT NOT NULL,
    UNIQUE (bot_id, peer_bot_id, content)
);

CREATE INDEX IF NOT EXISTS idx_bot_relation_memories_bot
    ON bot_relation_memories (bot_id, peer_bot_id, updated_at DESC);

CREATE TABLE IF NOT EXISTS bot_world_events (
    id           TEXT PRIMARY KEY,
    title        TEXT NOT NULL,
    detail       TEXT NOT NULL DEFAULT '',
    place        TEXT NOT NULL DEFAULT '',
    event_day    TEXT NOT NULL DEFAULT '',
    participants JSONB NOT NULL DEFAULT '[]'::jsonb,
    visible_all  BOOLEAN NOT NULL DEFAULT FALSE,
    source       TEXT NOT NULL DEFAULT 'pack',
    created_at   BIGINT NOT NULL,
    expires_at   BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_bot_world_events_recent
    ON bot_world_events (created_at DESC);

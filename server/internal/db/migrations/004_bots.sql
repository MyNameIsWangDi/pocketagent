-- 用户自建机器人：id 与 users.id 相同，机器人以真实账号身份在会话里发消息
CREATE TABLE IF NOT EXISTS bots (
    id          TEXT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    owner_uid   TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name        TEXT NOT NULL,
    avatar_seed INTEGER NOT NULL DEFAULT 0,
    persona     TEXT NOT NULL DEFAULT '',
    tools       JSONB NOT NULL DEFAULT '[]'::jsonb,
    enabled     BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  BIGINT NOT NULL,
    updated_at  BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_bots_owner ON bots (owner_uid, created_at);

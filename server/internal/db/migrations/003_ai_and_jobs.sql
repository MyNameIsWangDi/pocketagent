-- AI 助手固定账号：消息表 from_uid 外键需要它存在
INSERT INTO users (
    id, account, password_hash, nick_name, avatar_seed, signature,
    created_at, updated_at
) VALUES (
    'u_ai_bot', 'ai_bot', '!', '小助手', 5, '在每个聊天里 @我 就能用',
    (EXTRACT(EPOCH FROM now()) * 1000)::bigint,
    (EXTRACT(EPOCH FROM now()) * 1000)::bigint
) ON CONFLICT DO NOTHING;

-- 每个用户每天的小助手调用计数
CREATE TABLE IF NOT EXISTS ai_usage (
    user_id     TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    day         TEXT NOT NULL,
    count       INTEGER NOT NULL DEFAULT 0,
    updated_at  BIGINT NOT NULL,
    PRIMARY KEY (user_id, day)
);

CREATE INDEX IF NOT EXISTS idx_ai_usage_day ON ai_usage (day);

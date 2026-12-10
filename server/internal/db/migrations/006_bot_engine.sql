-- 伴侣引擎：关系状态、未回计数与消息节奏
ALTER TABLE bot_threads ADD COLUMN IF NOT EXISTS unanswered_count INTEGER NOT NULL DEFAULT 0;
ALTER TABLE bot_threads ADD COLUMN IF NOT EXISTS last_topic TEXT NOT NULL DEFAULT '';
ALTER TABLE bot_threads ADD COLUMN IF NOT EXISTS mood TEXT NOT NULL DEFAULT '';
ALTER TABLE bot_threads ADD COLUMN IF NOT EXISTS stage_score INTEGER NOT NULL DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_social_docs_bot_bubble
    ON social_docs (kind, created_at)
    WHERE deleted = FALSE;

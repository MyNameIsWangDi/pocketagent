-- 拟人化：话量、会话阶段、未回问题追踪
ALTER TABLE bots ADD COLUMN IF NOT EXISTS verbosity TEXT NOT NULL DEFAULT 'normal';

ALTER TABLE bot_threads ADD COLUMN IF NOT EXISTS phase TEXT NOT NULL DEFAULT '';
ALTER TABLE bot_threads ADD COLUMN IF NOT EXISTS last_question_at BIGINT NOT NULL DEFAULT 0;
ALTER TABLE bot_threads ADD COLUMN IF NOT EXISTS last_question_text TEXT NOT NULL DEFAULT '';
ALTER TABLE bot_threads ADD COLUMN IF NOT EXISTS chase_count INTEGER NOT NULL DEFAULT 0;
ALTER TABLE bot_threads ADD COLUMN IF NOT EXISTS awaiting_reply_since BIGINT NOT NULL DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_social_docs_bot_due
    ON social_docs (kind, updated_at)
    WHERE deleted = FALSE;

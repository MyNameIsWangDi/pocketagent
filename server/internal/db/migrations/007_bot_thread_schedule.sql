-- bot_threads 的主动消息节奏字段（005 里误加到了 bots 表）
ALTER TABLE bot_threads ADD COLUMN IF NOT EXISTS next_proactive_at BIGINT NOT NULL DEFAULT 0;
ALTER TABLE bot_threads ADD COLUMN IF NOT EXISTS last_reply_at BIGINT NOT NULL DEFAULT 0;

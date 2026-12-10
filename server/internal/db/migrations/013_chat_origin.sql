ALTER TABLE conversations ADD COLUMN IF NOT EXISTS origin_post_id TEXT NOT NULL DEFAULT '';

CREATE INDEX IF NOT EXISTS idx_conversations_origin_post
    ON conversations (origin_post_id) WHERE origin_post_id <> '';

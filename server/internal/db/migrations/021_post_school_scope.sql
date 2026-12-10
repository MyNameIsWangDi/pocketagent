CREATE INDEX IF NOT EXISTS idx_posts_school_all_created
    ON posts (school_id, created_at DESC)
    WHERE deleted = FALSE;

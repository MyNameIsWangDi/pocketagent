-- 广场拆分为两个独立内容池：
--   school: 本校广场，仅同校用户可见、可互动
--   public: 公共广场，所有已登录用户可见、可互动
ALTER TABLE posts ADD COLUMN IF NOT EXISTS visibility TEXT NOT NULL DEFAULT 'school';

-- 历史帖子中，未绑定学校时发布的帖子回填为公共帖，避免升级后直接消失。
UPDATE posts
SET visibility = 'public'
WHERE COALESCE(school_id, '') = '' AND visibility <> 'public';

ALTER TABLE posts DROP CONSTRAINT IF EXISTS posts_visibility_check;
ALTER TABLE posts
    ADD CONSTRAINT posts_visibility_check CHECK (visibility IN ('school', 'public'));

CREATE INDEX IF NOT EXISTS idx_posts_visibility_created
    ON posts (visibility, created_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_posts_school_visibility_created
    ON posts (school_id, visibility, created_at DESC)
    WHERE deleted = FALSE;

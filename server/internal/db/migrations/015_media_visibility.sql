ALTER TABLE media_files ADD COLUMN IF NOT EXISTS visibility TEXT NOT NULL DEFAULT 'public';
CREATE INDEX IF NOT EXISTS media_files_visibility_idx ON media_files(visibility);

-- 历史聊天里的图片 / 视频 / 语音 / 文件回填为私密；
-- 头像和广场帖子的媒体不在这里，保持公开直链。
UPDATE media_files mf
SET visibility = 'private'
WHERE mf.visibility = 'public'
  AND EXISTS (
    SELECT 1 FROM messages m
    WHERE m.kind IN ('image', 'video', 'voice', 'file')
      AND m.payload->>'imageUrl' LIKE '%/media/' || mf.id || '.%'
  );

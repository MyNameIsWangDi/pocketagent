-- 消息级 MIME：列表和气泡无需下载文件即可显示准确类型。
ALTER TABLE messages ADD COLUMN IF NOT EXISTS mime TEXT NOT NULL DEFAULT '';

CREATE INDEX IF NOT EXISTS idx_messages_mime ON messages (mime) WHERE mime <> '';

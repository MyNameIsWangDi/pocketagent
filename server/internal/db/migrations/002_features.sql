-- 资料补充字段
ALTER TABLE users ADD COLUMN IF NOT EXISTS nudge_suffix TEXT NOT NULL DEFAULT '';
ALTER TABLE users ADD COLUMN IF NOT EXISTS lat DOUBLE PRECISION NOT NULL DEFAULT 0;
ALTER TABLE users ADD COLUMN IF NOT EXISTS lng DOUBLE PRECISION NOT NULL DEFAULT 0;
ALTER TABLE users ADD COLUMN IF NOT EXISTS loc_at BIGINT NOT NULL DEFAULT 0;
ALTER TABLE users ADD COLUMN IF NOT EXISTS ban_reason TEXT NOT NULL DEFAULT '';
ALTER TABLE users ADD COLUMN IF NOT EXISTS invite_code TEXT NOT NULL DEFAULT '';
ALTER TABLE users ADD COLUMN IF NOT EXISTS invited_by TEXT NOT NULL DEFAULT '';
ALTER TABLE users ADD COLUMN IF NOT EXISTS banned_until BIGINT NOT NULL DEFAULT 0;

CREATE UNIQUE INDEX IF NOT EXISTS idx_users_invite_code
    ON users (invite_code) WHERE invite_code <> '';
CREATE INDEX IF NOT EXISTS idx_users_last_seen ON users (last_seen_at DESC);

-- 好友备注 / 星标 / 单项权限（仅本人视角）
CREATE TABLE IF NOT EXISTS friend_meta (
    owner_uid     TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    peer_uid      TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    remark        TEXT NOT NULL DEFAULT '',
    starred       BOOLEAN NOT NULL DEFAULT FALSE,
    chat_only     BOOLEAN NOT NULL DEFAULT FALSE,
    hide_timeline BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at    BIGINT NOT NULL,
    PRIMARY KEY (owner_uid, peer_uid)
);

-- 会话补充字段
ALTER TABLE conversations ADD COLUMN IF NOT EXISTS essence JSONB NOT NULL DEFAULT '[]'::jsonb;
ALTER TABLE conversations ADD COLUMN IF NOT EXISTS butler JSONB NOT NULL DEFAULT '{}'::jsonb;
ALTER TABLE conversations ADD COLUMN IF NOT EXISTS city TEXT NOT NULL DEFAULT '';
ALTER TABLE conversations ADD COLUMN IF NOT EXISTS join_code TEXT NOT NULL DEFAULT '';
ALTER TABLE conversation_members ADD COLUMN IF NOT EXISTS hidden_at BIGINT NOT NULL DEFAULT 0;

-- 帖子补充字段
ALTER TABLE posts ADD COLUMN IF NOT EXISTS accepted_comment_id TEXT NOT NULL DEFAULT '';
ALTER TABLE posts ADD COLUMN IF NOT EXISTS ai_edited BOOLEAN NOT NULL DEFAULT FALSE;

-- 举报
CREATE TABLE IF NOT EXISTS reports (
    id           TEXT PRIMARY KEY,
    reporter_uid TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    target_type  TEXT NOT NULL,
    target_id    TEXT NOT NULL DEFAULT '',
    target_uid   TEXT NOT NULL DEFAULT '',
    reason       TEXT NOT NULL DEFAULT '',
    detail       TEXT NOT NULL DEFAULT '',
    status       TEXT NOT NULL DEFAULT 'open',
    handling     TEXT NOT NULL DEFAULT '',
    created_at   BIGINT NOT NULL,
    handled_at   BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_reports_status ON reports (status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_reports_reporter ON reports (reporter_uid, created_at DESC);

-- 媒体文件
CREATE TABLE IF NOT EXISTS media_files (
    id          TEXT PRIMARY KEY,
    owner_uid   TEXT NOT NULL,
    kind        TEXT NOT NULL DEFAULT 'image',
    mime        TEXT NOT NULL DEFAULT '',
    ext         TEXT NOT NULL DEFAULT '',
    size_bytes  BIGINT NOT NULL DEFAULT 0,
    path        TEXT NOT NULL DEFAULT '',
    created_at  BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_media_owner ON media_files (owner_uid, created_at DESC);

-- AI 伙伴云同步
CREATE TABLE IF NOT EXISTS companions (
    user_id     TEXT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    companion   JSONB NOT NULL DEFAULT '{}'::jsonb,
    memories    JSONB NOT NULL DEFAULT '[]'::jsonb,
    updated_at  BIGINT NOT NULL
);

-- 课表 / DDL
CREATE TABLE IF NOT EXISTS schedules (
    user_id     TEXT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    data        JSONB NOT NULL DEFAULT '{}'::jsonb,
    updated_at  BIGINT NOT NULL
);

-- 校园集市（保留独立条目，广场帖子里的商品仍在 posts.product）
CREATE TABLE IF NOT EXISTS market_items (
    id           TEXT PRIMARY KEY,
    seller_uid   TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title        TEXT NOT NULL,
    description  TEXT NOT NULL DEFAULT '',
    price_cents  BIGINT NOT NULL DEFAULT 0,
    category     TEXT NOT NULL DEFAULT '其他',
    condition    TEXT NOT NULL DEFAULT '九成新',
    campus       TEXT NOT NULL DEFAULT '',
    status       TEXT NOT NULL DEFAULT 'active',
    images       JSONB NOT NULL DEFAULT '[]'::jsonb,
    deleted      BOOLEAN NOT NULL DEFAULT FALSE,
    created_at   BIGINT NOT NULL,
    updated_at   BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_market_created ON market_items (created_at DESC) WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_market_seller ON market_items (seller_uid, created_at DESC);

-- 通用文档表：承载轻量社交玩法（故事 / 漂流瓶 / 辩论 / 习惯 ...）
CREATE TABLE IF NOT EXISTS social_docs (
    id          TEXT PRIMARY KEY,
    kind        TEXT NOT NULL,
    owner_uid   TEXT NOT NULL DEFAULT '',
    ref_id      TEXT NOT NULL DEFAULT '',
    scope       TEXT NOT NULL DEFAULT '',
    data        JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at  BIGINT NOT NULL,
    updated_at  BIGINT NOT NULL,
    deleted     BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX IF NOT EXISTS idx_docs_kind_created ON social_docs (kind, created_at DESC) WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_docs_owner ON social_docs (owner_uid, kind, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_docs_ref ON social_docs (ref_id, kind);

-- 通用关系边：成员 / 点赞 / 投票 / 订阅 / 领取 ...
CREATE TABLE IF NOT EXISTS social_edges (
    kind        TEXT NOT NULL,
    from_id     TEXT NOT NULL,
    to_id       TEXT NOT NULL,
    data        JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at  BIGINT NOT NULL,
    PRIMARY KEY (kind, from_id, to_id)
);

CREATE INDEX IF NOT EXISTS idx_edges_to ON social_edges (kind, to_id);

-- 反馈
CREATE TABLE IF NOT EXISTS feedback (
    id          TEXT PRIMARY KEY,
    user_id     TEXT NOT NULL,
    content     TEXT NOT NULL,
    contact     TEXT NOT NULL DEFAULT '',
    created_at  BIGINT NOT NULL
);

-- 搜索热词
CREATE TABLE IF NOT EXISTS search_hot (
    keyword     TEXT PRIMARY KEY,
    hits        BIGINT NOT NULL DEFAULT 0,
    updated_at  BIGINT NOT NULL
);

-- 邀请记录
CREATE TABLE IF NOT EXISTS invites (
    id           TEXT PRIMARY KEY,
    inviter_uid  TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    invitee_uid  TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at   BIGINT NOT NULL,
    UNIQUE (invitee_uid)
);

CREATE INDEX IF NOT EXISTS idx_invites_inviter ON invites (inviter_uid, created_at DESC);

-- 公告
CREATE TABLE IF NOT EXISTS announcements (
    id          TEXT PRIMARY KEY,
    text        TEXT NOT NULL,
    created_at  BIGINT NOT NULL,
    active      BOOLEAN NOT NULL DEFAULT TRUE
);

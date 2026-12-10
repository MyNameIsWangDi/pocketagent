CREATE TABLE IF NOT EXISTS users (
    id                 TEXT PRIMARY KEY,
    account            TEXT NOT NULL UNIQUE,
    password_hash      TEXT NOT NULL,
    nick_name          TEXT NOT NULL,
    avatar_seed        INTEGER NOT NULL DEFAULT 0,
    avatar_url         TEXT NOT NULL DEFAULT '',
    signature          TEXT NOT NULL DEFAULT '',
    campus             TEXT NOT NULL DEFAULT '',
    department         TEXT NOT NULL DEFAULT '',
    grade              TEXT NOT NULL DEFAULT '',
    interests          JSONB NOT NULL DEFAULT '[]'::jsonb,
    privacy            JSONB NOT NULL DEFAULT '{"timelineVisibility":"public","showOnlineStatus":true,"readReceipts":true,"blockedWords":[],"whoCanAddMe":"everyone","whoCanDm":"everyone"}'::jsonb,
    is_admin           BOOLEAN NOT NULL DEFAULT FALSE,
    credit_score       INTEGER NOT NULL DEFAULT 100,
    credit_level       TEXT NOT NULL DEFAULT '',
    badges             JSONB NOT NULL DEFAULT '[]'::jsonb,
    mbti               TEXT NOT NULL DEFAULT '',
    social_manual      TEXT NOT NULL DEFAULT '',
    auto_reply_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    auto_reply_rule    TEXT NOT NULL DEFAULT '',
    created_at         BIGINT NOT NULL,
    updated_at         BIGINT NOT NULL,
    last_seen_at       BIGINT NOT NULL DEFAULT 0,
    banned_until       BIGINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_users_account_lower ON users (LOWER(account));
CREATE INDEX IF NOT EXISTS idx_users_nick_name ON users (nick_name);

CREATE TABLE IF NOT EXISTS sessions (
    id           TEXT PRIMARY KEY,
    user_id      TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash   TEXT NOT NULL UNIQUE,
    created_at   BIGINT NOT NULL,
    expires_at   BIGINT NOT NULL,
    last_seen_at BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_sessions_user ON sessions (user_id);
CREATE INDEX IF NOT EXISTS idx_sessions_expiry ON sessions (expires_at);

CREATE TABLE IF NOT EXISTS friendships (
    user_a      TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    user_b      TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at  BIGINT NOT NULL,
    PRIMARY KEY (user_a, user_b),
    CHECK (user_a < user_b)
);

CREATE INDEX IF NOT EXISTS idx_friendships_b ON friendships (user_b);

CREATE TABLE IF NOT EXISTS friend_requests (
    id          TEXT PRIMARY KEY,
    from_uid    TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    to_uid      TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    note        TEXT NOT NULL DEFAULT '',
    source      TEXT NOT NULL DEFAULT 'search',
    status      TEXT NOT NULL DEFAULT 'pending',
    created_at  BIGINT NOT NULL,
    updated_at  BIGINT NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_friend_requests_pending
    ON friend_requests (from_uid, to_uid) WHERE status = 'pending';
CREATE INDEX IF NOT EXISTS idx_friend_requests_to ON friend_requests (to_uid, status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_friend_requests_from ON friend_requests (from_uid, status, created_at DESC);

CREATE TABLE IF NOT EXISTS conversations (
    id                 TEXT PRIMARY KEY,
    type               TEXT NOT NULL CHECK (type IN ('single', 'group', 'public')),
    name               TEXT NOT NULL DEFAULT '',
    avatar_seed        INTEGER NOT NULL DEFAULT 0,
    avatar_url         TEXT NOT NULL DEFAULT '',
    owner_uid          TEXT NOT NULL DEFAULT '',
    announcement       TEXT NOT NULL DEFAULT '',
    pinned_message     JSONB,
    slow_mode_seconds  INTEGER NOT NULL DEFAULT 0,
    discoverable       BOOLEAN NOT NULL DEFAULT FALSE,
    description        TEXT NOT NULL DEFAULT '',
    tags               JSONB NOT NULL DEFAULT '[]'::jsonb,
    created_at         BIGINT NOT NULL,
    updated_at         BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_conversations_type ON conversations (type);
CREATE INDEX IF NOT EXISTS idx_conversations_discoverable ON conversations (discoverable, updated_at DESC);

CREATE TABLE IF NOT EXISTS conversation_members (
    conv_id       TEXT NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    user_id       TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role          TEXT NOT NULL DEFAULT 'member',
    joined_at     BIGINT NOT NULL,
    last_read_at  BIGINT NOT NULL DEFAULT 0,
    unread_count  INTEGER NOT NULL DEFAULT 0,
    pinned        BOOLEAN NOT NULL DEFAULT FALSE,
    muted         BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (conv_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_conversation_members_user ON conversation_members (user_id, conv_id);

CREATE TABLE IF NOT EXISTS messages (
    id          TEXT PRIMARY KEY,
    conv_id     TEXT NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    from_uid    TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    kind        TEXT NOT NULL DEFAULT 'text',
    text        TEXT NOT NULL DEFAULT '',
    payload     JSONB NOT NULL DEFAULT '{}'::jsonb,
    cards       JSONB NOT NULL DEFAULT '[]'::jsonb,
    trace       JSONB NOT NULL DEFAULT '[]'::jsonb,
    ai_name     TEXT NOT NULL DEFAULT '',
    ai_stage    INTEGER NOT NULL DEFAULT 0,
    ai_theme    TEXT NOT NULL DEFAULT '',
    ai_level    INTEGER NOT NULL DEFAULT 0,
    reply_to    JSONB,
    mentions    JSONB NOT NULL DEFAULT '[]'::jsonb,
    recalled    BOOLEAN NOT NULL DEFAULT FALSE,
    created_at  BIGINT NOT NULL,
    edited_at   BIGINT NOT NULL DEFAULT 0,
    client_id   TEXT NOT NULL DEFAULT ''
);

CREATE INDEX IF NOT EXISTS idx_messages_conv_created ON messages (conv_id, created_at DESC);
CREATE UNIQUE INDEX IF NOT EXISTS idx_messages_client_id
    ON messages (conv_id, client_id) WHERE client_id <> '';

CREATE TABLE IF NOT EXISTS message_reads (
    message_id  TEXT NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
    user_id     TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    read_at     BIGINT NOT NULL,
    PRIMARY KEY (message_id, user_id)
);

CREATE TABLE IF NOT EXISTS posts (
    id              TEXT PRIMARY KEY,
    author_uid      TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    text            TEXT NOT NULL DEFAULT '',
    images          JSONB NOT NULL DEFAULT '[]'::jsonb,
    videos          JSONB NOT NULL DEFAULT '[]'::jsonb,
    cards           JSONB NOT NULL DEFAULT '[]'::jsonb,
    category        TEXT NOT NULL DEFAULT '校园动态',
    tags            JSONB NOT NULL DEFAULT '[]'::jsonb,
    product         JSONB,
    activity        JSONB,
    lost_found      JSONB,
    errand          JSONB,
    course_review   JSONB,
    carpool         JSONB,
    food_review     JSONB,
    wanted          JSONB,
    anonymous       BOOLEAN NOT NULL DEFAULT FALSE,
    anon_alias      TEXT NOT NULL DEFAULT '',
    campus          TEXT NOT NULL DEFAULT '',
    allow_comments  BOOLEAN NOT NULL DEFAULT TRUE,
    comment_to_chat BOOLEAN NOT NULL DEFAULT FALSE,
    sync_to_profile BOOLEAN NOT NULL DEFAULT TRUE,
    review_status   TEXT NOT NULL DEFAULT 'approved',
    review_reason   TEXT NOT NULL DEFAULT '',
    pinned          BOOLEAN NOT NULL DEFAULT FALSE,
    featured        BOOLEAN NOT NULL DEFAULT FALSE,
    deleted         BOOLEAN NOT NULL DEFAULT FALSE,
    created_at      BIGINT NOT NULL,
    updated_at      BIGINT NOT NULL,
    publish_at      BIGINT NOT NULL DEFAULT 0,
    like_count      INTEGER NOT NULL DEFAULT 0,
    comment_count   INTEGER NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_posts_created ON posts (created_at DESC) WHERE deleted = FALSE;
CREATE INDEX IF NOT EXISTS idx_posts_author ON posts (author_uid, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_posts_category ON posts (category, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_posts_review ON posts (review_status, created_at DESC);

CREATE TABLE IF NOT EXISTS post_likes (
    post_id     TEXT NOT NULL REFERENCES posts(id) ON DELETE CASCADE,
    user_id     TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at  BIGINT NOT NULL,
    PRIMARY KEY (post_id, user_id)
);

CREATE TABLE IF NOT EXISTS post_favorites (
    post_id     TEXT NOT NULL REFERENCES posts(id) ON DELETE CASCADE,
    user_id     TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at  BIGINT NOT NULL,
    PRIMARY KEY (post_id, user_id)
);

CREATE TABLE IF NOT EXISTS comments (
    id           TEXT PRIMARY KEY,
    post_id      TEXT NOT NULL REFERENCES posts(id) ON DELETE CASCADE,
    author_uid   TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    text         TEXT NOT NULL,
    root_id      TEXT NOT NULL DEFAULT '',
    reply_to_id  TEXT NOT NULL DEFAULT '',
    anonymous    BOOLEAN NOT NULL DEFAULT FALSE,
    anon_alias   TEXT NOT NULL DEFAULT '',
    accepted     BOOLEAN NOT NULL DEFAULT FALSE,
    deleted      BOOLEAN NOT NULL DEFAULT FALSE,
    created_at   BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_comments_post ON comments (post_id, created_at ASC);
CREATE INDEX IF NOT EXISTS idx_comments_root ON comments (root_id, created_at ASC);

CREATE TABLE IF NOT EXISTS notifications (
    id           TEXT PRIMARY KEY,
    user_id      TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type         TEXT NOT NULL DEFAULT 'comment',
    post_id      TEXT NOT NULL DEFAULT '',
    comment_id   TEXT NOT NULL DEFAULT '',
    text         TEXT NOT NULL DEFAULT '',
    post_preview TEXT NOT NULL DEFAULT '',
    actor_uid    TEXT NOT NULL DEFAULT '',
    read         BOOLEAN NOT NULL DEFAULT FALSE,
    created_at   BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_notifications_user ON notifications (user_id, read, created_at DESC);

CREATE TABLE IF NOT EXISTS blocks (
    user_id     TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    target_uid  TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at  BIGINT NOT NULL,
    PRIMARY KEY (user_id, target_uid)
);

CREATE TABLE IF NOT EXISTS feed_feedback (
    user_id     TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    post_id     TEXT NOT NULL,
    action      TEXT NOT NULL,
    created_at  BIGINT NOT NULL,
    PRIMARY KEY (user_id, post_id, action)
);

CREATE TABLE IF NOT EXISTS topic_follows (
    user_id     TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    tag         TEXT NOT NULL,
    created_at  BIGINT NOT NULL,
    PRIMARY KEY (user_id, tag)
);

CREATE TABLE IF NOT EXISTS user_follows (
    follower_uid TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    followee_uid TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at   BIGINT NOT NULL,
    PRIMARY KEY (follower_uid, followee_uid)
);

CREATE TABLE IF NOT EXISTS match_queue (
    user_id      TEXT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    topics       JSONB NOT NULL DEFAULT '[]'::jsonb,
    same_campus  BOOLEAN NOT NULL DEFAULT FALSE,
    same_grade   BOOLEAN NOT NULL DEFAULT FALSE,
    anonymous    BOOLEAN NOT NULL DEFAULT FALSE,
    status       TEXT NOT NULL DEFAULT 'waiting',
    matched_uid  TEXT NOT NULL DEFAULT '',
    conv_id      TEXT NOT NULL DEFAULT '',
    created_at   BIGINT NOT NULL,
    updated_at   BIGINT NOT NULL,
    expires_at   BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_match_queue_status ON match_queue (status, created_at);

CREATE TABLE IF NOT EXISTS match_history (
    id          TEXT PRIMARY KEY,
    user_id     TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    peer_uid    TEXT NOT NULL DEFAULT '',
    conv_id     TEXT NOT NULL DEFAULT '',
    topics      JSONB NOT NULL DEFAULT '[]'::jsonb,
    anonymous   BOOLEAN NOT NULL DEFAULT FALSE,
    result      TEXT NOT NULL DEFAULT '',
    created_at  BIGINT NOT NULL
);

CREATE TABLE IF NOT EXISTS admin_audit_logs (
    id           TEXT PRIMARY KEY,
    admin_uid    TEXT NOT NULL,
    action       TEXT NOT NULL,
    target_type  TEXT NOT NULL DEFAULT '',
    target_id    TEXT NOT NULL DEFAULT '',
    detail       JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at   BIGINT NOT NULL
);

INSERT INTO conversations (
    id, type, name, avatar_seed, owner_uid, announcement, description, tags,
    created_at, updated_at
) VALUES (
    'public_lobby', 'public', '公共消息', 0, '', '欢迎来到公共消息，所有人都能在这里聊天',
    '所有同学都能发言的公共频道', '[]'::jsonb,
    (EXTRACT(EPOCH FROM NOW()) * 1000)::BIGINT,
    (EXTRACT(EPOCH FROM NOW()) * 1000)::BIGINT
) ON CONFLICT (id) DO NOTHING;


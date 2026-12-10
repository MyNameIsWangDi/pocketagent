CREATE TABLE IF NOT EXISTS schools (
    id          TEXT PRIMARY KEY,
    name        TEXT NOT NULL,
    short_name  TEXT NOT NULL DEFAULT '',
    city        TEXT NOT NULL DEFAULT '',
    domains     JSONB NOT NULL DEFAULT '[]'::jsonb,
    status      TEXT NOT NULL DEFAULT 'active',
    sort        INT NOT NULL DEFAULT 0,
    created_at  BIGINT NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_schools_name_lower ON schools (LOWER(name));
CREATE INDEX IF NOT EXISTS idx_schools_status_sort ON schools (status, sort);

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS school_id TEXT NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS school_verified BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS school_bound_at BIGINT NOT NULL DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_users_school ON users (school_id);

ALTER TABLE market_items
    ADD COLUMN IF NOT EXISTS school_id TEXT NOT NULL DEFAULT '';

CREATE INDEX IF NOT EXISTS idx_market_school_created
    ON market_items (school_id, created_at DESC) WHERE deleted = FALSE;

ALTER TABLE posts
    ADD COLUMN IF NOT EXISTS school_id TEXT NOT NULL DEFAULT '';

CREATE INDEX IF NOT EXISTS idx_posts_school_created
    ON posts (school_id, created_at DESC) WHERE deleted = FALSE AND product IS NOT NULL;

CREATE TABLE IF NOT EXISTS school_requests (
    id             TEXT PRIMARY KEY,
    requester_uid  TEXT NOT NULL,
    name           TEXT NOT NULL,
    city           TEXT NOT NULL DEFAULT '',
    note           TEXT NOT NULL DEFAULT '',
    status         TEXT NOT NULL DEFAULT 'pending',
    created_at     BIGINT NOT NULL,
    resolved_at    BIGINT NOT NULL DEFAULT 0,
    resolved_by    TEXT NOT NULL DEFAULT ''
);

CREATE INDEX IF NOT EXISTS idx_school_requests_status
    ON school_requests (status, created_at DESC);

CREATE TABLE IF NOT EXISTS school_verify_codes (
    id          TEXT PRIMARY KEY,
    user_id     TEXT NOT NULL,
    email       TEXT NOT NULL,
    code_hash   TEXT NOT NULL,
    expires_at  BIGINT NOT NULL,
    used_at     BIGINT NOT NULL DEFAULT 0,
    created_at  BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_school_verify_user
    ON school_verify_codes (user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS school_packs (
    pack_id     TEXT PRIMARY KEY,
    version     INT NOT NULL,
    checksum    TEXT NOT NULL,
    applied_at  BIGINT NOT NULL
);

CREATE TABLE IF NOT EXISTS identity_verifications (
    id             TEXT PRIMARY KEY,
    user_id        TEXT NOT NULL,
    school_id      TEXT NOT NULL,
    real_name      TEXT NOT NULL,
    gender         TEXT NOT NULL DEFAULT '',
    student_no     TEXT NOT NULL,
    department     TEXT NOT NULL DEFAULT '',
    campus_role    TEXT NOT NULL DEFAULT '学生',
    enroll_year    INT NOT NULL DEFAULT 0,
    note           TEXT NOT NULL DEFAULT '',
    photo_file_id  TEXT NOT NULL DEFAULT '',
    status         TEXT NOT NULL DEFAULT 'pending',
    review_reason  TEXT NOT NULL DEFAULT '',
    reviewed_by    TEXT NOT NULL DEFAULT '',
    reviewed_at    BIGINT NOT NULL DEFAULT 0,
    created_at     BIGINT NOT NULL,
    updated_at     BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_identity_status
    ON identity_verifications (status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_identity_user
    ON identity_verifications (user_id, created_at DESC);

-- 同一账号同时只能有一条待审记录。
CREATE UNIQUE INDEX IF NOT EXISTS idx_identity_pending_user
    ON identity_verifications (user_id) WHERE status = 'pending';

-- 同一学校的同一学号只能认证一个账号。
CREATE UNIQUE INDEX IF NOT EXISTS idx_identity_credential
    ON identity_verifications (school_id, LOWER(student_no))
    WHERE status = 'approved' AND student_no <> '';

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS identity_status TEXT NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS identity_verified BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX IF NOT EXISTS idx_users_identity
    ON users (identity_status, identity_verified);

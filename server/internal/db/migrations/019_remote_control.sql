CREATE TABLE IF NOT EXISTS remote_devices (
    id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL,
    name TEXT NOT NULL,
    platform TEXT NOT NULL,
    client_version TEXT NOT NULL DEFAULT '',
    last_seen_at BIGINT NOT NULL DEFAULT 0,
    created_at BIGINT NOT NULL,
    updated_at BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS remote_devices_user_idx
    ON remote_devices (user_id, last_seen_at DESC);

CREATE TABLE IF NOT EXISTS remote_pair_codes (
    code TEXT PRIMARY KEY,
    user_id TEXT NOT NULL,
    device_id TEXT NOT NULL,
    permissions JSONB NOT NULL DEFAULT '[]'::jsonb,
    expires_at BIGINT NOT NULL,
    used_at BIGINT,
    created_at BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS remote_pair_codes_user_idx
    ON remote_pair_codes (user_id, expires_at DESC);

CREATE TABLE IF NOT EXISTS remote_sessions (
    id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL,
    controller_device_id TEXT NOT NULL,
    target_device_id TEXT NOT NULL,
    permissions JSONB NOT NULL DEFAULT '[]'::jsonb,
    status TEXT NOT NULL DEFAULT 'active',
    expires_at BIGINT NOT NULL,
    created_at BIGINT NOT NULL,
    revoked_at BIGINT
);

CREATE INDEX IF NOT EXISTS remote_sessions_target_idx
    ON remote_sessions (target_device_id, status, expires_at);

CREATE INDEX IF NOT EXISTS remote_sessions_user_idx
    ON remote_sessions (user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS remote_commands (
    id TEXT PRIMARY KEY,
    request_id TEXT NOT NULL DEFAULT '',
    session_id TEXT NOT NULL,
    target_device_id TEXT NOT NULL,
    type TEXT NOT NULL,
    payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    status TEXT NOT NULL DEFAULT 'pending',
    result JSONB,
    error TEXT NOT NULL DEFAULT '',
    attempts INTEGER NOT NULL DEFAULT 0,
    created_at BIGINT NOT NULL,
    delivered_at BIGINT,
    finished_at BIGINT,
    expires_at BIGINT NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS remote_commands_request_idx
    ON remote_commands (session_id, request_id)
    WHERE request_id <> '';

CREATE INDEX IF NOT EXISTS remote_commands_poll_idx
    ON remote_commands (target_device_id, status, created_at)
    WHERE status IN ('pending', 'delivered', 'running');

CREATE INDEX IF NOT EXISTS remote_commands_session_idx
    ON remote_commands (session_id, created_at DESC);

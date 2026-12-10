-- 全站共同培养的星灵伙伴：公共态单行 + 贡献流水 + 升级播报。
-- 私有记忆仍留在 companions 表，不进入公共层。

CREATE TABLE IF NOT EXISTS shared_companion (
    id          TEXT PRIMARY KEY,
    name        TEXT NOT NULL DEFAULT '小助手',
    style       TEXT NOT NULL DEFAULT 'balanced',
    theme       TEXT NOT NULL DEFAULT 'violet',
    level       INTEGER NOT NULL DEFAULT 1,
    xp          INTEGER NOT NULL DEFAULT 0,
    total_xp    BIGINT  NOT NULL DEFAULT 0,
    version     BIGINT  NOT NULL DEFAULT 0,
    updated_at  BIGINT  NOT NULL DEFAULT 0,
    updated_by  TEXT NOT NULL DEFAULT ''
);

INSERT INTO shared_companion (id, level, xp, total_xp, updated_at)
VALUES ('global', 1, 0, 0, 0)
ON CONFLICT (id) DO NOTHING;

CREATE TABLE IF NOT EXISTS companion_contributions (
    id          BIGSERIAL PRIMARY KEY,
    uid         TEXT NOT NULL,
    day         TEXT NOT NULL,
    source      TEXT NOT NULL,
    xp          INTEGER NOT NULL,
    ref         TEXT NOT NULL DEFAULT '',
    created_at  BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_companion_contrib_uid_day
    ON companion_contributions (uid, day);
CREATE INDEX IF NOT EXISTS idx_companion_contrib_day
    ON companion_contributions (day, xp DESC);
CREATE INDEX IF NOT EXISTS idx_companion_contrib_created
    ON companion_contributions (created_at DESC);
CREATE UNIQUE INDEX IF NOT EXISTS idx_companion_contrib_dedupe
    ON companion_contributions (uid, source, ref, day) WHERE ref <> '';

CREATE TABLE IF NOT EXISTS companion_broadcasts (
    id          BIGSERIAL PRIMARY KEY,
    level       INTEGER NOT NULL,
    text        TEXT NOT NULL,
    created_at  BIGINT NOT NULL
);

-- 旧版本把公共字段写进了每人的私有 JSON，这里幂等清理。
UPDATE companions
SET companion = companion - 'level' - 'xp' - 'name' - 'style' - 'theme'
WHERE jsonb_typeof(companion) = 'object'
  AND companion ?| ARRAY['level', 'xp', 'name', 'style', 'theme'];

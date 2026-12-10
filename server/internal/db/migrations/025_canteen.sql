-- 校园食堂：食堂 → 楼层 → 菜品 → 点评
CREATE TABLE IF NOT EXISTS canteens (
    id          TEXT PRIMARY KEY,
    school_id   TEXT NOT NULL DEFAULT '',
    name        TEXT NOT NULL,
    location    TEXT NOT NULL DEFAULT '',
    floors      INT NOT NULL DEFAULT 1,
    cover       TEXT NOT NULL DEFAULT '',
    created_by  TEXT NOT NULL DEFAULT '',
    status      TEXT NOT NULL DEFAULT 'active',
    deleted     BOOLEAN NOT NULL DEFAULT FALSE,
    created_at  BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_canteens_school
    ON canteens (school_id, created_at ASC) WHERE deleted = FALSE;

CREATE UNIQUE INDEX IF NOT EXISTS idx_canteens_school_name
    ON canteens (school_id, LOWER(name)) WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS dishes (
    id           TEXT PRIMARY KEY,
    canteen_id   TEXT NOT NULL,
    school_id    TEXT NOT NULL DEFAULT '',
    name         TEXT NOT NULL,
    name_key     TEXT NOT NULL DEFAULT '',
    floor        INT NOT NULL DEFAULT 1,
    stall        TEXT NOT NULL DEFAULT '',
    price_cents  BIGINT NOT NULL DEFAULT 0,
    price_at     BIGINT NOT NULL DEFAULT 0,
    tags         JSONB NOT NULL DEFAULT '[]'::jsonb,
    images       JSONB NOT NULL DEFAULT '[]'::jsonb,
    rating_sum   INT NOT NULL DEFAULT 0,
    rating_count INT NOT NULL DEFAULT 0,
    photo_count  INT NOT NULL DEFAULT 0,
    report_count INT NOT NULL DEFAULT 0,
    created_by   TEXT NOT NULL DEFAULT '',
    status       TEXT NOT NULL DEFAULT 'active',
    deleted      BOOLEAN NOT NULL DEFAULT FALSE,
    created_at   BIGINT NOT NULL,
    updated_at   BIGINT NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_dishes_name_key
    ON dishes (canteen_id, name_key) WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_dishes_school_created
    ON dishes (school_id, created_at DESC) WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_dishes_canteen_floor
    ON dishes (canteen_id, floor, rating_count DESC) WHERE deleted = FALSE;

CREATE TABLE IF NOT EXISTS dish_reviews (
    id         TEXT PRIMARY KEY,
    dish_id    TEXT NOT NULL,
    uid        TEXT NOT NULL,
    score      INT NOT NULL DEFAULT 5,
    text       TEXT NOT NULL DEFAULT '',
    images     JSONB NOT NULL DEFAULT '[]'::jsonb,
    status     TEXT NOT NULL DEFAULT 'active',
    created_at BIGINT NOT NULL,
    updated_at BIGINT NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_dish_reviews_uid
    ON dish_reviews (dish_id, uid);

CREATE INDEX IF NOT EXISTS idx_dish_reviews_dish
    ON dish_reviews (dish_id, created_at DESC) WHERE status = 'active';
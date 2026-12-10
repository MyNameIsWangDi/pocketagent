-- 贡献会更新公共态 updated_at，不能再用它判断资料修改冷却。
ALTER TABLE shared_companion
    ADD COLUMN IF NOT EXISTS profile_updated_at BIGINT NOT NULL DEFAULT 0;

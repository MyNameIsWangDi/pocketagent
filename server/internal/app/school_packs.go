package app

import (
	"context"
	"crypto/sha256"
	"embed"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"io/fs"
	"log/slog"
	"sort"
	"strings"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"
)

//go:embed schoolpacks/*.json
var schoolPackFS embed.FS

type schoolPack struct {
	PackID  string       `json:"packId"`
	Version int          `json:"version"`
	Schools []schoolSeed `json:"schools"`
}

type schoolSeed struct {
	ID        string   `json:"id"`
	Name      string   `json:"name"`
	ShortName string   `json:"shortName"`
	City      string   `json:"city"`
	Domains   []string `json:"domains"`
	Sort      int      `json:"sort"`
}

// ApplySchoolPacks 幂等导入内置学校种子；管理员后续改名不会被旧包覆盖。
func ApplySchoolPacks(ctx context.Context, pool *pgxpool.Pool) error {
	names, err := fs.Glob(schoolPackFS, "schoolpacks/*.json")
	if err != nil {
		return err
	}
	sort.Strings(names)
	for _, name := range names {
		raw, err := schoolPackFS.ReadFile(name)
		if err != nil {
			return err
		}
		var pack schoolPack
		if err := json.Unmarshal(raw, &pack); err != nil {
			return fmt.Errorf("parse %s: %w", name, err)
		}
		if strings.TrimSpace(pack.PackID) == "" {
			return fmt.Errorf("school pack %s missing packId", name)
		}
		sum := sha256.Sum256(raw)
		checksum := hex.EncodeToString(sum[:])

		var oldVersion int
		var oldChecksum string
		queryErr := pool.QueryRow(ctx,
			`SELECT version, checksum FROM school_packs WHERE pack_id = $1`,
			pack.PackID).Scan(&oldVersion, &oldChecksum)
		if queryErr == nil && oldChecksum == checksum && oldVersion >= pack.Version {
			continue
		}
		if queryErr != nil && !errors.Is(queryErr, pgx.ErrNoRows) {
			return queryErr
		}

		tx, err := pool.Begin(ctx)
		if err != nil {
			return err
		}
		now := nowMillis()
		for _, item := range pack.Schools {
			if strings.TrimSpace(item.ID) == "" || strings.TrimSpace(item.Name) == "" {
				_ = tx.Rollback(ctx)
				return fmt.Errorf("school pack %s has invalid school", pack.PackID)
			}
			domains := item.Domains
			if domains == nil {
				domains = []string{}
			}
			_, err = tx.Exec(ctx, `
				INSERT INTO schools (id, name, short_name, city, domains, status, sort, created_at)
				VALUES ($1,$2,$3,$4,$5,'active',$6,$7)
				ON CONFLICT (id) DO UPDATE SET
					name = EXCLUDED.name,
					short_name = EXCLUDED.short_name,
					city = EXCLUDED.city,
					domains = EXCLUDED.domains,
					sort = EXCLUDED.sort
			`, item.ID, strings.TrimSpace(item.Name), strings.TrimSpace(item.ShortName),
				strings.TrimSpace(item.City), mustJSON(domains), item.Sort, now)
			if err != nil {
				_ = tx.Rollback(ctx)
				return fmt.Errorf("upsert school %s: %w", item.ID, err)
			}
		}
		_, err = tx.Exec(ctx, `
			INSERT INTO school_packs (pack_id, version, checksum, applied_at)
			VALUES ($1,$2,$3,$4)
			ON CONFLICT (pack_id) DO UPDATE SET
				version = EXCLUDED.version,
				checksum = EXCLUDED.checksum,
				applied_at = EXCLUDED.applied_at
		`, pack.PackID, pack.Version, checksum, now)
		if err != nil {
			_ = tx.Rollback(ctx)
			return fmt.Errorf("record school pack %s: %w", pack.PackID, err)
		}
		if err := tx.Commit(ctx); err != nil {
			return err
		}
		slog.Info("school pack applied", "pack", pack.PackID, "version", pack.Version, "schools", len(pack.Schools))
	}
	return nil
}

// BackfillSchoolBindings 只做精确匹配，不猜测、不伪造学校。
func BackfillSchoolBindings(ctx context.Context, pool *pgxpool.Pool) error {
	if _, err := pool.Exec(ctx, `
		UPDATE users u SET school_id = s.id
		FROM schools s
		WHERE u.school_id = ''
		  AND LOWER(TRIM(u.campus)) = LOWER(s.name)
	`); err != nil {
		return err
	}
	if _, err := pool.Exec(ctx, `
		UPDATE users u SET school_id = s.id
		FROM schools s
		WHERE u.school_id = ''
		  AND LOWER(TRIM(u.campus)) = LOWER(s.short_name)
		  AND (SELECT COUNT(*) FROM schools s2
		       WHERE LOWER(s2.short_name) = LOWER(s.short_name)) = 1
	`); err != nil {
		return err
	}
	if _, err := pool.Exec(ctx, `
		UPDATE market_items mi SET school_id = u.school_id
		FROM users u
		WHERE mi.school_id = '' AND mi.seller_uid = u.id AND u.school_id <> ''
	`); err != nil {
		return err
	}
	_, err := pool.Exec(ctx, `
		UPDATE posts p SET school_id = u.school_id
		FROM users u
		WHERE p.school_id = '' AND p.author_uid = u.id AND u.school_id <> ''
	`)
	return err
}

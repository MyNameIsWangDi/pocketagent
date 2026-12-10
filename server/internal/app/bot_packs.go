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
	"time"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"
)

//go:embed botpacks/*.json
var botPackFS embed.FS

type botPack struct {
	PackID           string                  `json:"packId"`
	Version          int                     `json:"version"`
	Bots             []botPackBot            `json:"bots"`
	Relations        []botPackRelation       `json:"relations"`
	WorldEvents      []botPackWorldEvent     `json:"worldEvents"`
	RelationMemories []botPackRelationMemory `json:"relationMemories"`
}

type botPackBot struct {
	Key         string   `json:"key"`
	Name        string   `json:"name"`
	Tagline     string   `json:"tagline"`
	Category    string   `json:"category"`
	Archetype   string   `json:"archetype"`
	Persona     string   `json:"persona"`
	Tone        string   `json:"tone"`
	Interests   []string `json:"interests"`
	WakeAt      int      `json:"wakeAt"`
	SleepAt     int      `json:"sleepAt"`
	Proactivity string   `json:"proactivity"`
	Verbosity   string   `json:"verbosity"`
	DailyLimit  int      `json:"dailyLimit"`
	AvatarSeed  int      `json:"avatarSeed"`
	SortOrder   int      `json:"sortOrder"`
}

type botPackRelation struct {
	From      string `json:"from"`
	To        string `json:"to"`
	Type      string `json:"type"`
	Closeness int    `json:"closeness"`
	Notes     string `json:"notes"`
}

type botPackWorldEvent struct {
	ID           string   `json:"id"`
	Title        string   `json:"title"`
	Detail       string   `json:"detail"`
	Place        string   `json:"place"`
	Day          string   `json:"day"`
	Participants []string `json:"participants"`
	VisibleAll   bool     `json:"visibleAll"`
}

type botPackRelationMemory struct {
	From    string `json:"from"`
	To      string `json:"to"`
	Content string `json:"content"`
	Day     string `json:"day"`
}

func botPackID(packID, key string) string {
	cleanPack := strings.Map(func(r rune) rune {
		if r >= 'a' && r <= 'z' || r >= '0' && r <= '9' || r == '_' {
			return r
		}
		return '_'
	}, strings.ToLower(strings.TrimSpace(packID)))
	cleanKey := strings.Map(func(r rune) rune {
		if r >= 'a' && r <= 'z' || r >= '0' && r <= '9' || r == '_' {
			return r
		}
		return '_'
	}, strings.ToLower(strings.TrimSpace(key)))
	return botUIDPrefix + cleanPack + "_" + cleanKey
}

// ApplyBotPacks 幂等导入官方角色包；启动时自动执行，不需要发 App 版本。
func ApplyBotPacks(ctx context.Context, pool *pgxpool.Pool) error {
	names, err := fs.Glob(botPackFS, "botpacks/*.json")
	if err != nil {
		return err
	}
	sort.Strings(names)
	for _, name := range names {
		raw, err := botPackFS.ReadFile(name)
		if err != nil {
			return err
		}
		var pack botPack
		if err := json.Unmarshal(raw, &pack); err != nil {
			return fmt.Errorf("parse %s: %w", name, err)
		}
		if strings.TrimSpace(pack.PackID) == "" {
			return fmt.Errorf("bot pack %s missing packId", name)
		}
		sum := sha256.Sum256(raw)
		checksum := hex.EncodeToString(sum[:])

		var oldVersion int
		var oldChecksum string
		queryErr := pool.QueryRow(ctx,
			`SELECT version, checksum FROM bot_packs WHERE pack_id = $1`,
			pack.PackID).Scan(&oldVersion, &oldChecksum)
		if queryErr == nil && oldChecksum == checksum && oldVersion >= pack.Version {
			continue
		}
		if queryErr != nil && !errors.Is(queryErr, pgx.ErrNoRows) {
			return queryErr
		}
		if err := applyBotPack(ctx, pool, pack, checksum); err != nil {
			return fmt.Errorf("apply bot pack %s: %w", pack.PackID, err)
		}
		slog.Info("bot pack applied", "pack", pack.PackID, "version", pack.Version, "bots", len(pack.Bots))
	}
	return nil
}

func applyBotPack(ctx context.Context, pool *pgxpool.Pool, pack botPack, checksum string) error {
	now := nowMillis()
	tx, err := pool.Begin(ctx)
	if err != nil {
		return err
	}
	defer func() { _ = tx.Rollback(ctx) }()

	ids := make(map[string]string, len(pack.Bots))
	for _, item := range pack.Bots {
		key := strings.TrimSpace(item.Key)
		if key == "" || strings.TrimSpace(item.Name) == "" {
			continue
		}
		botID := botPackID(pack.PackID, key)
		ids[key] = botID
		seed := normalizeBotSeed(item.AvatarSeed)
		kind := "companion"
		archetype := normalizeBotArchetype(item.Archetype)
		proactivity := normalizeBotProactivity(item.Proactivity)
		verbosity := normalizeBotVerbosity(item.Verbosity)
		dailyLimit := clampInt(item.DailyLimit, 0, 10)
		if dailyLimit == 0 && item.DailyLimit == 0 {
			dailyLimit = 3
		}
		wakeAt := clampInt(item.WakeAt, 0, 1439)
		sleepAt := clampInt(item.SleepAt, 0, 1439)
		if item.WakeAt == 0 && item.SleepAt == 0 {
			wakeAt, sleepAt = 480, 1410
		}

		if _, err := tx.Exec(ctx, `
			INSERT INTO users (id, account, password_hash, nick_name, avatar_seed, signature, created_at, updated_at)
			VALUES ($1,$2,'!',$3,$4,$5,$6,$6)
			ON CONFLICT (id) DO UPDATE SET
				nick_name = EXCLUDED.nick_name,
				avatar_seed = EXCLUDED.avatar_seed,
				signature = EXCLUDED.signature,
				updated_at = EXCLUDED.updated_at
		`, botID, botID, truncate(item.Name, 24), seed, truncate(item.Tagline, 80), now); err != nil {
			return err
		}
		if _, err := tx.Exec(ctx, `
			INSERT INTO bots (
				id, owner_uid, name, avatar_seed, persona, tools, enabled,
				kind, world_archetype, tone, interests, proactivity, verbosity,
				daily_limit, wake_at, sleep_at, claim_status, claimed_at, available_at,
				tagline, category, sort_order, is_official, pack_key, remark, created_at, updated_at
			)
			VALUES (
				$1,$2,$3,$4,$5,'[]'::jsonb,TRUE,
				$6,$7,$8,$9,$10,$11,
				$12,$13,$14,'available',0,0,
				$15,$16,$17,TRUE,$18,'',$19,$19
			)
			ON CONFLICT (id) DO UPDATE SET
				name = EXCLUDED.name,
				avatar_seed = EXCLUDED.avatar_seed,
				persona = EXCLUDED.persona,
				enabled = TRUE,
				kind = EXCLUDED.kind,
				world_archetype = EXCLUDED.world_archetype,
				tone = EXCLUDED.tone,
				interests = EXCLUDED.interests,
				proactivity = EXCLUDED.proactivity,
				verbosity = EXCLUDED.verbosity,
				daily_limit = EXCLUDED.daily_limit,
				wake_at = EXCLUDED.wake_at,
				sleep_at = EXCLUDED.sleep_at,
				tagline = EXCLUDED.tagline,
				category = EXCLUDED.category,
				sort_order = EXCLUDED.sort_order,
				is_official = TRUE,
				pack_key = EXCLUDED.pack_key,
				updated_at = EXCLUDED.updated_at
		`, botID, systemBotOwnerUID, truncate(item.Name, maxBotNameLen), seed,
			truncate(item.Persona, maxPersonaLen), kind, archetype,
			truncate(item.Tone, maxBotToneLen), mustJSON(item.Interests), proactivity, verbosity,
			dailyLimit, wakeAt, sleepAt, truncate(item.Tagline, 120), truncate(item.Category, 24),
			item.SortOrder, pack.PackID, now); err != nil {
			return err
		}
	}

	for _, rel := range pack.Relations {
		fromID, okFrom := ids[strings.TrimSpace(rel.From)]
		toID, okTo := ids[strings.TrimSpace(rel.To)]
		if !okFrom || !okTo || fromID == toID {
			continue
		}
		relation := strings.TrimSpace(rel.Type)
		if relation == "" {
			relation = "friend"
		}
		if _, err := tx.Exec(ctx, `
			INSERT INTO bot_relations (from_bot_id, to_bot_id, relation, closeness, notes, source, created_at, updated_at)
			VALUES ($1,$2,$3,$4,$5,'pack',$6,$6)
			ON CONFLICT (from_bot_id, to_bot_id) DO UPDATE SET
				relation = EXCLUDED.relation,
				closeness = EXCLUDED.closeness,
				notes = EXCLUDED.notes,
				source = 'pack',
				updated_at = EXCLUDED.updated_at
		`, fromID, toID, truncate(relation, 24), clampInt(rel.Closeness, 0, 100),
			truncate(rel.Notes, 160), now); err != nil {
			return err
		}
	}

	for _, memory := range pack.RelationMemories {
		fromID, okFrom := ids[strings.TrimSpace(memory.From)]
		toID, okTo := ids[strings.TrimSpace(memory.To)]
		content := truncate(strings.TrimSpace(memory.Content), 240)
		if !okFrom || !okTo || fromID == toID || content == "" {
			continue
		}
		for _, pair := range [][2]string{{fromID, toID}, {toID, fromID}} {
			if _, err := tx.Exec(ctx, `
				INSERT INTO bot_relation_memories
					(id, bot_id, peer_bot_id, content, memory_day, source, created_at, updated_at)
				VALUES ($1,$2,$3,$4,$5,'pack',$6,$6)
				ON CONFLICT (bot_id, peer_bot_id, content) DO UPDATE SET
					memory_day = EXCLUDED.memory_day,
					updated_at = EXCLUDED.updated_at
			`, newID("brm"), pair[0], pair[1], content, truncate(memory.Day, 16), now); err != nil {
				return err
			}
		}
	}

	for _, event := range pack.WorldEvents {
		title := truncate(strings.TrimSpace(event.Title), 80)
		if title == "" {
			continue
		}
		participants := []string{}
		for _, key := range event.Participants {
			if botID, ok := ids[strings.TrimSpace(key)]; ok {
				participants = append(participants, botID)
			}
		}
		eventID := pack.PackID + "_" + strings.TrimSpace(event.ID)
		if _, err := tx.Exec(ctx, `
			INSERT INTO bot_world_events
				(id, title, detail, place, event_day, participants, visible_all, source, created_at)
			VALUES ($1,$2,$3,$4,$5,$6,$7,'pack',$8)
			ON CONFLICT (id) DO UPDATE SET
				title = EXCLUDED.title,
				detail = EXCLUDED.detail,
				place = EXCLUDED.place,
				event_day = EXCLUDED.event_day,
				participants = EXCLUDED.participants,
				visible_all = EXCLUDED.visible_all
		`, eventID, title, truncate(event.Detail, 300), truncate(event.Place, 80),
			truncate(event.Day, 16), mustJSON(participants), event.VisibleAll, now); err != nil {
			return err
		}
	}

	if _, err := tx.Exec(ctx, `
		INSERT INTO bot_packs (pack_id, version, checksum, applied_at)
		VALUES ($1,$2,$3,$4)
		ON CONFLICT (pack_id) DO UPDATE SET
			version = EXCLUDED.version,
			checksum = EXCLUDED.checksum,
			applied_at = EXCLUDED.applied_at
	`, pack.PackID, pack.Version, checksum, time.Now().UnixMilli()); err != nil {
		return err
	}
	return tx.Commit(ctx)
}

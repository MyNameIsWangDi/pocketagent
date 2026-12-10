package app

import (
	"errors"
	"strings"
	"time"

	"github.com/jackc/pgx/v5"
)

const (
	systemBotOwnerUID = "u_system"
	botReleaseCooldown = 24 * time.Hour
)

// actBotCatalog 返回官方角色库。已领养的角色只暴露状态，不暴露领养者。
func (c *requestContext) actBotCatalog() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT `+botColumns+` FROM bots
		WHERE is_official = TRUE AND enabled = TRUE
		ORDER BY sort_order ASC, name ASC
	`)
	if err != nil {
		return nil, err
	}
	defer rows.Close()

	items := []any{}
	for rows.Next() {
		bot, err := scanBot(rows)
		if err != nil {
			return nil, err
		}
		items = append(items, bot.jsonFor(me.ID))
	}
	if err := rows.Err(); err != nil {
		return nil, err
	}
	var owned int
	if err := c.App.db.QueryRow(c.Ctx, `
		SELECT count(*) FROM bots WHERE owner_uid = $1 AND claim_status = 'claimed'
	`, me.ID).Scan(&owned); err != nil {
		return nil, err
	}
	return map[string]any{
		"bots":  items,
		"limit": maxBotsPerUser,
		"owned": owned,
	}, nil
}

// actBotClaim 原子领养一个官方角色，每人最多 maxBotsPerUser 个。
func (c *requestContext) actBotClaim() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	botID := strings.TrimSpace(stringArg(c.Body, "botId"))
	if botID == "" {
		return nil, badRequest("EMPTY", "缺少机器人 ID")
	}
	now := nowMillis()

	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return nil, err
	}
	defer func() { _ = tx.Rollback(c.Ctx) }()

	var status, owner string
	var availableAt int64
	err = tx.QueryRow(c.Ctx, `
		SELECT claim_status, owner_uid, available_at
		FROM bots
		WHERE id = $1 AND is_official = TRUE AND enabled = TRUE
		FOR UPDATE
	`, botID).Scan(&status, &owner, &availableAt)
	if errors.Is(err, pgx.ErrNoRows) {
		return nil, badRequest("BOT_NOT_FOUND", "角色不存在或已下架")
	}
	if err != nil {
		return nil, err
	}
	if status == "claimed" {
		if owner == me.ID {
			return nil, badRequest("ALREADY_MINE", "你已经领养过 TA 了")
		}
		return nil, badRequest("ALREADY_CLAIMED", "这个角色已经被别人选走了")
	}
	if availableAt > now {
		return nil, badRequest("BOT_COOLING", "这个角色刚被释放，冷却中")
	}

	// 锁住当前用户，避免并发领养绕过 3 个上限。
	if _, err := tx.Exec(c.Ctx, `SELECT 1 FROM users WHERE id = $1 FOR UPDATE`, me.ID); err != nil {
		return nil, err
	}
	var owned int
	if err := tx.QueryRow(c.Ctx, `
		SELECT count(*) FROM bots WHERE owner_uid = $1 AND claim_status = 'claimed'
	`, me.ID).Scan(&owned); err != nil {
		return nil, err
	}
	if owned >= maxBotsPerUser {
		return nil, badRequest("BOT_LIMIT", "最多只能同时领养 "+itoa(maxBotsPerUser)+" 个角色")
	}

	var claimed int
	err = tx.QueryRow(c.Ctx, `
		UPDATE bots
		SET owner_uid = $1, claim_status = 'claimed', claimed_at = $2,
		    available_at = 0, updated_at = $2
		WHERE id = $3 AND is_official = TRUE AND claim_status = 'available'
		  AND (available_at = 0 OR available_at <= $2)
		RETURNING 1
	`, me.ID, now, botID).Scan(&claimed)
	if errors.Is(err, pgx.ErrNoRows) {
		return nil, badRequest("ALREADY_CLAIMED", "这个角色刚刚被别人选走了")
	}
	if err != nil {
		return nil, err
	}
	if _, err := tx.Exec(c.Ctx, `
		INSERT INTO bot_claim_events (id, bot_id, uid, action, reason, created_at)
		VALUES ($1,$2,$3,'claim','',$4)
	`, newID("ev"), botID, me.ID, now); err != nil {
		return nil, err
	}
	if err := tx.Commit(c.Ctx); err != nil {
		return nil, err
	}

	convID := ""
	if id, ensureErr := c.ensureCompanionConversation(me.ID, botID); ensureErr == nil {
		convID = id
	}
	bot, err := c.loadOwnedBot(botID, me.ID)
	if err != nil {
		return nil, err
	}
	return map[string]any{
		"bot":    bot.jsonFor(me.ID),
		"convId": convID,
		"owned":  owned + 1,
		"limit":  maxBotsPerUser,
	}, nil
}

// actBotRelease 把角色放回角色库，并清理这一任领养者的私聊痕迹。
func (c *requestContext) actBotRelease() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	botID := strings.TrimSpace(stringArg(c.Body, "botId"))
	if _, err := c.loadOwnedBot(botID, me.ID); err != nil {
		return nil, err
	}
	if err := c.releaseBot(me.ID, botID, "user_release"); err != nil {
		return nil, err
	}
	return map[string]any{"released": true}, nil
}

func (c *requestContext) releaseBot(uid, botID, reason string) error {
	now := nowMillis()
	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return err
	}
	defer func() { _ = tx.Rollback(c.Ctx) }()

	if _, err := tx.Exec(c.Ctx, `
		UPDATE bots
		SET owner_uid = $3, claim_status = 'available', claimed_at = 0,
		    available_at = $4, updated_at = $2
		WHERE id = $1 AND owner_uid = $5
	`, botID, now, systemBotOwnerUID, now+botReleaseCooldown.Milliseconds(), uid); err != nil {
		return err
	}
	// 这一任领养者的私聊关系、记忆和临时世界事实不随着角色转给别人。
	if _, err := tx.Exec(c.Ctx,
		`DELETE FROM bot_threads WHERE bot_id = $1 AND peer_uid = $2`, botID, uid); err != nil {
		return err
	}
	if _, err := tx.Exec(c.Ctx,
		`DELETE FROM bot_world_facts WHERE bot_id = $1 AND peer_uid = $2`, botID, uid); err != nil {
		return err
	}
	if _, err := tx.Exec(c.Ctx,
		`DELETE FROM bot_memories WHERE bot_id = $1 AND peer_uid = $2`, botID, uid); err != nil {
		return err
	}
	convID := singleConversationID(uid, botID)
	if _, err := tx.Exec(c.Ctx, `DELETE FROM conversations WHERE id = $1 AND type = 'single'`, convID); err != nil {
		return err
	}
	if _, err := tx.Exec(c.Ctx, `
		INSERT INTO bot_claim_events (id, bot_id, uid, action, reason, created_at)
		VALUES ($1,$2,$3,'release',$4,$5)
	`, newID("ev"), botID, uid, reason, now); err != nil {
		return err
	}
	return tx.Commit(c.Ctx)
}

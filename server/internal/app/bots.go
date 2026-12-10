package app

import (
	"encoding/json"
	"strings"
)

const (
	botUIDPrefix    = "u_bot_"
	maxBotsPerUser  = 3
	maxBotNameLen   = 16
	maxPersonaLen   = 600
	maxBotTools     = 40
	maxBotToolLen   = 64
	maxBotSeed      = 99
	maxBotToneLen   = 80
	maxBotInterests = 12
)

type botRow struct {
	ID              string
	OwnerUID        string
	Name            string
	AvatarSeed      int
	Persona         string
	Tools           []string
	Enabled         bool
	Kind            string
	Archetype       string
	Tone            string
	Interests       []string
	Proactivity     string
	Verbosity       string
	DailyLimit      int
	WakeAt          int
	SleepAt         int
	NextProactiveAt int64
	ClaimStatus     string
	ClaimedAt       int64
	AvailableAt     int64
	Tagline         string
	Category        string
	SortOrder       int
	IsOfficial      bool
	PackKey         string
	Remark          string
	CreatedAt       int64
	UpdatedAt       int64
}

func isBotUID(uid string) bool {
	return uid == aiBotUID || strings.HasPrefix(uid, botUIDPrefix)
}

func normalizeBotSeed(seed int) int {
	if seed < 0 {
		return 0
	}
	if seed > maxBotSeed {
		return maxBotSeed
	}
	return seed
}

func normalizeBotTools(body map[string]any, key string) []string {
	raw := stringListArg(body, key)
	out := make([]string, 0, len(raw))
	seen := make(map[string]bool, len(raw))
	for _, name := range raw {
		name = truncate(strings.TrimSpace(name), maxBotToolLen)
		if name == "" || seen[name] {
			continue
		}
		seen[name] = true
		out = append(out, name)
		if len(out) >= maxBotTools {
			break
		}
	}
	return out
}

func decodeBotTools(raw []byte) []string {
	out := []string{}
	if len(raw) == 0 {
		return out
	}
	if err := json.Unmarshal(raw, &out); err != nil {
		return []string{}
	}
	if out == nil {
		return []string{}
	}
	return out
}

func (bot botRow) json() map[string]any {
	return bot.jsonFor("")
}

// jsonFor 隐藏别人的 ownerUid，避免角色库泄露领养者信息。
func (bot botRow) jsonFor(viewerUID string) map[string]any {
	ownerUID := bot.OwnerUID
	if viewerUID != "" && ownerUID != viewerUID && ownerUID != systemBotOwnerUID {
		ownerUID = ""
	}
	now := nowMillis()
	availableInMs := int64(0)
	if bot.AvailableAt > now {
		availableInMs = bot.AvailableAt - now
	}
	return map[string]any{
		"id": bot.ID, "ownerUid": ownerUID, "name": bot.Name,
		"avatarSeed": bot.AvatarSeed, "persona": bot.Persona, "tools": bot.Tools,
		"kind": bot.Kind, "tone": bot.Tone, "interests": bot.Interests,
		"archetype": bot.Archetype,
		"proactivity": bot.Proactivity, "verbosity": bot.Verbosity,
		"dailyLimit": bot.DailyLimit,
		"wakeAt":     bot.WakeAt, "sleepAt": bot.SleepAt,
		"nextProactiveAt": bot.NextProactiveAt,
		"claimStatus":     bot.ClaimStatus,
		"claimedAt":       bot.ClaimedAt,
		"availableAt":     bot.AvailableAt,
		"availableInMs":   availableInMs,
		"claimable":       bot.ClaimStatus == "available" && availableInMs == 0 && bot.Enabled,
		"claimedByMe":     viewerUID != "" && bot.OwnerUID == viewerUID && bot.ClaimStatus == "claimed",
		"tagline":         bot.Tagline,
		"category":        bot.Category,
		"sortOrder":       bot.SortOrder,
		"isOfficial":      bot.IsOfficial,
		"packKey":         bot.PackKey,
		"remark":          bot.Remark,
		"enabled":         bot.Enabled, "createdAt": bot.CreatedAt, "updatedAt": bot.UpdatedAt,
	}
}

const botColumns = `id, owner_uid, name, avatar_seed, persona, tools, enabled,
	kind, world_archetype, tone, interests, proactivity, verbosity, daily_limit, wake_at, sleep_at, next_proactive_at,
	claim_status, claimed_at, available_at, tagline, category, sort_order, is_official, pack_key, remark,
	created_at, updated_at`

func scanBot(row scanner) (botRow, error) {
	var bot botRow
	var tools []byte
	var interests []byte
	err := row.Scan(&bot.ID, &bot.OwnerUID, &bot.Name, &bot.AvatarSeed, &bot.Persona,
		&tools, &bot.Enabled, &bot.Kind, &bot.Archetype, &bot.Tone, &interests, &bot.Proactivity,
		&bot.Verbosity, &bot.DailyLimit, &bot.WakeAt, &bot.SleepAt, &bot.NextProactiveAt,
		&bot.ClaimStatus, &bot.ClaimedAt, &bot.AvailableAt, &bot.Tagline, &bot.Category,
		&bot.SortOrder, &bot.IsOfficial, &bot.PackKey, &bot.Remark,
		&bot.CreatedAt, &bot.UpdatedAt)
	if err != nil {
		return botRow{}, err
	}
	bot.Tools = decodeBotTools(tools)
	bot.Interests = decodeBotTools(interests)
	return bot, nil
}

func normalizeBotKind(kind string) string {
	if strings.TrimSpace(kind) == "companion" {
		return "companion"
	}
	return "twin"
}

func normalizeBotArchetype(value string) string {
	switch strings.TrimSpace(value) {
	case "student", "office", "tech", "teacher", "medical", "creative", "service":
		return strings.TrimSpace(value)
	default:
		return ""
	}
}

func normalizeBotProactivity(value string) string {
	switch strings.TrimSpace(value) {
	case "off", "low", "high":
		return strings.TrimSpace(value)
	default:
		return "normal"
	}
}

func normalizeBotVerbosity(value string) string {
	switch strings.TrimSpace(value) {
	case "terse", "chatty":
		return strings.TrimSpace(value)
	default:
		return "normal"
	}
}

func clampInt(value, min, max int) int {
	if value < min {
		return min
	}
	if value > max {
		return max
	}
	return value
}

func (c *requestContext) loadOwnedBot(botID, ownerUID string) (botRow, error) {
	bot, err := scanBot(c.App.db.QueryRow(c.Ctx,
		`SELECT `+botColumns+` FROM bots WHERE id = $1 AND owner_uid = $2`, botID, ownerUID))
	if err != nil {
		return botRow{}, badRequest("BOT_NOT_FOUND", "没有这个机器人，或者不属于你")
	}
	return bot, nil
}

func (c *requestContext) actBotCreate() (map[string]any, error) {
	return nil, badRequest("CREATION_DISABLED", "现在只能从官方角色库领养，不能自己创建机器人")
}

func (c *requestContext) actBotList() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	rows, err := c.App.db.Query(c.Ctx,
		`SELECT `+botColumns+` FROM bots WHERE owner_uid = $1 ORDER BY created_at ASC`, me.ID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()

	items := []any{}
	companions := []string{}
	for rows.Next() {
		bot, err := scanBot(rows)
		if err != nil {
			return nil, err
		}
		if bot.Kind == "companion" {
			companions = append(companions, bot.ID)
		}
		items = append(items, bot.jsonFor(me.ID))
	}
	if err := rows.Err(); err != nil {
		return nil, err
	}
	rows.Close()
	// 兼容升级前创建的陪伴型机器人：列表加载时顺手补建会话。
	for _, botID := range companions {
		_, _ = c.ensureCompanionConversation(me.ID, botID)
	}
	return map[string]any{"bots": items, "limit": maxBotsPerUser}, nil
}

func (c *requestContext) actBotUpdate() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	botID := strings.TrimSpace(stringArg(c.Body, "botId"))
	bot, err := c.loadOwnedBot(botID, me.ID)
	if err != nil {
		return nil, err
	}
	// 官方角色的人设、身份、作息由角色包统一维护，用户只能改自己的使用偏好。
	if _, ok := c.Body["enabled"]; ok {
		bot.Enabled = boolArg(c.Body, "enabled")
	}
	if _, ok := c.Body["remark"]; ok {
		bot.Remark = truncate(strings.TrimSpace(stringArg(c.Body, "remark")), 32)
	}
	bot.UpdatedAt = nowMillis()

	if _, err := c.App.db.Exec(c.Ctx, `
		UPDATE bots SET enabled = $2, remark = $3, updated_at = $4
		WHERE id = $1 AND owner_uid = $5
	`, bot.ID, bot.Enabled, bot.Remark, bot.UpdatedAt, me.ID); err != nil {
		return nil, err
	}
	convID := ""
	if bot.Kind == "companion" {
		if id, ensureErr := c.ensureCompanionConversation(me.ID, bot.ID); ensureErr == nil {
			convID = id
		}
	}
	return map[string]any{"bot": bot.jsonFor(me.ID), "convId": convID}, nil
}

// actBotDelete 保留旧接口，语义改成“释放回角色库”。
func (c *requestContext) actBotDelete() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	botID := strings.TrimSpace(stringArg(c.Body, "botId"))
	if _, err := c.loadOwnedBot(botID, me.ID); err != nil {
		return nil, err
	}
	if err := c.releaseBot(me.ID, botID, "delete_compat"); err != nil {
		return nil, err
	}
	return c.actBotList()
}

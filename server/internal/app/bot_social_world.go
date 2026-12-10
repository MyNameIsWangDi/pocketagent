package app

import (
	"context"
	"encoding/json"
	"strings"
)

// 机器人世界观：关系、关系内的共同记忆、同一世界里发生的事件。
// 这些数据只用于当前机器人能“认识”的范围，陌生机器人不会进入提示词。
type botWorldRelationView struct {
	BotID      string   `json:"botId"`
	Name       string   `json:"name"`
	AvatarSeed int      `json:"avatarSeed"`
	Relation   string   `json:"relation"`
	Closeness  int      `json:"closeness"`
	Notes      string   `json:"notes"`
	Tagline    string   `json:"tagline"`
	Memories   []string `json:"memories"`
}

type botWorldSharedEventView struct {
	ID           string   `json:"id"`
	Title        string   `json:"title"`
	Detail       string   `json:"detail"`
	Place        string   `json:"place"`
	Day          string   `json:"day"`
	Participants []string `json:"participants"`
	VisibleAll   bool     `json:"visibleAll"`
}

func botRelationLabel(value string) string {
	switch strings.TrimSpace(value) {
	case "friend":
		return "朋友"
	case "senior":
		return "学长/学姐"
	case "roommate":
		return "室友"
	case "classmate":
		return "同学"
	case "colleague":
		return "前同事"
	case "collaborator":
		return "合作过"
	case "bookfriend":
		return "书友"
	case "regular":
		return "熟客"
	case "neighbor":
		return "邻居"
	case "cousin":
		return "亲戚"
	case "netfriend":
		return "网友"
	case "acquaintance":
		return "点头之交"
	default:
		if value == "" {
			return "认识"
		}
		return value
	}
}

func (a *App) loadBotRelationViews(ctx context.Context, botID string) []botWorldRelationView {
	rows, err := a.db.Query(ctx, `
		SELECT b.id, b.name, b.avatar_seed, r.relation, r.closeness, COALESCE(r.notes, ''),
		       COALESCE(b.tagline, '')
		FROM bot_relations r
		JOIN bots b ON b.id = CASE
			WHEN r.from_bot_id = $1 THEN r.to_bot_id
			ELSE r.from_bot_id
		END
		WHERE (r.from_bot_id = $1 OR r.to_bot_id = $1)
		  AND b.kind = 'companion' AND b.enabled = TRUE
		ORDER BY r.closeness DESC, b.name ASC
	`, botID)
	if err != nil {
		return nil
	}
	defer rows.Close()

	out := []botWorldRelationView{}
	seen := map[string]int{}
	for rows.Next() {
		var item botWorldRelationView
		if err := rows.Scan(
			&item.BotID, &item.Name, &item.AvatarSeed,
			&item.Relation, &item.Closeness, &item.Notes, &item.Tagline,
		); err != nil {
			continue
		}
		item.Memories = []string{}
		if index, ok := seen[item.BotID]; ok {
			if item.Closeness > out[index].Closeness {
				out[index] = item
			}
			continue
		}
		seen[item.BotID] = len(out)
		out = append(out, item)
	}

	memoryRows, err := a.db.Query(ctx, `
		SELECT peer_bot_id, content
		FROM bot_relation_memories
		WHERE bot_id = $1
		ORDER BY updated_at DESC, created_at DESC
		LIMIT 40
	`, botID)
	if err != nil {
		return out
	}
	defer memoryRows.Close()
	for memoryRows.Next() {
		var peerID, content string
		if memoryRows.Scan(&peerID, &content) != nil {
			continue
		}
		content = strings.TrimSpace(content)
		if content == "" {
			continue
		}
		if index, ok := seen[peerID]; ok && len(out[index].Memories) < 4 {
			out[index].Memories = append(out[index].Memories, content)
		}
	}
	return out
}

func (a *App) loadBotWorldSharedEvents(ctx context.Context, botID string) []botWorldSharedEventView {
	rows, err := a.db.Query(ctx, `
		SELECT e.id, e.title, e.detail, e.place, e.event_day, e.visible_all,
		       COALESCE((
		           SELECT jsonb_agg(u.nick_name ORDER BY u.nick_name)
		           FROM users u
		           WHERE u.id IN (
		               SELECT jsonb_array_elements_text(e.participants)
		           )
		       ), '[]'::jsonb)
		FROM bot_world_events e
		WHERE e.visible_all = TRUE OR e.participants ? $1::text
		ORDER BY e.created_at DESC
		LIMIT 12
	`, botID)
	if err != nil {
		return nil
	}
	defer rows.Close()
	out := []botWorldSharedEventView{}
	for rows.Next() {
		var item botWorldSharedEventView
		var names []byte
		if err := rows.Scan(
			&item.ID, &item.Title, &item.Detail, &item.Place,
			&item.Day, &item.VisibleAll, &names,
		); err != nil {
			continue
		}
		item.Participants = []string{}
		if len(names) > 0 {
			_ = json.Unmarshal(names, &item.Participants)
		}
		if item.Participants == nil {
			item.Participants = []string{}
		}
		out = append(out, item)
	}
	return out
}

// botSocialPromptBlock 只把当前机器人认识的人和参与过的事件交给模型。
func (a *App) botSocialPromptBlock(ctx context.Context, bot engineBot) string {
	relations := a.loadBotRelationViews(ctx, bot.ID)
	events := a.loadBotWorldSharedEvents(ctx, bot.ID)
	if len(relations) == 0 && len(events) == 0 {
		return ""
	}

	var sb strings.Builder
	sb.WriteString("\n【你在这个世界里的关系】\n")
	if len(relations) == 0 {
		sb.WriteString("你暂时没有特别熟的人。\n")
	} else {
		for _, relation := range relations {
			sb.WriteString("- " + relation.Name + "（" + botRelationLabel(relation.Relation) +
				"，亲近度 " + itoa(relation.Closeness) + "）")
			if relation.Notes != "" {
				sb.WriteString("：" + truncate(relation.Notes, 100))
			}
			if relation.Tagline != "" {
				sb.WriteString("；对方身份：" + truncate(relation.Tagline, 100))
			}
			sb.WriteString("\n")
			for _, memory := range relation.Memories {
				sb.WriteString("  共同记忆：" + truncate(memory, 140) + "\n")
			}
		}
	}

	if len(events) > 0 {
		sb.WriteString("【你们这个世界最近发生的事】\n")
		for _, event := range events {
			who := ""
			if len(event.Participants) > 0 {
				who = "，参与：" + strings.Join(event.Participants, "、")
			}
			sb.WriteString("- " + event.Day + " " + event.Title)
			if event.Place != "" {
				sb.WriteString("，地点：" + event.Place)
			}
			if event.Detail != "" {
				sb.WriteString("；" + truncate(event.Detail, 160))
			}
			sb.WriteString(who + "\n")
		}
	}

	sb.WriteString("关系边界：你只认识上面列出来的人；上面没有的人不要假装认识，也不要编造共同经历。" +
		"共同记忆只在话题自然相关时提，不要主动把整张关系表复述给用户。" +
		"公开事件可以当作你听说过的校园消息；不在你关系里、也没有参与的事件不要说得像亲身经历。\n")
	return sb.String()
}

func (a *App) botSocialWorldPayload(ctx context.Context, botID string) map[string]any {
	relations := a.loadBotRelationViews(ctx, botID)
	events := a.loadBotWorldSharedEvents(ctx, botID)
	return map[string]any{
		"relations":   relations,
		"worldEvents": events,
	}
}

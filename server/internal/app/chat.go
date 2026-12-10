package app

import (
	"encoding/json"
	"strconv"
	"strings"
	"sync"

	"github.com/jackc/pgx/v5"
)

const publicConvID = "public_lobby"

var allowedKinds = map[string]bool{
	"text": true, "image": true, "video": true, "voice": true, "file": true,
	"location": true, "transfer": true, "post_card": true, "poll": true, "chain": true,
	"search_card": true, "chat_bundle": true, "offer_card": true, "split_bill": true,
	"time_vote": true, "dice": true, "checklist": true, "red_packet": true,
	"word_game": true, "voice_fx": true, "checkin_card": true, "survey_card": true,
	"miniapp": true, "system": true,
}

type conversation struct {
	ID            string
	Type          string
	Name          string
	AvatarSeed    int
	AvatarURL     string
	Owner         string
	Announcement  string
	PinnedMessage []byte
	SlowMode      int
	Discoverable  bool
	Description   string
	Tags          []string
	Butler        []byte
	CreatedAt     int64
	UpdatedAt     int64

	Unread     int
	Pinned     bool
	Muted      bool
	LastReadAt int64
	HiddenAt   int64
	Joined     bool
}

func (c *requestContext) ensurePublicMembership() {
	_, _ = c.App.db.Exec(c.Ctx, `
		INSERT INTO conversation_members (conv_id, user_id, role, joined_at)
		VALUES ($1,$2,'member',$3) ON CONFLICT DO NOTHING
	`, publicConvID, c.User.ID, nowMillis())
}

func (c *requestContext) loadConversation(convID, viewer string) (*conversation, error) {
	var cv conversation
	var tags []byte
	err := c.App.db.QueryRow(c.Ctx, `
		SELECT c.id, c.type, c.name, c.avatar_seed, c.avatar_url, c.owner_uid, c.announcement,
		       c.pinned_message, c.slow_mode_seconds, c.discoverable, c.description, c.tags,
		       c.butler, c.created_at, c.updated_at,
		       COALESCE(m.unread_count,0), COALESCE(m.pinned,false), COALESCE(m.muted,false),
		       COALESCE(m.last_read_at,0), COALESCE(m.hidden_at,0), (m.user_id IS NOT NULL)
		FROM conversations c
		LEFT JOIN conversation_members m ON m.conv_id = c.id AND m.user_id = $2
		WHERE c.id = $1
	`, convID, viewer).Scan(
		&cv.ID, &cv.Type, &cv.Name, &cv.AvatarSeed, &cv.AvatarURL, &cv.Owner, &cv.Announcement,
		&cv.PinnedMessage, &cv.SlowMode, &cv.Discoverable, &cv.Description, &tags,
		&cv.Butler, &cv.CreatedAt, &cv.UpdatedAt,
		&cv.Unread, &cv.Pinned, &cv.Muted, &cv.LastReadAt, &cv.HiddenAt, &cv.Joined,
	)
	if err != nil {
		return nil, err
	}
	cv.Tags = jsonStrings(tags)
	return &cv, nil
}

func (c *requestContext) isMemberOf(convID, viewer string) (*conversation, bool) {
	cv, err := c.loadConversation(convID, viewer)
	if err != nil {
		return nil, false
	}
	if !cv.Joined && cv.ID != publicConvID {
		return nil, false
	}
	return cv, true
}

// 「评论后私聊」的作者，即使对方从搜索/资料页绕开原帖入口，也必须先在
// 最近一条开启该开关的帖子下评论过，才能发起私聊。
func (c *requestContext) commentGateForPeer(viewer, peer string) bool {
	var postID string
	err := c.App.db.QueryRow(c.Ctx, `
		SELECT id FROM posts
		WHERE author_uid = $1 AND comment_to_chat = TRUE AND deleted = FALSE
		  AND review_status = 'approved' AND created_at > $2
		ORDER BY created_at DESC LIMIT 1
	`, peer, nowMillis()-30*24*3600*1000).Scan(&postID)
	if err != nil || postID == "" {
		return false
	}
	var commented bool
	_ = c.App.db.QueryRow(c.Ctx,
		`SELECT EXISTS(SELECT 1 FROM comments
		 WHERE post_id = $1 AND author_uid = $2 AND deleted = FALSE)`,
		postID, viewer).Scan(&commented)
	return !commented
}

func (c *requestContext) conversationJSON(cv *conversation, viewer string) map[string]any {
	name := cv.Name
	avatarSeed := cv.AvatarSeed
	avatarURL := cv.AvatarURL
	peerUID := ""
	online := false
	signature := ""
	peerReadAt := int64(0)
	memberCount := 2
	reads := map[string]int64{}

	if cv.Type == "single" {
		var peer profile
		var lastSeen int64
		var showOnline bool
		var peerInterests, peerPrivacy, peerBadges []byte
		err := c.App.db.QueryRow(c.Ctx, `
			SELECT `+profileColumns+`
			FROM conversation_members cm JOIN users u ON u.id = cm.user_id
			WHERE cm.conv_id = $1 AND cm.user_id <> $2 LIMIT 1
		`, cv.ID, viewer).Scan(profileScanDest(&peer, &peerInterests, &peerPrivacy, &peerBadges)...)
		_ = showOnline
		if err == nil {
			peerUID = peer.ID
			lastSeen = peer.LastSeenAt
			c.applyMeta(&peer, viewer)
			name = peer.Remark
			if name == "" {
				name = peer.NickName
			}
			avatarSeed = peer.AvatarSeed
			avatarURL = peer.AvatarURL
			signature = peer.Signature
			showOnline = true
			if privacy, ok := peer.Privacy["showOnlineStatus"].(bool); ok {
				showOnline = privacy
			}
			online = showOnline && lastSeen > nowMillis()-5*60*1000
			_ = c.App.db.QueryRow(c.Ctx,
				`SELECT last_read_at FROM conversation_members WHERE conv_id = $1 AND user_id = $2`,
				cv.ID, peer.ID).Scan(&peerReadAt)
		}
	} else {
		_ = c.App.db.QueryRow(c.Ctx,
			`SELECT COUNT(*) FROM conversation_members WHERE conv_id = $1`, cv.ID).Scan(&memberCount)
		rows, err := c.App.db.Query(c.Ctx,
			`SELECT user_id, last_read_at FROM conversation_members WHERE conv_id = $1`, cv.ID)
		if err == nil {
			defer rows.Close()
			for rows.Next() {
				var uid string
				var at int64
				if rows.Scan(&uid, &at) == nil {
					reads[uid] = at
				}
			}
		}
	}

	lastText := ""
	lastAt := cv.UpdatedAt
	var kind, text, lastFrom string
	var createdAt int64
	var lastRecalled bool
	if err := c.App.db.QueryRow(c.Ctx,
		`SELECT kind, text, created_at, from_uid, recalled FROM messages WHERE conv_id = $1
		 ORDER BY created_at DESC LIMIT 1`, cv.ID).Scan(&kind, &text, &createdAt, &lastFrom, &lastRecalled); err == nil {
		if lastRecalled {
			lastText = recallPreview(lastFrom == viewer)
		} else {
			lastText = messagePreview(kind, text)
		}
		lastAt = createdAt
	}
	var hasMention bool
	_ = c.App.db.QueryRow(c.Ctx, `
		SELECT EXISTS(
			SELECT 1 FROM messages
			WHERE conv_id = $1 AND created_at > $2 AND mentions @> $3::jsonb
		)
	`, cv.ID, cv.LastReadAt, string(mustJSON([]string{viewer}))).Scan(&hasMention)

	var pinnedMessage any
	if len(cv.PinnedMessage) > 0 && string(cv.PinnedMessage) != "null" {
		pinnedMessage = json.RawMessage(cv.PinnedMessage)
	}
	var butler any
	if len(cv.Butler) > 0 && string(cv.Butler) != "null" && string(cv.Butler) != "{}" {
		butler = json.RawMessage(cv.Butler)
	}

	avatarText := strings.TrimSpace(name)
	if avatarText != "" {
		avatarText = string([]rune(avatarText)[:1])
	}
	out := map[string]any{
		"id": cv.ID, "type": cv.Type, "name": name, "avatarSeed": avatarSeed,
		"avatarUrl": avatarURL, "avatarText": avatarText, "peerUid": peerUID,
		"peerOnline": online, "signature": signature, "unread": cv.Unread,
		"pinned": cv.Pinned, "muted": cv.Muted, "lastText": lastText, "lastAt": lastAt,
		"memberCount": memberCount, "peerReadAt": peerReadAt, "announcement": cv.Announcement,
		"owner": cv.Owner, "hasMention": hasMention, "discoverable": cv.Discoverable,
		"description": cv.Description, "tags": tagsOrEmpty(cv.Tags), "reads": reads,
		"pinnedMessage": pinnedMessage, "slowModeSeconds": cv.SlowMode, "aiButler": butler,
		"streakDays": 0, "intimacyScore": 0, "intimacyLevel": "", "joined": cv.Joined,
	}
	return out
}

func tagsOrEmpty(tags []string) []string {
	if tags == nil {
		return []string{}
	}
	return tags
}

func (c *requestContext) conversationsFor(viewer string) ([]any, int, error) {
	list, total, _, err := c.conversationsForSince(viewer, 0)
	return list, total, err
}

// conversationsForSince 返回 updated_at > since 的会话；since=0 时返回全量。
// 第三个返回值是本次结果的游标，调用方下次把它作为 since 传回来。
func (c *requestContext) conversationsForSince(viewer string, since int64) ([]any, int, int64, error) {
	c.ensurePublicMembership()
	args := []any{viewer}
	where := "m.user_id = $1"
	if since > 0 {
		args = append(args, since)
		where += " AND c.updated_at > $2"
	}
	order := "m.pinned DESC, c.updated_at DESC"
	limit := 120
	if since > 0 {
		// 增量同步按时间正序取，游标单调前进，不会因为置顶排序漏数据。
		order = "c.updated_at ASC"
		limit = 500
	}
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT c.id, c.type, c.name, c.avatar_seed, c.avatar_url, c.owner_uid, c.announcement,
		       c.pinned_message, c.slow_mode_seconds, c.discoverable, c.description, c.tags,
		       c.butler, c.created_at, c.updated_at,
		       COALESCE(m.unread_count,0), COALESCE(m.pinned,false), COALESCE(m.muted,false),
		       COALESCE(m.last_read_at,0), COALESCE(m.hidden_at,0), (m.user_id IS NOT NULL)
		FROM conversations c JOIN conversation_members m ON m.conv_id = c.id
		WHERE `+where+`
		ORDER BY `+order+`
		LIMIT `+strconv.Itoa(limit)+`
	`, args...)
	if err != nil {
		return nil, 0, since, err
	}
	defer rows.Close()
	conversations := []conversation{}
	for rows.Next() {
		var cv conversation
		var tags []byte
		if err := rows.Scan(
			&cv.ID, &cv.Type, &cv.Name, &cv.AvatarSeed, &cv.AvatarURL, &cv.Owner, &cv.Announcement,
			&cv.PinnedMessage, &cv.SlowMode, &cv.Discoverable, &cv.Description, &tags,
			&cv.Butler, &cv.CreatedAt, &cv.UpdatedAt,
			&cv.Unread, &cv.Pinned, &cv.Muted, &cv.LastReadAt, &cv.HiddenAt, &cv.Joined,
		); err != nil {
			return nil, 0, since, err
		}
		cv.Tags = jsonStrings(tags)
		if cv.HiddenAt > 0 && cv.HiddenAt >= cv.UpdatedAt {
			continue
		}
		conversations = append(conversations, cv)
	}

	singleIDs := []string{}
	groupIDs := []string{}
	allIDs := []string{}
	for _, cv := range conversations {
		allIDs = append(allIDs, cv.ID)
		if cv.Type == "single" {
			singleIDs = append(singleIDs, cv.ID)
		} else {
			groupIDs = append(groupIDs, cv.ID)
		}
	}
	if len(conversations) == 0 {
		total, _ := c.unreadTotalFor(viewer)
		return []any{}, total, since, nil
	}
	cursor := since
	for _, cv := range conversations {
		if cv.UpdatedAt > cursor {
			cursor = cv.UpdatedAt
		}
	}
	type peerInfo struct {
		p          profile
		lastReadAt int64
	}
	peers := map[string]peerInfo{}
	if len(singleIDs) > 0 {
		peerRows, err := c.App.db.Query(c.Ctx, `
			SELECT cm.conv_id,
			       u.id, u.account, u.nick_name, u.avatar_seed, u.avatar_url, u.signature,
			       u.campus, u.department, u.grade, u.interests, u.privacy, u.is_admin, u.credit_score,
			       u.credit_level, u.badges, u.created_at, u.nudge_suffix, u.mbti, u.social_manual,
			       u.auto_reply_enabled, u.auto_reply_rule, u.last_seen_at, u.banned_until, u.ban_reason,
			       COALESCE(fm.remark,''), COALESCE(fm.starred,false),
			       COALESCE(fm.chat_only,false), COALESCE(fm.hide_timeline,false),
			       COALESCE(cm.last_read_at,0)
			FROM conversation_members cm
			JOIN users u ON u.id = cm.user_id
			LEFT JOIN friend_meta fm ON fm.owner_uid = $2 AND fm.peer_uid = u.id
			WHERE cm.conv_id = ANY($1) AND cm.user_id <> $2
		`, singleIDs, viewer)
		if err == nil {
			for peerRows.Next() {
				var convID string
				var info peerInfo
				var interests, privacy, badges []byte
				if peerRows.Scan(
					&convID,
					&info.p.ID, &info.p.Account, &info.p.NickName, &info.p.AvatarSeed, &info.p.AvatarURL, &info.p.Signature,
					&info.p.Campus, &info.p.Department, &info.p.Grade, &interests, &privacy, &info.p.IsAdmin, &info.p.CreditScore,
					&info.p.CreditLevel, &badges, &info.p.CreatedAt, &info.p.NudgeSuffix, &info.p.MBTI, &info.p.SocialManual,
					&info.p.AutoReplyEnabled, &info.p.AutoReplyRule, &info.p.LastSeenAt, &info.p.BannedUntil, &info.p.BanReason,
					&info.p.Remark, &info.p.Starred, &info.p.ChatOnly, &info.p.HideTimeline,
					&info.lastReadAt,
				) == nil {
					info.p.Interests = jsonStrings(interests)
					info.p.Privacy = normalizePrivacy(privacy)
					info.p.Badges = jsonStrings(badges)
					peers[convID] = info
				}
			}
			peerRows.Close()
		}
	}

	memberCount := map[string]int{}
	reads := map[string]map[string]int64{}
	if len(groupIDs) > 0 {
		memberRows, err := c.App.db.Query(c.Ctx, `
			SELECT conv_id, user_id, last_read_at FROM conversation_members
			WHERE conv_id = ANY($1)
		`, groupIDs)
		if err == nil {
			for memberRows.Next() {
				var convID, uid string
				var at int64
				if memberRows.Scan(&convID, &uid, &at) == nil {
					memberCount[convID]++
					if reads[convID] == nil {
						reads[convID] = map[string]int64{}
					}
					reads[convID][uid] = at
				}
			}
			memberRows.Close()
		}
	}

	type lastMessage struct {
		kind     string
		text     string
		at       int64
		from     string
		recalled bool
	}
	lastMessages := map[string]lastMessage{}
	lastRows, err := c.App.db.Query(c.Ctx, `
		SELECT DISTINCT ON (conv_id) conv_id, kind, text, created_at, from_uid, recalled
		FROM messages WHERE conv_id = ANY($1)
		ORDER BY conv_id, created_at DESC
	`, allIDs)
	if err == nil {
		for lastRows.Next() {
			var convID string
			var item lastMessage
			if lastRows.Scan(&convID, &item.kind, &item.text, &item.at, &item.from, &item.recalled) == nil {
				lastMessages[convID] = item
			}
		}
		lastRows.Close()
	}

	mentions := map[string]bool{}
	mentionRows, err := c.App.db.Query(c.Ctx, `
		SELECT DISTINCT m.conv_id
		FROM messages m
		JOIN conversation_members cm ON cm.conv_id = m.conv_id AND cm.user_id = $2
		WHERE m.conv_id = ANY($1) AND m.mentions @> $3::jsonb
		  AND m.created_at > cm.last_read_at
	`, allIDs, viewer, string(mustJSON([]string{viewer})))
	if err == nil {
		for mentionRows.Next() {
			var convID string
			if mentionRows.Scan(&convID) == nil {
				mentions[convID] = true
			}
		}
		mentionRows.Close()
	}

	out := []any{}
	for i := range conversations {
		cv := &conversations[i]
		name := cv.Name
		avatarSeed := cv.AvatarSeed
		avatarURL := cv.AvatarURL
		peerUID := ""
		online := false
		signature := ""
		peerReadAt := int64(0)
		members := 2
		convReads := map[string]int64{}
		if cv.Type == "single" {
			if info, ok := peers[cv.ID]; ok {
				peer := info.p
				peerUID = peer.ID
				name = peer.Remark
				if name == "" {
					name = peer.NickName
				}
				avatarSeed = peer.AvatarSeed
				avatarURL = peer.AvatarURL
				signature = peer.Signature
				showOnline := true
				if privacy, ok := peer.Privacy["showOnlineStatus"].(bool); ok {
					showOnline = privacy
				}
				online = showOnline && peer.LastSeenAt > nowMillis()-5*60*1000
				peerReadAt = info.lastReadAt
			}
		} else {
			members = memberCount[cv.ID]
			if members < 2 {
				members = 2
			}
			if value := reads[cv.ID]; value != nil {
				convReads = value
			}
		}
		lastText := ""
		lastAt := cv.UpdatedAt
		if item, ok := lastMessages[cv.ID]; ok {
			if item.recalled {
				lastText = recallPreview(item.from == viewer)
			} else {
				lastText = messagePreview(item.kind, item.text)
			}
			lastAt = item.at
		}
		var pinnedMessage any
		if len(cv.PinnedMessage) > 0 && string(cv.PinnedMessage) != "null" {
			pinnedMessage = json.RawMessage(cv.PinnedMessage)
		}
		var butler any
		if len(cv.Butler) > 0 && string(cv.Butler) != "null" && string(cv.Butler) != "{}" {
			butler = json.RawMessage(cv.Butler)
		}
		avatarText := strings.TrimSpace(name)
		if avatarText != "" {
			avatarText = string([]rune(avatarText)[:1])
		}
		item := map[string]any{
			"id": cv.ID, "type": cv.Type, "name": name, "avatarSeed": avatarSeed,
			"avatarUrl": avatarURL, "avatarText": avatarText, "peerUid": peerUID,
			"peerOnline": online, "signature": signature, "unread": cv.Unread,
			"pinned": cv.Pinned, "muted": cv.Muted, "lastText": lastText, "lastAt": lastAt,
			"memberCount": members, "peerReadAt": peerReadAt, "announcement": cv.Announcement,
			"owner": cv.Owner, "hasMention": mentions[cv.ID], "discoverable": cv.Discoverable,
			"description": cv.Description, "tags": tagsOrEmpty(cv.Tags), "reads": convReads,
			"pinnedMessage": pinnedMessage, "slowModeSeconds": cv.SlowMode, "aiButler": butler,
			"streakDays": 0, "intimacyScore": 0, "intimacyLevel": "", "joined": cv.Joined,
		}
		out = append(out, item)
	}
	// 未读总数必须覆盖所有会话，不能只统计本次增量返回的部分。
	total, _ := c.unreadTotalFor(viewer)
	return out, total, cursor, nil
}

// unreadTotalFor 统计未读总数，口径与 conversationsFor 保持一致：
// 已隐藏且隐藏时间不早于最后更新的会话不计入。
func (c *requestContext) unreadTotalFor(viewer string) (int, error) {
	var total int
	err := c.App.db.QueryRow(c.Ctx, `
		SELECT COALESCE(SUM(m.unread_count),0)
		FROM conversation_members m
		JOIN conversations c ON c.id = m.conv_id
		WHERE m.user_id = $1 AND NOT (m.hidden_at > 0 AND m.hidden_at >= c.updated_at)
	`, viewer).Scan(&total)
	return total, err
}

// conversationIDsFor 只取会话 id，供增量同步时客户端剔除已退出/已隐藏的会话。
func (c *requestContext) conversationIDsFor(viewer string) ([]string, error) {
	rows, err := c.App.db.Query(c.Ctx, `
		SELECT c.id
		FROM conversation_members m JOIN conversations c ON c.id = m.conv_id
		WHERE m.user_id = $1 AND NOT (m.hidden_at > 0 AND m.hidden_at >= c.updated_at)
	`, viewer)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	ids := []string{}
	for rows.Next() {
		var id string
		if rows.Scan(&id) == nil {
			ids = append(ids, id)
		}
	}
	return ids, nil
}

func (c *requestContext) actChatList() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	list, total, err := c.conversationsFor(me.ID)
	if err != nil {
		return nil, err
	}
	return map[string]any{"conversations": list, "unreadTotal": total}, nil
}

func (c *requestContext) actChatOpen() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	peerUID := strings.TrimSpace(stringArg(c.Body, "peerUid"))
	if peerUID == "" || peerUID == me.ID {
		return nil, badRequest("BAD_TARGET", "缺少对方 uid")
	}
	peer, err := c.loadProfile(peerUID)
	if err != nil {
		return nil, badRequest("NO_USER", "对方不存在")
	}
	if c.blockedEither(me.ID, peerUID) {
		return nil, badRequest("BLOCKED", "对方暂时无法接收你的消息")
	}
	fromPostID := strings.TrimSpace(stringArg(c.Body, "fromPostId"))
	if fromPostID != "" && !c.isFriend(me.ID, peerUID) {
		var authorUID string
		var commentToChat bool
		var postCategory string
		var postVisibility, postSchoolID string
		err := c.App.db.QueryRow(c.Ctx,
			`SELECT author_uid, comment_to_chat, category, visibility, school_id
			 FROM posts WHERE id = $1 AND deleted = FALSE`,
			fromPostID).Scan(&authorUID, &commentToChat, &postCategory, &postVisibility, &postSchoolID)
		if err == nil && !c.canViewPost(post{
			ID: fromPostID, AuthorUID: authorUID, Visibility: postVisibility, SchoolID: postSchoolID,
		}, me.ID) {
			return nil, badRequest("NO_POST", "动态不存在或已删除")
		}
		if err == nil && postCategory == "闲置交易" && me.SchoolID == "" {
			return nil, badRequest("NEED_SCHOOL", "请先绑定学校再联系集市卖家")
		}
		if err == nil && authorUID == peerUID && commentToChat {
			var commented bool
			_ = c.App.db.QueryRow(c.Ctx,
				`SELECT EXISTS(SELECT 1 FROM comments WHERE post_id = $1 AND author_uid = $2 AND deleted = FALSE)`,
				fromPostID, me.ID).Scan(&commented)
			if !commented {
				return nil, badRequest("COMMENT_REQUIRED", "作者已开启「评论后私聊」，请先评论帖子")
			}
		}
	} else if fromPostID == "" && !c.isFriend(me.ID, peerUID) {
		if c.commentGateForPeer(me.ID, peerUID) {
			return nil, badRequest("COMMENT_REQUIRED", "作者已开启「评论后私聊」，请先评论 TA 的帖子")
		}
	}
	if !c.isFriend(me.ID, peerUID) {
		if who, _ := peer.Privacy["whoCanDm"].(string); who == "friends" {
			return nil, badRequest("PRIVACY_DM", "对方只允许好友私聊，先加个好友吧")
		}
	}
	convID := singleConversationID(me.ID, peerUID)
	now := nowMillis()
	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return nil, err
	}
	defer func() { _ = tx.Rollback(c.Ctx) }()
	if _, err := tx.Exec(c.Ctx, `
		INSERT INTO conversations (id, type, origin_post_id, created_at, updated_at)
		VALUES ($1,'single',$2,$3,$3)
		ON CONFLICT (id) DO NOTHING
	`, convID, fromPostID, now); err != nil {
		return nil, err
	}
	if fromPostID != "" {
		_, _ = tx.Exec(c.Ctx, `
			UPDATE conversations SET origin_post_id = $1
			WHERE id = $2 AND origin_post_id = ''
		`, fromPostID, convID)
	}
	for _, uid := range []string{me.ID, peerUID} {
		if _, err := tx.Exec(c.Ctx, `
			INSERT INTO conversation_members (conv_id, user_id, role, joined_at)
			VALUES ($1,$2,'member',$3) ON CONFLICT DO NOTHING
		`, convID, uid, now); err != nil {
			return nil, err
		}
	}
	if err := tx.Commit(c.Ctx); err != nil {
		return nil, err
	}
	return map[string]any{"convId": convID, "peer": peer.publicJSON()}, nil
}

type messageRow struct {
	ID        string
	ConvID    string
	FromUID   string
	Kind      string
	Text      string
	Mime      string
	Payload   []byte
	Cards     []byte
	Trace     []byte
	AIName    string
	AIStage   int
	AITheme   string
	AILevel   int
	ReplyTo   []byte
	Mentions  []string
	Recalled  bool
	CreatedAt int64
	EditedAt  int64
	ClientID  string
}

const messageColumns = `m.id, m.conv_id, m.from_uid, m.kind, m.text, m.mime, m.payload, m.cards, m.trace,
	m.ai_name, m.ai_stage, m.ai_theme, m.ai_level, m.reply_to, m.mentions, m.recalled, m.created_at,
	m.edited_at, m.client_id`

func scanMessage(row scanner) (messageRow, error) {
	var msg messageRow
	var mentions []byte
	err := row.Scan(&msg.ID, &msg.ConvID, &msg.FromUID, &msg.Kind, &msg.Text, &msg.Mime, &msg.Payload,
		&msg.Cards, &msg.Trace, &msg.AIName, &msg.AIStage, &msg.AITheme, &msg.AILevel,
		&msg.ReplyTo, &mentions, &msg.Recalled, &msg.CreatedAt, &msg.EditedAt, &msg.ClientID)
	if err != nil {
		return msg, err
	}
	msg.Mentions = jsonStrings(mentions)
	return msg, nil
}

func (c *requestContext) messageJSON(msg messageRow, sender profile, viewer string, read bool) map[string]any {
	payload := decodeJSONMap(msg.Payload)
	burnAfter := int(int64Value(payload["burnAfterSec"]))
	burnReadAt := int64Value(payload["burnReadAt"])
	burned := burnAfter > 0 && burnReadAt > 0 && nowMillis() >= burnReadAt+int64(burnAfter)*1000
	text := msg.Text
	imageURL := stringValue(payload["imageUrl"])
	if msg.Recalled || burned {
		text = ""
		imageURL = ""
	}
	out := map[string]any{
		"id": msg.ID, "convId": msg.ConvID, "fromUid": msg.FromUID, "fromMe": msg.FromUID == viewer,
		"kind": msg.Kind, "text": text, "mime": msg.Mime,
		"imageUrl": imageURL, "imageLabel": stringValue(payload["imageLabel"]),
		"voiceSeconds": intValue(payload["voiceSeconds"]), "amount": stringValue(payload["amount"]),
		"senderName": sender.NickName, "senderSeed": sender.AvatarSeed, "senderAvatarUrl": sender.AvatarURL,
		"createdAt": msg.CreatedAt, "editedAt": msg.EditedAt, "recalled": msg.Recalled, "read": read,
		"sendState": "", "uploadProgress": -1,
		"trace": jsonRawOr(msg.Trace, "[]"), "cards": jsonRawOr(msg.Cards, "[]"),
		"aiName": msg.AIName, "aiStage": msg.AIStage, "aiTheme": msg.AITheme, "aiLevel": msg.AILevel,
		"fileSize": int64Value(payload["fileSize"]), "lat": floatValue(payload["lat"]),
		"lng": floatValue(payload["lng"]), "mentions": tagsOrEmpty(msg.Mentions),
		"burnAfterSec": burnAfter, "burnReadAt": burnReadAt, "burned": burned,
		"reactions": map[string]any{}, "isAutoReply": boolValue(payload["isAutoReply"]),
		"localPath": "",
	}
	if text := stringValue(payload["replyTo"]); text != "" {
		out["replyTo"] = json.RawMessage(text)
	} else if len(msg.ReplyTo) > 0 && string(msg.ReplyTo) != "null" {
		out["replyTo"] = json.RawMessage(msg.ReplyTo)
	} else {
		out["replyTo"] = nil
	}
	for _, key := range []string{
		"postCard", "poll", "chain", "searchCard", "bundle", "offer", "splitBill",
		"timeVote", "dice", "checklist", "redPacket", "wordGame", "voiceFx", "checkin", "survey",
		"miniApp", "fileBundle",
	} {
		if value, ok := payload[key]; ok {
			out[key] = value
		}
	}
	if reactions, ok := payload["reactions"]; ok {
		out["reactions"] = reactions
	}
	return out
}

func int64Value(value any) int64 {
	switch typed := value.(type) {
	case float64:
		return int64(typed)
	case json.Number:
		n, _ := typed.Int64()
		return n
	case int64:
		return typed
	case int:
		return int64(typed)
	}
	return 0
}

func intValue(value any) int {
	return int(int64Value(value))
}

func floatValue(value any) float64 {
	switch typed := value.(type) {
	case float64:
		return typed
	case json.Number:
		f, _ := typed.Float64()
		return f
	}
	return 0
}

func boolValue(value any) bool {
	typed, ok := value.(bool)
	return ok && typed
}

func (c *requestContext) messagesPage(convID, viewer string, before, after int64, limit int) ([]any, bool, int64, map[string]int64, error) {
	conv, ok := c.isMemberOf(convID, viewer)
	if !ok {
		return nil, false, 0, nil, badRequest("FORBIDDEN", "不在这个会话里")
	}
	if limit <= 0 || limit > 100 {
		limit = 40
	}
	var rows pgx.Rows
	var err error
	switch {
	case after > 0:
		rows, err = c.App.db.Query(c.Ctx, `SELECT `+messageColumns+` FROM messages m
			WHERE m.conv_id = $1 AND (m.created_at > $2 OR m.edited_at > $2)
			ORDER BY GREATEST(m.created_at, m.edited_at) ASC LIMIT $3`,
			convID, after, limit)
	case before > 0:
		rows, err = c.App.db.Query(c.Ctx, `SELECT `+messageColumns+` FROM messages m
			WHERE m.conv_id = $1 AND m.created_at < $2 ORDER BY m.created_at DESC LIMIT $3`,
			convID, before, limit)
	default:
		rows, err = c.App.db.Query(c.Ctx, `SELECT `+messageColumns+` FROM messages m
			WHERE m.conv_id = $1 ORDER BY m.created_at DESC LIMIT $2`, convID, limit)
	}
	if err != nil {
		return nil, false, 0, nil, err
	}
	defer rows.Close()
	list := []messageRow{}
	for rows.Next() {
		msg, err := scanMessage(rows)
		if err != nil {
			return nil, false, 0, nil, err
		}
		list = append(list, msg)
	}
	// 非增量查询按时间正序返回
	if after <= 0 {
		for i, j := 0, len(list)-1; i < j; i, j = i+1, j-1 {
			list[i], list[j] = list[j], list[i]
		}
	}
	uids := make([]string, 0, len(list))
	for _, msg := range list {
		uids = append(uids, msg.FromUID)
	}
	profiles := c.loadProfiles(uids)
	peerReadAt := int64(0)
	reads := map[string]int64{}
	if conv.Type == "single" {
		_ = c.App.db.QueryRow(c.Ctx, `
			SELECT last_read_at FROM conversation_members WHERE conv_id = $1 AND user_id <> $2 LIMIT 1
		`, convID, viewer).Scan(&peerReadAt)
	} else {
		r, err := c.App.db.Query(c.Ctx,
			`SELECT user_id, last_read_at FROM conversation_members WHERE conv_id = $1`, convID)
		if err == nil {
			defer r.Close()
			for r.Next() {
				var uid string
				var at int64
				if r.Scan(&uid, &at) == nil {
					reads[uid] = at
				}
			}
		}
	}
	out := make([]any, 0, len(list))
	for _, msg := range list {
		read := conv.Type != "single" || peerReadAt >= msg.CreatedAt
		out = append(out, c.messageJSON(msg, profiles[msg.FromUID], viewer, read))
	}
	return out, len(list) >= limit, peerReadAt, reads, nil
}

func (c *requestContext) actChatMessages() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	messages, hasMore, peerReadAt, reads, err := c.messagesPage(
		convID, me.ID, int64Arg(c.Body, "before"), int64Arg(c.Body, "after"), intArg(c.Body, "limit"))
	if err != nil {
		return nil, err
	}
	conv, _ := c.loadConversation(convID, me.ID)
	readMap := any(reads)
	if conv != nil && conv.Type != "group" {
		readMap = map[string]int64{}
	}
	return map[string]any{
		"messages": messages, "hasMore": hasMore, "peerReadAt": peerReadAt, "reads": readMap,
	}, nil
}

func (c *requestContext) actChatMedia() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	conv, ok := c.isMemberOf(convID, me.ID)
	if !ok {
		return nil, badRequest("FORBIDDEN", "不在这个会话里")
	}
	rows, err := c.App.db.Query(c.Ctx, `SELECT `+messageColumns+` FROM messages m
		WHERE m.conv_id = $1 AND m.recalled = FALSE
		  AND m.kind IN ('image','video','voice','file','poll','chain','post_card','chat_bundle','search_card')
		ORDER BY m.created_at DESC LIMIT 120`, convID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	list := []messageRow{}
	uids := []string{}
	for rows.Next() {
		msg, err := scanMessage(rows)
		if err != nil {
			return nil, err
		}
		list = append(list, msg)
		uids = append(uids, msg.FromUID)
	}
	profiles := c.loadProfiles(uids)
	out := []any{}
	for _, msg := range list {
		item := c.messageJSON(msg, profiles[msg.FromUID], me.ID, true)
		item["trace"] = []any{}
		item["cards"] = []any{}
		out = append(out, item)
	}
	_ = conv
	return map[string]any{"messages": out}, nil
}

// chat.message 按 id 读取单条消息的最新状态，供转发前校验等场景使用。
func (c *requestContext) actChatMessage() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	msgID := strings.TrimSpace(stringArg(c.Body, "messageId"))
	if convID == "" || msgID == "" {
		return nil, badRequest("BAD_REQUEST", "参数不完整")
	}
	conv, ok := c.isMemberOf(convID, me.ID)
	if !ok {
		return nil, badRequest("FORBIDDEN", "不在这个会话里")
	}
	row := c.App.db.QueryRow(c.Ctx,
		`SELECT `+messageColumns+` FROM messages m WHERE m.id = $1 AND m.conv_id = $2`,
		msgID, convID)
	msg, err := scanMessage(row)
	if err != nil {
		return nil, badRequest("NO_MESSAGE", "消息不存在")
	}
	profiles := c.loadProfiles([]string{msg.FromUID})
	read := true
	if conv.Type == "single" {
		var peerReadAt int64
		_ = c.App.db.QueryRow(c.Ctx,
			`SELECT last_read_at FROM conversation_members WHERE conv_id = $1 AND user_id <> $2 LIMIT 1`,
			convID, me.ID).Scan(&peerReadAt)
		read = peerReadAt >= msg.CreatedAt
	}
	return map[string]any{
		"message": c.messageJSON(msg, profiles[msg.FromUID], me.ID, read),
	}, nil
}

func (c *requestContext) actChatSearch() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	keyword := strings.TrimSpace(stringArg(c.Body, "keyword"))
	if keyword == "" {
		return map[string]any{"items": []any{}}, nil
	}
	limit := intArg(c.Body, "limit")
	if limit <= 0 || limit > 100 {
		limit = 60
	}
	args := []any{me.ID, "%" + keyword + "%"}
	where := []string{"m.recalled = FALSE", "(m.text ILIKE $2 OR m.kind = 'file' OR m.kind = 'image')",
		`(m.conv_id = $1 OR m.conv_id = ` + quoteLiteral(publicConvID) + ` OR m.conv_id IN (
			SELECT conv_id FROM conversation_members WHERE user_id = $1))`}
	if sender := stringArg(c.Body, "sender"); sender == "me" {
		args = append(args, me.ID)
		where = append(where, "m.from_uid = $"+itoa(len(args)))
	} else if sender == "others" {
		args = append(args, me.ID)
		where = append(where, "m.from_uid <> $"+itoa(len(args)))
	}
	kind := stringArg(c.Body, "kind")
	if kind != "" && kind != "all" {
		if kind == "media" {
			where = append(where, "m.kind IN ('image','video','voice','file')")
		} else {
			args = append(args, kind)
			where = append(where, "m.kind = $"+itoa(len(args)))
		}
	}
	if since := int64Arg(c.Body, "since"); since > 0 {
		args = append(args, since)
		where = append(where, "m.created_at >= $"+itoa(len(args)))
	}
	if until := int64Arg(c.Body, "until"); until > 0 {
		args = append(args, until)
		where = append(where, "m.created_at <= $"+itoa(len(args)))
	}
	if convID := strings.TrimSpace(stringArg(c.Body, "convId")); convID != "" {
		args = append(args, convID)
		where = append(where, "m.conv_id = $"+itoa(len(args)))
	}
	args = append(args, limit)
	query := `SELECT ` + messageColumns + ` FROM messages m WHERE ` + strings.Join(where, " AND ") +
		` ORDER BY m.created_at DESC LIMIT $` + itoa(len(args))
	rows, err := c.App.db.Query(c.Ctx, query, args...)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	list := []messageRow{}
	senderIDs := []string{}
	convIDs := []string{}
	for rows.Next() {
		msg, err := scanMessage(rows)
		if err != nil {
			return nil, err
		}
		list = append(list, msg)
		senderIDs = append(senderIDs, msg.FromUID)
		convIDs = append(convIDs, msg.ConvID)
	}
	profiles := c.loadProfiles(senderIDs)
	items := []any{}
	for _, msg := range list {
		conv, err := c.loadConversation(msg.ConvID, me.ID)
		if err != nil {
			continue
		}
		name := conv.Name
		seed := conv.AvatarSeed
		convType := conv.Type
		peerUID := ""
		if convType == "single" {
			var uid, nick string
			var avatarSeed int
			if err := c.App.db.QueryRow(c.Ctx, `
				SELECT u.id, u.nick_name, u.avatar_seed
				FROM conversation_members cm JOIN users u ON u.id = cm.user_id
				WHERE cm.conv_id = $1 AND cm.user_id <> $2 LIMIT 1`, msg.ConvID, me.ID,
			).Scan(&uid, &nick, &avatarSeed); err == nil {
				peerUID = uid
				name = nick
				seed = avatarSeed
			}
		}
		avatarText := ""
		if runes := []rune(name); len(runes) > 0 {
			avatarText = string(runes[:1])
		}
		items = append(items, map[string]any{
			"convId": msg.ConvID, "convName": name, "convType": convType, "avatarSeed": seed,
			"avatarText": avatarText, "peerUid": peerUID, "messageId": msg.ID,
			"fromMe": msg.FromUID == me.ID, "senderName": profiles[msg.FromUID].NickName,
			"kind": msg.Kind, "text": truncate(msg.Text, 300), "createdAt": msg.CreatedAt,
		})
	}
	return map[string]any{"items": items}, nil
}

func quoteLiteral(value string) string {
	return "'" + strings.ReplaceAll(value, "'", "''") + "'"
}

func (c *requestContext) actChatSend() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	conv, ok := c.isMemberOf(convID, me.ID)
	if !ok {
		return nil, badRequest("FORBIDDEN", "不在这个会话里")
	}
	kind := stringArg(c.Body, "kind")
	if kind == "" {
		kind = "text"
	}
	if !allowedKinds[kind] {
		return nil, badRequest("BAD_KIND", "不支持的消息类型")
	}
	text := truncate(strings.TrimSpace(stringArg(c.Body, "text")), 4000)
	if kind == "text" && text == "" {
		return nil, badRequest("EMPTY", "消息不能为空")
	}
	if kind == "image" || kind == "video" || kind == "voice" {
		if strings.TrimSpace(stringArg(c.Body, "imageUrl")) == "" {
			return nil, badRequest("EMPTY", "缺少文件")
		}
	}
	if kind == "file" {
		hasBundle := c.Body["fileBundle"] != nil
		if !hasBundle && strings.TrimSpace(stringArg(c.Body, "imageUrl")) == "" {
			return nil, badRequest("EMPTY", "缺少文件")
		}
	}
	singlePeerUID := ""
	if conv.Type == "single" {
		var peerUID string
		_ = c.App.db.QueryRow(c.Ctx,
			`SELECT user_id FROM conversation_members WHERE conv_id = $1 AND user_id <> $2 LIMIT 1`,
			convID, me.ID).Scan(&peerUID)
		singlePeerUID = peerUID
		if peerUID != "" {
			if !c.isFriend(me.ID, peerUID) {
				peerProfile, _ := c.loadProfile(peerUID)
				if who, _ := peerProfile.Privacy["whoCanDm"].(string); who == "friends" {
					return nil, badRequest("PRIVACY_DM", "对方只允许好友私聊，先加个好友吧")
				}
				var originPostID string
				_ = c.App.db.QueryRow(c.Ctx,
					`SELECT origin_post_id FROM conversations WHERE id = $1`, convID).Scan(&originPostID)
				if originPostID != "" {
					var commentToChat bool
					var authorUID string
					err := c.App.db.QueryRow(c.Ctx,
						`SELECT author_uid, comment_to_chat FROM posts
						 WHERE id = $1 AND deleted = FALSE`, originPostID).Scan(&authorUID, &commentToChat)
					if err == nil && commentToChat && authorUID == peerUID {
						var commented bool
						_ = c.App.db.QueryRow(c.Ctx,
							`SELECT EXISTS(SELECT 1 FROM comments
							 WHERE post_id = $1 AND author_uid = $2 AND deleted = FALSE)`,
							originPostID, me.ID).Scan(&commented)
						if !commented {
							return nil, badRequest("COMMENT_REQUIRED", "作者已开启「评论后私聊」，请先评论帖子")
						}
					}
				} else if c.commentGateForPeer(me.ID, peerUID) {
					return nil, badRequest("COMMENT_REQUIRED", "作者已开启「评论后私聊」，请先评论 TA 的帖子")
				}
			}
			var blocked bool
			_ = c.App.db.QueryRow(c.Ctx,
				`SELECT EXISTS(SELECT 1 FROM blocks WHERE user_id = $1 AND target_uid = $2)`,
				me.ID, peerUID).Scan(&blocked)
			if blocked {
				return nil, badRequest("BLOCKED_BY_ME", "你已将对方加入黑名单，解除后可发消息")
			}
			_ = c.App.db.QueryRow(c.Ctx,
				`SELECT EXISTS(SELECT 1 FROM blocks WHERE user_id = $1 AND target_uid = $2)`,
				peerUID, me.ID).Scan(&blocked)
			if blocked {
				return nil, badRequest("BLOCKED", "消息已发出，但被对方拒收了")
			}
		}
	} else if conv.SlowMode > 0 && me.ID != conv.Owner && !c.isAdmin() {
		var lastAt int64
		_ = c.App.db.QueryRow(c.Ctx,
			`SELECT created_at FROM messages WHERE conv_id = $1 AND from_uid = $2
			 ORDER BY created_at DESC LIMIT 1`, convID, me.ID).Scan(&lastAt)
		if wait := int64(conv.SlowMode)*1000 - (nowMillis() - lastAt); lastAt > 0 && wait > 0 {
			return nil, badRequest("SLOW_MODE", "慢速模式：还需等待 "+itoa(int(wait/1000)+1)+" 秒")
		}
	}
	if kind == "text" {
		if lastAt := c.lastMessageAt(convID, me.ID); nowMillis()-lastAt < 800 {
			return nil, badRequest("RATE_LIMIT", "发消息太快了，缓一缓再发")
		}
	}
	payload := map[string]any{}
	for _, key := range []string{
		"imageUrl", "imageLabel", "voiceSeconds", "amount", "fileSize", "lat", "lng",
		"postCard", "poll", "chain", "searchCard", "bundle", "offer", "splitBill",
		"timeVote", "dice", "checklist", "redPacket", "wordGame", "voiceFx", "checkin",
		"survey", "miniApp", "fileBundle", "mime", "burnAfterSec", "isAutoReply",
	} {
		if value, ok := c.Body[key]; ok && value != nil {
			payload[key] = value
		}
	}
	if text == "" {
		text = messagePreview(kind, "")
	}
	now := nowMillis()
	msgID := newID("msg")
	var replyRef any
	if replyToID := strings.TrimSpace(stringArg(c.Body, "replyToId")); replyToID != "" {
		var refKind, refText, refFrom string
		if err := c.App.db.QueryRow(c.Ctx,
			`SELECT kind, text, from_uid FROM messages WHERE id = $1`, replyToID,
		).Scan(&refKind, &refText, &refFrom); err == nil {
			name := ""
			if p, err := c.loadProfile(refFrom); err == nil {
				name = p.NickName
			}
			ref := map[string]any{
				"id": replyToID, "senderName": name, "kind": refKind, "text": truncate(refText, 80),
			}
			payload["replyTo"] = ref
			replyRef = ref
		}
	}
	mentions := stringListArg(c.Body, "mentions")
	if mentions == nil {
		mentions = []string{}
	}
	rawCards := []byte("[]")
	if value, ok := c.Body["cards"]; ok && value != nil {
		rawCards = mustJSON(value)
	}
	rawTrace := []byte("[]")
	if value, ok := c.Body["trace"]; ok && value != nil {
		rawTrace = mustJSON(value)
	}
	tx, err := c.App.db.Begin(c.Ctx)
	if err != nil {
		return nil, err
	}
	defer func() { _ = tx.Rollback(c.Ctx) }()
	if _, err := tx.Exec(c.Ctx, `
		INSERT INTO messages (id, conv_id, from_uid, kind, text, payload, cards, trace,
			ai_name, ai_stage, ai_theme, ai_level, reply_to, mentions, recalled, created_at, client_id, mime)
		VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,FALSE,$15,$16,$17)
	`, msgID, convID, me.ID, kind, text, mustJSON(payload),
		rawCards, rawTrace,
		stringArg(c.Body, "aiName"), intArg(c.Body, "aiStage"), stringArg(c.Body, "aiTheme"),
		intArg(c.Body, "aiLevel"), mustJSON(payload["replyTo"]), mustJSON(mentions), now,
		strings.TrimSpace(stringArg(c.Body, "clientId")),
		truncate(strings.TrimSpace(stringArg(c.Body, "mime")), 120),
	); err != nil {
		return nil, err
	}
	if _, err := tx.Exec(c.Ctx, `
		UPDATE conversations SET updated_at = $1 WHERE id = $2
	`, now, convID); err != nil {
		return nil, err
	}
	if _, err := tx.Exec(c.Ctx, `
		UPDATE conversation_members
		SET unread_count = unread_count + 1
		WHERE conv_id = $1 AND user_id <> $2
	`, convID, me.ID); err != nil {
		return nil, err
	}
	if _, err := tx.Exec(c.Ctx, `
		UPDATE conversation_members SET unread_count = 0, last_read_at = $1
		WHERE conv_id = $2 AND user_id = $3
	`, now, convID, me.ID); err != nil {
		return nil, err
	}
	if err := tx.Commit(c.Ctx); err != nil {
		return nil, err
	}
	// 机器人即使不回复（被 @ 小助手、暂停、没有引擎行），收到消息也算已读，
	// 否则用户在自己的气泡下面会一直看到“未读”。
	if singlePeerUID != "" && isBotUID(singlePeerUID) {
		_, _ = c.App.db.Exec(c.Ctx, `
			UPDATE conversation_members SET last_read_at = GREATEST(last_read_at, $3)
			WHERE conv_id = $1 AND user_id = $2
		`, convID, singlePeerUID, now)
	}

	// 聊天里发送的图片 / 视频 / 语音 / 文件按私密媒体处理，
	// 之后只能通过 media.url 换取带过期签名的临时地址。
	switch kind {
	case "image", "video", "voice", "file":
		if mediaID := mediaIDFromURL(stringArg(c.Body, "imageUrl")); mediaID != "" {
			_, _ = c.App.db.Exec(c.Ctx,
				`UPDATE media_files SET visibility = 'private' WHERE id = $1 AND owner_uid = $2`,
				mediaID, me.ID)
		}
		if bundle, ok := c.Body["fileBundle"].(map[string]any); ok {
			if items, ok := bundle["items"].([]any); ok {
				for _, raw := range items {
					item, ok := raw.(map[string]any)
					if !ok {
						continue
					}
					if mediaID := mediaIDFromURL(stringValue(item["fileId"])); mediaID != "" {
						_, _ = c.App.db.Exec(c.Ctx,
							`UPDATE media_files SET visibility = 'private' WHERE id = $1 AND owner_uid = $2`,
							mediaID, me.ID)
					}
				}
			}
		}
	}

	// 单聊里如果对方是机器人，由服务端安排一轮拟人回复（多气泡、带节奏）。
	// 明确叫内置小助手时跳过，否则会同时出现“小助手答一次 + 伴随机器人答一次”。
	if kind == "text" && conv.Type == "single" && !mentionsBuiltInAssistant(text) {
		go c.App.enqueueCompanionReply(me.ID, convID, text, now)
	}
	if kind == "text" && conv.Type != "single" {
		go c.App.enqueueGroupBotReplies(convID, me.ID, text, now, mentions)
	}

	if len(mentions) > 0 {
		for _, uid := range mentions {
			if uid == me.ID || uid == "all" || uid == "everyone" {
				continue
			}
			_, _ = c.App.db.Exec(c.Ctx, `
				INSERT INTO notifications (id, user_id, type, post_id, comment_id, text, actor_uid, read, created_at)
				VALUES ($1,$2,'mention','',$3,$4,$5,FALSE,$6)
			`, newID("ntf"), uid, msgID, truncate("在群聊里提到了你："+text, 120), me.ID, now)
		}
	}
	return map[string]any{"id": msgID, "createdAt": now, "replyTo": replyRef}, nil
}

func (c *requestContext) lastMessageAt(convID, uid string) int64 {
	var at int64
	_ = c.App.db.QueryRow(c.Ctx,
		`SELECT created_at FROM messages WHERE conv_id = $1 AND from_uid = $2
		 ORDER BY created_at DESC LIMIT 1`, convID, uid).Scan(&at)
	return at
}

func (c *requestContext) actChatRead() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	if _, ok := c.isMemberOf(convID, me.ID); !ok {
		if convID != publicConvID {
			return nil, badRequest("FORBIDDEN", "不在这个会话里")
		}
		c.ensurePublicMembership()
	}
	now := nowMillis()
	updateRead := true
	if privacy, ok := me.Privacy["readReceipts"].(bool); ok {
		updateRead = privacy
	}
	if updateRead {
		_, err = c.App.db.Exec(c.Ctx, `
			UPDATE conversation_members SET unread_count = 0, last_read_at = $1
			WHERE conv_id = $2 AND user_id = $3
		`, now, convID, me.ID)
	} else {
		_, err = c.App.db.Exec(c.Ctx,
			`UPDATE conversation_members SET unread_count = 0 WHERE conv_id = $1 AND user_id = $2`,
			convID, me.ID)
	}
	return map[string]any{}, err
}

var (
	typingMu sync.Mutex
	typingAt = map[string]map[string]int64{}
)

func (c *requestContext) actChatTyping() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	if _, ok := c.isMemberOf(convID, me.ID); !ok {
		return map[string]any{"typing": []any{}}, nil
	}
	now := nowMillis()
	typingMu.Lock()
	bucket := typingAt[convID]
	if bucket == nil {
		bucket = map[string]int64{}
		typingAt[convID] = bucket
	}
	if boolArg(c.Body, "active") {
		bucket[me.ID] = now
	}
	peers := []any{}
	for uid, at := range bucket {
		if uid == me.ID || now-at > 6000 {
			continue
		}
		name := "对方"
		if p, err := c.loadProfile(uid); err == nil {
			name = p.NickName
		}
		peers = append(peers, map[string]any{"uid": uid, "name": name, "at": at})
	}
	typingMu.Unlock()
	for botID := range botTypingPeers(convID, now) {
		name := "对方"
		if p, err := c.loadProfile(botID); err == nil {
			name = p.NickName
		}
		peers = append(peers, map[string]any{"uid": botID, "name": name, "at": now})
	}
	return map[string]any{"typing": peers}, nil
}

func (c *requestContext) actChatRecall() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	msgID := strings.TrimSpace(stringArg(c.Body, "messageId"))
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	var fromUID string
	var createdAt int64
	if err := c.App.db.QueryRow(c.Ctx,
		`SELECT from_uid, created_at FROM messages WHERE id = $1 AND conv_id = $2`,
		msgID, convID).Scan(&fromUID, &createdAt); err != nil {
		return nil, badRequest("NO_MESSAGE", "消息不存在")
	}
	if fromUID != me.ID && !c.isAdmin() {
		conv, _ := c.loadConversation(convID, me.ID)
		if conv == nil || conv.Owner != me.ID {
			return nil, badRequest("FORBIDDEN", "只能撤回自己的消息")
		}
	}
	// 自己的普通消息统一 2 小时内可撤回；群主/管理员处置不受此限制。
	if fromUID == me.ID && nowMillis()-createdAt > 2*60*60*1000 {
		return nil, badRequest("RECALL_EXPIRED", "超过 2 小时的消息不能撤回")
	}
	_, err = c.App.db.Exec(c.Ctx,
		`UPDATE messages SET recalled = TRUE, text = '', payload = '{}'::jsonb,
			cards = '[]'::jsonb, trace = '[]'::jsonb, reply_to = NULL, edited_at = $1
		 WHERE id = $2`,
		nowMillis(), msgID)
	return map[string]any{}, err
}

func (c *requestContext) actChatFlag() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	flag := stringArg(c.Body, "flag")
	now := nowMillis()
	switch flag {
	case "hide":
		_, err = c.App.db.Exec(c.Ctx,
			`UPDATE conversation_members SET hidden_at = $1 WHERE conv_id = $2 AND user_id = $3`,
			now, convID, me.ID)
		return map[string]any{"value": true}, err
	case "pinned", "muted":
		var value bool
		column := "pinned"
		if flag == "muted" {
			column = "muted"
		}
		err = c.App.db.QueryRow(c.Ctx, `
			UPDATE conversation_members SET `+column+` = NOT `+column+`
			WHERE conv_id = $1 AND user_id = $2 RETURNING `+column, convID, me.ID).Scan(&value)
		return map[string]any{"value": value}, err
	case "unread":
		var unread int
		_ = c.App.db.QueryRow(c.Ctx,
			`SELECT unread_count FROM conversation_members WHERE conv_id = $1 AND user_id = $2`,
			convID, me.ID).Scan(&unread)
		next := 1
		if unread > 0 {
			next = 0
		}
		_, err = c.App.db.Exec(c.Ctx,
			`UPDATE conversation_members SET unread_count = $1 WHERE conv_id = $2 AND user_id = $3`,
			next, convID, me.ID)
		return map[string]any{"value": next > 0}, err
	}
	return nil, badRequest("BAD_FLAG", "不支持的操作")
}

func (c *requestContext) isAdmin() bool {
	if c.User == nil {
		return false
	}
	var admin bool
	_ = c.App.db.QueryRow(c.Ctx, `SELECT is_admin FROM users WHERE id = $1`, c.User.ID).Scan(&admin)
	return admin
}

func (c *requestContext) actSync() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	convID := strings.TrimSpace(stringArg(c.Body, "convId"))
	after := int64Arg(c.Body, "after")
	since := int64Arg(c.Body, "since")
	if since < 0 {
		since = 0
	}
	list, total, cursor, err := c.conversationsForSince(me.ID, since)
	if err != nil {
		return nil, err
	}
	// 增量同步时附带当前会话 id 集合，客户端据此剔除已退出 / 已隐藏的会话。
	var ids any
	if since > 0 {
		if list2, err := c.conversationIDsFor(me.ID); err == nil {
			ids = list2
		}
	}
	requests, err := c.friendRequests("in")
	if err != nil {
		return nil, err
	}
	var notifyUnread int
	_ = c.App.db.QueryRow(c.Ctx,
		`SELECT COUNT(*) FROM notifications WHERE user_id = $1 AND read = FALSE`, me.ID).Scan(&notifyUnread)
	messages := []any{}
	hasMore := false
	peerReadAt := int64(0)
	if convID != "" {
		var err error
		messages, hasMore, peerReadAt, _, err = c.messagesPage(convID, me.ID, 0, after, 100)
		if err != nil {
			return nil, err
		}
		if len(messages) > 0 {
			now := nowMillis()
			_, _ = c.App.db.Exec(c.Ctx, `
				UPDATE conversation_members SET unread_count = 0, last_read_at = $1
				WHERE conv_id = $2 AND user_id = $3`, now, convID, me.ID)
			for _, item := range list {
				if m, ok := item.(map[string]any); ok && m["id"] == convID {
					m["unread"] = 0
					m["hasMention"] = false
				}
			}
			if fresh, err := c.unreadTotalFor(me.ID); err == nil {
				total = fresh
			} else {
				total = 0
				for _, item := range list {
					if m, ok := item.(map[string]any); ok {
						if unread, ok := m["unread"].(int); ok {
							total += unread
						}
					}
				}
			}
		}
	}
	return map[string]any{
		"conversations": list, "unreadTotal": total, "notifyUnread": notifyUnread,
		"requests": requests, "messages": messages, "hasMore": hasMore,
		"peerReadAt": peerReadAt, "now": nowMillis(),
		"convCursor": cursor, "convIncremental": since > 0, "convIds": ids,
	}, nil
}

// 保留给 group.butler 等后续模块使用。
func errorIfNotMember(ok bool) error {
	if !ok {
		return badRequest("FORBIDDEN", "不在这个会话里")
	}
	return nil
}

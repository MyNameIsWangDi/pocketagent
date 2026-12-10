package app

import (
	"encoding/json"
	"strings"
)

type scanner interface {
	Scan(dest ...any) error
}

type profile struct {
	ID               string
	Account          string
	NickName         string
	AvatarSeed       int
	AvatarURL        string
	Signature        string
	Campus           string
	Department       string
	Grade            string
	Interests        []string
	Privacy          map[string]any
	IsAdmin          bool
	CreditScore      int
	CreditLevel      string
	Badges           []string
	CreatedAt        int64
	NudgeSuffix      string
	MBTI             string
	SocialManual     string
	AutoReplyEnabled bool
	AutoReplyRule    string
	LastSeenAt       int64
	BannedUntil      int64
	BanReason        string
	SchoolID         string
	SchoolName       string
	SchoolVerified   bool
	SchoolBoundAt    int64
	IdentityStatus   string
	IdentityVerified bool

	Starred      bool
	Remark       string
	ChatOnly     bool
	HideTimeline bool
}

// profileColumnList 是唯一的资料列定义，profileColumns 与 profileScanDest 都由它派生。
var profileColumnList = []string{
	"u.id", "u.account", "u.nick_name", "u.avatar_seed", "u.avatar_url", "u.signature",
	"u.campus", "u.department", "u.grade", "u.interests", "u.privacy", "u.is_admin", "u.credit_score",
	"u.credit_level", "u.badges", "u.created_at", "u.nudge_suffix", "u.mbti", "u.social_manual",
	"u.auto_reply_enabled", "u.auto_reply_rule", "u.last_seen_at", "u.banned_until", "u.ban_reason",
	"u.school_id", "COALESCE((SELECT s.name FROM schools s WHERE s.id = u.school_id), '')",
	"u.school_verified", "u.school_bound_at", "u.identity_status", "u.identity_verified",
}

var profileColumns = strings.Join(profileColumnList, ", ")

// profileScanDest 必须与 profileColumns 一一对应。
// 所有带额外列的查询都用它拼接，避免新增资料字段时漏改某处 Scan。
func profileScanDest(p *profile, interests, privacy, badges *[]byte) []any {
	return []any{
		&p.ID, &p.Account, &p.NickName, &p.AvatarSeed, &p.AvatarURL, &p.Signature,
		&p.Campus, &p.Department, &p.Grade, interests, privacy, &p.IsAdmin, &p.CreditScore,
		&p.CreditLevel, badges, &p.CreatedAt, &p.NudgeSuffix, &p.MBTI, &p.SocialManual,
		&p.AutoReplyEnabled, &p.AutoReplyRule, &p.LastSeenAt, &p.BannedUntil, &p.BanReason,
		&p.SchoolID, &p.SchoolName, &p.SchoolVerified, &p.SchoolBoundAt,
		&p.IdentityStatus, &p.IdentityVerified,
	}
}

func scanProfile(row scanner) (profile, error) {
	var p profile
	var interests, privacy, badges []byte
	err := row.Scan(profileScanDest(&p, &interests, &privacy, &badges)...)
	if err != nil {
		return p, err
	}
	p.Interests = jsonStrings(interests)
	p.Badges = jsonStrings(badges)
	p.Privacy = normalizePrivacy(privacy)
	return p, nil
}

func (p profile) json() map[string]any {
	interests := p.Interests
	if interests == nil {
		interests = []string{}
	}
	badges := p.Badges
	if badges == nil {
		badges = []string{}
	}
	privacy := p.Privacy
	if privacy == nil {
		privacy = normalizePrivacy(nil)
	}
	return map[string]any{
		"uid":              p.ID,
		"account":          p.Account,
		"nickName":         p.NickName,
		"avatarSeed":       p.AvatarSeed,
		"avatarUrl":        p.AvatarURL,
		"signature":        p.Signature,
		"campus":           p.Campus,
		"department":       p.Department,
		"grade":            p.Grade,
		"interests":        interests,
		"privacy":          privacy,
		"isAdmin":          p.IsAdmin,
		"starred":          p.Starred,
		"remark":           p.Remark,
		"creditScore":      p.CreditScore,
		"creditLevel":      p.CreditLevel,
		"badges":           badges,
		"createdAt":        p.CreatedAt,
		"nudgeSuffix":      p.NudgeSuffix,
		"mbti":             p.MBTI,
		"socialManual":     p.SocialManual,
		"autoReplyEnabled": p.AutoReplyEnabled,
		"autoReplyRule":    p.AutoReplyRule,
		"schoolId":         p.SchoolID,
		"schoolName":       p.SchoolName,
		"schoolVerified":   p.SchoolVerified,
		"schoolBoundAt":    p.SchoolBoundAt,
		"identityStatus":   p.IdentityStatus,
		"identityVerified": p.IdentityVerified,
		"permission": map[string]any{
			"chatOnly":     p.ChatOnly,
			"hideTimeline": p.HideTimeline,
		},
	}
}

// publicJSON 是给其他用户看的资料投影：不包含登录账号、隐私设置、信用分、
// 托管规则、管理员标记等只应本人或后台看到的信息。
func (p profile) publicJSON() map[string]any {
	interests := p.Interests
	if interests == nil {
		interests = []string{}
	}
	badges := p.Badges
	if badges == nil {
		badges = []string{}
	}
	return map[string]any{
		"uid":              p.ID,
		"nickName":         p.NickName,
		"avatarSeed":       p.AvatarSeed,
		"avatarUrl":        p.AvatarURL,
		"signature":        p.Signature,
		"campus":           p.Campus,
		"department":       p.Department,
		"grade":            p.Grade,
		"interests":        interests,
		"starred":          p.Starred,
		"remark":           p.Remark,
		"creditLevel":      p.CreditLevel,
		"badges":           badges,
		"createdAt":        p.CreatedAt,
		"nudgeSuffix":      p.NudgeSuffix,
		"mbti":             p.MBTI,
		"schoolId":         p.SchoolID,
		"schoolName":       p.SchoolName,
		"schoolVerified":   p.SchoolVerified,
		"identityVerified": p.IdentityVerified,
		"permission": map[string]any{
			"chatOnly":     p.ChatOnly,
			"hideTimeline": p.HideTimeline,
		},
	}
}

// anonymized 用于匿名发帖 / 匿名评论的作者投影。
func anonymizedProfile(alias string, seed int) map[string]any {
	if alias == "" {
		alias = "匿名同学"
	}
	return map[string]any{
		"uid":        "",
		"nickName":   alias,
		"avatarSeed": seed,
		"avatarUrl":  "",
		"signature":  "",
		"campus":     "",
		"department": "",
		"grade":      "",
		"isAdmin":    false,
	}
}

func jsonStrings(raw []byte) []string {
	if len(raw) == 0 {
		return nil
	}
	var out []string
	if err := json.Unmarshal(raw, &out); err != nil {
		return nil
	}
	return out
}

func jsonAny(raw []byte, fallback any) any {
	if len(raw) == 0 {
		return fallback
	}
	var out any
	if err := json.Unmarshal(raw, &out); err != nil {
		return fallback
	}
	return out
}

func jsonRawOr(raw []byte, fallback string) json.RawMessage {
	if len(raw) == 0 {
		return json.RawMessage(fallback)
	}
	return json.RawMessage(raw)
}

func messagePreview(kind, text string) string {
	switch kind {
	case "image":
		return "[图片]"
	case "video":
		return "[视频]"
	case "voice":
		return "[语音]"
	case "file":
		return "[文件]"
	case "location":
		return "[位置]"
	case "poll":
		return "[投票] " + text
	case "chain":
		return "[接龙] " + text
	case "red_packet":
		return "[红包] " + text
	case "miniapp":
		return "[小程序] " + text
	}
	if strings.TrimSpace(text) == "" {
		return "[消息]"
	}
	return text
}

func recallPreview(fromMe bool) string {
	if fromMe {
		return "你撤回了一条消息"
	}
	return "撤回了一条消息"
}

func boolToInt(value bool) int {
	if value {
		return 1
	}
	return 0
}

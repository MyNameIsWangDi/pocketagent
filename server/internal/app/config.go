package app

import (
	"os"
	"strconv"
	"strings"
)

type Config struct {
	Addr        string
	DatabaseURL string
	SessionDays int
	PublicBase  string
	MediaDir    string
	MediaSignKey string
	BotLLMBase  string
	BotLLMKey   string
	BotLLMModel string
	SMTPHost    string
	SMTPPort    string
	SMTPUser    string
	SMTPPass    string
	SMTPFrom    string
	// IdentityRequired 为 true 时，发帖 / 评论 / 发布商品前必须完成身份认证。
	// 测试期默认关闭，上线时通过环境变量 IDENTITY_REQUIRED=1 打开。
	IdentityRequired bool
}

func LoadConfig() Config {
	sessionDays := 30
	if raw := os.Getenv("SESSION_DAYS"); raw != "" {
		if parsed, err := strconv.Atoi(raw); err == nil && parsed > 0 {
			sessionDays = parsed
		}
	}
	addr := os.Getenv("HTTP_ADDR")
	if addr == "" {
		addr = ":8080"
	}
	base := strings.TrimRight(os.Getenv("PUBLIC_BASE_URL"), "/")
	if base == "" {
		base = "http://101.201.51.220"
	}
	mediaDir := os.Getenv("MEDIA_DIR")
	if mediaDir == "" {
		mediaDir = "./data/media"
	}
	botBase := strings.TrimSpace(os.Getenv("BOT_LLM_BASE_URL"))
	if botBase == "" {
		botBase = "https://api-maas.teleai.com.cn/v1/chat/completions"
	}
	botModel := strings.TrimSpace(os.Getenv("BOT_LLM_MODEL"))
	if botModel == "" {
		botModel = "Xing4.1-Preview"
	}
	smtpPort := strings.TrimSpace(os.Getenv("SMTP_PORT"))
	if smtpPort == "" {
		smtpPort = "587"
	}
	smtpFrom := strings.TrimSpace(os.Getenv("SMTP_FROM"))
	if smtpFrom == "" {
		smtpFrom = strings.TrimSpace(os.Getenv("SMTP_USER"))
	}
	identityRequired := false
	switch strings.ToLower(strings.TrimSpace(os.Getenv("IDENTITY_REQUIRED"))) {
	case "1", "true", "yes", "on":
		identityRequired = true
	}
	return Config{
		Addr:        addr,
		DatabaseURL: os.Getenv("DATABASE_URL"),
		SessionDays: sessionDays,
		PublicBase:  base,
		MediaDir:    mediaDir,
		MediaSignKey: strings.TrimSpace(os.Getenv("MEDIA_SIGN_KEY")),
		BotLLMBase:  botBase,
		BotLLMKey:   strings.TrimSpace(os.Getenv("BOT_LLM_API_KEY")),
		BotLLMModel: botModel,
		SMTPHost:    strings.TrimSpace(os.Getenv("SMTP_HOST")),
		SMTPPort:    smtpPort,
		SMTPUser:    strings.TrimSpace(os.Getenv("SMTP_USER")),
		SMTPPass:    os.Getenv("SMTP_PASS"),
		SMTPFrom:    smtpFrom,
		IdentityRequired: identityRequired,
	}
}


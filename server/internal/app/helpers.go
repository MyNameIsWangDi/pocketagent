package app

import (
	"encoding/json"
	"errors"
	"strconv"
	"strings"
	"time"
	"unicode/utf8"
)

func stringArg(body map[string]any, key string) string {
	value, ok := body[key]
	if !ok || value == nil {
		return ""
	}
	switch typed := value.(type) {
	case string:
		return typed
	case json.Number:
		return typed.String()
	default:
		return ""
	}
}

func int64Arg(body map[string]any, key string) int64 {
	value, ok := body[key]
	if !ok || value == nil {
		return 0
	}
	switch typed := value.(type) {
	case json.Number:
		if parsed, err := typed.Int64(); err == nil {
			return parsed
		}
		if parsed, err := typed.Float64(); err == nil {
			return int64(parsed)
		}
	case float64:
		return int64(typed)
	case int64:
		return typed
	case int:
		return int64(typed)
	}
	return 0
}

func intArg(body map[string]any, key string) int {
	return int(int64Arg(body, key))
}

func floatArg(body map[string]any, key string) float64 {
	value, ok := body[key]
	if !ok || value == nil {
		return 0
	}
	switch typed := value.(type) {
	case json.Number:
		parsed, err := typed.Float64()
		if err != nil {
			return 0
		}
		return parsed
	case float64:
		return typed
	case int64:
		return float64(typed)
	case int:
		return float64(typed)
	}
	return 0
}

func boolArg(body map[string]any, key string) bool {
	value, ok := body[key]
	if !ok || value == nil {
		return false
	}
	switch typed := value.(type) {
	case bool:
		return typed
	case string:
		return typed == "true" || typed == "1"
	case json.Number:
		return typed.String() == "1"
	case float64:
		return typed != 0
	}
	return false
}

func stringListArg(body map[string]any, key string) []string {
	value, ok := body[key]
	if !ok || value == nil {
		return nil
	}
	switch typed := value.(type) {
	case []any:
		out := make([]string, 0, len(typed))
		for _, item := range typed {
			if text, ok := item.(string); ok && strings.TrimSpace(text) != "" {
				out = append(out, strings.TrimSpace(text))
			}
		}
		return out
	case []string:
		return typed
	case string:
		var out []string
		for _, part := range strings.FieldsFunc(typed, func(r rune) bool {
			return r == ',' || r == '，' || r == '、' || r == ' '
		}) {
			if part = strings.TrimSpace(part); part != "" {
				out = append(out, part)
			}
		}
		return out
	}
	return nil
}

func rawArg(body map[string]any, key string) []byte {
	value, ok := body[key]
	if !ok || value == nil {
		return nil
	}
	raw, err := json.Marshal(value)
	if err != nil {
		return nil
	}
	return raw
}

func rawOrNull(body map[string]any, key string) any {
	raw := rawArg(body, key)
	if len(raw) == 0 || string(raw) == "null" {
		return nil
	}
	return raw
}

func decodeJSONMap(raw []byte) map[string]any {
	if len(raw) == 0 || string(raw) == "null" {
		return map[string]any{}
	}
	out := map[string]any{}
	if err := json.Unmarshal(raw, &out); err != nil {
		return map[string]any{}
	}
	return out
}

func decodeJSONList(raw []byte) []any {
	if len(raw) == 0 || string(raw) == "null" {
		return []any{}
	}
	out := []any{}
	if err := json.Unmarshal(raw, &out); err != nil {
		return []any{}
	}
	return out
}

func normalizePrivacy(raw []byte) map[string]any {
	privacy := decodeJSONMap(raw)
	defaults := map[string]any{
		"timelineVisibility": "public",
		"showOnlineStatus":   true,
		"readReceipts":       true,
		"blockedWords":       []any{},
		"whoCanAddMe":        "everyone",
		"whoCanDm":           "everyone",
		"hideVisits":         false,
	}
	for key, value := range defaults {
		if _, ok := privacy[key]; !ok {
			privacy[key] = value
		}
	}
	return privacy
}

func requireString(body map[string]any, key, reason, message string) (string, error) {
	value := strings.TrimSpace(stringArg(body, key))
	if value == "" {
		return "", &apiError{Reason: reason, Message: message}
	}
	return value, nil
}

func ensureReason(err error, reason, message string) error {
	if err == nil {
		return nil
	}
	var ae *apiError
	if errors.As(err, &ae) {
		return err
	}
	return &apiError{Reason: reason, Message: message}
}

func itoa(value int) string {
	return strconv.Itoa(value)
}

func truncate(text string, max int) string {
	if max <= 0 || utf8.RuneCountInString(text) <= max {
		return text
	}
	runes := []rune(text)
	return string(runes[:max])
}

// splitBubbleText 把超过单条气泡上限的文本按句子边界拆成多条，
// 而不是悄悄截断丢掉后半段。找不到句末时用逗号之类的软边界；
// 连软边界都没有才硬切，并补一个“…”让用户知道这里被截过。
func splitBubbleText(text string, limit int) []string {
	text = strings.TrimSpace(text)
	if text == "" || limit <= 0 {
		return nil
	}
	runes := []rune(text)
	if len(runes) <= limit {
		return []string{text}
	}
	hardBoundary := map[rune]bool{
		'。': true, '！': true, '？': true, '!': true, '?': true, '\n': true, '；': true, ';': true,
	}
	softBoundary := map[rune]bool{
		'，': true, ',': true, '、': true, '：': true, ':': true, ' ': true,
	}
	out := []string{}
	for len(runes) > limit {
		cut := 0
		for i := limit - 1; i >= limit/2; i-- {
			if hardBoundary[runes[i]] {
				cut = i + 1
				break
			}
		}
		if cut == 0 {
			for i := limit - 1; i >= limit/2; i-- {
				if softBoundary[runes[i]] {
					cut = i + 1
					break
				}
			}
		}
		hardCut := cut == 0
		if hardCut {
			cut = limit
		}
		part := strings.TrimSpace(string(runes[:cut]))
		if part != "" {
			if hardCut {
				part += "…"
			}
			out = append(out, part)
		}
		runes = runes[cut:]
	}
	if tail := strings.TrimSpace(string(runes)); tail != "" {
		out = append(out, tail)
	}
	return out
}

func mustJSON(value any) []byte {
	raw, err := json.Marshal(value)
	if err != nil {
		return []byte("null")
	}
	return raw
}

func stringValue(value any) string {
	switch typed := value.(type) {
	case string:
		return typed
	case json.Number:
		return typed.String()
	default:
		return ""
	}
}

func rawFields(body map[string]any, keys ...string) map[string]any {
	out := map[string]any{}
	for _, key := range keys {
		value, ok := body[key]
		if !ok || value == nil {
			continue
		}
		out[key] = value
	}
	return out
}

func timeFromMillis(ms int64) time.Time {
	return time.UnixMilli(ms)
}

func shortCode(length int) string {
	id := newID("")
	if length <= 0 {
		length = 6
	}
	if len(id) <= length {
		return strings.ToUpper(id)
	}
	return strings.ToUpper(id[len(id)-length:])
}


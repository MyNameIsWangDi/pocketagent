package app

import (
	"encoding/json"
	"testing"
)

func TestStringListArg(t *testing.T) {
	body := map[string]any{
		"list":   []any{" 学习 ", "", 3, "游戏"},
		"text":   "音乐，电影、旅行",
		"number": json.Number("3"),
	}
	got := stringListArg(body, "list")
	if len(got) != 2 || got[0] != "学习" || got[1] != "游戏" {
		t.Fatalf("unexpected list: %#v", got)
	}
	got = stringListArg(body, "text")
	if len(got) != 3 || got[0] != "音乐" || got[2] != "旅行" {
		t.Fatalf("unexpected text list: %#v", got)
	}
	if len(stringListArg(body, "number")) != 0 {
		t.Fatal("non-list values should be ignored")
	}
}

func TestNumericArgs(t *testing.T) {
	body := map[string]any{
		"i": json.Number("42"),
		"f": json.Number("3.5"),
		"s": "7",
	}
	if int64Arg(body, "i") != 42 || intArg(body, "i") != 42 {
		t.Fatal("json number int parse failed")
	}
	if floatArg(body, "f") != 3.5 {
		t.Fatal("json number float parse failed")
	}
	if int64Arg(body, "s") != 0 {
		t.Fatal("string should not be treated as a number")
	}
}

func TestNormalizeAiLookClamps(t *testing.T) {
	look := normalizeAiLook(map[string]any{
		"aiName":  "  小助手  ",
		"aiStage": json.Number("9"),
		"aiLevel": json.Number("120"),
		"aiTheme": "neon",
	})
	if look.Name != "小助手" {
		t.Fatalf("unexpected name: %q", look.Name)
	}
	if look.Stage != 5 || look.Level != 99 {
		t.Fatalf("clamp failed: %+v", look)
	}
	if look.Theme != "violet" {
		t.Fatalf("unknown theme should fall back: %q", look.Theme)
	}
	zero := normalizeAiLook(map[string]any{"aiStage": json.Number("0"), "aiLevel": json.Number("8")})
	if zero.Level != 0 {
		t.Fatal("level should be zero before stage one")
	}
}

func TestAiMetaArrayLimitsItems(t *testing.T) {
	body := map[string]any{"cards": []any{1, 2, 3}}
	raw := aiMetaArray(body, "cards", 2)
	var out []any
	if err := json.Unmarshal(raw, &out); err != nil {
		t.Fatalf("unmarshal: %v", err)
	}
	if len(out) != 2 {
		t.Fatalf("expected 2 items, got %d", len(out))
	}
	if string(aiMetaArray(map[string]any{"cards": "bad"}, "cards", 2)) != "[]" {
		t.Fatal("non-array should become empty array")
	}
}

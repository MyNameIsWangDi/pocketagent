package app

import "testing"

func TestMentionsBuiltInAssistant(t *testing.T) {
	cases := []struct {
		text string
		want bool
	}{
		{"@小助手 总结一下", true},
		{"@小助手", true},
		{"@ai 你好", true},
		{"@AI", true},
		{"x@ai.com", false},
		{"你好@ai", true},
		{"@aim 你好", false},
		{"@air", false},
		{"普通消息", false},
	}
	for _, tc := range cases {
		if got := mentionsBuiltInAssistant(tc.text); got != tc.want {
			t.Fatalf("mentionsBuiltInAssistant(%q) = %v, want %v", tc.text, got, tc.want)
		}
	}
}

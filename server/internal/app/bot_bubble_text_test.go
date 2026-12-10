package app

import (
	"strings"
	"testing"
)

func TestSplitBubbleTextKeepsSentenceBoundary(t *testing.T) {
	text := strings.Repeat("今天天气不错，适合出去走走。", 12)
	parts := splitBubbleText(text, 60)
	if len(parts) < 2 {
		t.Fatalf("expected multiple bubbles, got %d", len(parts))
	}
	joined := strings.Join(parts, "")
	if strings.ReplaceAll(joined, "…", "") != strings.ReplaceAll(text, " ", "") {
		t.Fatalf("split lost content:\nwant %q\ngot  %q", text, joined)
	}
	for _, part := range parts {
		if len([]rune(part)) > 60 {
			t.Fatalf("bubble too long: %d", len([]rune(part)))
		}
	}
}

func TestSplitBubbleTextMarksHardCut(t *testing.T) {
	text := strings.Repeat("a", 130)
	parts := splitBubbleText(text, 60)
	if len(parts) != 3 {
		t.Fatalf("expected 3 bubbles, got %d", len(parts))
	}
	if !strings.HasSuffix(parts[0], "…") {
		t.Fatalf("hard cut should be visible: %q", parts[0])
	}
}

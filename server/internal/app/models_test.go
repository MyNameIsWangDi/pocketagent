package app

import (
	"testing"
)

// profileColumns 与 profileScanDest 必须保持一一对应。
// 这条测试专门拦截“新增资料字段后漏改某处 Scan”导致的 500。
func TestProfileScanDestMatchesColumns(t *testing.T) {
	var p profile
	var interests, privacy, badges []byte
	dest := profileScanDest(&p, &interests, &privacy, &badges)
	want := len(profileColumnList)
	if len(dest) != want {
		t.Fatalf("profileScanDest has %d destinations, profileColumns has %d columns", len(dest), want)
	}
}

package app

import (
	"strings"
	"testing"
)

func TestHashPasswordRoundTrip(t *testing.T) {
	encoded, err := hashPassword("secret123")
	if err != nil {
		t.Fatalf("hashPassword: %v", err)
	}
	if !strings.HasPrefix(encoded, "argon2id$") {
		t.Fatalf("unexpected hash format: %s", encoded)
	}
	if !verifyPassword(encoded, "secret123") {
		t.Fatal("correct password should verify")
	}
	if verifyPassword(encoded, "secret124") {
		t.Fatal("wrong password must not verify")
	}
}

func TestVerifyPasswordRejectsMalformed(t *testing.T) {
	for _, encoded := range []string{
		"",
		"plain",
		"argon2id$v=19$m=1,t=1,p=1$bad$bad",
		"argon2id$v=19$m=0,t=1,p=1$c2FsdA$a2V5",
	} {
		if verifyPassword(encoded, "secret123") {
			t.Fatalf("malformed hash verified: %q", encoded)
		}
	}
}

func TestTokenHashIsStableAndOpaque(t *testing.T) {
	token, err := randomToken()
	if err != nil {
		t.Fatalf("randomToken: %v", err)
	}
	if token == "" || len(token) < 32 {
		t.Fatalf("token too short: %q", token)
	}
	first := hashToken(token)
	second := hashToken(token)
	if first != second {
		t.Fatal("token hash should be deterministic")
	}
	if first == token {
		t.Fatal("token hash must not equal the raw token")
	}
	if len(first) != 64 {
		t.Fatalf("unexpected sha256 length: %d", len(first))
	}
}

func TestSingleConversationIDIsOrderIndependent(t *testing.T) {
	if got := singleConversationID("u_a", "u_b"); got != "s_u_a_u_b" {
		t.Fatalf("unexpected id: %s", got)
	}
	if singleConversationID("u_a", "u_b") != singleConversationID("u_b", "u_a") {
		t.Fatal("conversation id must be order independent")
	}
}

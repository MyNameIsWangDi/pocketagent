package app

import "testing"

func TestPublicProfileJSONHidesSensitiveFields(t *testing.T) {
	p := profile{
		ID:          "u_test",
		Account:     "secret@example.com",
		NickName:    "小明",
		CreditScore: 123,
		IsAdmin:     true,
		AutoReplyRule: "不要告诉别人",
		SocialManual:   "内部人格设定",
	}
	out := p.publicJSON()
	for _, key := range []string{"account", "privacy", "creditScore", "autoReplyRule", "isAdmin", "socialManual"} {
		if _, exists := out[key]; exists {
			t.Fatalf("public profile leaked field %q", key)
		}
	}
	if out["uid"] != "u_test" || out["nickName"] != "小明" {
		t.Fatalf("public profile lost basic fields: %#v", out)
	}
}

func TestDistanceLabelIsCoarse(t *testing.T) {
	cases := map[int]string{
		-1:    "距离未知",
		300:   "500m 以内",
		700:   "1km 以内",
		2500:  "3km 以内",
		9000:  "10km 以内",
		20000: "10km 以外",
	}
	for meters, want := range cases {
		if got := distanceLabel(meters); got != want {
			t.Fatalf("distanceLabel(%d) = %q, want %q", meters, got, want)
		}
	}
}

package app

import (
	"encoding/json"
	"testing"
	"time"
)

func TestBuildBotWorldProfileStudent(t *testing.T) {
	bot := engineBot{
		ID:        "u_bot_test",
		Name:      "林小满",
		Persona:   "江城大学新闻系大三女生，喜欢摄影和咖啡",
		Tone:      "慢热、嘴硬心软",
		Interests: []string{"摄影"},
	}
	profile := buildBotWorldProfile(bot)
	if profile.Archetype != "student" {
		t.Fatalf("archetype = %q, want student", profile.Archetype)
	}
	if profile.School != "江城大学" {
		t.Fatalf("school = %q", profile.School)
	}
	if profile.Major != "新闻系" {
		t.Fatalf("major = %q, want 新闻系", profile.Major)
	}
	if profile.Age < 18 || profile.Age > 30 {
		t.Fatalf("age = %d", profile.Age)
	}
	if len(profile.Traits) == 0 || len(profile.Hobbies) == 0 {
		t.Fatalf("traits/hobbies empty: %+v", profile)
	}
}

func TestBotWorldDayDeterministic(t *testing.T) {
	bot := engineBot{
		ID: "u_bot_test", Name: "林小满", Persona: "江城大学新闻系大三女生，喜欢摄影",
		WakeAt: 480, SleepAt: 1410,
	}
	profile := buildBotWorldProfile(bot)
	now := time.Date(2026, 12, 8, 12, 0, 0, 0, botZone)
	first := buildBotWorldDay(bot, profile, "2026-12-08", now)
	second := buildBotWorldDay(bot, profile, "2026-12-08", now)
	a, _ := json.Marshal(first)
	b, _ := json.Marshal(second)
	if string(a) != string(b) {
		t.Fatal("same bot/day should generate the same world")
	}
	if len(first.Events) < 5 || len(first.Outfit.Accessories) == 0 {
		t.Fatalf("world too empty: %+v", first)
	}
}

func TestResolveBotWorldNow(t *testing.T) {
	bot := engineBot{
		ID: "u_bot_test", Name: "林小满", Persona: "江城大学新闻系大三女生",
		WakeAt: 480, SleepAt: 1410,
	}
	profile := buildBotWorldProfile(bot)
	world := buildBotWorldDay(bot, profile, "2026-12-08", time.Date(2026, 12, 8, 12, 0, 0, 0, botZone))
	noon := resolveBotWorldNow(world, time.Date(2026, 12, 8, 12, 0, 0, 0, botZone))
	if noon.Activity == "" || noon.Place == "" {
		t.Fatalf("noon state empty: %+v", noon)
	}
	if noon.Sleeping {
		t.Fatalf("should not be sleeping at noon: %+v", noon)
	}
	night := resolveBotWorldNow(world, time.Date(2026, 12, 9, 3, 0, 0, 0, botZone))
	if !night.Sleeping {
		t.Fatalf("should be sleeping at 03:00: %+v", night)
	}
	if night.PhoneAccess != 0 {
		t.Fatalf("sleeping phoneAccess = %d", night.PhoneAccess)
	}
}

func TestExplicitArchetypeOverridesPersonaGuess(t *testing.T) {
	bot := engineBot{
		ID:        "u_bot_test",
		Name:      "小新",
		Persona:   "26岁，在北京一家公司上班，平时喜欢摄影。",
		Archetype: "student",
	}
	profile := buildBotWorldProfile(bot)
	if profile.Archetype != "student" {
		t.Fatalf("显式选择学生身份后应为 student，实际 %q", profile.Archetype)
	}
	if profile.School == "" || profile.Grade == "" {
		t.Fatalf("学生档案应补齐学校/年级，实际 school=%q grade=%q", profile.School, profile.Grade)
	}
}

func TestResolveBotWorldNowAppliesSceneOverride(t *testing.T) {
	day := botWorldDay{
		Day:           "2026-12-08",
		Events:        []botWorldEvent{{Start: 600, End: 720, Title: "开会", Place: "会议室", PhoneAccess: 1}},
		SceneActivity: "在公司楼下买咖啡",
		ScenePlace:    "公司楼下咖啡店",
		SceneDetail:   "刚开完会，出来透口气",
		SceneUntil:    15*60 + 30,
		ScenePhone:    3,
	}
	state := resolveBotWorldNow(day, time.Date(2026, 12, 8, 15, 0, 0, 0, botZone))
	if state.Activity != "在公司楼下买咖啡" || state.Place != "公司楼下咖啡店" {
		t.Fatalf("当前场景应使用聊天里改写的状态，实际 %q / %q", state.Activity, state.Place)
	}
	if state.PhoneAccess != 3 {
		t.Fatalf("手机状态应跟随改写，实际 %d", state.PhoneAccess)
	}
}

func TestBotWorldEditIntent(t *testing.T) {
	for _, text := range []string{
		"换件衣服吧", "把外套换成大衣", "你去楼下买杯咖啡", "穿件蓝色卫衣",
		"带个充电宝", "你现在去食堂", "你现在下楼去咖啡店买杯冰美式吧",
	} {
		if !botWorldEditIntent(text) {
			t.Fatalf("%q 应识别为改变世界的请求", text)
		}
	}
	for _, text := range []string{"你今天穿的什么", "在干嘛", "今天天气怎么样"} {
		if botWorldEditIntent(text) {
			t.Fatalf("%q 不应识别为改变世界的请求", text)
		}
	}
}

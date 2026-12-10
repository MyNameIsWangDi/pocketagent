package app

import "testing"

func TestBotSpeechRepeatsBlocksUnrelatedReplay(t *testing.T) {
	recent := []string{
		"刚开完会，腿都坐麻了😄",
		"奶咖色厚毛衣配黑色羽绒服",
	}

	if !botSpeechRepeats("刚开完会腿都麻了，下午还得撑一会儿", "你今天穿的什么啊", recent) {
		t.Fatal("应拦截上一轮已经说过的生活细节")
	}
	if !botSpeechRepeats("刚开完会腿都麻了", "你好", recent) {
		t.Fatal("与当前问题无关的重复也应拦截")
	}
	if botSpeechRepeats("奶咖色厚毛衣配黑色羽绒服", "你今天穿的什么啊", recent) {
		t.Fatal("对方再次问同一件事时，应允许再次回答")
	}
	if botSpeechRepeats("牛仔裤加运动鞋，舒服就行", "你今天穿的什么啊", recent) {
		t.Fatal("新内容不应误判为重复")
	}
}

func TestBotSimpleQuestion(t *testing.T) {
	for _, text := range []string{"你今天穿的什么啊", "吃了吗", "在干嘛", "戴表了吗"} {
		if !botSimpleQuestion(text) {
			t.Fatalf("%q 应识别为简单事实问题", text)
		}
	}
	for _, text := range []string{"我今天遇到一件特别烦的事，想跟你说说", "你觉得我应该怎么处理这段关系"} {
		if botSimpleQuestion(text) {
			t.Fatalf("%q 不应识别为简单事实问题", text)
		}
	}
}

func TestBotSpeechRepeatsWithinTurn(t *testing.T) {
	emitted := []string{"奶咖色厚毛衣配黑色羽绒服"}
	if !botSpeechRepeats("奶咖色厚毛衣配黑色羽绒服，配牛仔裤", "你好", emitted) {
		t.Fatal("同一轮里的近似重复应拦截")
	}
}

func TestBotLooksLikeQuestion(t *testing.T) {
	for _, text := range []string{"那聊聊呗 发生啥了", "你那边咋了", "今天过得怎么样", "要不要一起吃饭"} {
		if !botLooksLikeQuestion(text) {
			t.Fatalf("%q 应识别为提问", text)
		}
	}
	if botLooksLikeQuestion("我刚开完会，腿都坐麻了") {
		t.Fatal("陈述句不应识别为提问")
	}
}

func TestBotClosingLine(t *testing.T) {
	for _, text := range []string{"你要是累了就歇会儿 回头再聊", "那你先忙", "早点休息", "改天聊", "先不看了，回头见"} {
		if !botClosingLine(text) {
			t.Fatalf("%q 应识别为结束对话", text)
		}
	}
	if botClosingLine("那聊聊呗 发生啥了") {
		t.Fatal("普通提问不应识别为结束对话")
	}
}

func TestBotWantsToTalkNow(t *testing.T) {
	for _, text := range []string{"现在就想", "想聊", "陪我聊会儿", "在吗"} {
		if !botWantsToTalkNow(text) {
			t.Fatalf("%q 应识别为明确想聊天", text)
		}
	}
	if botWantsToTalkNow("我今天有点困") {
		t.Fatal("普通陈述不应识别为明确想聊天")
	}
}

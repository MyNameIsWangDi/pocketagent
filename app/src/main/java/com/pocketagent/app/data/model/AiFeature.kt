package com.pocketagent.app.data.model

/**
 * AI 功能位：决定「这次调用算哪个功能」。
 *
 * 端上和服务端用同一套 code，服务端 ai_routes 按它选模型、
 * ai_usage_daily 按它汇总，所以新增功能只加常量，不改表。
 */
object AiFeature {
    const val CHAT = "chat"
    const val BOT_REPLY = "bot_reply"
    const val TITLE = "title"
    const val SUMMARY = "summary"
    const val TRANSLATE = "translate"
    const val MEMORY = "memory"
    const val MINI_APP = "mini_app"
    const val MODERATION = "moderation"
    const val ASR = "asr"
    const val OTHER = "other"

    private val labels = mapOf(
        CHAT to "AI 对话",
        BOT_REPLY to "机器人回复",
        TITLE to "标题生成",
        SUMMARY to "会话摘要",
        TRANSLATE to "翻译",
        MEMORY to "记忆整理",
        MINI_APP to "小程序生成",
        MODERATION to "内容审核",
        ASR to "语音转写",
        OTHER to "其他"
    )

    fun labelOf(code: String): String = when {
        code.isBlank() -> labels.getValue(CHAT)
        else -> labels[code] ?: code
    }
}
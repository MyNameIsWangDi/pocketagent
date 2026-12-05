package com.pocketagent.app.data.model

import kotlinx.serialization.Serializable

/** 角色配置：AI 人设的完整可定制项。 */
@Serializable
data class AgentPersona(
    val emoji: String = "🤖",
    val name: String = "PocketAgent",
    val greeting: String = "",
    /** balanced / concise / detailed / playful */
    val replyStyle: String = "balanced",
    val temperature: Float = -1f,
    val allowClarify: Boolean = true,
    val quickPrompts: List<String> = emptyList(),
    /** 角色级补充指令，追加在 systemPrompt 之后 */
    val extraPrompt: String = "",
    /** 工具白名单（空 = 不限制） */
    val allowedTools: Set<String> = emptySet(),
    /** 工具黑名单 */
    val deniedTools: Set<String> = emptySet(),
    /** 该角色偏好的小程序模式：native / web / wechat / ""（每次询问） */
    val miniAppModePreference: String = ""
) {
    fun styleInstruction(): String = when (replyStyle) {
        "concise" -> "回答务必简短，优先用要点列表，不要展开无关细节。"
        "detailed" -> "回答要详尽，给出背景、步骤与注意事项，必要时分小节。"
        "playful" -> "语气轻松活泼，可适度使用 emoji，但不影响信息准确。"
        else -> "回答清晰、结构化，按需要分点。"
    }

    companion object {
        val STYLES = listOf(
            "balanced" to "均衡",
            "concise" to "简洁",
            "detailed" to "详尽",
            "playful" to "活泼"
        )

        val EMOJI_CHOICES = listOf(
            "🤖", "🧠", "✨", "📚", "💡", "🎯", "🩺", "🧘",
            "🍳", "✈️", "💼", "🎨", "🌱", "🐱", "🔧", "🎵"
        )
    }
}

/** 卡片类型常量，避免各处硬编码字符串。 */
object CardTypes {
    const val WEB = "web"
    const val LIST = "list"
    const val STAT = "stat"
    const val MARKDOWN = "markdown"
    const val LEDGER = "ledger"
    const val REMINDER = "reminder"
    const val CONFIRM = "confirm"
    const val LINKS = "links"
    const val STEPS = "steps"

    val ALL = listOf(WEB, LIST, STAT, MARKDOWN, LEDGER, REMINDER, CONFIRM, LINKS, STEPS)
}

package com.pocketagent.app.data.model

import kotlinx.serialization.Serializable

/** 卡片内容块：AI 通过 show_card 工具把结果渲染成可交互卡片。 */
@Serializable
data class CardPayload(
    /** web | ledger | stat | list | markdown | reminder | confirm | weather | steps | links */
    val type: String = "markdown",
    val title: String = "",
    val subtitle: String? = null,
    val url: String? = null,
    val markdown: String? = null,
    /** 直接内嵌渲染的 HTML 片段或整页文档 */
    val html: String? = null,
    val items: List<CardItem> = emptyList(),
    val stats: List<CardStat> = emptyList(),
    /** 卡片强调色（hex），如 #FF7A5C */
    val accent: String? = null,
    /** 卡片图标 emoji */
    val emoji: String? = null,
    /** confirm 类型的操作按钮文案 */
    val confirmLabel: String? = null,
    val dismissLabel: String? = null,
    /** 操作回传给 AI 的指令（用户点确认时发送） */
    val actionPrompt: String? = null
)

@Serializable
data class CardItem(
    val label: String,
    val value: String? = null,
    val hint: String? = null,
    val url: String? = null
)

@Serializable
data class CardStat(
    val label: String,
    val value: String
)

/** 自定义工具的参数定义。 */
@Serializable
data class CustomToolParam(
    val name: String,
    val type: String = "string",
    val description: String = "",
    val required: Boolean = true,
    val enumValues: List<String> = emptyList()
)

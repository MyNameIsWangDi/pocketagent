package com.pocketagent.app.data.model

import kotlinx.serialization.Serializable

/** 卡片内容块：AI 通过 show_card 工具把结果渲染成可交互卡片。 */
@Serializable
data class CardPayload(
    /** web | ledger | stat | list | choice | markdown | reminder | confirm | weather | steps | links | ui | widget */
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
    /** 操作回传给 AI 的指令（用户点右侧确认按钮时发送） */
    val actionPrompt: String? = null,
    /** 操作回传给 AI 的指令（用户点左侧/备选按钮时发送） */
    val dismissPrompt: String? = null,
    /**
     * 任意 UI 树（type = "ui" / "widget" 或直接控件类型时使用）。
     *
     * 复用小程序那套 [UiNode]：AI 可以用 column/row/grid/text/stat/table/chart/
     * progress/ring/switch/slider/input/button/tabs/web/video/audio/qr 等自由拼卡片或单独调用控件。
     */
    val ui: UiNode? = null,
    /** 卡片最大高度（dp），超出后在卡片内滚动；null 表示不限制。 */
    val maxHeight: Float? = null,
    /** true 表示直接展示独立控件，不额外包一层卡片边框与标题头。 */
    val standalone: Boolean = false,
    /** 关联的 MCP 服务器 ID（用于 Web 卡片内完成 App 内 OAuth 授权回调）。 */
    val mcpServerId: Long? = null,
    /** 关联的 MCP 服务器名称。 */
    val mcpServerName: String? = null
)

@Serializable
data class CardItem(
    val label: String,
    val value: String? = null,
    val hint: String? = null,
    val url: String? = null,
    /** 列表项左侧图片 / 图标地址（http 图片或 emoji），用于「左图 + 右两行文字」排版 */
    val image: String? = null,
    /** 点击该列表/选择项时回传给 AI 的指令 */
    val actionPrompt: String? = null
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
    val enumValues: List<String> = emptyList(),
    /** type=array 时的元素类型 */
    val itemType: String? = null,
    /** 默认值（JSON 文本） */
    val defaultValue: String? = null
)

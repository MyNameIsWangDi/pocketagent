package com.pocketagent.app.data.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 小程序界面节点（v2）。
 *
 * 设计目标：让 AI 能像写 HTML/CSS 一样描述界面，而不是只能拼几种固定组件。
 *
 * ## 布局
 * - `column` / `row` / `grid` / `stack` / `scroll` / `center` / `card` / `surface`
 * - 通用布局属性：`gap` `padding` `paddingX` `paddingY` `align` `justify`
 *   `width` `height` `flex` `columns`(grid) `scroll` `horizontal`
 *
 * ## 内容
 * - `text` `title` `label` `icon` `emoji` `image` `avatar` `badge` `tag`
 * - `stat` `stats` `list` `table` `chart` `progress` `ring` `timeline`
 *
 * ## 交互
 * - `input` `textarea` `switch` `checkbox` `radio` `slider` `stepper` `select`
 * - `button` `iconbutton` `tabs` `link`
 *
 * ## 反馈
 * - `alert` `empty` `loading` `divider` `spacer`
 *
 * ## 样式（几乎所有节点通用）
 * - `bg` 背景色 · `gradient` 渐变("a,b") · `radius` 圆角
 * - `border` 边框色 · `borderWidth` 边框宽 · `shadow` 阴影
 * - `color` 文字色 · `size` 字号 · `fontWeight`(bold/medium) · `italic`
 * - `textAlign`(start/center/end) · `maxLines` · `lineHeight` · `opacity`
 */
@Serializable
data class UiNode(
    // ---------------- 基础
    val type: String = "text",
    val text: String? = null,
    val label: String? = null,
    val value: String? = null,
    val title: String? = null,
    val subtitle: String? = null,
    val emoji: String? = null,
    val icon: String? = null,
    val hint: String? = null,
    val placeholder: String? = null,
    val action: String? = null,

    // ---------------- 布局
    val align: String? = null,        // start / center / end / stretch
    val justify: String? = null,      // start / center / end / between / around / evenly
    val gap: Float? = null,
    val padding: Float? = null,
    val paddingX: Float? = null,
    val paddingY: Float? = null,
    val width: Float? = null,
    val height: Float? = null,
    val flex: Float? = null,
    val columns: Int? = null,
    val scroll: Boolean? = null,
    val horizontal: Boolean? = null,
    /** 强调色（按钮等） */
    val accent: String? = null,

    // ---------------- 样式
    val bg: String? = null,
    val gradient: String? = null,     // "hex1,hex2"
    val radius: Float? = null,
    val border: String? = null,
    val borderWidth: Float? = null,
    val shadow: Float? = null,
    val opacity: Float? = null,
    val color: String? = null,
    val size: Float? = null,
    val weight: String? = null,       // 兼容旧字段，等同 fontWeight
    val fontWeight: String? = null,
    val italic: Boolean? = null,
    val textAlign: String? = null,
    val maxLines: Int? = null,
    val lineHeight: Float? = null,

    // ---------------- 数据 / 状态
    val percent: Float? = null,       // progress / ring 0-100
    val checked: Boolean? = null,     // switch / checkbox / radio
    val disabled: Boolean? = null,
    val min: Float? = null,           // slider
    val max: Float? = null,
    val step: Float? = null,
    val options: List<String> = emptyList(),  // select / radio / tabs
    val selected: Int? = null,
    val imageUrl: String? = null,
    val url: String? = null,
    val key: String? = null,
    val inputType: String? = null,

    // ---------------- 复合
    val items: List<UiListItem> = emptyList(),
    val children: List<UiNode> = emptyList()
)

@Serializable
data class UiListItem(
    val label: String = "",
    val value: String? = null,
    val hint: String? = null,
    val emoji: String? = null,
    val color: String? = null,
    val percent: Float? = null,
    val checked: Boolean? = null,
    val url: String? = null,
    val action: String? = null
)

/** 解析 AI 返回的视图 JSON（容错：字段缺失按默认值处理）。 */
object UiNodeParser {
    fun parse(raw: String): UiNode? = runCatching {
        val element = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            .parseToJsonElement(raw)
        parseNode(element as? JsonObject ?: return null)
    }.getOrNull()

    private fun parseNode(obj: JsonObject): UiNode {
        fun str(key: String): String? = (obj[key] as? JsonPrimitive)?.content
        fun num(key: String): Float? = (obj[key] as? JsonPrimitive)?.content?.toFloatOrNull()
        fun int(key: String): Int? = (obj[key] as? JsonPrimitive)?.content?.toFloatOrNull()?.toInt()
        fun bool(key: String): Boolean? = when ((obj[key] as? JsonPrimitive)?.content) {
            "true" -> true
            "false" -> false
            else -> null
        }
        fun strList(key: String): List<String> =
            (obj[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty()

        val items = (obj["items"] as? JsonArray)?.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            UiListItem(
                label = (o["label"] as? JsonPrimitive)?.content.orEmpty(),
                value = (o["value"] as? JsonPrimitive)?.content,
                hint = (o["hint"] as? JsonPrimitive)?.content,
                emoji = (o["emoji"] as? JsonPrimitive)?.content,
                color = (o["color"] as? JsonPrimitive)?.content,
                percent = (o["percent"] as? JsonPrimitive)?.content?.toFloatOrNull(),
                checked = when ((o["checked"] as? JsonPrimitive)?.content) {
                    "true" -> true
                    "false" -> false
                    else -> null
                },
                url = (o["url"] as? JsonPrimitive)?.content,
                action = (o["action"] as? JsonPrimitive)?.content
            )
        }.orEmpty()

        val children = (obj["children"] as? JsonArray)?.mapNotNull { el ->
            (el as? JsonObject)?.let { parseNode(it) }
        }.orEmpty()

        return UiNode(
            type = str("type") ?: "text",
            text = str("text"),
            label = str("label"),
            value = str("value"),
            title = str("title"),
            subtitle = str("subtitle"),
            emoji = str("emoji"),
            icon = str("icon"),
            hint = str("hint"),
            placeholder = str("placeholder"),
            action = str("action"),

            align = str("align"),
            justify = str("justify"),
            gap = num("gap"),
            padding = num("padding"),
            paddingX = num("paddingX"),
            paddingY = num("paddingY"),
            width = num("width"),
            height = num("height"),
            flex = num("flex"),
            columns = int("columns"),
            scroll = bool("scroll"),
            horizontal = bool("horizontal"),
            accent = str("accent"),

            bg = str("bg"),
            gradient = str("gradient"),
            radius = num("radius"),
            border = str("border"),
            borderWidth = num("borderWidth"),
            shadow = num("shadow"),
            opacity = num("opacity"),
            color = str("color"),
            size = num("size"),
            weight = str("weight"),
            fontWeight = str("fontWeight"),
            italic = bool("italic"),
            textAlign = str("textAlign"),
            maxLines = int("maxLines"),
            lineHeight = num("lineHeight"),

            percent = num("percent"),
            checked = bool("checked"),
            disabled = bool("disabled"),
            min = num("min"),
            max = num("max"),
            step = num("step"),
            options = strList("options"),
            selected = int("selected"),
            imageUrl = str("imageUrl"),
            url = str("url"),
            key = str("key"),
            inputType = str("inputType"),

            items = items,
            children = children
        )
    }
}

package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.model.CardItem
import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.model.CardStat
import com.pocketagent.app.data.model.UiNode
import com.pocketagent.app.data.model.UiNodeParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * 卡片与独立控件工具：
 * 1) 卡片套东西：type=ui 可自由嵌套 card / column / row / grid / tabs(带children) / collapsible / web / 媒体 / 交互表单；
 * 2) 直接调用单独控件：type=widget 或直接填控件名（button/switch/slider/stepper/select/qr/video/audio/chart/table/ring/progress/code/alert 等），
 *    无需外层卡片套壳即可在对话里直接呈现可交互控件，并支持 native_action 直调安卓原生能力。
 */
class ShowCardTool : AgentTool {
    override val name = "show_card"
    override val description =
        "在对话里渲染交互卡片或直接调用单个原生控件。\n" +
            "【模式1：卡片套东西（推荐 type=ui）】用 ui 树自由组合任意嵌套排版：\n" +
            "  容器：column(纵向) / row(横向) / grid / stack / wrap(自动换行) / scroll / center / card / surface / collapsible / tabs(children 多页切换)\n" +
            "  内嵌能力：web（url 或 html）/ video / audio / image / avatar / gallery / qr / chart / table / list / stat / stats / progress / ring / timeline / code / rating\n" +
            "  表单交互：input / textarea / switch / checkbox / radio / slider / stepper / select / button / link / badge_row\n" +
            "  任意嵌套示例（每行左图 + 右侧上下两行文字）：\n" +
            "   {\"type\":\"ui\",\"title\":\"推荐\",\"ui\":{\"type\":\"column\",\"gap\":10,\"children\":[\n" +
            "     {\"type\":\"card\",\"title\":\"标题\",\"children\":[\n" +
            "       {\"type\":\"row\",\"gap\":10,\"align\":\"center\",\"children\":[\n" +
            "         {\"type\":\"image\",\"src\":\"https://…/a.png\",\"width\":52,\"height\":52,\"radius\":10},\n" +
            "         {\"type\":\"column\",\"flex\":1,\"gap\":2,\"children\":[\n" +
            "           {\"type\":\"text\",\"text\":\"主标题\",\"fontWeight\":\"bold\"},\n" +
            "           {\"type\":\"label\",\"text\":\"副标题说明\"}]}]}]}]}}\n" +
            "  也支持不带 type=ui 的写法：直接把 type 写成 card/column/row 等容器名（整个参数即根节点），\n" +
            "  或省略 type 只传 children（自动按 column 排布），或把树放在 ui / widget / root / node / tree / card 任一字段。\n" +
            "【模式2：直接调用单独控件】不需要包卡片时，把 type 设为 \"widget\"（传 widget 对象）或直接写成控件名：" +
            "button / switch / slider / stepper / select / radio / input / textarea / progress / ring / qr / video / audio / image / gallery / chart / table / rating / code / alert / badge_row / timeline。\n" +
            "  可直接把该控件的参数放在顶层（如 label/text/value/src/percent/options/min/max/action/native_action/native_args）。\n" +
            "【原生直调能力】button / link / switch 支持 native_action（clipboard_write / open_url / open_app / share_text / notify / dialog / vibrate / toast）+ native_args。\n" +
            "【预设模板】type=web、list（items 支持 image 左图 + label/hint 两行文字）、choice、stat、markdown、links、steps、confirm。\n" +
            "【暂停准则】当卡片用于让用户选择或确认（confirm/choice/含 action_prompt）时，调用后请停下来等用户点击。"
    override val category = ToolCategory.UTILITY

    override val parametersSchema: JsonObject = schemaObject(required = emptyList()) {
        putJsonObject("type") {
            put("type", "string")
            put(
                "description",
                "类型：容器卡片用 ui；网页用 web；预设卡用 list/choice/stat/markdown/links/steps/confirm；" +
                    "直接调用单个控件用 widget 或直接填控件名；也可直接填容器节点名 card/column/row（此时整个参数即 UI 根节点）。" +
                    "省略时按参数形态自动推断"
            )
        }
        putJsonObject("ui") {
            put("type", "object")
            put(
                "description",
                "UI 树根节点（可任意嵌套 card/column/row/web/tabs/collapsible 与 40+ 控件）；" +
                    "也可用 widget / root / node / tree / card 作为同义字段。" +
                    "字段：type/text/label/value/title/subtitle/emoji/icon/url/html/src/action/nativeAction/nativeArgs/" +
                    "key/checked/percent/min/max/step/options/selected/items/children 及样式 bg/gradient/color/radius/padding/width/height/flex/columns/align/justify/gap"
            )
            put("additionalProperties", true)
        }
        putJsonObject("root") {
            put("type", "object")
            put("description", "同 ui：UI 树根节点（备选字段名）")
            put("additionalProperties", true)
        }
        putJsonObject("node") {
            put("type", "object")
            put("description", "同 ui：UI 树根节点（备选字段名）")
            put("additionalProperties", true)
        }
        putJsonObject("tree") {
            put("type", "object")
            put("description", "同 ui：UI 树根节点（备选字段名）")
            put("additionalProperties", true)
        }
        putJsonObject("children") {
            put("type", "array")
            put("description", "省略 type 时直接给顶层子节点数组，会自动按 column 纵向排布")
            putJsonObject("items") {
                put("type", "object")
                put("additionalProperties", true)
            }
        }
        putJsonObject("widget") {
            put("type", "object")
            put("description", "type=widget 时的单个控件节点对象，字段与 ui 节点一致")
            put("additionalProperties", true)
        }
        putJsonObject("standalone") {
            put("type", "boolean")
            put("description", "true=直接渲染独立控件（无外层卡片框）；false=卡片包裹。直接传控件名或 widget 时默认 true")
        }
        putJsonObject("max_height") {
            put("type", "number")
            put("description", "卡片最大高度（dp）；超出后在卡片内部滚动，默认不限制")
        }
        putJsonObject("emoji") {
            put("type", "string")
            put("description", "卡片或控件图标 emoji，如 📅 ✅ 💡")
        }
        putJsonObject("accent") {
            put("type", "string")
            put("description", "强调色 hex，如 #FF7A5C；不填则用主题色")
        }
        putJsonObject("confirm_label") {
            put("type", "string")
            put("description", "confirm 卡片右侧按钮文案，默认「确认」")
        }
        putJsonObject("dismiss_label") {
            put("type", "string")
            put("description", "confirm 卡片左侧按钮文案，默认「取消」；也可写第二个选项")
        }
        putJsonObject("action_prompt") {
            put("type", "string")
            put("description", "用户点右侧确认按钮时发回的指令")
        }
        putJsonObject("dismiss_action_prompt") {
            put("type", "string")
            put("description", "用户点左侧按钮时发回的指令")
        }
        putJsonObject("title") {
            put("type", "string")
            put("description", "卡片标题（独立控件可省略）")
        }
        putJsonObject("subtitle") {
            put("type", "string")
            put("description", "卡片副标题")
        }
        putJsonObject("url") {
            put("type", "string")
            put("description", "web 卡片或控件的目标地址（http:// 或 https://）")
        }
        putJsonObject("html") {
            put("type", "string")
            put("description", "web 卡片要直接渲染的 HTML 内容")
        }
        putJsonObject("src") {
            put("type", "string")
            put("description", "独立媒体控件（video/audio/image）的媒体地址")
        }
        putJsonObject("label") {
            put("type", "string")
            put("description", "独立控件文案 / 标签")
        }
        putJsonObject("text") {
            put("type", "string")
            put("description", "独立控件文本内容")
        }
        putJsonObject("value") {
            put("type", "string")
            put("description", "独立控件值（如 qr 二维码内容、stepper 初始值、code 代码正文等）")
        }
        putJsonObject("action") {
            put("type", "string")
            put("description", "独立交互控件点击后回传给 AI 的指令（支持 {{key}} 占位符或 native:cap:arg）")
        }
        putJsonObject("native_action") {
            put("type", "string")
            put("description", "独立控件直接触发的原生能力名：clipboard_write / open_url / open_app / share_text / notify / vibrate / toast")
        }
        putJsonObject("native_args") {
            put("type", "object")
            put("description", "传给 native_action 的参数对象，如 {\"text\":\"xxx\"} 或 {\"url\":\"https://...\"}")
            put("additionalProperties", true)
        }
        putJsonObject("percent") {
            put("type", "number")
            put("description", "progress / ring / slider 百分比或当前值")
        }
        putJsonObject("checked") {
            put("type", "boolean")
            put("description", "switch / checkbox 初始开关状态")
        }
        putJsonObject("options") {
            put("type", "array")
            put("description", "select / radio / tabs 的选项字符串数组")
            putJsonObject("items") { put("type", "string") }
        }
        putJsonObject("markdown") {
            put("type", "string")
            put("description", "markdown 卡片的正文")
        }
        putJsonObject("items") {
            put("type", "array")
            put("description", "list / choice / chart / table / badge_row / timeline 的条目数组")
            putJsonObject("items") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("label") { put("type", "string"); put("description", "主标题（第一行文字）") }
                    putJsonObject("hint") { put("type", "string"); put("description", "副标题（第二行文字）") }
                    putJsonObject("value") { put("type", "string") }
                    putJsonObject("image") {
                        put("type", "string")
                        put("description", "左侧图片 URL 或 emoji，实现左图 + 右侧两行文字排版")
                    }
                    putJsonObject("url") { put("type", "string") }
                    putJsonObject("action") { put("type", "string") }
                    putJsonObject("action_prompt") { put("type", "string") }
                }
                put("required", buildJsonArray { add(JsonPrimitive("label")) })
            }
        }
        putJsonObject("stats") {
            put("type", "array")
            put("description", "stat 卡片的指标数组")
            putJsonObject("items") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("label") { put("type", "string") }
                    putJsonObject("value") { put("type", "string") }
                }
                put("required", buildJsonArray {
                    add(JsonPrimitive("label"))
                    add(JsonPrimitive("value"))
                })
            }
        }
    }

    override suspend fun execute(args: JsonObject): String = toCard(args)?.let { describe(it) }
        ?: incompleteMessage(args)

    override suspend fun executeRich(args: JsonObject): ToolResult {
        val card = toCard(args) ?: return ToolResult.Text(incompleteMessage(args))
        return ToolResult.Rich(text = describe(card), card = card)
    }

    /** 参数不足以组成任何卡片时，明确告诉模型缺什么，避免它反复瞎试。 */
    private fun incompleteMessage(args: JsonObject): String = buildString {
        append("卡片参数不完整：没有找到可渲染的内容。")
        append("\n当前收到的顶层字段：")
        append(if (args.isEmpty()) "（空对象）" else args.keys.joinToString("、"))
        append(
            "\n正确写法示例：\n" +
                "{\"type\":\"ui\",\"title\":\"标题\",\"ui\":{\"type\":\"card\",\"children\":[" +
                "{\"type\":\"text\",\"text\":\"正文\"}]}}\n" +
                "也支持：{\"type\":\"ui\",\"children\":[{\"type\":\"text\",\"text\":\"正文\"}]}" +
                "（省略 ui 字段，children 直接作为根节点）"
        )
    }

    private fun parseUiElement(el: kotlinx.serialization.json.JsonElement?): UiNode? = when (el) {
        is JsonObject -> UiNodeParser.parseObject(el)
        is JsonPrimitive -> el.content.takeIf { it.isNotBlank() }?.let { UiNodeParser.parse(it) }
        else -> null
    }

    /** 顶层键里出现这些字段，说明调用方其实是想画 UI 树，只是漏写/写错了 type。 */
    private val UI_HINT_KEYS = setOf(
        "ui", "widget", "children", "child", "nodes"
    )

    private fun toCard(args: JsonObject): CardPayload? {
        val rawTypeInput = args.stringArg("type")?.trim()?.lowercase()
        val rawType = rawTypeInput
            ?: inferTypeFromArgs(args)
            ?: return null
        val isDirectWidget = rawType == "widget" || rawType == "control" ||
            rawType in STANDALONE_CONTROL_TYPES
        // type 写成容器/控件节点名（card / column / row / image …）时，整体视为 ui 树，兼容旧写法
        val isUiShorthand = rawType == "ui" || rawType == "layout" ||
            rawType in UI_NODE_SHORTHAND_TYPES
        val title = args.stringArg("title")?.trim().orEmpty().let { t ->
            if (t.isNotBlank()) t
            else if (isDirectWidget || isUiShorthand) "" else "结果卡片"
        }
        val subtitle = args.stringArg("subtitle")
        val url = args.stringArg("url")?.takeIf { it.startsWith("http", ignoreCase = true) }
            ?: args.stringArg("endpoint")?.takeIf { it.startsWith("http", ignoreCase = true) }
        val html = args.stringArg("html")?.takeIf { it.isNotBlank() }
        val markdown = args.stringArg("markdown")
        val items = (args["items"] as? JsonArray)?.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val label = (obj["label"] as? JsonPrimitive)?.content
                ?: (obj["title"] as? JsonPrimitive)?.content
                ?: (obj["text"] as? JsonPrimitive)?.content
                ?: return@mapNotNull null
            CardItem(
                label = label,
                value = (obj["value"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() },
                hint = ((obj["hint"] ?: obj["subtitle"]) as? JsonPrimitive)
                    ?.content?.takeIf { it.isNotBlank() },
                url = (obj["url"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() },
                image = ((obj["image"] ?: obj["imageUrl"] ?: obj["src"] ?: obj["icon"]) as? JsonPrimitive)
                    ?.content?.takeIf { it.isNotBlank() },
                actionPrompt = ((obj["action_prompt"] ?: obj["action"]) as? JsonPrimitive)
                    ?.content?.takeIf { it.isNotBlank() }
            )
        }.orEmpty()
        val stats = (args["stats"] as? JsonArray)?.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val label = (obj["label"] as? JsonPrimitive)?.content ?: return@mapNotNull null
            val value = (obj["value"] as? JsonPrimitive)?.content ?: return@mapNotNull null
            CardStat(label = label, value = value)
        }.orEmpty()

        val explicitNode = parseUiElement(args["widget"])
            ?: parseUiElement(args["ui"])
            ?: parseUiElement(args["root"])
            ?: parseUiElement(args["node"])
            ?: parseUiElement(args["tree"])
            ?: parseUiElement(args["card"])
            ?: parseUiElement(args["child"])
        val resolvedUi = when {
            explicitNode != null -> explicitNode
            isDirectWidget -> synthesizeStandaloneNode(rawType, args)
            isUiShorthand -> synthesizeUiRootFromArgs(args, if (rawType == "ui") null else rawType)
            else -> null
        }

        // 预设模板（web/list/confirm…）允许内容为空：由卡片自身渲染缺省/兜底提示，
        // 不能在这里返回 null，否则会变成「卡片参数不完整」。
        val isPresetType = rawType in PRESET_TYPES
        if (resolvedUi == null && !isUiShorthand && !isDirectWidget && !isPresetType &&
            url == null && html == null && markdown == null &&
            items.isEmpty() && stats.isEmpty()
        ) {
            return null
        }

        val effectiveType = when {
            isDirectWidget -> "widget"
            isUiShorthand -> "ui"
            else -> rawType
        }
        val standalone = args.boolArg("standalone") ?: isDirectWidget
        val maxHeight = args.floatArg("max_height") ?: args.floatArg("maxHeight")

        return CardPayload(
            type = effectiveType,
            title = title,
            subtitle = subtitle,
            url = url,
            markdown = markdown,
            html = html,
            items = items,
            stats = stats,
            emoji = args.stringArg("emoji")?.takeIf { it.isNotBlank() },
            accent = args.stringArg("accent")?.takeIf { it.isNotBlank() },
            confirmLabel = args.stringArg("confirm_label")?.takeIf { it.isNotBlank() },
            dismissLabel = args.stringArg("dismiss_label")?.takeIf { it.isNotBlank() },
            actionPrompt = args.stringArg("action_prompt")?.takeIf { it.isNotBlank() },
            dismissPrompt = args.stringArg("dismiss_action_prompt")?.takeIf { it.isNotBlank() },
            ui = resolvedUi,
            maxHeight = maxHeight,
            standalone = standalone
        )
    }

    /** type 缺失时根据参数形态推断：有 ui/widget/children 视为 ui 树，有 url/html 视为 web，等等。 */
    private fun inferTypeFromArgs(args: JsonObject): String? {
        if (args.keys.any { it in UI_HINT_KEYS }) return "ui"
        val url = args.stringArg("url")
        if (!url.isNullOrBlank() && url.startsWith("http", ignoreCase = true)) return "web"
        if (!args.stringArg("html").isNullOrBlank()) return "web"
        if (!args.stringArg("markdown").isNullOrBlank()) return "markdown"
        if (args["items"] is JsonArray) return "list"
        if (args["stats"] is JsonArray) return "stat"
        if (!args.stringArg("action_prompt").isNullOrBlank() ||
            !args.stringArg("dismiss_action_prompt").isNullOrBlank()
        ) return "confirm"
        return null
    }

    /** type 直接写成节点名（card/column/row/...）时，把整个 args 当作 UI 树根节点。 */
    private fun synthesizeUiRootFromArgs(args: JsonObject, rawType: String?): UiNode? {
        val root = buildJsonObject {
            args.forEach { (k, v) ->
                if (k != "standalone" && k != "max_height" && k != "maxHeight" &&
                    k != "widget" && k != "ui" && k != "root" && k != "node" &&
                    k != "tree" && k != "card"
                ) {
                    put(k, v)
                }
            }
            // 只有 children 没有 type 时，默认用 column 分组，避免整棵树变成单个 text
            val hasType = !rawType.isNullOrBlank()
            val hasChildren = args["children"] is JsonArray || args["child"] is JsonObject
            put("type", rawType ?: if (hasChildren) "column" else "text")
            if (!hasType && !hasChildren) {
                // 没有任何结构信息时保留原始字段供 text 渲染
            }
        }
        return UiNodeParser.parseObject(root)
    }

    /** 直接传控件 type（如 qr/button/switch/slider/video/chart）而未套 widget 对象时，从顶层参数合成 UiNode。 */
    private fun synthesizeStandaloneNode(rawType: String, args: JsonObject): UiNode {
        val nodeType = if (rawType == "widget" || rawType == "control") {
            args.stringArg("widget_type") ?: args.stringArg("control") ?: "button"
        } else {
            rawType
        }
        val synthesized = buildJsonObject {
            args.forEach { (k, v) ->
                if (k != "type" && k != "standalone" && k != "max_height") {
                    put(k, v)
                }
            }
            put("type", nodeType)
        }
        return UiNodeParser.parseObject(synthesized)
    }

    private fun describe(card: CardPayload): String = buildString {
        val label = card.title.ifBlank { card.ui?.type ?: card.type }
        if (card.standalone && (card.type == "widget" || card.type == "ui")) {
            append("已渲染独立控件「$label」")
        } else {
            append("已展示「$label」卡片")
        }
        card.subtitle?.let { append("\n$it") }
        if (card.type == "ui" || card.type == "widget") {
            val root = card.ui
            if (root == null) {
                append("\n⚠️ ui/widget 为空，未渲染出内容")
            } else {
                val counts = mutableMapOf<String, Int>()
                fun walk(n: UiNode) {
                    val t = n.type.lowercase()
                    counts[t] = (counts[t] ?: 0) + 1
                    n.children.forEach { walk(it) }
                }
                walk(root)
                append("\nUI 渲染完成：根节点 ${root.type}，共 ")
                append(counts.values.sum())
                append(" 个节点（")
                append(counts.entries.sortedByDescending { it.value }.take(6)
                    .joinToString("、") { "${it.key}×${it.value}" })
                append("）")
            }
        }
        if (card.type == "web") {
            when {
                !card.html.isNullOrBlank() ->
                    append("\n内嵌 HTML 内容 ${card.html.length} 字符，已在卡片中直接渲染")
                card.url != null -> append("\n网页已在卡片内嵌浏览: ${card.url}")
            }
        }
        if (card.items.isNotEmpty()) {
            append("\n")
            append(card.items.take(8).joinToString("\n") { item ->
                "- ${item.label}${item.value?.let { " : $it" } ?: ""}"
            })
        }
        if (card.stats.isNotEmpty()) {
            append("\n")
            append(card.stats.joinToString(" | ") { "${it.label}=${it.value}" })
        }
        if (card.markdown != null) append("\n${card.markdown.take(400)}")
    }

    private companion object {
        val STANDALONE_CONTROL_TYPES = setOf(
            "button", "link", "iconbutton",
            "switch", "checkbox", "radio", "slider", "stepper", "select", "tabs",
            "input", "textarea",
            "progress", "ring", "qr", "qrcode",
            "video", "audio", "image", "avatar", "gallery", "carousel",
            "chart", "table", "rating", "code", "alert",
            "badge", "tag", "badge_row", "chips", "timeline",
            "collapsible", "accordion", "section", "webview"
        )

        /** 可以被当作 ui 树根节点直接传入的容器类型（旧写法兼容）。 */
        val UI_NODE_SHORTHAND_TYPES = setOf(
            "card", "surface", "column", "row", "grid", "stack", "center", "scroll",
            "group", "wrap", "container"
        )

        /** 预设模板类型：即使内容为空也保留卡片，由 UI 层展示兜底提示。 */
        val PRESET_TYPES = setOf(
            "web", "list", "choice", "stat", "markdown", "links", "steps", "confirm"
        )
    }
}

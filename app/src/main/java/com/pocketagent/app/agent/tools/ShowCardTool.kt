package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.model.CardItem
import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.model.CardStat
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlinx.serialization.json.add

/**
 * 卡片工具：让 AI 主动把结果渲染成界面卡片（网页卡 / 列表卡 / 数据卡）。
 */
class ShowCardTool : AgentTool {
    override val name = "show_card"
    override val description =
        "在对话中以卡片形式展示结果，让回复更直观。" +
            "type=web 内嵌网页卡（url 或 html）；type=list 列表卡（items）；type=stat 数据卡（stats + optional items）；" +
            "type=markdown 富文本卡；type=links 链接卡（items 每项含 label 与 url）；" +
            "type=steps 步骤卡（items 按顺序展示流程/待办）；" +
            "type=confirm 确认卡（向用户征求同意，用户点击后会把 actionPrompt 发回给你）。" +
            "可选 emoji 作卡片图标、accent 作强调色（如 #FF7A5C）。" +
            "当需要向用户询问信息、确认操作、展示选项时优先使用卡片而不是纯文本。"
    override val category = ToolCategory.UTILITY

    override val parametersSchema: JsonObject = schemaObject(required = listOf("type", "title")) {
        putJsonObject("type") {
            put("type", "string")
            put("enum", buildJsonArray {
                add(JsonPrimitive("web"))
                add(JsonPrimitive("list"))
                add(JsonPrimitive("stat"))
                add(JsonPrimitive("markdown"))
                add(JsonPrimitive("links"))
                add(JsonPrimitive("steps"))
                add(JsonPrimitive("confirm"))
            })
            put("description", "卡片类型")
        }
        putJsonObject("emoji") {
            put("type", "string")
            put("description", "卡片图标 emoji，如 📅 ✅ 💡")
        }
        putJsonObject("accent") {
            put("type", "string")
            put("description", "强调色 hex，如 #FF7A5C；不填则用主题色")
        }
        putJsonObject("confirm_label") {
            put("type", "string")
            put("description", "confirm 卡片的确认按钮文案，默认「确认」")
        }
        putJsonObject("dismiss_label") {
            put("type", "string")
            put("description", "confirm 卡片的取消按钮文案，默认「取消」")
        }
        putJsonObject("action_prompt") {
            put("type", "string")
            put("description", "用户点确认时要发给你的指令，如「确认删除这条备忘」")
        }
        putJsonObject("title") {
            put("type", "string")
            put("description", "卡片标题")
        }
        putJsonObject("subtitle") {
            put("type", "string")
            put("description", "卡片副标题")
        }
        putJsonObject("url") {
            put("type", "string")
            put("description", "web 卡片的网页地址，必须以 http:// 或 https:// 开头，将在卡片内直接浏览")
        }
        putJsonObject("html") {
            put("type", "string")
            put("description", "web 卡片要直接渲染的 HTML 片段或整页文档（html 与 url 二选一，优先 html）")
        }
        putJsonObject("markdown") {
            put("type", "string")
            put("description", "markdown 卡片的正文")
        }
        putJsonObject("items") {
            put("type", "array")
            put("description", "list 卡片的条目数组")
            putJsonObject("items") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("label") { put("type", "string") }
                    putJsonObject("value") { put("type", "string") }
                    putJsonObject("hint") { put("type", "string") }
                    putJsonObject("url") { put("type", "string") }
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
        ?: "卡片参数不完整。"

    override suspend fun executeRich(args: JsonObject): ToolResult {
        val card = toCard(args) ?: return ToolResult.Text("卡片参数不完整。")
        return ToolResult.Rich(text = describe(card), card = card)
    }

    private fun toCard(args: JsonObject): CardPayload? {
        val type = args.stringArg("type") ?: return null
        val title = args.stringArg("title")?.ifBlank { "结果卡片" } ?: "结果卡片"
        val subtitle = args.stringArg("subtitle")
        val url = args.stringArg("url")?.takeIf { it.startsWith("http") }
        val html = args.stringArg("html")?.takeIf { it.isNotBlank() }
        val markdown = args.stringArg("markdown")
        val items = (args["items"] as? JsonArray)?.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val label = (obj["label"] as? JsonPrimitive)?.content ?: return@mapNotNull null
            CardItem(
                label = label,
                value = (obj["value"] as? JsonPrimitive)?.content,
                hint = (obj["hint"] as? JsonPrimitive)?.content,
                url = (obj["url"] as? JsonPrimitive)?.content
            )
        }.orEmpty()
        val stats = (args["stats"] as? JsonArray)?.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val label = (obj["label"] as? JsonPrimitive)?.content ?: return@mapNotNull null
            val value = (obj["value"] as? JsonPrimitive)?.content ?: return@mapNotNull null
            CardStat(label = label, value = value)
        }.orEmpty()

        return CardPayload(
            type = type,
            title = title,
            subtitle = subtitle,
            url = url,
            markdown = markdown,
            html = html,
            items = items,
            stats = stats,
            emoji = args.stringArg("emoji"),
            accent = args.stringArg("accent"),
            confirmLabel = args.stringArg("confirm_label"),
            dismissLabel = args.stringArg("dismiss_label"),
            actionPrompt = args.stringArg("action_prompt")
        )
    }

    private fun describe(card: CardPayload): String = buildString {
        append("已展示「${card.title}」卡片")
        card.subtitle?.let { append("\n$it") }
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
}

package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.model.UiListItem
import com.pocketagent.app.data.model.UiNode
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * 「展示信息」专用工具：把结构化信息渲染成卡片。
 *
 * 设计目的：模型不必记复杂 UI 树语法，只要把标题 / 列表 / 关键数据 / 表格 / 链接 / 图片 / 按钮
 * 塞进固定字段，就会自动排版成一张卡片。相比自由 UI 树，这个工具的容错性更高，
 * 也更容易被模型在「想展示信息」时主动选中。
 */
class ShowInfoTool : AgentTool {

    override val name = "show_info"
    override val description =
        "把信息用卡片展示给用户（回答里只要出现多项数据、列表、对比、表格、链接集合、图片，就优先用本工具渲染，而不是用纯文字罗列）。\n" +
            "只需填你用得到的字段，排版自动完成：\n" +
            "- title / subtitle / emoji / accent：卡片标题、副标题、图标、主题色\n" +
            "- summary：一段说明文字（支持 markdown）\n" +
            "- stats：关键指标数组 [{\"label\":\"总计\",\"value\":\"¥328\"}]\n" +
            "- items：条目数组 [{\"label\":\"主标题\",\"hint\":\"副标题\",\"value\":\"右侧值\",\"image\":\"图片URL或emoji\",\"url\":\"点击跳转\",\"action\":\"点击后回给我的指令\"}]，有 image 时自动左图右文\n" +
            "- sections：分组区块 [{\"title\":\"分组名\",\"text\":\"说明\",\"items\":[...]}]，每组自动套一张子卡片\n" +
            "- table：表格 {\"columns\":[\"名称\",\"数量\",\"金额\"],\"rows\":[[\"A\",\"2\",\"¥20\"]]}\n" +
            "- links：链接数组 [{\"label\":\"官网\",\"url\":\"https://…\"}]\n" +
            "- images：图片地址数组（单向轮播）\n" +
            "- actions：底部按钮 [{\"label\":\"查看详情\",\"action\":\"查看详情\"}]，点击会把 action 发回给你\n" +
            "示例：{\"title\":\"本周支出\",\"stats\":[{\"label\":\"合计\",\"value\":\"¥328\"}],\"items\":[{\"label\":\"餐饮\",\"hint\":\"12 笔\",\"value\":\"¥180\"}]}"

    override val category = ToolCategory.UTILITY

    override val parametersSchema: JsonObject = schemaObject(required = emptyList()) {
        putJsonObject("title") { put("type", "string"); put("description", "卡片标题") }
        putJsonObject("subtitle") { put("type", "string"); put("description", "卡片副标题") }
        putJsonObject("emoji") { put("type", "string"); put("description", "卡片图标 emoji") }
        putJsonObject("accent") { put("type", "string"); put("description", "主题色 hex，如 #FF7A5C") }
        putJsonObject("summary") {
            put("type", "string")
            put("description", "卡片正文说明（支持 markdown，可省略）")
        }
        putJsonObject("markdown") {
            put("type", "string")
            put("description", "同 summary 的别名")
        }
        putJsonObject("stats") {
            put("type", "array")
            put("description", "关键指标")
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
        putJsonObject("items") { put("type", "array"); put("description", "条目数组"); putItemSchema(this) }
        putJsonObject("sections") {
            put("type", "array")
            put("description", "分组区块，每组自动套一张子卡片")
            putJsonObject("items") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("title") { put("type", "string") }
                    putJsonObject("text") { put("type", "string") }
                    putJsonObject("items") { put("type", "array"); putItemSchema(this) }
                }
            }
        }
        putJsonObject("table") {
            put("type", "object")
            put("description", "表格：columns 为表头，rows 为二维数组")
            putJsonObject("properties") {
                putJsonObject("columns") {
                    put("type", "array")
                    putJsonObject("items") { put("type", "string") }
                }
                putJsonObject("rows") {
                    put("type", "array")
                    putJsonObject("items") {
                        put("type", "array")
                        putJsonObject("items") { put("type", "string") }
                    }
                }
            }
        }
        putJsonObject("links") {
            put("type", "array")
            putJsonObject("items") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("label") { put("type", "string") }
                    putJsonObject("url") { put("type", "string") }
                    putJsonObject("hint") { put("type", "string") }
                }
                put("required", buildJsonArray { add(JsonPrimitive("label")) })
            }
        }
        putJsonObject("images") {
            put("type", "array")
            put("description", "图片地址数组")
            putJsonObject("items") { put("type", "string") }
        }
        putJsonObject("actions") {
            put("type", "array")
            put("description", "底部按钮")
            putJsonObject("items") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("label") { put("type", "string") }
                    putJsonObject("action") { put("type", "string") }
                }
                put("required", buildJsonArray { add(JsonPrimitive("label")) })
            }
        }
        putJsonObject("max_height") { put("type", "number"); put("description", "卡片最大高度（dp）") }
    }

    private fun putItemSchema(builder: kotlinx.serialization.json.JsonObjectBuilder) {
        builder.putJsonObject("items") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("label") { put("type", "string"); put("description", "主标题（第一行）") }
                putJsonObject("hint") { put("type", "string"); put("description", "副标题（第二行）") }
                putJsonObject("value") { put("type", "string"); put("description", "右侧数值") }
                putJsonObject("image") { put("type", "string"); put("description", "左侧图片 URL 或 emoji") }
                putJsonObject("url") { put("type", "string") }
                putJsonObject("action") { put("type", "string") }
            }
            put("required", buildJsonArray { add(JsonPrimitive("label")) })
        }
    }

    override suspend fun execute(args: JsonObject): String = describe(buildCard(args))

    override suspend fun executeRich(args: JsonObject): ToolResult {
        val card = buildCard(args)
        return ToolResult.Rich(text = describe(card), card = card)
    }

    private fun buildCard(args: JsonObject): CardPayload {
        val children = mutableListOf<UiNode>()

        args.stringArg("summary")?.takeIf { it.isNotBlank() }?.let {
            children += UiNode(type = "text", text = it, size = 13.5f)
        } ?: args.stringArg("markdown")?.takeIf { it.isNotBlank() }?.let {
            children += UiNode(type = "text", text = it, size = 13.5f)
        }

        val stats = parsePairs(args["stats"], "label", "value")
        if (stats.isNotEmpty()) {
            children += UiNode(
                type = "stats",
                items = stats.map { (label, value) -> UiListItem(label = label, value = value) }
            )
        }

        val topItems = parseItems(args["items"])
        if (topItems.isNotEmpty()) {
            children += UiNode(type = "list", items = topItems)
        }

        (args["sections"] as? JsonArray)?.forEach { el ->
            val obj = el as? JsonObject ?: return@forEach
            val sectionTitle = (obj["title"] as? JsonPrimitive)?.content
                ?: (obj["label"] as? JsonPrimitive)?.content
                ?: return@forEach
            val sectionText = (obj["text"] as? JsonPrimitive)?.content
            val sectionItems = parseItems(obj["items"])
            val inner = mutableListOf<UiNode>()
            sectionText?.takeIf { it.isNotBlank() }?.let {
                inner += UiNode(type = "text", text = it, size = 13f)
            }
            if (sectionItems.isNotEmpty()) {
                inner += UiNode(type = "list", items = sectionItems)
            }
            if (inner.isEmpty()) return@forEach
            children += UiNode(type = "card", title = sectionTitle, gap = 8f, children = inner)
        }

        parseTable(args["table"])?.let { children += it }

        val links = parseItems(args["links"])
        if (links.isNotEmpty()) {
            children += UiNode(
                type = "list",
                title = "相关链接",
                items = links.map { it.copy(action = it.action ?: "打开 ${it.url}") }
            )
        }

        val images = (args["images"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.content?.takeIf { s -> s.isNotBlank() } }
            .orEmpty()
        when {
            images.size == 1 -> children += UiNode(type = "image", src = images[0], height = 180f)
            images.size > 1 -> children += UiNode(type = "gallery", images = images)
        }

        val actions = (args["actions"] as? JsonArray)?.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val label = (obj["label"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val action = (obj["action"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() } ?: label
            UiNode(type = "button", text = label, action = action)
        }.orEmpty()
        if (actions.isNotEmpty()) {
            children += UiNode(type = "row", gap = 8f, children = actions.map { it.copy(flex = 1f) })
        }

        if (children.isEmpty()) {
            children += UiNode(
                type = "text",
                text = "（没有可展示的内容：请填写 title / summary / items / stats / table 中任意字段）",
                size = 13f
            )
        }

        val title = args.stringArg("title")?.trim().orEmpty()
        return CardPayload(
            type = "ui",
            title = title.ifBlank { "信息卡片" },
            subtitle = args.stringArg("subtitle"),
            emoji = args.stringArg("emoji")?.takeIf { it.isNotBlank() },
            accent = args.stringArg("accent")?.takeIf { it.isNotBlank() },
            ui = UiNode(
                type = "column",
                gap = 10f,
                children = children
            ),
            maxHeight = args.floatArg("max_height")
        )
    }

    private fun parsePairs(el: kotlinx.serialization.json.JsonElement?, k1: String, k2: String): List<Pair<String, String>> =
        (el as? JsonArray)?.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val a = (obj[k1] as? JsonPrimitive)?.content ?: return@mapNotNull null
            val b = (obj[k2] as? JsonPrimitive)?.content ?: return@mapNotNull null
            a to b
        }.orEmpty()

    private fun parseItems(el: kotlinx.serialization.json.JsonElement?): List<UiListItem> =
        (el as? JsonArray)?.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val label = (obj["label"] as? JsonPrimitive)?.content
                ?: (obj["title"] as? JsonPrimitive)?.content
                ?: (obj["text"] as? JsonPrimitive)?.content
                ?: return@mapNotNull null
            UiListItem(
                label = label,
                hint = ((obj["hint"] ?: obj["subtitle"] ?: obj["desc"]) as? JsonPrimitive)
                    ?.content?.takeIf { it.isNotBlank() },
                value = ((obj["value"] ?: obj["amount"]) as? JsonPrimitive)
                    ?.content?.takeIf { it.isNotBlank() },
                image = ((obj["image"] ?: obj["imageUrl"] ?: obj["src"] ?: obj["icon"]) as? JsonPrimitive)
                    ?.content?.takeIf { it.isNotBlank() },
                url = (obj["url"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() },
                action = ((obj["action"] ?: obj["action_prompt"]) as? JsonPrimitive)
                    ?.content?.takeIf { it.isNotBlank() }
            )
        }.orEmpty()

    private fun parseTable(el: kotlinx.serialization.json.JsonElement?): UiNode? {
        val obj = el as? JsonObject ?: return null
        val columns = (obj["columns"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.content }
            .orEmpty()
        val rows = (obj["rows"] as? JsonArray)
            ?.mapNotNull { rowEl ->
                (rowEl as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }
            }
            .orEmpty()
        if (rows.isEmpty()) return null
        val colCount = columns.size.coerceAtLeast(rows.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)

        val rowNodes = mutableListOf<UiNode>()
        if (columns.isNotEmpty()) {
            rowNodes += UiNode(
                type = "row",
                gap = 6f,
                children = (0 until colCount).map { i ->
                    UiNode(
                        type = "label",
                        text = columns.getOrElse(i) { "" },
                        flex = 1f,
                        fontWeight = "bold"
                    )
                }
            )
            rowNodes += UiNode(type = "divider")
        }
        rows.take(30).forEach { row ->
            rowNodes += UiNode(
                type = "row",
                gap = 6f,
                children = (0 until colCount).map { i ->
                    UiNode(type = "text", text = row.getOrElse(i) { "" }, flex = 1f, size = 12.5f)
                }
            )
        }
        return UiNode(type = "column", gap = 6f, children = rowNodes)
    }

    private fun describe(card: CardPayload): String {
        val rootCount = card.ui?.children?.size ?: 0
        return "已用卡片展示「${card.title}」（$rootCount 个内容块）。正文无需再重复卡片里的内容，只做一句简短补充。"
    }
}

package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.model.CardItem
import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.repository.ShortcutRepository
import com.pocketagent.app.data.repository.ShortcutStep
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * App 操作捷径记忆工具。
 * AI 可查询「以前有没有做过同类操作」，成功后可把序列存起来下次直接复用。
 */
class ShortcutTool(
    private val shortcuts: ShortcutRepository
) : AgentTool {

    override val name = "app_shortcut"
    override val description =
        "记忆和复用 App 操作捷径。" +
            "action=find 查找是否做过同类操作（传 query）；" +
            "action=remember 记录一条成功路径（传 query、app_name、steps）；" +
            "action=list 查看所有捷径；action=forget 删除捷径；action=clear 清空。" +
            "在成功完成一个多步手机操作后，主动用 remember 存下来，可显著加快下次同类任务。"
    override val category = ToolCategory.DEVICE

    override val parametersSchema: JsonObject = schemaObject(required = listOf("action")) {
        putJsonObject("action") {
            put("type", "string")
            put("enum", buildJsonArray {
                add(JsonPrimitive("find"))
                add(JsonPrimitive("remember"))
                add(JsonPrimitive("list"))
                add(JsonPrimitive("forget"))
                add(JsonPrimitive("clear"))
            })
            put("description", "操作类型")
        }
        putJsonObject("query") {
            put("type", "string")
            put("description", "用户需求原话，如「打开微信看朋友圈」")
        }
        putJsonObject("app_name") {
            put("type", "string")
            put("description", "目标应用名称或包名")
        }
        putJsonObject("steps") {
            put("type", "array")
            put("description", "成功操作序列，每项 {tool, args}")
            putJsonObject("items") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("tool") { put("type", "string") }
                    putJsonObject("args") {
                        put("type", "object")
                        put("additionalProperties", true)
                    }
                }
                put("required", buildJsonArray { add(JsonPrimitive("tool")) })
            }
        }
        putJsonObject("shortcut_id") {
            put("type", "integer")
            put("description", "forget 时的捷径 id")
        }
    }

    override suspend fun execute(args: JsonObject): String =
        when (val r = executeRich(args)) {
            is ToolResult.Text -> r.text
            is ToolResult.Rich -> r.text
        }

    override suspend fun executeRich(args: JsonObject): ToolResult {
        return when (args.stringArg("action")?.lowercase()) {
            "find" -> find(args)
            "remember" -> remember(args)
            "list" -> list()
            "forget" -> forget(args)
            "clear" -> {
                shortcuts.clearAll()
                ToolResult.Text("已清空所有操作捷径")
            }
            else -> ToolResult.Text("不支持的 action，可选：find / remember / list / forget / clear")
        }
    }

    private suspend fun find(args: JsonObject): ToolResult {
        val query = args.stringArg("query")?.trim().orEmpty()
        if (query.isBlank()) return ToolResult.Text("错误：find 需要提供 query")
        val appName = args.stringArg("app_name")

        val match = shortcuts.findMatch(query, appName)
            ?: return ToolResult.Text("没有找到与「$query」匹配的历史捷径，需要重新探索操作路径。")

        val steps = shortcuts.stepsOf(match)
        val text = buildString {
            append("找到捷径：${shortcuts.describe(match)}\n")
            append("可直接按顺序执行以下操作，不必重新推理：\n")
            steps.forEachIndexed { i, s ->
                append("${i + 1}. ${s.tool}")
                if (s.args.isNotEmpty()) append(" ${s.args}")
                append("\n")
            }
            append("执行完若成功，可调用 app_shortcut(action=remember) 累加一次成功记录。")
        }

        return ToolResult.Rich(
            text = text,
            card = CardPayload(
                type = "steps",
                title = "已有操作捷径",
                subtitle = match.sampleQuery,
                emoji = "⚡",
                stats = listOf(
                    com.pocketagent.app.data.model.CardStat("步骤", "${steps.size}"),
                    com.pocketagent.app.data.model.CardStat("成功", "${match.successCount} 次")
                ),
                items = steps.map { s ->
                    CardItem(
                        label = s.tool,
                        hint = s.args.entries.joinToString(" ") { "${it.key}=${it.value}" }.take(60)
                    )
                }
            )
        )
    }

    private suspend fun remember(args: JsonObject): ToolResult {
        val query = args.stringArg("query")?.trim().orEmpty()
        if (query.isBlank()) return ToolResult.Text("错误：remember 需要提供 query")

        val array = args["steps"] as? JsonArray
            ?: return ToolResult.Text("错误：remember 需要提供 steps 数组")

        val steps = array.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val tool = (obj["tool"] as? JsonPrimitive)?.content ?: return@mapNotNull null
            val argObj = (obj["args"] as? JsonObject)?.mapValues { (_, v) ->
                (v as? JsonPrimitive)?.content.orEmpty()
            }.orEmpty()
            ShortcutStep(tool, argObj)
        }
        if (steps.isEmpty()) return ToolResult.Text("错误：steps 不能为空")

        val appName = args.stringArg("app_name").orEmpty()
        shortcuts.remember(query, appName, steps)
        return ToolResult.Text(
            "已记住「$query」的操作路径（${steps.size} 步），下次同类任务可直接复用。"
        )
    }

    private suspend fun list(): ToolResult {
        val all = shortcuts.getAll()
        if (all.isEmpty()) {
            return ToolResult.Text("还没有记录任何操作捷径。")
        }
        val text = all.take(15).joinToString("\n") { c ->
            "#${c.id} ${c.sampleQuery}${if (c.appName.isNotBlank()) "（${c.appName}）" else ""} " +
                "· ${c.successCount} 次 · ${shortcuts.stepsOf(c).size} 步"
        }
        return ToolResult.Rich(
            text = text,
            card = CardPayload(
                type = "list",
                title = "操作捷径",
                subtitle = "共 ${all.size} 条",
                emoji = "⚡",
                items = all.take(10).map { c ->
                    CardItem(
                        label = c.sampleQuery,
                        value = "${c.successCount} 次",
                        hint = "${shortcuts.stepsOf(c).size} 步" +
                            if (c.appName.isNotBlank()) " · ${c.appName}" else ""
                    )
                }
            )
        )
    }

    private suspend fun forget(args: JsonObject): ToolResult {
        val id = args.intArg("shortcut_id")?.toLong()
            ?: return ToolResult.Text("错误：forget 需要提供 shortcut_id")
        shortcuts.delete(id)
        return ToolResult.Text("已删除捷径 #$id")
    }
}

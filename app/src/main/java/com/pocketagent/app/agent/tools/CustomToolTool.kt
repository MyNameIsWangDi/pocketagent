package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.local.CustomToolEntity
import com.pocketagent.app.data.model.CardItem
import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.model.CustomToolParam
import com.pocketagent.app.data.repository.FeatureRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * 让 AI **自己创建工具**并加入工具列表。
 *
 * 支持四种：
 *  - `script`：本地 JS 沙箱脚本（计算、格式化、文本处理、JSON 变换）
 *  - `http`：调用 HTTP 接口（URL 模板 + 方法 + 请求头 + 请求体）
 *  - `combo`：编排已有工具（按顺序调用 2~5 个工具，把上一步结果传给下一步）
 *  - `ui`：界面工具——调用后直接渲染一张自定义卡片（表单、看板、计时器等）
 *
 * 另有原生能力：
 *  - `action=native` 列出可用的原生能力（剪贴板、通知、震动、分享等），
 *    可把它包成自定义工具固化下来，例如「复制到剪贴板」。
 *
 * 创建后立即生效——下一轮请求就会出现在工具清单里。
 */
class CustomToolTool(
    private val features: FeatureRepository,
    private val native: NativeCapabilities
) : AgentTool {

    private val json = Json { ignoreUnknownKeys = true }

    override val name = "make_tool"
    override val description =
        "给自己创建一个新工具，创建后立即可用（同名覆盖）。\n" +
            "【kind=script】本地 JS 沙箱，适合计算/格式化/文本处理/JSON 变换。\n" +
            "  ctx.args 读参数；return 返回字符串。可用 Math/Date/String/Array/RegExp/JSON。\n" +
            "  示例：const n=Number(ctx.args.n||0); return String(n*n);\n" +
            "【kind=http】调外部接口。给 url（可含 {{参数名}} 占位）、http_method、headers、body。\n" +
            "【kind=combo】编排已有工具。steps 里按顺序写 {\"tool\":\"工具名\",\"args\":{...}}，\n" +
            "  上一步结果可用 {{prev}} 引用；适合把多步操作固化成一句话。\n" +
            "【kind=ui】界面工具。调用时直接渲染一张自定义卡片（ui 字段存 UI 树模板，\n" +
            "  和 show_card 的 ui 同一套节点）；适合表单、看板、清单类工具。\n" +
            "【原生能力】action=native 列出可用原生能力（复制到剪贴板、发通知、震动、分享文本、\n" +
            "  打开链接、读取剪贴板）。想看某个能力怎么用就列出来。\n" +
            "action=create 新建；list 列出；get 查看详情；delete 删除；test 试跑。"
    override val category = ToolCategory.UTILITY

    override val parametersSchema: JsonObject = schemaObject(required = listOf("action")) {
        putJsonObject("action") {
            put("type", "string")
            put("enum", buildJsonArray {
                listOf("create", "list", "get", "delete", "test", "native").forEach {
                    add(JsonPrimitive(it))
                }
            })
            put("description", "操作类型")
        }
        putJsonObject("tool_id") {
            put("type", "integer")
            put("description", "工具 id（get/delete/test 用）")
        }
        putJsonObject("name") {
            put("type", "string")
            put("description", "工具名，英文小写+下划线，如 text_stats")
        }
        putJsonObject("description") {
            put("type", "string")
            put("description", "工具说明：什么时候该用它、解决什么问题")
        }
        putJsonObject("kind") {
            put("type", "string")
            put("enum", buildJsonArray {
                listOf("script", "http", "combo", "ui").forEach { add(JsonPrimitive(it)) }
            })
            put("description", "工具类型，默认 script")
        }
        putJsonObject("script") {
            put("type", "string")
            put("description", "kind=script 的 JS 源码，必须 return 结果")
        }
        putJsonObject("url") {
            put("type", "string")
            put("description", "kind=http 的 URL 模板，可含 {{参数名}}")
        }
        putJsonObject("http_method") {
            put("type", "string")
            put("description", "GET / POST / PUT / DELETE，默认 GET")
        }
        putJsonObject("headers") {
            put("type", "object")
            put("description", "kind=http 的额外请求头，值可含 {{参数名}}")
        }
        putJsonObject("body") {
            put("type", "string")
            put("description", "kind=http 的请求体模板（POST/PUT 用），可含 {{参数名}}")
        }
        putJsonObject("steps") {
            put("type", "array")
            put("description", "kind=combo 的步骤列表，按顺序执行")
            putJsonObject("items") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("tool") { put("type", "string") }
                    putJsonObject("args") { put("type", "object") }
                }
                put("required", buildJsonArray { add(JsonPrimitive("tool")) })
            }
        }
        putJsonObject("ui") {
            put("type", "object")
            put("description", "kind=ui 的 UI 树模板（字段同 show_card 的 ui）")
            put("additionalProperties", true)
        }
        putJsonObject("params") {
            put("type", "array")
            put("description", "参数定义")
            putJsonObject("items") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("name") { put("type", "string") }
                    putJsonObject("type") {
                        put("type", "string")
                        put("description", "string / number / boolean / array / object")
                    }
                    putJsonObject("description") { put("type", "string") }
                    putJsonObject("required") { put("type", "boolean") }
                    putJsonObject("enum") {
                        put("type", "array")
                        putJsonObject("items") { put("type", "string") }
                    }
                    putJsonObject("itemType") { put("type", "string") }
                    putJsonObject("default") { put("type", "string") }
                }
                put("required", buildJsonArray { add(JsonPrimitive("name")) })
            }
        }
        putJsonObject("test_args") {
            put("type", "object")
            put("description", "test 时的参数对象")
        }
    }

    override suspend fun execute(args: JsonObject): String =
        when (val r = runCatching { executeRich(args) }.getOrElse {
            ToolResult.Text("工具操作失败：${it.message}")
        }) {
            is ToolResult.Text -> r.text
            is ToolResult.Rich -> r.text
        }

    override suspend fun executeRich(args: JsonObject): ToolResult =
        when (args.stringArg("action")?.lowercase()) {
            "create" -> create(args)
            "list" -> list()
            "get" -> get(args)
            "delete" -> delete(args)
            "test" -> test(args)
            "native" -> native()
            else -> ToolResult.Text(
                "不支持的 action，可选：create / list / get / delete / test / native"
            )
        }

    // ------------------------------------------------------------ 原生能力

    private fun native(): ToolResult {
        val caps = NativeCapabilities.list
        return ToolResult.Rich(
            text = "可用原生能力：\n" + caps.joinToString("\n") {
                "- ${it.name}(${it.params})：${it.description}"
            } + "\n\n把它包成工具：kind=script，脚本里调用 native.${caps.first().name}({...})。",
            card = CardPayload(
                type = "list",
                title = "原生能力",
                subtitle = "可在自定义工具里直接调用",
                emoji = "⚙️",
                items = caps.map {
                    CardItem(label = it.name, value = it.params, hint = it.description)
                }
            )
        )
    }

    // ------------------------------------------------------------ 创建

    private suspend fun create(args: JsonObject): ToolResult {
        val name = args.stringArg("name")?.trim()?.lowercase().orEmpty()
        if (name.isBlank()) return ToolResult.Text("错误：需要 name（英文小写+下划线）")
        if (!name.matches(Regex("^[a-z][a-z0-9_]{1,40}$"))) {
            return ToolResult.Text("错误：name 只能是小写字母开头，含小写字母/数字/下划线")
        }

        val kind = args.stringArg("kind")?.lowercase()
            ?.takeIf { it in setOf("http", "combo", "ui") } ?: "script"
        val script = args.stringArg("script").orEmpty()
        val url = args.stringArg("url").orEmpty()
        val description = args.stringArg("description").orEmpty()
        if (description.isBlank()) {
            return ToolResult.Text("错误：需要 description（说明何时使用）")
        }

        when (kind) {
            "script" -> if (script.isBlank()) {
                return ToolResult.Text("错误：kind=script 时必须提供 script（JS 源码）")
            }
            "http" -> if (url.isBlank()) {
                return ToolResult.Text("错误：kind=http 时必须提供 url")
            }
            "combo" -> {
                val steps = (args["steps"] as? JsonArray).orEmpty()
                if (steps.isEmpty()) {
                    return ToolResult.Text("错误：kind=combo 时必须提供 steps（至少 1 步）")
                }
            }
            "ui" -> if (args["ui"] !is JsonObject) {
                return ToolResult.Text("错误：kind=ui 时必须提供 ui（UI 树对象）")
            }
        }

        val params = (args["params"] as? JsonArray)?.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            CustomToolParam(
                name = (o["name"] as? JsonPrimitive)?.content.orEmpty(),
                type = (o["type"] as? JsonPrimitive)?.content ?: "string",
                description = (o["description"] as? JsonPrimitive)?.content.orEmpty(),
                required = (o["required"] as? JsonPrimitive)?.content != "false",
                enumValues = (o["enum"] as? JsonArray)
                    ?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty(),
                itemType = (o["itemType"] as? JsonPrimitive)?.content,
                defaultValue = (o["default"] as? JsonPrimitive)?.content
            )
        }.orEmpty()

        // combo / ui 用 script 字段承载配置 JSON，避免新增数据库列
        val payloadScript = when (kind) {
            "combo" -> json.encodeToString(JsonObject.serializer(), buildComboConfig(args))
            "ui" -> json.encodeToString(JsonObject.serializer(), args["ui"] as JsonObject)
            else -> script
        }

        val headersJson = (args["headers"] as? JsonObject)?.toString() ?: "{}"

        val entity = CustomToolEntity(
            name = name,
            description = description,
            parametersJson = json.encodeToString(
                kotlinx.serialization.builtins.ListSerializer(CustomToolParam.serializer()),
                params
            ),
            httpMethod = args.stringArg("http_method")?.uppercase() ?: "GET",
            urlTemplate = url,
            headersJson = headersJson,
            bodyTemplate = args.stringArg("body").orEmpty(),
            kind = kind,
            script = payloadScript,
            enabled = true
        )
        val id = features.saveCustomTool(entity)

        // 立刻试跑，尽早暴露脚本错误
        val probeMsg = if (kind == "script") {
            val probe = com.pocketagent.app.data.script.ScriptToolRuntime.run(
                code = script,
                args = JsonObject(emptyMap())
            )
            when {
                probe.ok -> "\n试跑通过，输出：${probe.output.take(120)}"
                else -> "\n⚠️ 试跑失败：${probe.error}（建议修正 script 后重建）"
            }
        } else ""

        val kindLabel = when (kind) {
            "http" -> "HTTP 接口"
            "combo" -> "工具编排"
            "ui" -> "界面工具"
            else -> "本地脚本"
        }
        return ToolResult.Rich(
            text = "工具「$name」已创建（id=$id，类型=$kindLabel），下一轮对话即可调用。$probeMsg",
            card = CardPayload(
                type = "list",
                title = "新工具已就绪 · $name",
                subtitle = description.take(60),
                emoji = "🛠️",
                items = listOf(
                    CardItem(label = "类型", value = kindLabel),
                    CardItem(
                        label = "参数",
                        value = if (params.isEmpty()) "无" else params.joinToString(", ") { it.name }
                    ),
                    CardItem(label = "调用", value = "直接说需求，我会自动用它")
                )
            )
        )
    }

    private fun buildComboConfig(args: JsonObject): JsonObject {
        val steps = (args["steps"] as? JsonArray) ?: JsonArray(emptyList())
        return JsonObject(mapOf("steps" to steps))
    }

    // ------------------------------------------------------------ 其它操作

    private suspend fun list(): ToolResult {
        val all = features.getCustomTools()
        if (all.isEmpty()) {
            return ToolResult.Text("还没有自定义工具。我可以用 make_tool 创建一个。")
        }
        return ToolResult.Rich(
            text = all.joinToString("\n") {
                "#${it.id} ${it.name}（${it.kind}）：${it.description}"
            },
            card = CardPayload(
                type = "list",
                title = "我的工具",
                subtitle = "共 ${all.size} 个",
                emoji = "🛠️",
                items = all.take(12).map {
                    CardItem(
                        label = it.name,
                        hint = it.description.take(40),
                        value = when (it.kind) {
                            "script" -> "脚本"
                            "http" -> "HTTP"
                            "combo" -> "编排"
                            "ui" -> "界面"
                            else -> it.kind
                        }
                    )
                }
            )
        )
    }

    private suspend fun get(args: JsonObject): ToolResult {
        val id = args.intArg("tool_id")?.toLong()
            ?: return ToolResult.Text("错误：get 需要 tool_id")
        val tool = features.getCustomTools().firstOrNull { it.id == id }
            ?: return ToolResult.Text("找不到工具 #$id")
        val body = buildString {
            append("#${tool.id} ${tool.name}\n")
            append("类型：${tool.kind}\n")
            append("说明：${tool.description}\n")
            append("参数：${tool.parametersJson}\n")
            when (tool.kind) {
                "http" -> {
                    append("方法：${tool.httpMethod}\n")
                    append("URL：${tool.urlTemplate}\n")
                    append("请求头：${tool.headersJson}\n")
                    if (tool.bodyTemplate.isNotBlank()) {
                        append("请求体：${tool.bodyTemplate}\n")
                    }
                }
                else -> append("源码/配置：\n${tool.script.take(1500)}\n")
            }
            append("启用：${tool.enabled}")
        }
        return ToolResult.Text(body)
    }

    private suspend fun delete(args: JsonObject): ToolResult {
        val id = args.intArg("tool_id")?.toLong()
            ?: return ToolResult.Text("错误：delete 需要 tool_id")
        features.deleteCustomTool(id)
        return ToolResult.Text("已删除工具 #$id")
    }

    private suspend fun test(args: JsonObject): ToolResult {
        val id = args.intArg("tool_id")?.toLong()
            ?: return ToolResult.Text("错误：test 需要 tool_id")
        val tool = features.getCustomTools().firstOrNull { it.id == id }
            ?: return ToolResult.Text("找不到工具 #$id")
        val testArgs = (args["test_args"] as? JsonObject) ?: JsonObject(emptyMap())
        return withContext(Dispatchers.IO) {
            runCatching { CustomToolRuntime.execute(tool, testArgs) }
                .map { ToolResult.Text("工具「${tool.name}」试跑结果：\n$it") }
                .getOrElse {
                    ToolResult.Text("试跑失败：${it.message ?: it.javaClass.simpleName}")
                }
        }
    }
}

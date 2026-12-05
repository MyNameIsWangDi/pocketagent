package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.local.MiniAppEntity
import com.pocketagent.app.data.model.CardItem
import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.repository.MiniAppRepository
import com.pocketagent.app.data.script.MiniAppRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * 每个小程序自动派生的调用工具。
 *
 * 设计意图：AI 造小程序时**顺带就有了一个工具**，不用再单独 make_tool。
 * 工具名 = `app_<appId>_<拼音化名称片段>`，调用后：
 *  - web 模式：直接读写该小程序的持久化数据（WebView localStorage 快照），
 *    用户下次打开小程序就能看到 AI 写入的数据；
 *  - native / wechat 模式：直接跑一次脚本（可带 action 指令）并返回渲染结果。
 *
 * 内置小程序（记账本/行程计划）的写操作仍走 mini_app_data，本工具只读摘要，
 * 避免两条写路径互相覆盖。
 */
class MiniAppInvokeTool(
    private val app: MiniAppEntity,
    private val apps: MiniAppRepository
) : AgentTool {

    override val name: String = toolNameFor(app)

    override val description: String = buildString {
        append("调用用户的小程序「${app.name}」")
        if (app.builtIn) append("（内置，代码只读）")
        append("，运行模式：")
        append(if (app.mode == "web") "网页" else "原生")
        append("。")
        if (app.description.isNotBlank()) append(app.description.take(80)).append("。")
        append("\n参数 action：")
        append("summary=读数据摘要（默认）；list=列出全部数据键；")
        append("get=按 key 读一个值；set=按 key 写一个值（用户打开小程序即可看到）；")
        if (app.mode != "web") append("run=执行一条界面指令 cmd；")
        append("open=提示用户打开小程序。")
        if (app.builtIn) {
            append("\n内置小程序的写入请优先用 mini_app_data(action=\"${app.builtInKey}\", cmd=\"...\")。")
        }
    }

    override val category = ToolCategory.UTILITY

    override val parametersSchema: JsonObject = schemaObject(required = listOf()) {
        putJsonObject("action") {
            put("type", "string")
            put("enum", buildJsonArray {
                listOf("summary", "list", "get", "set", "run", "open").forEach {
                    add(JsonPrimitive(it))
                }
            })
            put("description", "summary=读摘要（默认）；list=列全部键；get/set=按 key 读写；run=执行界面指令；open=提示用户打开")
        }
        putJsonObject("key") {
            put("type", "string")
            put("description", "action=get/set 时的数据键名")
        }
        putJsonObject("value") {
            put("type", "string")
            put("description", "action=set 时要写入的值，可传 JSON 文本（数组/对象）也能传普通字符串")
        }
        putJsonObject("cmd") {
            put("type", "string")
            put("description", "action=run 时的界面指令，格式与小程序内部按钮 action 一致；留空则只渲染首屏")
        }
    }

    override suspend fun execute(args: JsonObject): String = when (val r = executeRich(args)) {
        is ToolResult.Text -> r.text
        is ToolResult.Rich -> r.text
    }

    override suspend fun executeRich(args: JsonObject): ToolResult {
        // 每次都读最新的实体：代码/名称可能已经被 update 改过
        val current = apps.getApp(app.id) ?: app
        val action = args.stringArg("action")?.lowercase()?.trim().orEmpty().ifEmpty { "summary" }
        val key = args.stringArg("key")?.trim().orEmpty()
        val value = args.stringArg("value").orEmpty()
        val cmd = args.stringArg("cmd")?.trim().orEmpty()

        if (action == "open") {
            return ToolResult.Text(
                "请提示用户打开「我的小程序 → ${current.name}」进行操作，" +
                    "或告诉我要改什么数据，我可以直接写进去。"
            )
        }

        // 内置小程序：写入统一走 mini_app_data，避免两条写路径互相覆盖
        if (current.builtIn && (action == "set" || action == "run")) {
            return ToolResult.Text(
                "「${current.name}」是内置小程序，请改用 mini_app_data(action=\"${current.builtInKey}\", cmd=\"...\") 写入数据。"
            )
        }

        // 网页小程序的 code 是 HTML，不能当 JS 跑
        if (action == "run" && current.mode == "web") {
            return ToolResult.Text(
                "「${current.name}」是网页小程序，没有界面指令接口。\n" +
                    "请用 action=get / list / set 读写它的数据；需要用户看到界面时提示他打开「我的小程序 → ${current.name}」。"
            )
        }

        return when (action) {
            "get", "set", "list" ->
                if (current.mode == "web") webData(current, action, key, value)
                else nativeState(current, action, key, value)

            "run" -> runNative(current, cmd)

            else -> summary(current)
        }
    }

    // ---------------------------------------------------------------- 摘要

    private suspend fun summary(current: MiniAppEntity): ToolResult {
        val items = mutableListOf<CardItem>()
        if (current.mode == "web") {
            val data = readWebData(current.id)
            items += CardItem(label = "运行模式", value = "网页")
            items += CardItem(label = "数据键", value = data.keys.size.toString())
            data.entries.take(8).forEach { (k, v) ->
                items += CardItem(label = k, hint = v.take(160))
            }
            if (data.isEmpty()) {
                items += CardItem(label = "数据", hint = "还没有数据（用户打开小程序并操作后才会产生）")
            }
        } else {
            val stateJson = apps.loadStateJson(current.id)
            items += CardItem(label = "运行模式", value = if (current.mode == "wechat") "微信风" else "原生")
            items += CardItem(label = "当前状态", hint = stateJson?.take(300) ?: "{}")
            val kv = apps.loadKv(current.id)
            if (kv.isNotEmpty()) {
                items += CardItem(label = "本地键值", hint = kv.keys.take(8).joinToString(", "))
            }
        }
        if (current.builtIn) {
            items += CardItem(label = "写入方式", value = "mini_app_data(action=\"${current.builtInKey}\")")
        }
        items += CardItem(label = "打开方式", value = "我的小程序 → ${current.name}")

        return ToolResult.Rich(
            text = "小程序「${current.name}」（id=${current.id}）当前数据：\n" +
                items.joinToString("\n") { "- ${it.label}${it.value?.let { v -> "：$v" } ?: ""}" +
                    (it.hint?.let { h -> "：$h" } ?: "") },
            card = CardPayload(
                type = "list",
                title = current.name,
                subtitle = if (current.builtIn) "内置 · 只读代码" else "由 AI 创建",
                emoji = current.emoji,
                items = items
            )
        )
    }

    // ------------------------------------------------------- 网页小程序数据

    /** 读整份网页小程序数据（key -> 值的 JSON 文本）。 */
    private suspend fun readWebData(appId: Long): Map<String, String> {
        val raw = apps.loadWebSnapshot(appId) ?: return emptyMap()
        return runCatching {
            val root = json.parseToJsonElement(raw) as? JsonObject ?: return emptyMap()
            val data = root["data"] as? JsonObject ?: return emptyMap()
            data.mapValues { (_, v) -> (v as? JsonPrimitive)?.content.orEmpty() }
        }.getOrDefault(emptyMap())
    }

    private suspend fun webData(
        current: MiniAppEntity,
        action: String,
        key: String,
        value: String
    ): ToolResult {
        val data = readWebData(current.id).toMutableMap()

        return when (action) {
            "list" -> {
                if (data.isEmpty()) {
                    ToolResult.Text("「${current.name}」还没有持久化数据。")
                } else {
                    ToolResult.Text(
                        "「${current.name}」共 ${data.size} 个数据键：\n" +
                            data.keys.joinToString("\n") { "- $it" }
                    )
                }
            }

            "get" -> {
                if (key.isBlank()) return ToolResult.Text("错误：action=get 需要 key")
                val v = data[key] ?: return ToolResult.Text("「${current.name}」没有键 $key")
                ToolResult.Text("$key = ${v.take(2000)}")
            }

            "set" -> {
                if (key.isBlank()) return ToolResult.Text("错误：action=set 需要 key")
                // 值按 JSON 存（与 PocketData.set 的行为一致）；不是合法 JSON 就当普通字符串
                val encoded = runCatching {
                    json.parseToJsonElement(value).toString()
                }.getOrElse { JsonPrimitive(value).toString() }
                data[key] = encoded
                saveWebData(current.id, data)
                ToolResult.Text("已写入「${current.name}」的数据键 $key = ${encoded.take(500)}。\n用户下次打开小程序即可看到。")
            }

            else -> ToolResult.Text("未知 action：$action")
        }
    }

    private suspend fun saveWebData(appId: Long, data: Map<String, String>) {
        val payload = buildJsonObject {
            put("appId", appId.toString())
            putJsonObject("data") {
                data.forEach { (k, v) -> put(k, v) }
            }
            // 标记来源：页面启动时据此决定「覆盖」还是「只补缺失键」
            put("source", "host")
            put("at", System.currentTimeMillis())
        }
        apps.saveWebSnapshot(appId, payload.toString())
    }

    // ------------------------------------------------------- 原生小程序状态

    private suspend fun nativeState(
        current: MiniAppEntity,
        action: String,
        key: String,
        value: String
    ): ToolResult {
        val stateJson = apps.loadStateJson(current.id) ?: "{}"
        val root = runCatching {
            json.parseToJsonElement(stateJson) as? JsonObject ?: JsonObject(emptyMap())
        }.getOrDefault(JsonObject(emptyMap()))

        return when (action) {
            "list" -> ToolResult.Text(
                if (root.isEmpty()) "「${current.name}」当前状态为空。"
                else "「${current.name}」状态键：${root.keys.joinToString(", ")}"
            )

            "get" -> {
                if (key.isBlank()) return ToolResult.Text("错误：action=get 需要 key")
                val v = root[key] ?: return ToolResult.Text("「${current.name}」状态里没有键 $key")
                ToolResult.Text("$key = ${v.toString().take(2000)}")
            }

            "set" -> {
                if (key.isBlank()) return ToolResult.Text("错误：action=set 需要 key")
                val element = runCatching {
                    json.parseToJsonElement(value)
                }.getOrElse { JsonPrimitive(value) }
                val merged = buildJsonObject {
                    root.forEach { (k, v) -> put(k, v) }
                    put(key, element)
                }
                apps.saveState(current.id, merged.toString())
                ToolResult.Text(
                    "已写入「${current.name}」状态键 $key = ${element.toString().take(500)}。\n" +
                        "用户下次打开小程序即可看到。"
                )
            }

            else -> ToolResult.Text("未知 action：$action")
        }
    }

    // ------------------------------------------------------ 原生小程序执行

    private suspend fun runNative(current: MiniAppEntity, cmd: String): ToolResult =
        withContext(Dispatchers.IO) {
            if (current.code.isBlank()) return@withContext ToolResult.Text("「${current.name}」代码为空")

            val result = MiniAppRuntime.run(
                code = current.code,
                stateJson = apps.loadStateJson(current.id),
                action = cmd,
                payload = "",
                kv = apps.loadKv(current.id)
            )
            if (!result.ok) {
                return@withContext ToolResult.Text("❌ 运行失败：${result.error}")
            }
            result.kv.forEach { (k, v) -> apps.saveKv(current.id, k, v) }
            result.stateJson?.let { apps.saveState(current.id, it) }

            val view = result.viewJson.orEmpty()
            ToolResult.Text(
                "✅ 「${current.name}」已执行${if (cmd.isBlank()) "首屏渲染" else "指令 $cmd"}。\n" +
                    "状态：${result.stateJson?.take(400) ?: "未变化"}\n" +
                    "界面片段：${view.take(300)}"
            )
        }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** 工具名要符合 function-name 规则：小写字母/数字/下划线。 */
        fun toolNameFor(app: MiniAppEntity): String {
            val slug = app.name.lowercase()
                .map { if (it in 'a'..'z' || it in '0'..'9') it else '_' }
                .joinToString("")
                .replace(Regex("_+"), "_")
                .trim('_')
                .take(20)
            val suffix = if (slug.isBlank()) "app" else slug
            return "app_${app.id}_$suffix".take(64)
        }
    }
}

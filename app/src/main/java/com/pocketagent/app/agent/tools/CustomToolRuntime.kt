package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.local.CustomToolEntity
import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.model.UiNodeParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 自定义工具的统一执行入口：按 kind 分派。
 *
 * - `script` → JS 沙箱
 * - `http`   → HTTP 请求
 * - `combo`  → 顺序编排其它工具
 * - `ui`     → 渲染界面卡
 */
object CustomToolRuntime {

    private val json = Json { ignoreUnknownKeys = true }

    /** 执行并返回纯文本（给模型看的观测）。 */
    suspend fun execute(tool: CustomToolEntity, args: JsonObject): String =
        when (val r = executeRich(tool, args)) {
            is ToolResult.Text -> r.text
            is ToolResult.Rich -> r.text
        }

    suspend fun executeRich(
        tool: CustomToolEntity,
        args: JsonObject,
        invoke: (suspend (String, JsonObject) -> String)? = null
    ): ToolResult = when (tool.kind) {
        "combo" -> runCombo(tool, args, invoke)
        "ui" -> renderUi(tool, args)
        "http" -> ToolResult.Text(com.pocketagent.app.agent.tools.CustomHttpTool(tool).execute(args))
        else -> {
            val r = com.pocketagent.app.data.script.ScriptToolRuntime.run(
                code = tool.script,
                args = args
            )
            if (r.ok) ToolResult.Text(r.output) else ToolResult.Text("脚本失败：${r.error}")
        }
    }

    // ------------------------------------------------------------ ui

    private fun renderUi(tool: CustomToolEntity, args: JsonObject): ToolResult {
        val raw = tool.script.ifBlank { "{}" }
        val substituted = substitute(raw, args)
        val node = UiNodeParser.parse(substituted)
            ?: return ToolResult.Text("界面配置无效，无法解析 UI 树")
        return ToolResult.Rich(
            text = "已渲染界面「${tool.name}」",
            card = CardPayload(
                type = "ui",
                title = tool.name,
                subtitle = tool.description.take(50),
                ui = node,
                emoji = "🖼️"
            )
        )
    }

    // ------------------------------------------------------------ combo

    private suspend fun runCombo(
        tool: CustomToolEntity,
        args: JsonObject,
        invoke: (suspend (String, JsonObject) -> String)?
    ): ToolResult {
        if (invoke == null) return ToolResult.Text("编排工具需要在对话中运行")
        val cfg = runCatching { json.parseToJsonElement(tool.script) as JsonObject }
            .getOrNull() ?: return ToolResult.Text("编排配置无效")
        val steps = (cfg["steps"] as? JsonArray).orEmpty()
        val log = StringBuilder()
        var prev = ""
        for ((i, el) in steps.withIndex()) {
            val step = el as? JsonObject ?: continue
            val name = (step["tool"] as? JsonPrimitive)?.content ?: continue
            val rawArgs = step["args"] as? JsonObject ?: JsonObject(emptyMap())
            // 替换 {{prev}} 与 {{参数名}}
            val argText = substitute(rawArgs.toString(), args).replace("{{prev}}", escape(prev))
            val parsed = runCatching { json.parseToJsonElement(argText) as JsonObject }
                .getOrElse { JsonObject(emptyMap()) }
            val out = runCatching { invoke(name, parsed) }.getOrElse {
                log.append("\n第 ${i + 1} 步 $name 失败：${it.message}")
                return ToolResult.Text("编排中断：\n$log")
            }
            prev = out
            log.append("\n第 ${i + 1} 步 $name → ${out.take(200)}")
        }
        return ToolResult.Text("编排完成：$log")
    }

    // ------------------------------------------------------------ 模板替换

    private fun substitute(template: String, args: JsonObject): String {
        var out = template
        args.forEach { (k, v) ->
            val text = when (v) {
                is JsonPrimitive -> v.content
                else -> v.toString()
            }
            out = out.replace("{{$k}}", escape(text))
        }
        return out
    }

    /** 替换进 JSON 时要做转义，否则引号会破坏结构。 */
    private fun escape(s: String): String =
        s.replace("\\", "\\\\").replace("\"", "\\\"")
            .replace("\n", "\\n").replace("\r", "")
}

package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.local.CustomToolEntity
import com.pocketagent.app.data.model.CustomToolParam
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * 把数据库里的自定义工具适配成 [AgentTool]，按 kind 分派到 [CustomToolRuntime]。
 *
 * 这样可以支持 script / http / combo / ui 四种类型，而不是只有 HTTP 一种。
 */
class CustomToolAdapter(
    private val entity: CustomToolEntity,
    private val native: NativeCapabilities?,
    /** combo 类型需要回调注册表去调用其它工具。 */
    private val invokeOther: (suspend (String, JsonObject) -> String)? = null
) : AgentTool {

    private val json = Json { ignoreUnknownKeys = true }

    override val name: String = entity.name
    override val description: String = entity.description
    override val category: ToolCategory = ToolCategory.CUSTOM

    override val parametersSchema: JsonObject = runCatching {
        val params = json.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(CustomToolParam.serializer()),
            entity.parametersJson
        )
        schemaObject(required = params.filter { it.required }.map { it.name }) {
            params.forEach { p ->
                putJsonObject(p.name) {
                    put("type", p.type)
                    if (p.description.isNotBlank()) put("description", p.description)
                    if (p.enumValues.isNotEmpty()) {
                        put("enum", buildJsonArray {
                            p.enumValues.forEach { add(JsonPrimitive(it)) }
                        })
                    }
                    if (p.type == "array" && p.itemType != null) {
                        putJsonObject("items") { put("type", p.itemType) }
                    }
                    p.defaultValue?.let { put("default", it) }
                }
            }
        }
    }.getOrElse { schemaObject() {} }

    override suspend fun execute(args: JsonObject): String =
        when (val r = executeRich(args)) {
            is ToolResult.Text -> r.text
            is ToolResult.Rich -> r.text
        }

    override suspend fun executeRich(args: JsonObject): ToolResult = when (entity.kind) {
        "ui", "combo" -> CustomToolRuntime.executeRich(entity, args, invokeOther)
        "script" -> {
            val r = com.pocketagent.app.data.script.ScriptToolRuntime.run(
                code = entity.script,
                args = args,
                native = native
            )
            if (r.ok) ToolResult.Text(r.output) else ToolResult.Text("脚本失败：${r.error}")
        }
        else -> ToolResult.Text(CustomHttpTool(entity).execute(args))
    }
}

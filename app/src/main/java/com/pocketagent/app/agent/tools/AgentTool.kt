package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.remote.FunctionDefinitionDto
import com.pocketagent.app.data.remote.ToolDefinitionDto
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

enum class ToolCategory {
    UTILITY,
    DEVICE,
    /** 用户自定义 HTTP 工具 */
    CUSTOM,
    /** 远端 MCP 服务器提供的工具 */
    MCP
}

/** 工具执行结果：纯文本，或附带一张可渲染卡片。 */
sealed class ToolResult {
    data class Text(val text: String) : ToolResult()
    data class Rich(val text: String, val card: CardPayload) : ToolResult()
}

interface AgentTool {
    val name: String
    val description: String
    val category: ToolCategory
    val parametersSchema: JsonObject
    suspend fun execute(args: JsonObject): String

    /** 需要回传卡片的工具重写此方法。 */
    suspend fun executeRich(args: JsonObject): ToolResult = ToolResult.Text(execute(args))

    fun toDefinitionDto(): ToolDefinitionDto = ToolDefinitionDto(
        type = "function",
        function = FunctionDefinitionDto(
            name = name,
            description = description,
            parameters = parametersSchema
        )
    )
}

fun JsonObject.stringArg(key: String): String? =
    (this[key] as? JsonPrimitive)?.content

fun JsonObject.intArg(key: String): Int? =
    (this[key] as? JsonPrimitive)?.content?.toIntOrNull()

fun JsonObject.longArg(key: String): Long? =
    (this[key] as? JsonPrimitive)?.content?.let {
        it.toLongOrNull() ?: it.toDoubleOrNull()?.toLong()
    }

fun JsonObject.floatArg(key: String): Float? =
    (this[key] as? JsonPrimitive)?.content?.toFloatOrNull()

fun JsonObject.doubleArg(key: String): Double? =
    (this[key] as? JsonPrimitive)?.content?.toDoubleOrNull()

fun JsonObject.boolArg(key: String): Boolean? =
    (this[key] as? JsonPrimitive)?.content?.let {
        it.equals("true", ignoreCase = true) || it == "1"
    }

fun schemaObject(
    required: List<String> = emptyList(),
    block: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit
): JsonObject = buildJsonObject {
    put("type", "object")
    putJsonObject("properties", block)
    if (required.isNotEmpty()) {
        put("required", buildJsonArray { required.forEach { add(JsonPrimitive(it)) } })
    }
}

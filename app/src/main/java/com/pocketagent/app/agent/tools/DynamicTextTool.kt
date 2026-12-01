package com.pocketagent.app.agent.tools

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** 运行时动态提示词工具：内容由调用方在注册时提供。 */
class DynamicTextTool(
    override val name: String,
    override val description: String,
    private val toolCategory: ToolCategory = ToolCategory.UTILITY,
    private val provider: suspend () -> String
) : AgentTool {

    override val category: ToolCategory = toolCategory

    override val parametersSchema: JsonObject = schemaObject() {}

    override suspend fun execute(args: JsonObject): String = provider()
}

/** 单个 MCP 服务器的运行时状态。 */
data class McpServerStatus(
    val serverId: Long,
    val name: String,
    val endpoint: String,
    val connected: Boolean,
    val toolCount: Int = 0,
    val toolNames: List<String> = emptyList(),
    val error: String? = null
) {
    fun describe(): String = buildString {
        append("$name（$endpoint）：")
        if (connected) {
            append("已连接，${toolCount} 个工具")
            if (toolNames.isNotEmpty()) append("（${toolNames.take(8).joinToString("、")}）")
        } else {
            append("连接失败 —— ${error ?: "未知原因"}")
        }
    }
}

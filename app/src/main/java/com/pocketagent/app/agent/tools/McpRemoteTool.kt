package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.local.McpServerEntity
import com.pocketagent.app.mcp.McpClient
import com.pocketagent.app.mcp.McpResult
import com.pocketagent.app.mcp.McpToolInfo
import kotlinx.serialization.json.JsonObject

/**
 * 把远端 MCP 工具包装成本地 AgentTool。
 */
class McpRemoteTool(
    private val server: McpServerEntity,
    private val info: McpToolInfo,
    private val client: McpClient
) : AgentTool {

    override val name: String = info.qualifiedName(server.name)
    override val description: String = buildString {
        append("[MCP·${server.name}] ")
        append(info.description.ifBlank { info.name })
    }
    override val category = ToolCategory.MCP
    override val parametersSchema: JsonObject = info.inputSchema

    override suspend fun execute(args: JsonObject): String =
        when (val result = client.callTool(server, info.name, args.toString())) {
            is McpResult.Ok -> result.payload
            is McpResult.Err -> result.message
        }
}

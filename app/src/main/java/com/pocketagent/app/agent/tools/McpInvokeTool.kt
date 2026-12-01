package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.local.McpServerEntity
import com.pocketagent.app.mcp.McpClient
import com.pocketagent.app.mcp.McpResult
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * MCP 通用调用入口：模型在不确定具体工具名、或需要动态探索时使用。
 * 会先列出该服务器全部工具，再按名称调用。
 */
class McpInvokeTool(
    private val server: McpServerEntity,
    private val client: McpClient
) : AgentTool {

    override val name: String =
        "mcp_${server.name.lowercase().replace(Regex("[^a-z0-9]"), "_")}_invoke"

    override val description: String = buildString {
        append("[MCP·${server.name}] ")
        append("调用该服务器上的任意工具。先传 tool 为工具名、arguments 为参数对象；")
        append("若不确定工具名，把 tool 留空即可返回该服务器的可用工具清单。")
    }

    override val category = ToolCategory.MCP

    override val parametersSchema: JsonObject = schemaObject(required = listOf()) {
        putJsonObject("tool") {
            put("type", "string")
            put("description", "要调用的工具名（留空则返回工具清单）")
        }
        putJsonObject("arguments") {
            put("type", "object")
            put("description", "传给该工具的参数对象")
        }
    }

    override suspend fun execute(args: JsonObject): String {
        val tools = client.listTools(server).getOrElse {
            return "无法获取 ${server.name} 的工具清单: ${it.message}"
        }

        val requested = (args["tool"] as? JsonPrimitive)?.content?.trim().orEmpty()
        if (requested.isBlank()) {
            if (tools.isEmpty()) return "${server.name} 没有提供任何工具"
            return buildString {
                append("${server.name} 可用工具（共 ${tools.size} 个）：\n")
                tools.forEach { t ->
                    append("- ${t.name}")
                    if (t.description.isNotBlank()) append("：${t.description.take(120)}")
                    append("\n")
                }
                append("\n请再次调用本工具，并把 tool 填为上面某个名称。")
            }
        }

        val target = tools.firstOrNull { it.name.equals(requested, ignoreCase = true) }
            ?: return "该服务器没有名为 \"$requested\" 的工具。可用：${
                tools.joinToString("、") { it.name }
            }"

        val argObj = args["arguments"] as? JsonObject ?: JsonObject(emptyMap())
        return when (val r = client.callTool(server, target.name, argObj.toString())) {
            is McpResult.Ok -> r.payload
            is McpResult.Err -> r.message
        }
    }
}

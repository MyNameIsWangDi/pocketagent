package com.pocketagent.app.agent.tools

import android.content.Context
import com.pocketagent.app.data.local.CustomToolEntity
import com.pocketagent.app.data.remote.ToolDefinitionDto
import com.pocketagent.app.data.repository.AgentRepository
import com.pocketagent.app.data.repository.CustomModuleRepository
import com.pocketagent.app.data.repository.FeatureRepository
import com.pocketagent.app.data.repository.MiniAppRepository
import com.pocketagent.app.data.repository.ReminderRepository
import com.pocketagent.app.data.repository.ShortcutRepository
import com.pocketagent.app.data.repository.TripRepository
import com.pocketagent.app.mcp.McpClient
import com.pocketagent.app.mcp.McpToolInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.util.concurrent.ConcurrentHashMap

data class ToolExecution(
    val result: ToolResult,
    val toolName: String
)

/** MCP 探测结果缓存：避免每次对话都重新握手。 */
data class McpToolCacheEntry(
    val tools: List<McpToolInfo>,
    val fetchedAt: Long = System.currentTimeMillis()
)

class ToolRegistry(
    private val context: Context,
    private val repository: AgentRepository,
    private val features: FeatureRepository,
    private val trips: TripRepository,
    private val modules: CustomModuleRepository,
    private val reminders: ReminderRepository,
    private val shortcuts: ShortcutRepository,
    private val miniApps: MiniAppRepository,
    private val goals: com.pocketagent.app.data.repository.GoalRepository,
    private val mcpClient: McpClient = McpClient()
) {
    private val json = Json { ignoreUnknownKeys = true }

    private companion object {
        /** 单次请求最多暴露的 MCP 工具数量，避免工具过多导致模型忽略。 */
        const val MAX_MCP_TOOL_DEFS = 40
    }

    private val builtInTools: List<AgentTool> = listOf(
        GetCurrentTimeTool(),
        CalculateTool(),
        WebSearchTool(),
        WebFetchTool(),
        NotesManageTool(repository),
        LedgerTool(features),
        TripPlanTool(trips),
        CustomModuleTool(modules),
        MiniAppTool(miniApps),
        GoalTool(goals),
        ReminderTool(reminders),
        ShowCardTool(),
        ShortcutTool(shortcuts),
        DeviceOpenAppTool(context),
        DeviceGetScreenTool(),
        DeviceTapTool(context),
        DeviceInputTextTool(),
        DeviceSwipeTool(),
        DeviceGlobalActionTool()
    )

    private suspend fun customTools(): List<AgentTool> =
        runCatching { features.getEnabledCustomTools().map { CustomHttpTool(it) } }
            .getOrDefault(emptyList())

    // ------------------------------------------------------------------- MCP

    private val mcpCache = ConcurrentHashMap<Long, McpToolCacheEntry>()

    /** 记录每个 MCP 服务器最近一次的连接状态，供提示词与 mcp_status 使用。 */
    private val mcpStatusMap = ConcurrentHashMap<Long, McpServerStatus>()

    fun mcpStatuses(): List<McpServerStatus> = mcpStatusMap.values.sortedBy { it.name }

    /** 强制刷新某个 MCP 服务器的工具列表。 */
    suspend fun refreshMcpTools(serverId: Long): Result<List<McpToolInfo>> {
        val server = features.getMcpServer(serverId)
            ?: return Result.failure(IllegalStateException("MCP 服务器不存在"))
        return mcpClient.listTools(server)
            .onSuccess { tools ->
                mcpCache[serverId] = McpToolCacheEntry(tools)
                mcpStatusMap[serverId] = McpServerStatus(
                    serverId = serverId,
                    name = server.name,
                    endpoint = server.endpoint,
                    connected = true,
                    toolCount = tools.size,
                    toolNames = tools.map { it.name }
                )
            }
            .onFailure { err ->
                mcpStatusMap[serverId] = McpServerStatus(
                    serverId = serverId,
                    name = server.name,
                    endpoint = server.endpoint,
                    connected = false,
                    error = err.message
                )
            }
    }

    /** 预热所有已启用 MCP 服务器的工具清单，使首轮对话即可直接调用。 */
    suspend fun warmupMcpTools(): Int = withContext(Dispatchers.IO) {
        runCatching {
            features.getEnabledMcpServers().sumOf { server ->
                runCatching { mcpToolsFor(server).size }.getOrDefault(0)
            }
        }.getOrDefault(0)
    }

    fun invalidateMcpCache(serverId: Long) {
        mcpCache.remove(serverId)
    }

    private suspend fun mcpToolsFor(server: com.pocketagent.app.data.local.McpServerEntity): List<AgentTool> {
        val cached = mcpCache[server.id]
        val tools = if (cached != null && !serverIsStale(server.id)) {
            cached.tools
        } else {
            val result = mcpClient.listTools(server)
            result.fold(
                onSuccess = { fetched ->
                    mcpCache[server.id] = McpToolCacheEntry(fetched)
                    mcpStatusMap[server.id] = McpServerStatus(
                        serverId = server.id,
                        name = server.name,
                        endpoint = server.endpoint,
                        connected = true,
                        toolCount = fetched.size,
                        toolNames = fetched.map { it.name }
                    )
                },
                onFailure = { err ->
                    // 关键：失败也要记录，让提示词与模型知道这台服务器没连上
                    mcpStatusMap[server.id] = McpServerStatus(
                        serverId = server.id,
                        name = server.name,
                        endpoint = server.endpoint,
                        connected = false,
                        error = err.message
                    )
                }
            )
            result.getOrNull().orEmpty()
        }
        val direct = tools
            .filter { mcpValidToolName(it.name) }
            .filter { it.name.length <= 48 }
            .map { McpRemoteTool(server, it, mcpClient) }
        // 每个服务器都附一个通用 invoke 入口：模型可先列清单再调用，避免工具过多时选错
        return direct + McpInvokeTool(server, mcpClient)
    }

    private fun serverIsStale(serverId: Long): Boolean = false

    private fun mcpValidToolName(name: String): Boolean =
        name.isNotBlank() && name.length <= 64

    // ------------------------------------------------------------ definitions

    suspend fun getDefinitions(
        enableUtility: Boolean,
        enableDevice: Boolean,
        enableCustom: Boolean = true,
        enableMcp: Boolean = true
    ): List<ToolDefinitionDto> {
        val builtIn = builtInTools
            .filter { tool ->
                when (tool.category) {
                    ToolCategory.UTILITY -> enableUtility
                    ToolCategory.DEVICE -> enableDevice
                    ToolCategory.CUSTOM -> enableCustom
                    ToolCategory.MCP -> enableMcp
                }
            }
            .map { it.toDefinitionDto() }

        val custom = if (enableCustom) {
            customTools()
                .filter { t -> builtInTools.none { it.name == t.name } }
                .map { it.toDefinitionDto() }
        } else {
            emptyList()
        }

        val mcp = if (enableMcp) {
            val mcpTools: List<AgentTool> = withContext(Dispatchers.IO) {
                runCatching {
                    val result = mutableListOf<AgentTool>()
                    features.getEnabledMcpServers().forEach { server ->
                        runCatching { mcpToolsFor(server) }
                            .getOrDefault(emptyList())
                            .let { result.addAll(it) }
                    }
                    result
                }.getOrDefault(emptyList())
            }
            val taken = (builtInTools.map { it.name } + custom.map { it.function.name }).toSet()

            // 模型单次调用能稳定处理的工具数量有限：每个 MCP 服务器优先保留 invoke 入口，
            // 其余直接工具按总额截断，避免请求体过大导致模型忽略工具。
            val definitions = mcpTools
                .sortedByDescending { it.name.endsWith("_invoke") }
                .filter { it.name !in taken }
                .distinctBy { it.name }
                .take(MAX_MCP_TOOL_DEFS)
                .map { it.toDefinitionDto() }

            // 附带 mcp_status 自查工具：模型可随时确认哪些 MCP 连上了、哪些需要重新授权
            definitions + statusTool().toDefinitionDto()
        } else {
            emptyList()
        }

        return builtIn + custom + mcp
    }

    /** 让模型自查 MCP 连接状态的工具。 */
    private fun statusTool(): AgentTool = DynamicTextTool(
        name = "mcp_status",
        description = "查看已安装 MCP 服务器的连接状态。若用户提到某服务（如 Notion、GitHub）而你找不到其工具，" +
            "先调用本工具确认它是未授权还是连接失败，再如实告知用户需要重新授权。",
        toolCategory = ToolCategory.MCP
    ) {
        val statuses = mcpStatuses()
        if (statuses.isEmpty()) {
            "当前没有已启用的 MCP 服务器。用户需要在「MCP 工具」页安装并完成授权。"
        } else {
            buildString {
                append("MCP 服务器状态：\n")
                statuses.forEach { append("- ${it.describe()}\n") }
                val broken = statuses.filter { !it.connected }
                if (broken.isNotEmpty()) {
                    append("\n以下服务器未连接，需要用户到「MCP 工具 → 已安装」点「重新授权」：")
                    append(broken.joinToString("、") { it.name })
                }
            }
        }
    }

    suspend fun customToolNames(): List<String> = customTools().map { it.name }

    suspend fun execute(name: String, argumentsJson: String): ToolExecution {
        val tool = builtInTools.firstOrNull { it.name == name }
            ?: customTools().firstOrNull { it.name == name }
            ?: if (name == "mcp_status") statusTool() else null
            ?: run {
                // MCP 工具以 mcp_<server>_<tool> 命名，按前缀逐个服务器匹配
                withContext(Dispatchers.IO) {
                    var found: AgentTool? = null
                    for (server in features.getEnabledMcpServers()) {
                        val match = runCatching {
                            mcpToolsFor(server).firstOrNull { it.name == name }
                        }.getOrNull()
                        if (match != null) {
                            found = match
                            break
                        }
                    }
                    found
                }
            }

        if (tool == null) {
            return ToolExecution(ToolResult.Text("错误: 未知工具 \"$name\""), name)
        }

        val args: JsonObject = runCatching {
            if (argumentsJson.isBlank()) JsonObject(emptyMap())
            else json.parseToJsonElement(argumentsJson).jsonObject
        }.getOrElse {
            return ToolExecution(ToolResult.Text("参数 JSON 解析失败: ${it.message}"), name)
        }

        val result = runCatching { tool.executeRich(args) }.getOrElse {
            ToolResult.Text("工具执行异常 ($name): ${it.message}")
        }
        return ToolExecution(result, name)
    }
}

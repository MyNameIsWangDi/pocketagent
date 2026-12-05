package com.pocketagent.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pocketagent.app.PocketAgentApp
import com.pocketagent.app.accessibility.AgentAccessibilityService
import com.pocketagent.app.agent.AgentActionBus
import com.pocketagent.app.agent.AgentRunService
import com.pocketagent.app.agent.AgentRunState
import kotlinx.coroutines.flow.map
import com.pocketagent.app.data.local.AgentRoleEntity
import com.pocketagent.app.data.local.ConversationEntity
import com.pocketagent.app.data.local.CustomToolEntity
import com.pocketagent.app.data.local.McpOAuthTokenEntity
import com.pocketagent.app.data.local.McpServerEntity
import com.pocketagent.app.data.local.MessageEntity
import com.pocketagent.app.data.local.MiniAppEntity
import com.pocketagent.app.data.local.QuotaSettingEntity
import com.pocketagent.app.data.local.UsageRecordEntity
import com.pocketagent.app.data.model.ApiProfile
import com.pocketagent.app.data.model.AgentPersona
import com.pocketagent.app.data.model.DefaultVoiceApiConfig
import com.pocketagent.app.data.model.VoiceConfig
import com.pocketagent.app.data.repository.UsageOverview
import com.pocketagent.app.mcp.McpOAuth
import com.pocketagent.app.mcp.McpOAuthDiscovery
import com.pocketagent.app.mcp.McpRegistryClient
import com.pocketagent.app.ui.theme.ThemeMode
import com.pocketagent.app.ui.theme.ThemePreference
import kotlinx.serialization.json.jsonObject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class ConnectionUiState(    val isTesting: Boolean = false,
    val testMessage: String? = null,
    val isSuccess: Boolean = false,
    val isFetchingModels: Boolean = false,
    val fetchedModels: List<String> = emptyList(),
    val latencyMs: Long? = null,
    val lastTestedAt: Long? = null
)

/** 小程序运行状态。 */
data class MiniAppViewState(
    val appId: Long = 0,
    val loading: Boolean = false,
    val node: com.pocketagent.app.data.model.UiNode? = null,
    /** 保存的状态 JSON（对象/数组皆可），下次渲染原样交回脚本 */
    val stateMap: Map<String, String> = emptyMap(),
    val stateJson: String? = null,
    val error: String? = null,
    /** 出错时正在执行的动作（首屏为空），修复时可一并交给 AI */
    val failedAction: String = "",
    /** 出错时携带的 payload */
    val failedPayload: String = "",
    /** 网页小程序的持久化数据快照（JSON），用于 WebView 数据被清后恢复 */
    val webSnapshot: String? = null,
    val logs: List<String> = emptyList()
)

/** 运行状态仪表盘（API / 无障碍 / 模型 / 工具）。 */data class DashboardState(
    val apiConfigured: Boolean = false,
    val apiReachable: Boolean? = null,
    val healthChecking: Boolean = false,
    val healthMessage: String? = null,
    val latencyMs: Long? = null,
    val lastCheckedAt: Long? = null,
    val checkedAt: Long = System.currentTimeMillis(),
    val accessibilityConnected: Boolean = false,
    val providerName: String = "未配置",
    val modelName: String = "未配置",
    val toolCount: Int = 0
)

/** MCP 服务器探测状态。 */
data class McpProbeState(
    val serverId: Long = 0,
    val loading: Boolean = false,
    val success: Boolean? = null,
    val toolNames: List<String> = emptyList(),
    val message: String? = null
)

/** MCP OAuth 授权状态。 */
data class McpAuthState(
    val serverId: Long = 0,
    val waiting: Boolean = false,
    val status: String? = null,
    val inAppAuthUrl: String? = null,
    val serverName: String = ""
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as PocketAgentApp
    private val repository = app.repository
    private val features = app.featureRepository
    private val openAiClient = app.openAiClient
    private val toolRegistry = app.toolRegistry
    private val mcpClient = app.mcpClient
    private val usageRepository = app.usageRepository
    private val registryClient = app.mcpRegistryClient
    private val miniAppRepository = app.miniAppRepository
    private val goalRepository = app.goalRepository
    private val hookRepository = app.hookRepository
    private val orchestrator = app.orchestrator
    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

    val profiles: StateFlow<List<ApiProfile>> = repository.observeProfiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val roles: StateFlow<List<AgentRoleEntity>> = repository.observeRoles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val conversations: StateFlow<List<ConversationEntity>> = repository.observeConversations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customTools: StateFlow<List<CustomToolEntity>> = features.observeCustomTools()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun saveCustomTool(tool: CustomToolEntity) {
        viewModelScope.launch {
            features.saveCustomTool(tool)
            _uiNotice.value = "自定义工具「${tool.name}」已保存"
        }
    }

    fun deleteCustomTool(id: Long) {
        viewModelScope.launch { features.deleteCustomTool(id) }
    }

    suspend fun testCustomTool(tool: CustomToolEntity, argsJson: String): String {
        val args = runCatching {
            json.parseToJsonElement(argsJson.ifBlank { "{}" }).jsonObject
        }.getOrElse { return "参数 JSON 无效: ${it.message}" }
        return com.pocketagent.app.agent.tools.CustomHttpTool(tool).execute(args)
    }

    private val _activeConversationId = MutableStateFlow<Long?>(null)
    val activeConversationId: StateFlow<Long?> = _activeConversationId.asStateFlow()

    /** 所有对话的运行状态（按 conversationId 索引）。 */
    val runStates: StateFlow<Map<Long, AgentRunState>> = orchestrator.runStates

    /** 当前对话的运行状态。切对话时自动切换，看到的是各自独立的进度。 */
    val runState: StateFlow<AgentRunState> = _activeConversationId
        .flatMapLatest { id ->
            orchestrator.runStates.map { states ->
                (id?.let { states[it] } ?: AgentRunState()).copy(activeConversationId = id)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AgentRunState())

    /** 有任务在跑的对话 id 集合，供侧栏徽标使用。 */
    val runningConversationIds: StateFlow<Set<Long>> = orchestrator.runStates
        .map { states -> states.filterValues { it.isRunning }.keys.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val accessibilityConnected: StateFlow<Boolean> = AgentAccessibilityService.isConnected


    val activeConversation: StateFlow<ConversationEntity?> = _activeConversationId
        .flatMapLatest { id ->
            if (id == null) flowOf(null) else repository.observeConversation(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeMessages: StateFlow<List<MessageEntity>> = _activeConversationId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.observeMessages(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeProfile: StateFlow<ApiProfile?> = combine(activeConversation, profiles) { conv, list ->
        val pid = conv?.profileId
        list.firstOrNull { it.id == pid } ?: list.firstOrNull { it.isDefault } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeRole: StateFlow<AgentRoleEntity?> = combine(activeConversation, roles) { conv, list ->
        val rid = conv?.roleId
        list.firstOrNull { it.id == rid } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _connectionState = MutableStateFlow(ConnectionUiState())
    val connectionState: StateFlow<ConnectionUiState> = _connectionState.asStateFlow()

    /** 响应速度档位：TURBO=极速 / FAST=快速 / EXPERT=专家。 */
    enum class SpeedMode(val label: String, val badge: String? = null) {
        TURBO("极速", "快速直答"),
        FAST("快速"),
        EXPERT("专家", "工作任务")
    }

    private val _speedMode = MutableStateFlow(SpeedMode.FAST)
    val speedMode: StateFlow<SpeedMode> = _speedMode.asStateFlow()

    /** 兼容旧调用：false=非专家，true=专家（更多推理步数 + 任务规划提示）。 */
    val expertMode: StateFlow<Boolean> = _speedMode
        .map { it == SpeedMode.EXPERT }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun setSpeedMode(mode: SpeedMode) {
        _speedMode.value = mode
    }

    fun setExpertMode(on: Boolean) {
        _speedMode.value = if (on) SpeedMode.EXPERT else SpeedMode.FAST
    }

    /** 专家模式下是否允许自动执行手机操控（默认关闭，避免误操作）。 */
    private val _expertAllowDevice = MutableStateFlow(false)
    val expertAllowDevice: StateFlow<Boolean> = _expertAllowDevice.asStateFlow()

    fun setExpertAllowDevice(on: Boolean) {
        _expertAllowDevice.value = on
    }

    /** 专家模式的单轮最大推理步数（12 / 24 / 48）。 */
    private val _expertMaxSteps = MutableStateFlow(24)
    val expertMaxSteps: StateFlow<Int> = _expertMaxSteps.asStateFlow()

    fun setExpertMaxSteps(steps: Int) {
        _expertMaxSteps.value = steps.coerceIn(6, 60)
    }

    /**
     * 计划模式：三态。
     *  - AUTO   自动判断（默认）：代码检测多步任务，必要时提醒模型用 goal
     *  - ALWAYS 强制开启：每轮都要求先 set_plan
     *  - OFF    关闭：不鼓励用计划，纯对话/单步
     */
    enum class PlanMode(val label: String) {
        AUTO("自动"),
        ALWAYS("总是"),
        OFF("关闭")
    }

    private val _planMode = MutableStateFlow(PlanMode.AUTO)
    val planMode: StateFlow<PlanMode> = _planMode.asStateFlow()

    fun setPlanMode(mode: PlanMode) {
        _planMode.value = mode
    }

    /** 用户手动发起"按计划执行"：新建计划并立刻让 AI 拆解。 */
    fun startPlanMode(text: String) {
        if (text.isBlank()) {
            _uiNotice.value = "先说说你想完成什么，我来拆成计划"
            return
        }
        _planMode.value = PlanMode.ALWAYS
        sendMessage(text)
    }

    private val _uiNotice = MutableStateFlow<String?>(null)
    val uiNotice: StateFlow<String?> = _uiNotice.asStateFlow()

    private val _themeMode = MutableStateFlow(ThemePreference.load(application))
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        ThemePreference.save(getApplication(), mode)
    }

    /** 设置页「运行状态仪表盘」数据（参考 droidrun-portal 的连接状态面板）。 */
    private val _dashboardState = MutableStateFlow(
        DashboardState()
    )
    val dashboardState: StateFlow<DashboardState> = _dashboardState.asStateFlow()

    fun refreshDashboard(profile: ApiProfile?) {
        _dashboardState.value = _dashboardState.value.copy(
            apiConfigured = profile != null &&
                profile.apiKey.isNotBlank() &&
                profile.baseUrl.isNotBlank() &&
                profile.model.isNotBlank(),
            modelName = profile?.model ?: "未配置",
            providerName = profile?.name ?: "未配置",
            accessibilityConnected = AgentAccessibilityService.isConnected.value,
            toolCount = if (profile?.supportsToolCalling == true) 11 else 0,
            checkedAt = System.currentTimeMillis()
        )
    }

    fun checkApiHealth(profile: ApiProfile?) {
        if (profile == null) {
            _dashboardState.value = _dashboardState.value.copy(apiReachable = false)
            return
        }
        viewModelScope.launch {
            _dashboardState.value = _dashboardState.value.copy(healthChecking = true)
            val startedAt = System.currentTimeMillis()
            val result = openAiClient.testConnection(profile)
            val elapsed = System.currentTimeMillis() - startedAt
            _dashboardState.value = _dashboardState.value.copy(
                healthChecking = false,
                apiReachable = result.isSuccess,
                latencyMs = elapsed,
                lastCheckedAt = System.currentTimeMillis(),
                healthMessage = result.exceptionOrNull()?.message
            )
        }
    }

    init {
        viewModelScope.launch {
            // 首帧就会跑：数据库第一次建表/读表万一失败，不能把整个进程带崩
            runCatching {
                val convs = repository.observeConversations().first()
                if (_activeConversationId.value == null) {
                    if (convs.isNotEmpty()) {
                        _activeConversationId.value = convs.first().id
                    } else {
                        val id = repository.createConversation()
                        _activeConversationId.value = id
                    }
                }
            }.onFailure {
                android.util.Log.e("MainViewModel", "init conversation failed", it)
            }
        }
    }

    override fun onCleared() {
        voiceManager.release()
        super.onCleared()
    }

    fun clearNotice() {
        _uiNotice.value = null
    }

    fun selectConversation(id: Long) {
        _activeConversationId.value = id
    }

    fun createNewConversation(roleId: Long? = null) {
        viewModelScope.launch {
            val role = roleId?.let { repository.getRoleById(it) } ?: roles.value.firstOrNull()
            val id = repository.createConversation(
                title = "新对话",
                profileId = activeProfile.value?.id,
                role = role
            )
            _activeConversationId.value = id
        }
    }

    fun toggleConversationPin(id: Long, pinned: Boolean) {
        viewModelScope.launch { repository.setConversationPinned(id, pinned) }
    }

    fun deleteConversation(id: Long) {        viewModelScope.launch {
            repository.deleteConversation(id)
            if (_activeConversationId.value == id) {
                val remaining = conversations.value.filter { it.id != id }
                _activeConversationId.value = remaining.firstOrNull()?.id ?: repository.createConversation()
            }
        }
    }

    fun clearCurrentConversation() {
        val convId = _activeConversationId.value ?: return
        viewModelScope.launch {
            repository.clearConversationMessages(convId)
        }
    }

    /**
     * 在模型卡片里切换模型：有多份 API 配置时切换配置，
     * 只有一份时直接改这条配置的模型名，并立刻生效。
     */
    fun selectModel(modelName: String) {
        val name = modelName.trim()
        if (name.isBlank()) return
        val list = profiles.value
        val current = activeProfile.value
        val target = list.firstOrNull { it.model.equals(name, ignoreCase = true) }
        if (target != null && target.id != current?.id) {
            val conv = activeConversation.value
            if (conv != null) {
                viewModelScope.launch { repository.updateConversation(conv.copy(profileId = target.id)) }
            } else if (current == null) {
                _uiNotice.value = "已切换到 ${target.model}"
            }
            return
        }
        if (current == null) return
        if (current.model.equals(name, ignoreCase = true)) return
        viewModelScope.launch {
            repository.saveProfile(current.copy(model = name))
            _uiNotice.value = "模型已切换为 $name"
        }
    }

    fun switchConversationProfile(profileId: Long) {
        val conv = activeConversation.value ?: return
        viewModelScope.launch {
            repository.updateConversation(conv.copy(profileId = profileId))
        }
    }

    fun switchConversationRole(role: AgentRoleEntity) {
        val conv = activeConversation.value ?: return
        viewModelScope.launch {
            repository.updateConversation(
                conv.copy(
                    roleId = role.id,
                    enableUtilityTools = role.enableUtilityTools,
                    enableDeviceTools = role.enableDeviceTools,
                    enableCustomTools = role.enableCustomTools,
                    enableMcpTools = role.enableMcpTools
                )
            )
        }
    }

    fun toggleUtilityTools(enabled: Boolean) {
        val conv = activeConversation.value ?: return
        viewModelScope.launch {
            repository.updateConversation(conv.copy(enableUtilityTools = enabled))
        }
    }

    fun toggleDeviceTools(enabled: Boolean) {
        val conv = activeConversation.value ?: return
        viewModelScope.launch {
            repository.updateConversation(conv.copy(enableDeviceTools = enabled))
        }
    }

    fun toggleCustomTools(enabled: Boolean) {
        val conv = activeConversation.value ?: return
        viewModelScope.launch {
            repository.updateConversation(conv.copy(enableCustomTools = enabled))
        }
    }

    fun toggleMcpTools(enabled: Boolean) {
        val conv = activeConversation.value ?: return
        viewModelScope.launch {
            repository.updateConversation(conv.copy(enableMcpTools = enabled))
        }
    }

    // ------------------------------------------------------------------ 用量

    private val _usageOverview = MutableStateFlow(UsageOverview())
    val usageOverview: StateFlow<UsageOverview> = _usageOverview.asStateFlow()

    val usageRecords: StateFlow<List<UsageRecordEntity>> = usageRepository.observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val quotas: StateFlow<List<QuotaSettingEntity>> = usageRepository.observeQuotas()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun refreshUsage() {
        viewModelScope.launch { _usageOverview.value = usageRepository.overview() }
    }

    fun clearUsageRecords() {
        viewModelScope.launch {
            usageRepository.clearAll()
            _usageOverview.value = usageRepository.overview()
        }
    }

    fun saveQuota(setting: QuotaSettingEntity) {
        viewModelScope.launch {
            usageRepository.saveQuota(setting)
            _uiNotice.value = "额度信息已保存"
        }
    }

    // ------------------------------------------------------------------ MCP

    val mcpServers: StateFlow<List<McpServerEntity>> = features.observeMcpServers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _mcpCatalog = MutableStateFlow(McpRegistryClient.RegistryState())
    val mcpCatalog: StateFlow<McpRegistryClient.RegistryState> = _mcpCatalog.asStateFlow()

    private val _mcpAuthState = MutableStateFlow(McpAuthState())
    val mcpAuthState: StateFlow<McpAuthState> = _mcpAuthState.asStateFlow()

    private var pendingOAuthServerId: Long = 0

    companion object {
        private const val PROBE_TIMEOUT_MS = 25_000L
    }
    /** 加载可下载的 MCP 目录（无需配置 AI）。 */
    fun refreshMcpCatalog() {
        if (_mcpCatalog.value.loading) return
        _mcpCatalog.value = _mcpCatalog.value.copy(loading = true, error = null)
        viewModelScope.launch {
            _mcpCatalog.value = registryClient.fetch()
        }
    }

    fun resetMcpAuth() {
        _mcpAuthState.value = McpAuthState()
    }

    /** 记录进行中的授权服务器，跨进程重建也能恢复。 */
    private fun persistPendingOAuthServer(serverId: Long) {
        pendingOAuthServerId = serverId
        getApplication<android.app.Application>()
            .getSharedPreferences("pocket_agent_prefs", android.content.Context.MODE_PRIVATE)
            .edit()
            .putLong("pending_oauth_server_id", serverId)
            .apply()
    }

    private fun readPendingOAuthServer(): Long {
        if (pendingOAuthServerId != 0L) return pendingOAuthServerId
        val saved = getApplication<android.app.Application>()
            .getSharedPreferences("pocket_agent_prefs", android.content.Context.MODE_PRIVATE)
            .getLong("pending_oauth_server_id", 0L)
        pendingOAuthServerId = saved
        return saved
    }

    /** 一键连接：自动发现 OAuth、注册客户端并在 App 内 Web 卡片/弹窗完成授权。 */
    fun connectMcpWithOAuth(
        name: String,
        endpoint: String,
        catalogId: String?,
        note: String = ""
    ) {
        viewModelScope.launch {
            _mcpAuthState.value = McpAuthState(status = "正在发现授权服务器...", serverName = name.trim())
            val existing = catalogId?.let { features.findMcpByCatalogId(it) }
            val base = McpServerEntity(
                id = existing?.id ?: 0,
                name = name.trim(),
                endpoint = endpoint.trim(),
                headersJson = "{}",
                transport = "http",
                enabled = true,
                catalogId = catalogId,
                note = note,
                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                authType = "oauth",
                oauthClientId = existing?.oauthClientId.orEmpty(),
                oauthClientSecret = existing?.oauthClientSecret.orEmpty(),
                oauthScopes = existing?.oauthScopes.orEmpty(),
                oauthRedirectUri = McpOAuth.REDIRECT_URI
            )

            val discovered = McpOAuthDiscovery.discover(base)
            discovered.fold(
                onSuccess = { server ->
                    val id = features.saveMcpServer(server)
                    pendingOAuthServerId = id
                    persistPendingOAuthServer(id)
                    _mcpAuthState.value = McpAuthState(
                        serverId = id,
                        status = "正在准备授权页...",
                        serverName = server.name
                    )
                    val request = McpOAuth.buildAuthRequest(getApplication(), server.copy(id = id))
                    if (request == null) {
                        _mcpAuthState.value = McpAuthState(
                            serverId = id,
                            status = "自动发现失败：缺少授权端点",
                            serverName = server.name
                        )
                        return@fold
                    }
                    _mcpAuthState.value = McpAuthState(
                        serverId = id,
                        waiting = true,
                        status = "请在应用内登录并同意授权，完成后会自动连接",
                        inAppAuthUrl = request.url,
                        serverName = server.name
                    )
                },
                onFailure = { err ->
                    // 发现失败时退回令牌方式，仍保存服务器
                    val id = features.saveMcpServer(base.copy(authType = "token"))
                    _mcpAuthState.value = McpAuthState(
                        serverId = id,
                        status = "自动授权不可用（${err.message}），请改用令牌方式",
                        serverName = base.name
                    )
                }
            )
        }
    }

    /** 备选：外部浏览器打开当前授权链接。 */
    fun openExternalMcpOAuth(url: String) {
        if (!McpOAuth.launchAuth(getApplication(), url)) {
            _uiNotice.value = "无法打开外部浏览器"
        }
    }

    /** 发起 OAuth 应用内授权（对已安装服务器重新授权）。 */
    fun startMcpOAuthForServer(serverId: Long) {
        viewModelScope.launch { launchOAuthInternal(serverId) }
    }

    /** 重新自动发现并授权（配置缺失时修复）。 */
    fun reauthorizeMcp(serverId: Long) {
        viewModelScope.launch {
            val server = features.getMcpServer(serverId) ?: return@launch
            _mcpAuthState.value = McpAuthState(
                serverId = serverId,
                status = "正在发现授权服务器...",
                serverName = server.name
            )
            McpOAuthDiscovery.discover(server).fold(
                onSuccess = { refreshed ->
                    features.saveMcpServer(refreshed.copy(id = serverId))
                    launchOAuthInternal(serverId)
                },
                onFailure = { err ->
                    _mcpAuthState.value = McpAuthState(
                        serverId = serverId,
                        status = "自动授权不可用：${err.message}",
                        serverName = server.name
                    )
                }
            )
        }
    }

    private suspend fun launchOAuthInternal(serverId: Long) {
        val server = features.getMcpServer(serverId)
        if (server == null) {
            _uiNotice.value = "MCP 服务器不存在"
            return
        }
        val request = McpOAuth.buildAuthRequest(getApplication(), server)
        if (request == null) {
            _mcpAuthState.value = McpAuthState(
                serverId = serverId,
                status = "请先填写 OAuth Client ID 与授权端点",
                serverName = server.name
            )
            return
        }
        pendingOAuthServerId = serverId
        persistPendingOAuthServer(serverId)
        _mcpAuthState.value = McpAuthState(
            serverId = serverId,
            status = "请在应用内登录并同意授权，完成后会自动连接",
            waiting = true,
            inAppAuthUrl = request.url,
            serverName = server.name
        )
    }

    /** 处理 pocketagent://mcp/oauth 回调（支持 App 内 Web 卡片拦截或外部浏览器 DeepLink）。 */
    fun handleMcpOAuthCallback(uri: android.net.Uri, explicitServerId: Long? = null) {
        viewModelScope.launch {
            val serverId = explicitServerId?.takeIf { it > 0L }
                ?: readPendingOAuthServer().takeIf { it > 0L }
                ?: McpOAuth.pendingServerId(getApplication())
            if (serverId == 0L) {
                _mcpAuthState.value = McpAuthState(status = "没有进行中的授权请求")
                return@launch
            }
            val server = features.getMcpServer(serverId) ?: run {
                _mcpAuthState.value = McpAuthState(serverId = serverId, status = "未找到对应的 MCP 服务器")
                return@launch
            }
            _mcpAuthState.value = McpAuthState(
                serverId = serverId,
                waiting = true,
                status = "正在换取授权令牌…",
                inAppAuthUrl = null,
                serverName = server.name
            )
            val result = McpOAuth.handleCallback(getApplication(), uri, server)
            result.fold(
                onSuccess = { set ->
                    val cipher = app.cipher
                    features.saveMcpToken(
                        McpOAuthTokenEntity(
                            serverId = serverId,
                            accessTokenEnc = cipher.encrypt(set.accessToken),
                            refreshTokenEnc = cipher.encrypt(set.refreshToken.orEmpty()),
                            tokenType = set.tokenType,
                            scope = set.scope,
                            expiresAt = set.expiresAt
                        )
                    )
                    mcpClient.setAccessToken(serverId, set.accessToken)
                    toolRegistry.invalidateMcpCache(serverId)
                    _mcpAuthState.value = McpAuthState(
                        serverId = serverId,
                        waiting = true,
                        status = "授权成功，正在探测工具...",
                        inAppAuthUrl = null,
                        serverName = server.name
                    )
                    pendingOAuthServerId = 0
                    getApplication<android.app.Application>()
                        .getSharedPreferences("pocket_agent_prefs", android.content.Context.MODE_PRIVATE)
                        .edit()
                        .remove("pending_oauth_server_id")
                        .apply()
                    probeMcpServer(serverId, afterAuth = true)
                },
                onFailure = { err ->
                    _mcpAuthState.value = McpAuthState(
                        serverId = serverId,
                        waiting = false,
                        status = err.message ?: "授权失败",
                        inAppAuthUrl = null,
                        serverName = server.name
                    )
                }
            )
        }
    }

    /** 断开 OAuth 授权。 */
    fun disconnectMcpOAuth(serverId: Long) {
        viewModelScope.launch {
            features.clearMcpToken(serverId)
            mcpClient.setAccessToken(serverId, null)
            toolRegistry.invalidateMcpCache(serverId)
            _mcpAuthState.value = McpAuthState(serverId = serverId, status = "已断开授权")
        }
    }

    private val _mcpProbe = MutableStateFlow<McpProbeState>(McpProbeState())
    val mcpProbe: StateFlow<McpProbeState> = _mcpProbe.asStateFlow()

    fun resetMcpProbe() {
        _mcpProbe.value = McpProbeState()
    }

    /** 安装（或更新）来自目录的 MCP 服务器，并立即探测工具。 */
    fun installMcpServer(
        name: String,
        endpoint: String,
        headersJson: String,
        catalogId: String?,
        note: String = "",
        authType: String = "token",
        oauthAuthorizeUrl: String = "",
        oauthTokenUrl: String = "",
        oauthScopes: String = "",
        oauthClientId: String = "",
        oauthClientSecret: String = "",
        authHeaderMode: String = "bearer",
        transportMode: String = "auto"
    ): Long {
        var createdId = 0L
        viewModelScope.launch {
            val existing = catalogId?.let { features.findMcpByCatalogId(it) }
            val id = features.saveMcpServer(
                McpServerEntity(
                    id = existing?.id ?: 0,
                    name = name.trim(),
                    endpoint = endpoint.trim(),
                    headersJson = headersJson.ifBlank { "{}" },
                    transport = "http",
                    enabled = true,
                    catalogId = catalogId,
                    note = note,
                    createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                    authType = authType,
                    oauthAuthorizeUrl = oauthAuthorizeUrl,
                    oauthTokenUrl = oauthTokenUrl,
                    oauthScopes = oauthScopes,
                    oauthClientId = oauthClientId,
                    oauthClientSecret = oauthClientSecret,
                    authHeaderMode = authHeaderMode,
                    transportMode = transportMode
                )
            )
            createdId = id
            _uiNotice.value = "已安装 MCP：$name"
            if (authType == "oauth") {
                launchOAuthInternal(id)
            } else {
                probeMcpServer(id)
            }
        }
        return createdId
    }

    fun toggleMcpServer(server: McpServerEntity, enabled: Boolean) {
        viewModelScope.launch { features.saveMcpServer(server.copy(enabled = enabled)) }
    }

    fun deleteMcpServer(id: Long) {
        viewModelScope.launch {
            features.deleteMcpServer(id)
            toolRegistry.invalidateMcpCache(id)
        }
    }

    /** 探测 MCP 服务器可用工具。afterAuth=true 时同步更新授权状态，避免一直停在「正在连接」。 */
    fun probeMcpServer(serverId: Long, afterAuth: Boolean = false) {
        viewModelScope.launch {
            _mcpProbe.value = McpProbeState(serverId = serverId, loading = true)
            if (afterAuth) {
                _mcpAuthState.value = McpAuthState(
                    serverId = serverId,
                    waiting = true,
                    status = "授权成功，正在连接服务器..."
                )
            }

            // 探测可能因网络或服务器无响应而长时间挂起，加超时兜底
            val result = withTimeoutOrNull(PROBE_TIMEOUT_MS) {
                toolRegistry.refreshMcpTools(serverId)
            }

            val state = when {
                result == null -> McpProbeState(
                    serverId = serverId,
                    loading = false,
                    success = false,
                    message = "连接超时（超过 ${PROBE_TIMEOUT_MS / 1000} 秒无响应）"
                )
                result.isSuccess -> {
                    val tools = result.getOrDefault(emptyList())
                    McpProbeState(
                        serverId = serverId,
                        loading = false,
                        success = true,
                        toolNames = tools.map { it.name },
                        message = if (tools.isEmpty()) "已连接，但该服务器未提供工具"
                        else "已连接，发现 ${tools.size} 个工具"
                    )
                }
                else -> McpProbeState(
                    serverId = serverId,
                    loading = false,
                    success = false,
                    message = result.exceptionOrNull()?.message ?: "连接失败"
                )
            }
            _mcpProbe.value = state

            // 关键修复：授权流程结束后必须回写授权状态，否则界面永远停在「正在连接」
            if (afterAuth) {
                val curName = _mcpAuthState.value.serverName
                _mcpAuthState.value = McpAuthState(
                    serverId = serverId,
                    waiting = false,
                    inAppAuthUrl = null,
                    serverName = curName,
                    status = when {
                        state.success == true -> "授权成功，${state.message}"
                        else -> "授权已完成，但连接失败：${state.message ?: "未知错误"}"
                    }
                )
                if (state.success == true) {
                    _uiNotice.value = if (curName.isNotBlank()) "MCP「$curName」${state.message}"
                    else "MCP 授权成功：${state.message}"
                }
            }
        }
    }

    suspend fun testMcpCall(server: McpServerEntity, toolName: String, argsJson: String): String {
        val tools = toolRegistry.refreshMcpTools(server.id).getOrNull().orEmpty()
        val info = tools.firstOrNull { it.name == toolName }
            ?: return "该服务器未提供工具 $toolName"
        return when (val r = mcpClient.callTool(server, info.name, argsJson)) {
            is com.pocketagent.app.mcp.McpResult.Ok -> r.payload
            is com.pocketagent.app.mcp.McpResult.Err -> r.message
        }
    }

    /** 当前角色个性化配置。 */
    fun personaOf(role: AgentRoleEntity?): AgentPersona {
        if (role == null) return AgentPersona()
        fun parseSet(raw: String): Set<String> =
            runCatching {
                json.decodeFromString<List<String>>(raw.ifBlank { "[]" })
            }.getOrDefault(emptyList()).filter { it.isNotBlank() }.toSet()
        return AgentPersona(
            emoji = role.emoji,
            name = role.name,
            greeting = role.greeting,
            replyStyle = role.replyStyle,
            temperature = role.temperature,
            allowClarify = role.allowClarify,
            quickPrompts = parseSet(role.quickPromptsJson).toList(),
            extraPrompt = role.extraPrompt,
            allowedTools = parseSet(role.allowedToolsJson),
            deniedTools = parseSet(role.deniedToolsJson),
            miniAppModePreference = role.miniAppModePreference
        )
    }

    fun sendMessage(text: String) {
        val baseProfile = activeProfile.value
        if (baseProfile == null || baseProfile.apiKey.isBlank() ||
            baseProfile.baseUrl.isBlank() || baseProfile.model.isBlank()
        ) {
            _uiNotice.value = "请先在「API 配置」中输入您的 Base URL、API Key 和模型名称"
            return
        }

        // 角色级覆盖：专属模型 / 温度 / 专家模式 / 步数
        val role = activeRole.value
        val profile = if (!role?.modelOverride.isNullOrBlank()) {
            baseProfile.copy(model = role!!.modelOverride)
        } else baseProfile
        val roleTemp = role?.temperatureOverride ?: -1f
        val effectiveProfile = if (roleTemp >= 0f) profile.copy(temperature = roleTemp) else profile
        val effectiveSpeed = if (_speedMode.value == SpeedMode.FAST && role?.preferExpertMode == true) {
            SpeedMode.EXPERT
        } else {
            _speedMode.value
        }
        val useExpert = effectiveSpeed == SpeedMode.EXPERT
        val steps = role?.maxStepsOverride?.takeIf { it > 0 } ?: _expertMaxSteps.value

        val app = getApplication<PocketAgentApp>()
        val convId0 = _activeConversationId.value
        val convRunning = convId0?.let { app.agentRunner.isConversationRunning(it) } == true

        AgentRunService.start(app)
        viewModelScope.launch {
            val convId = convId0 ?: repository.createConversation(
                profileId = effectiveProfile.id,
                role = activeRole.value
            ).also { _activeConversationId.value = it }

            val started = app.agentRunner.send(
                conversationId = convId,
                userText = text,
                profile = effectiveProfile,
                persona = personaOf(activeRole.value),
                expertMode = useExpert,
                allowDeviceInExpert = _expertAllowDevice.value,
                expertMaxSteps = steps,
                planMode = _planMode.value.name,
                speedMode = effectiveSpeed.name,
                skillPrompt = skillRepository.buildSkillPrompt(_selectedSkillIds.value),
                onFinish = { AgentRunService.stop(app) }
            )
            if (!started) {
                val limit = app.agentRunner.limit.value
                _uiNotice.value = if (limit > 0) {
                    "已同时进行 $limit 个对话，等其中一个完成后再发送，或到设置里调高上限"
                } else {
                    "启动失败，稍后再试"
                }
                AgentRunService.stop(app)
            } else if (convRunning) {
                _uiNotice.value = "上一条还在处理，这条已排队，等它完成后自动发送"
            }
        }
    }

    fun stopGeneration() {
        val app = getApplication<PocketAgentApp>()
        val convId = _activeConversationId.value
        if (convId != null) app.agentRunner.cancel(convId) else app.agentRunner.cancelAll()
        if (!app.agentRunner.isAnyRunning()) AgentRunService.stop(app)
    }

    /** 停掉指定对话（侧栏 / 顶栏用）。 */
    fun stopConversation(conversationId: Long) {
        val app = getApplication<PocketAgentApp>()
        app.agentRunner.cancel(conversationId)
        if (!app.agentRunner.isAnyRunning()) AgentRunService.stop(app)
    }

    /** 删除该对话的排队消息。 */
    fun removeQueuedMessage(conversationId: Long, messageId: Long) {
        getApplication<PocketAgentApp>().agentRunner.removeQueued(conversationId, messageId)
    }

    /** 队列消息快照。 */
    val queuedMessages: StateFlow<Map<Long, List<com.pocketagent.app.agent.QueuedMessage>>> =
        getApplication<PocketAgentApp>().agentRunner.queued

    /** 并发上限设置（0 = 无上限）。 */
    private val _concurrencyLimit = MutableStateFlow(
        app.getSharedPreferences("pocket_agent_prefs", android.content.Context.MODE_PRIVATE)
            .getInt("concurrency_limit", app.agentRunner.limit.value)
            .also { app.agentRunner.setLimit(it) }
    )
    val concurrencyLimit: StateFlow<Int> = _concurrencyLimit.asStateFlow()

    fun setConcurrencyLimit(value: Int) {
        val v = value.coerceAtLeast(0)
        _concurrencyLimit.value = v
        getApplication<PocketAgentApp>().agentRunner.setLimit(v)
        getApplication<PocketAgentApp>()
            .getSharedPreferences("pocket_agent_prefs", android.content.Context.MODE_PRIVATE)
            .edit().putInt("concurrency_limit", v).apply()
    }

    fun deleteMessage(messageId: Long) {
        viewModelScope.launch { repository.deleteMessage(messageId) }
    }

    // ------------------------------------------------------------ 连接应用

    private val connectorRepository = app.connectorRepository

    val appConnectors: StateFlow<List<com.pocketagent.app.data.local.AppConnectorEntity>> =
        connectorRepository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _connectorBusyId = MutableStateFlow(0L)
    val connectorBusyId: StateFlow<Long> = _connectorBusyId.asStateFlow()

    private val _connectorStatus = MutableStateFlow<String?>(null)
    val connectorStatus: StateFlow<String?> = _connectorStatus.asStateFlow()

    fun isConnectorInstalled(c: com.pocketagent.app.data.local.AppConnectorEntity): Boolean =
        connectorRepository.isConfigured(c)

    fun setConnectorEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch { connectorRepository.setEnabled(id, enabled) }
    }

    /** 已授权的连接器 id 集合（异步刷新，避免界面里阻塞查询）。 */
    private val _authorizedConnectorIds = MutableStateFlow<Set<Long>>(emptySet())
    val authorizedConnectorIds: StateFlow<Set<Long>> = _authorizedConnectorIds.asStateFlow()

    fun refreshConnectorAuthStates() {
        viewModelScope.launch {
            val ids = connectorRepository.getAll()
                .filter { connectorRepository.isAuthorized(it) }
                .map { it.id }
                .toSet()
            _authorizedConnectorIds.value = ids
        }
    }

    /** 保存开放平台应用配置（client_key / secret / scopes / 回调地址）。 */
    fun saveConnectorConfig(
        id: Long,
        clientKey: String,
        clientSecret: String,
        scopes: String,
        redirectUri: String,
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val ok = connectorRepository.saveConfig(id, clientKey, clientSecret, scopes, redirectUri)
            _connectorStatus.value = if (ok) "配置已保存，可以点「连接」授权" else "保存失败"
            onDone(ok)
        }
    }

    /** 发起 OAuth 授权：打开授权页（App 内 WebView 或外部浏览器）。 */
    fun startConnectorOAuth(id: Long) {
        viewModelScope.launch {
            val c = connectorRepository.getById(id) ?: return@launch
            if (!connectorRepository.isConfigured(c)) {
                _connectorStatus.value = "请先填写 client_key 与 client_secret"
                return@launch
            }
            val url = connectorRepository.buildAuthUrl(c)
            if (url == null) {
                _connectorStatus.value = "无法生成授权链接（检查 client_key / 授权端点）"
                return@launch
            }
            _connectorAuthUrl.value = url
            _connectorBusyId.value = id
            _connectorStatus.value = "请在授权页登录并同意授权"
        }
    }

    private val _connectorAuthUrl = MutableStateFlow<String?>(null)
    /** 待打开的授权页地址；UI 用 WebView 打开。 */
    val connectorAuthUrl: StateFlow<String?> = _connectorAuthUrl.asStateFlow()

    fun closeConnectorAuth() {
        _connectorAuthUrl.value = null
        _connectorBusyId.value = 0L
    }

    /** 处理回调 pocketagent://connector/oauth?code=…&state=… */
    fun handleConnectorOAuthCallback(uri: android.net.Uri) {
        viewModelScope.launch {
            _connectorStatus.value = "正在换取授权令牌…"
            connectorRepository.handleCallback(uri).fold(
                onSuccess = { id ->
                    _connectorAuthUrl.value = null
                    _connectorBusyId.value = 0L
                    _authorizedConnectorIds.value = _authorizedConnectorIds.value + id
                    val c = connectorRepository.getById(id)
                    _connectorStatus.value = "✅ ${c?.name ?: "应用"} 授权成功，可以让 AI 读取数据了"
                },
                onFailure = { err ->
                    _connectorAuthUrl.value = null
                    _connectorBusyId.value = 0L
                    _connectorStatus.value = "授权失败：${err.message}"
                }
            )
        }
    }

    fun disconnectConnector(id: Long) {
        viewModelScope.launch {
            connectorRepository.disconnect(id)
            _authorizedConnectorIds.value = _authorizedConnectorIds.value - id
            _connectorStatus.value = "已断开授权"
        }
    }

    fun clearConnectorStatus() {
        _connectorStatus.value = null
    }

    // ------------------------------------------------------------ Skills
    private val skillRepository = app.skillRepository

    /** 全部 skill（含内置与自建）。 */
    val skills: StateFlow<List<com.pocketagent.app.data.local.SkillEntity>> =
        skillRepository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 当前对话挂载的 skill id（按对话隔离）。 */
    private val _selectedSkillIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedSkillIds: StateFlow<Set<Long>> = _selectedSkillIds.asStateFlow()

    fun toggleSkill(id: Long) {
        val cur = _selectedSkillIds.value
        _selectedSkillIds.value = if (id in cur) cur - id else cur + id
    }

    fun clearSkills() {
        _selectedSkillIds.value = emptySet()
    }

    fun saveSkill(skill: com.pocketagent.app.data.local.SkillEntity) {
        viewModelScope.launch {
            val id = skillRepository.save(skill)
            if (id > 0) {
                _uiNotice.value = if (skill.builtIn) "已更新技能开关" else "技能「${skill.name}」已保存"
            }
        }
    }

    fun setSkillEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            skillRepository.setEnabled(id, enabled)
            if (!enabled) _selectedSkillIds.value = _selectedSkillIds.value - id
        }
    }

    fun deleteSkill(id: Long) {
        viewModelScope.launch {
            skillRepository.delete(id)
            _selectedSkillIds.value = _selectedSkillIds.value - id
        }
    }

    /**
     * 重新生成最后一条回复。
     * 参照 LibreChat / SillyTavern：不删除旧回复，而是把它与新生成为同一变体组，
     * 用户可用箭头在多个版本间切换。
     */
    fun regenerateResponse() {
        val convId = _activeConversationId.value ?: return
        if (app.agentRunner.isConversationRunning(convId)) {
            _uiNotice.value = "这个对话还在处理上一条，稍后再重新生成"
            return
        }
        val profile = activeProfile.value ?: return
        val conv = activeConversation.value ?: return
        if (profile.apiKey.isBlank() || profile.baseUrl.isBlank() || profile.model.isBlank()) {
            _uiNotice.value = "请先在「API 配置」中补全 Base URL、API Key 和模型名称"
            return
        }

        viewModelScope.launch {
            val messages = repository.getMessages(convId)
            val lastUserIndex = messages.indexOfLast { it.role == "user" }
            if (lastUserIndex < 0) return@launch

            // 该用户消息之后已存在的助手回复 -> 归入同一变体组
            val existingReplies = messages.drop(lastUserIndex + 1)
                .filter { it.role == "assistant" && !it.isError }
            val groupId = existingReplies.firstOrNull()?.let {
                repository.ensureVariantGroup(it).variantGroupId
            } ?: 0L

            // 批量删除工具/中间消息，保留助手回复作为旧变体
            val toolIds = messages.drop(lastUserIndex + 1)
                .filter { it.role == "tool" }
                .map { it.id }
            repository.deleteMessages(toolIds)

            val effectiveSpeed = _speedMode.value
            // 本轮挂载的 skill：正文追加到系统提示词末尾
            val skillPrompt = skillRepository.buildSkillPrompt(_selectedSkillIds.value)
            AgentRunService.start(app)
            app.agentRunner.resume(
                conversationId = convId,
                profile = profile,
                systemPrompt = activeRole.value?.systemPrompt.orEmpty() + skillPrompt,
                enableUtilityTools = conv.enableUtilityTools,
                enableDeviceTools = conv.enableDeviceTools,
                enableCustomTools = conv.enableCustomTools,
                enableMcpTools = conv.enableMcpTools,
                variantGroupId = groupId.takeIf { it > 0 },
                persona = personaOf(activeRole.value),
                expertMode = effectiveSpeed == SpeedMode.EXPERT,
                expertMaxSteps = _expertMaxSteps.value,
                planMode = _planMode.value.name,
                speedMode = effectiveSpeed.name,
                onFinish = { AgentRunService.stop(app) }
            )
        }
    }

    // ------------------------------------------------------------ 变体 / 编辑

    // ------------------------------------------------------------ 语音输入

    private fun loadVoiceConfig(): VoiceConfig {
        val prefs = app.getSharedPreferences("pocket_agent_prefs", android.content.Context.MODE_PRIVATE)
        val useTeleAi = prefs.getBoolean("voice_use_teleai", true)
        val endpoint = prefs.getString("voice_endpoint", null)
            ?.takeIf { it.isNotBlank() } ?: DefaultVoiceApiConfig.ENDPOINT
        val model = prefs.getString("voice_model", null)
            ?.takeIf { it.isNotBlank() } ?: DefaultVoiceApiConfig.MODEL
        val hasSavedKey = prefs.contains("voice_api_key_enc")
        val encKey = prefs.getString("voice_api_key_enc", null).orEmpty()
        val apiKey = when {
            !hasSavedKey -> DefaultVoiceApiConfig.API_KEY
            encKey.isBlank() -> ""
            else -> runCatching { app.cipher.decrypt(encKey) }.getOrNull()
                ?.takeIf { it.isNotBlank() } ?: DefaultVoiceApiConfig.API_KEY
        }
        return VoiceConfig(
            useTeleAi = useTeleAi,
            endpoint = endpoint,
            apiKey = apiKey,
            model = model
        )
    }

    private val _voiceConfig = MutableStateFlow(loadVoiceConfig())
    val voiceConfig: StateFlow<VoiceConfig> = _voiceConfig.asStateFlow()

    private val voiceManager by lazy {
        com.pocketagent.app.voice.VoiceInputManager(getApplication()).apply {
            updateConfig(_voiceConfig.value)
        }
    }

    val voiceState: StateFlow<com.pocketagent.app.voice.VoiceState> = voiceManager.state

    private val _voiceResult = MutableStateFlow<String?>(null)
    /** 识别到的最终文本，界面消费后置空。 */
    val voiceResult: StateFlow<String?> = _voiceResult.asStateFlow()

    init {
        viewModelScope.launch {
            voiceManager.state.collect { state ->
                if (state.finalText.isNotBlank()) {
                    val text = voiceManager.consumeText()
                    if (text.isNotBlank()) {
                        _voiceResult.value = text
                    }
                }
            }
        }
    }

    fun saveVoiceConfig(config: VoiceConfig) {
        val clean = config.copy(
            endpoint = config.endpoint.trim().ifBlank { DefaultVoiceApiConfig.ENDPOINT },
            apiKey = config.apiKey.trim(),
            model = config.model.trim().ifBlank { DefaultVoiceApiConfig.MODEL }
        )
        _voiceConfig.value = clean
        voiceManager.updateConfig(clean)
        val encKey = if (clean.apiKey.isBlank()) "" else {
            runCatching { app.cipher.encrypt(clean.apiKey) }.getOrDefault("")
        }
        app.getSharedPreferences("pocket_agent_prefs", android.content.Context.MODE_PRIVATE)
            .edit()
            .putBoolean("voice_use_teleai", clean.useTeleAi)
            .putString("voice_endpoint", clean.endpoint)
            .putString("voice_model", clean.model)
            .putString("voice_api_key_enc", encKey)
            .apply()
        _uiNotice.value = when {
            !clean.useTeleAi -> "已切换为系统语音识别"
            clean.apiKey.isBlank() -> "已清空天翼语音密钥，将使用系统语音识别"
            else -> "天翼 AI 语音配置已保存"
        }
    }

    fun resetVoiceConfig() {
        saveVoiceConfig(VoiceConfig())
    }

    fun startVoiceInput() {
        _voiceResult.value = null
        voiceManager.updateConfig(_voiceConfig.value)
        voiceManager.start()
    }

    fun stopVoiceInput() {
        voiceManager.stop()
        val text = voiceManager.consumeText()
        if (text.isNotBlank()) _voiceResult.value = text
    }

    fun cancelVoiceInput() {
        voiceManager.cancel()
    }

    fun consumeVoiceResult() {
        _voiceResult.value = null
    }

    // ------------------------------------------------------------ 小程序

    val miniApps: StateFlow<List<MiniAppEntity>> = miniAppRepository.observeAppsByRecentUse()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _miniAppView = MutableStateFlow<MiniAppViewState>(MiniAppViewState())
    val miniAppView: StateFlow<MiniAppViewState> = _miniAppView.asStateFlow()

    /** 打开小程序并执行首屏渲染。 */
    fun openMiniApp(app: MiniAppEntity) {
        viewModelScope.launch { miniAppRepository.markUsed(app.id) }
        viewModelScope.launch {
            val raw = miniAppRepository.loadStateJson(app.id)
            val snapshot = if (app.mode == "web") miniAppRepository.loadWebSnapshot(app.id) else null
            _miniAppView.value = MiniAppViewState(
                appId = app.id,
                loading = true,
                stateJson = raw,
                webSnapshot = snapshot
            )
            renderMiniApp(app, raw, action = "", payload = "")
        }
    }

    /** 网页小程序把数据快照交给宿主备份（WebView 数据被清后可恢复）。 */
    fun backupWebMiniAppData(appId: Long, json: String) {
        if (appId <= 0L || json.isBlank()) return
        viewModelScope.launch {
            miniAppRepository.saveWebSnapshot(appId, json)
        }
    }

    /** 处理小程序内的按钮点击：本机执行，不调用大模型。 */
    fun dispatchMiniAppAction(action: String, payload: String = "") {
        val current = _miniAppView.value
        val appId = current.appId
        if (appId == 0L) return
        viewModelScope.launch {
            val app = miniAppRepository.getApp(appId) ?: return@launch
            // 关键：只有「还没有可显示界面」时才进加载态。
            // 已有 node 时保留当前画面原地更新，否则每次点击都会白屏闪一下。
            if (current.node == null) {
                _miniAppView.value = current.copy(loading = true)
            }
            renderMiniApp(app, current.stateJson, action, payload)
        }
    }

    private suspend fun renderMiniApp(
        app: MiniAppEntity,
        stateJson: String?,
        action: String,
        payload: String
    ) {
        val result = com.pocketagent.app.data.script.MiniAppRuntime.run(
            code = app.code,
            stateJson = stateJson,
            action = action,
            payload = payload,
            kv = miniAppRepository.loadKv(app.id)
        )

        if (!result.ok) {
            _miniAppView.value = MiniAppViewState(
                appId = app.id,
                loading = false,
                stateJson = stateJson,
                error = result.error,
                failedAction = action,
                failedPayload = payload,
                logs = result.logs
            )
            return
        }

        // 执行宿主 API
        result.hostCalls.forEach { call ->
            when (call.name) {
                "clipboard" -> {
                    val cm = getApplication<android.app.Application>()
                        .getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                        as? android.content.ClipboardManager
                    cm?.setPrimaryClip(android.content.ClipData.newPlainText("mini_app", call.arg))
                    _uiNotice.value = "已复制到剪贴板"
                }
                "notify" -> _uiNotice.value = call.arg
                "alarm" -> {
                    // 提醒功能已下线：小程序设闹钟改走系统时钟（native.setAlarm 语义）
                    val ts = call.arg.toLongOrNull()
                    if (ts != null && ts > 0) {
                        _uiNotice.value = "提醒功能已下线，可在「我的小程序 → 行程计划」管理计划"
                    } else {
                        _uiNotice.value = "提醒功能已下线"
                    }
                }
                "vibrate" -> {
                    val ms = call.arg.toLongOrNull() ?: 30L
                    vibrateShort(ms)
                }
                "share" -> {
                    runCatching {
                        val ctx = getApplication<android.app.Application>()
                        val i = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_TEXT, call.arg)
                            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        ctx.startActivity(
                            android.content.Intent.createChooser(i, "分享")
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
                "openUrl" -> {
                    runCatching {
                        val ctx = getApplication<android.app.Application>()
                        ctx.startActivity(
                            android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse(call.arg)
                            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
                // 网络请求：沙箱内不能阻塞，这里异步发起并把结果写回 kv，
                // 脚本下次渲染可通过 kv.get('http:<url>') 读取。
                "http" -> {
                    viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching {
                            val url = java.net.URL(call.arg)
                            val proto = url.protocol.lowercase()
                            if (proto != "http" && proto != "https") return@runCatching
                            val conn = url.openConnection() as java.net.HttpURLConnection
                            try {
                                conn.connectTimeout = 6000
                                conn.readTimeout = 8000
                                conn.requestMethod = "GET"
                                if (conn.responseCode in 200..299) {
                                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                                    miniAppRepository.saveKv(app.id, "http:${call.arg}", body.take(200_000))
                                }
                            } finally {
                                conn.disconnect()
                            }
                        }
                    }
                }
            }
        }

        // 持久化脚本写入的 KV
        result.kv.forEach { (k, v) ->
            miniAppRepository.saveKv(app.id, k, v)
        }

        if (result.stateJson != null) {
            miniAppRepository.saveState(app.id, result.stateJson)
        }

        val node = result.viewJson?.let { raw ->
            // 先校验组件白名单：未知组件给出明确错误，便于 AI 自我纠正
            val invalid = com.pocketagent.app.data.script.MiniAppRuntime
                .validateAndNormalize(raw)
            if (invalid != null) {
                _miniAppView.value = MiniAppViewState(
                    appId = app.id,
                    loading = false,
                    stateJson = result.stateJson ?: stateJson,
                    error = invalid,
                    failedAction = action,
                    failedPayload = payload,
                    logs = result.logs
                )
                return
            }
            com.pocketagent.app.data.model.UiNodeParser.parse(raw)
        }

        _miniAppView.value = MiniAppViewState(
            appId = app.id,
            loading = false,
            node = node,
            stateJson = result.stateJson ?: stateJson,
            error = if (node == null) "界面解析失败" else null,
            failedAction = if (node == null) action else "",
            failedPayload = if (node == null) payload else "",
            logs = result.logs
        )
    }

    /**
     * 让 AI 修复出错的小程序：把错误信息、出错动作、状态与代码片段一起发进对话，
     * 触发 AI 用 mini_app(action=update) 重新生成代码，并在交付前自测。
     */
    fun requestMiniAppFix() {
        val cur = _miniAppView.value
        val appId = cur.appId
        if (appId == 0L) return
        viewModelScope.launch {
            val app = miniAppRepository.getApp(appId) ?: return@launch
            val prompt = buildString {
                append("请修复小程序 #$appId「${app.name}」（模式：${app.mode}）。\n")
                append("\n【错误信息】\n")
                append(cur.error?.takeIf { it.isNotBlank() } ?: "运行结果为空，界面未渲染")
                if (cur.failedAction.isNotBlank()) {
                    append("\n\n【出错时触发的动作】\n")
                    append(cur.failedAction)
                    if (cur.failedPayload.isNotBlank()) {
                        append("  payload=").append(cur.failedPayload)
                    }
                }
                val state = cur.stateJson
                if (!state.isNullOrBlank()) {
                    append("\n\n【出错时的状态 JSON】\n")
                    append(state.take(1500))
                }
                if (cur.logs.isNotEmpty()) {
                    append("\n\n【运行日志】\n")
                    append(cur.logs.takeLast(10).joinToString("\n"))
                }
                append("\n\n【当前代码】\n```").append(app.mode).append("\n")
                append(app.code.take(4000))
                append("\n```\n")
                append(
                    "\n请直接用 mini_app(action=\"update\", app_id=$appId) 覆盖修复，" +
                        "并在返回前用 mini_app(action=\"run\", app_id=$appId)（或 action=\"test\"）自测通过再交付。" +
                        "不要只解释原因，要产出可运行的新代码。"
                )
            }
            sendMessage(prompt)
        }
    }

    fun deleteMiniApp(id: Long) {
        viewModelScope.launch { miniAppRepository.deleteApp(id) }
    }

    // ---- 网页模式小程序可调用的宿主能力

    fun showNotice(text: String) {
        _uiNotice.value = text
    }

    fun vibrateShort(ms: Long = 30L) {
        runCatching {
            val v = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                (app.getSystemService(android.content.Context.VIBRATOR_MANAGER_SERVICE)
                    as? android.os.VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                app.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                v?.vibrate(
                    android.os.VibrationEffect.createOneShot(
                        ms, android.os.VibrationEffect.DEFAULT_AMPLITUDE
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                v?.vibrate(ms)
            }
        }
    }

    fun shareText(text: String) {
        runCatching {
            val ctx = getApplication<android.app.Application>()
            val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(android.content.Intent.EXTRA_TEXT, text)
            }
            ctx.startActivity(
                android.content.Intent.createChooser(send, "分享")
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun openUrl(url: String) {
        runCatching {
            val uri = android.net.Uri.parse(url)
            val scheme = uri.scheme?.lowercase()
            if (scheme != "http" && scheme != "https") return@runCatching
            val ctx = getApplication<android.app.Application>()
            ctx.startActivity(
                android.content.Intent(android.content.Intent.ACTION_VIEW, uri)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    /**
     * 用模板直接创建小程序（不经大模型），创建后立刻可运行。
     * @param onCreated 回调返回新 id，便于界面立刻打开
     */
    fun createMiniAppFromTemplate(
        name: String,
        emoji: String,
        fields: List<String>,
        kind: com.pocketagent.app.data.script.MiniAppTemplates.Kind,
        webMode: Boolean = false,
        onCreated: (Long) -> Unit = {}
    ) {
        val finalName = name.trim().ifBlank { "我的小程序" }
        val code = com.pocketagent.app.data.script.MiniAppTemplates.build(
            name = finalName,
            emoji = emoji,
            fields = fields,
            kind = kind,
            webMode = webMode
        )
        viewModelScope.launch {
            val id = miniAppRepository.saveApp(
                name = finalName,
                emoji = emoji.ifBlank { kind.emoji },
                description = (if (webMode) "网页 · " else "原生 · ") +
                    kind.label + (if (fields.isEmpty()) "" else "：" + fields.joinToString("、")),
                code = code,
                permissions = "",
                mode = if (webMode) "web" else "native"
            )
            _uiNotice.value = "小程序「$finalName」已创建"
            onCreated(id)
        }
    }

    // ------------------------------------------------------------ 工具一览

    private val _allTools = MutableStateFlow<List<com.pocketagent.app.agent.tools.ToolInfo>>(emptyList())
    val allTools: StateFlow<List<com.pocketagent.app.agent.tools.ToolInfo>> =
        _allTools.asStateFlow()

    private val _toolsLoading = MutableStateFlow(false)
    val toolsLoading: StateFlow<Boolean> = _toolsLoading.asStateFlow()

    fun refreshAllTools() {
        viewModelScope.launch {
            _toolsLoading.value = true
            _allTools.value = runCatching { toolRegistry.describeAll() }
                .getOrDefault(emptyList())
            _toolsLoading.value = false
        }
    }

    // ------------------------------------------------------------ 流程钩子

    val agentHooks: StateFlow<List<com.pocketagent.app.data.local.AgentHookEntity>> =
        hookRepository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun saveAgentHook(hook: com.pocketagent.app.data.local.AgentHookEntity) {
        viewModelScope.launch {
            hookRepository.save(hook)
            _uiNotice.value = "钩子「${hook.name}」已保存"
        }
    }

    fun deleteAgentHook(id: Long) {
        viewModelScope.launch { hookRepository.delete(id) }
    }

    fun toggleAgentHook(id: Long, enabled: Boolean) {
        viewModelScope.launch { hookRepository.setEnabled(id, enabled) }
    }

    // ------------------------------------------------------------ 目标与计划（由 AI 维护，界面只读）

    val goals: StateFlow<List<com.pocketagent.app.data.local.GoalEntity>> =
        goalRepository.observeGoals()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTasks: StateFlow<List<com.pocketagent.app.data.local.GoalTaskEntity>> =
        goalRepository.observeAllTasks()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun tasksOfGoal(goalId: Long) = goalRepository.observeTasksOf(goalId)

    fun createGoal(
        title: String,
        category: String,
        deadline: String,
        note: String,
        emoji: String = "🎯"
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            goalRepository.saveGoal(
                com.pocketagent.app.data.local.GoalEntity(
                    title = title.trim(),
                    category = category,
                    deadline = deadline,
                    note = note,
                    emoji = emoji
                )
            )
            _uiNotice.value = "目标「${title.trim()}」已创建"
        }
    }

    fun deleteGoal(id: Long) {
        viewModelScope.launch { goalRepository.deleteGoal(id) }
    }

    fun setGoalStatus(id: Long, status: String) {
        viewModelScope.launch { goalRepository.setGoalStatus(id, status) }
    }

    fun addGoalTask(
        goalId: Long,
        title: String,
        planDate: String = "",
        priority: String = "normal"
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            goalRepository.addTask(goalId, title.trim(), planDate, priority)
        }
    }

    fun toggleGoalTask(taskId: Long, done: Boolean) {
        viewModelScope.launch { goalRepository.toggleTask(taskId, done) }
    }

    fun deleteGoalTask(taskId: Long) {
        viewModelScope.launch { goalRepository.deleteTask(taskId) }
    }

    /**
     * 计划卡上直接点某一步：按目标 id + 序号（从 0 开始）切换完成状态。
     * 用于用户手动推进，不必等 AI 回报。
     */
    fun togglePlanStep(goalId: Long, stepIndex: Int) {
        viewModelScope.launch {
            val tasks = goalRepository.observeTasksOf(goalId).first()
                .sortedBy { it.id }
            val task = tasks.getOrNull(stepIndex) ?: return@launch
            goalRepository.toggleTask(task.id, !task.done)
        }
    }

    /** 当前未完成计划的步骤（供计划卡实时渲染）。 */
    fun planTasks(goalId: Long) = goalRepository.observeTasksOf(goalId)

    /** 最近一个进行中的计划：用于「继续」时自动续接。 */
    val activePlan: StateFlow<com.pocketagent.app.data.local.GoalEntity?> =
        goalRepository.observeGoals()
            .map { list -> list.firstOrNull { it.status == "active" } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // ------------------------------------------------------------ 提醒（功能已下线）

    /** 在变体组内切换显示版本。 */
    fun switchVariant(groupId: Long, messageId: Long) {
        viewModelScope.launch {
            repository.switchVariant(groupId, messageId)
        }
    }

    suspend fun loadVariants(groupId: Long): List<MessageEntity> =
        repository.getVariants(groupId)

    /** 编辑用户消息：更新内容并丢弃其后的全部回复，重新生成。 */
    fun editUserMessage(messageId: Long, newText: String) {
        val convId = _activeConversationId.value ?: return
        if (app.agentRunner.isConversationRunning(convId)) {
            _uiNotice.value = "这个对话还在处理，稍后再编辑"
            return
        }
        val profile = activeProfile.value ?: return
        val conv = activeConversation.value ?: return
        val text = newText.trim()
        if (text.isEmpty()) return

        viewModelScope.launch {
            val messages = repository.getMessages(convId)
            val targetIndex = messages.indexOfFirst { it.id == messageId }
            if (targetIndex < 0) return@launch

            val target = messages[targetIndex]
            repository.updateMessage(target.copy(content = text))
            repository.deleteMessages(messages.drop(targetIndex + 1).map { it.id })

            val effectiveSpeed = _speedMode.value
            // 本轮挂载的 skill：正文追加到系统提示词末尾
            val skillPrompt = skillRepository.buildSkillPrompt(_selectedSkillIds.value)
            AgentRunService.start(app)
            app.agentRunner.resume(
                conversationId = convId,
                profile = profile,
                systemPrompt = activeRole.value?.systemPrompt.orEmpty() + skillPrompt,
                enableUtilityTools = conv.enableUtilityTools,
                enableDeviceTools = conv.enableDeviceTools,
                enableCustomTools = conv.enableCustomTools,
                enableMcpTools = conv.enableMcpTools,
                persona = personaOf(activeRole.value),
                expertMode = effectiveSpeed == SpeedMode.EXPERT,
                expertMaxSteps = _expertMaxSteps.value,
                planMode = _planMode.value.name,
                speedMode = effectiveSpeed.name,
                onFinish = { AgentRunService.stop(app) }
            )
        }
    }

    fun saveApiProfile(profile: ApiProfile, onSaved: (() -> Unit)? = null) {        viewModelScope.launch {
            runCatching {
                val savedId = repository.saveProfile(profile)
                activeConversation.value?.let { conv ->
                    if (conv.profileId == null || profile.isDefault) {
                        repository.updateConversation(conv.copy(profileId = savedId))
                    }
                }
            }.onSuccess {
                _uiNotice.value = "API 配置「${profile.name}」已保存"
                onSaved?.invoke()
            }.onFailure { err ->
                _uiNotice.value = "保存失败：${err.message ?: "加密异常"}"
            }
        }
    }

    fun setDefaultProfile(id: Long) {
        viewModelScope.launch {
            repository.setDefaultProfile(id)
        }
    }

    fun deleteProfile(id: Long) {
        viewModelScope.launch {
            repository.deleteProfile(id)
        }
    }

    fun resetConnectionState() {
        _connectionState.value = ConnectionUiState()
    }

    fun testApiConnection(profile: ApiProfile) {
        viewModelScope.launch {
            _connectionState.value = _connectionState.value.copy(
                isTesting = true,
                testMessage = null,
                latencyMs = null
            )
            val startedAt = System.currentTimeMillis()
            val result = openAiClient.testConnection(profile)
            val elapsed = System.currentTimeMillis() - startedAt
            _connectionState.value = _connectionState.value.copy(
                isTesting = false,
                isSuccess = result.isSuccess,
                latencyMs = elapsed,
                lastTestedAt = System.currentTimeMillis(),
                testMessage = result.getOrElse { it.message ?: "连接失败" }
            )
            _dashboardState.value = _dashboardState.value.copy(
                latencyMs = elapsed,
                lastCheckedAt = System.currentTimeMillis(),
                apiReachable = result.isSuccess
            )
        }
    }

    fun fetchAvailableModels(baseUrl: String, apiKey: String) {
        if (baseUrl.isBlank() || apiKey.isBlank()) {
            _connectionState.value = _connectionState.value.copy(
                isSuccess = false,
                testMessage = "请先填写 Base URL 和 API Key 再拉取模型"
            )
            return
        }
        viewModelScope.launch {
            _connectionState.value = _connectionState.value.copy(
                isFetchingModels = true,
                testMessage = null
            )
            val res = openAiClient.fetchModels(baseUrl, apiKey)
            res.onSuccess { models ->
                _connectionState.value = _connectionState.value.copy(
                    isFetchingModels = false,
                    fetchedModels = models,
                    isSuccess = true,
                    testMessage = "成功获取 ${models.size} 个可用模型"
                )
            }.onFailure { err ->
                _connectionState.value = _connectionState.value.copy(
                    isFetchingModels = false,
                    isSuccess = false,
                    testMessage = "拉取模型失败: ${err.message}"
                )
            }
        }
    }

    fun saveRole(role: AgentRoleEntity) {
        viewModelScope.launch {
            repository.saveRole(role)
            _uiNotice.value = "角色「${role.name}」已保存"
        }
    }

    fun deleteRole(role: AgentRoleEntity) {
        viewModelScope.launch {
            repository.deleteRole(role)
        }
    }

}

package com.pocketagent.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pocketagent.app.PocketAgentApp
import com.pocketagent.app.accessibility.AgentAccessibilityService
import com.pocketagent.app.agent.AgentActionBus
import com.pocketagent.app.agent.AgentRunService
import com.pocketagent.app.agent.AgentRunState
import com.pocketagent.app.data.local.AgentRoleEntity
import com.pocketagent.app.data.local.ConversationEntity
import com.pocketagent.app.data.local.CustomModuleEntity
import com.pocketagent.app.data.local.CustomModuleRecordEntity
import com.pocketagent.app.data.local.CustomToolEntity
import com.pocketagent.app.data.local.LedgerEntryEntity
import com.pocketagent.app.data.local.McpOAuthTokenEntity
import com.pocketagent.app.data.local.McpServerEntity
import com.pocketagent.app.data.local.MessageEntity
import com.pocketagent.app.data.local.MiniAppEntity
import com.pocketagent.app.data.local.NoteEntity
import com.pocketagent.app.data.local.QuotaSettingEntity
import com.pocketagent.app.data.local.ReminderEntity
import com.pocketagent.app.data.local.TripPlanEntity
import com.pocketagent.app.data.local.TripStopEntity
import com.pocketagent.app.data.local.UsageRecordEntity
import com.pocketagent.app.data.model.ApiProfile
import com.pocketagent.app.data.model.AgentPersona
import com.pocketagent.app.data.repository.LedgerSummary
import com.pocketagent.app.data.repository.UsageOverview
import com.pocketagent.app.mcp.McpOAuth
import com.pocketagent.app.mcp.McpOAuthDiscovery
import com.pocketagent.app.mcp.McpRegistryClient
import com.pocketagent.app.ui.theme.ThemeMode
import com.pocketagent.app.ui.theme.ThemePreference
import kotlinx.serialization.json.jsonObject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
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
    val logs: List<String> = emptyList()
)

/** AI 生成的模块界面状态。 */
data class ModuleViewState(    val moduleId: Long = 0,
    val hasScript: Boolean = false,
    val loading: Boolean = false,
    val node: com.pocketagent.app.data.model.UiNode? = null,
    val error: String? = null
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
    val status: String? = null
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
    private val tripRepository = app.tripRepository
    private val moduleRepository = app.moduleRepository
    private val reminderRepository = app.reminderRepository
    private val miniAppRepository = app.miniAppRepository
    private val goalRepository = app.goalRepository
    private val orchestrator = app.orchestrator

    val profiles: StateFlow<List<ApiProfile>> = repository.observeProfiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val roles: StateFlow<List<AgentRoleEntity>> = repository.observeRoles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val conversations: StateFlow<List<ConversationEntity>> = repository.observeConversations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notes: StateFlow<List<NoteEntity>> = repository.observeNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val ledgerEntries: StateFlow<List<LedgerEntryEntity>> = features.observeLedger()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customTools: StateFlow<List<CustomToolEntity>> = features.observeCustomTools()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _ledgerSummary = MutableStateFlow<LedgerSummary?>(null)
    val ledgerSummary: StateFlow<LedgerSummary?> = _ledgerSummary.asStateFlow()

    fun refreshLedgerSummary() {
        viewModelScope.launch { _ledgerSummary.value = features.ledgerSummary() }
    }

    fun addLedgerEntry(amount: Double, type: String, category: String, note: String) {
        viewModelScope.launch {
            features.addLedgerEntry(amount, type, category, note)
            _ledgerSummary.value = features.ledgerSummary()
        }
    }

    fun deleteLedgerEntry(id: Long) {
        viewModelScope.launch {
            features.deleteLedgerEntry(id)
            _ledgerSummary.value = features.ledgerSummary()
        }
    }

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
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val args = runCatching {
            json.parseToJsonElement(argsJson.ifBlank { "{}" }).jsonObject
        }.getOrElse { return "参数 JSON 无效: ${it.message}" }
        return com.pocketagent.app.agent.tools.CustomHttpTool(tool).execute(args)
    }

    val runState: StateFlow<AgentRunState> = orchestrator.runState

    val accessibilityConnected: StateFlow<Boolean> = AgentAccessibilityService.isConnected

    private val _activeConversationId = MutableStateFlow<Long?>(null)
    val activeConversationId: StateFlow<Long?> = _activeConversationId.asStateFlow()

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

    /** 模型档位：false=快速，true=专家（更多推理步数 + 任务规划提示）。 */
    private val _expertMode = MutableStateFlow(false)
    val expertMode: StateFlow<Boolean> = _expertMode.asStateFlow()

    fun setExpertMode(on: Boolean) {
        _expertMode.value = on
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

    private val _uiNotice = MutableStateFlow<String?>(null)
    val uiNotice: StateFlow<String?> = _uiNotice.asStateFlow()

    private val _themeMode = MutableStateFlow(ThemePreference.load(application))
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        ThemePreference.save(getApplication(), mode)
    }

    private var generationJob: Job? = null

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
            repository.ensureBuiltInRoles()
            repository.ensureDefaultApiProfile(app)
            val list = repository.observeConversations()
            list.collect { convs ->
                if (_activeConversationId.value == null) {
                    if (convs.isNotEmpty()) {
                        _activeConversationId.value = convs.first().id
                    } else {
                        val id = repository.createConversation()
                        _activeConversationId.value = id
                    }
                }
            }
        }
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

    /** 一键连接：自动发现 OAuth、注册客户端并打开浏览器授权。 */
    fun connectMcpWithOAuth(
        name: String,
        endpoint: String,
        catalogId: String?,
        note: String = ""
    ) {
        viewModelScope.launch {
            _mcpAuthState.value = McpAuthState(status = "正在发现授权服务器...")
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
                        status = "正在打开授权页..."
                    )
                    val request = McpOAuth.buildAuthRequest(getApplication(), server.copy(id = id))
                    if (request == null) {
                        _mcpAuthState.value = McpAuthState(
                            serverId = id,
                            status = "自动发现失败：缺少授权端点"
                        )
                        return@fold
                    }
                    val launched = McpOAuth.launchAuth(getApplication(), request.url)
                    _mcpAuthState.value = McpAuthState(
                        serverId = id,
                        waiting = launched,
                        status = if (launched) {
                            "已打开登录页，登录并同意授权后会自动返回"
                        } else {
                            "无法打开浏览器"
                        }
                    )
                },
                onFailure = { err ->
                    // 发现失败时退回令牌方式，仍保存服务器
                    val id = features.saveMcpServer(base.copy(authType = "token"))
                    _mcpAuthState.value = McpAuthState(
                        serverId = id,
                        status = "自动授权不可用（${err.message}），请改用令牌方式"
                    )
                }
            )
        }
    }

    /** 发起 OAuth 浏览器授权（对已安装服务器重新授权）。 */
    fun startMcpOAuthForServer(serverId: Long) {
        viewModelScope.launch { launchOAuthInternal(serverId) }
    }

    /** 重新自动发现并授权（配置缺失时修复）。 */
    fun reauthorizeMcp(serverId: Long) {
        viewModelScope.launch {
            val server = features.getMcpServer(serverId) ?: return@launch
            _mcpAuthState.value = McpAuthState(serverId = serverId, status = "正在发现授权服务器...")
            McpOAuthDiscovery.discover(server).fold(
                onSuccess = { refreshed ->
                    features.saveMcpServer(refreshed.copy(id = serverId))
                    launchOAuthInternal(serverId)
                },
                onFailure = { err ->
                    _mcpAuthState.value = McpAuthState(
                        serverId = serverId,
                        status = "自动授权不可用：${err.message}"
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
                status = "请先填写 OAuth Client ID 与授权端点"
            )
            return
        }
        pendingOAuthServerId = serverId
        getApplication<android.app.Application>()
            .getSharedPreferences("pocket_agent_prefs", android.content.Context.MODE_PRIVATE)
            .edit()
            .putLong("pending_oauth_server_id", serverId)
            .apply()
        val launched = McpOAuth.launchAuth(getApplication(), request.url)
        _mcpAuthState.value = McpAuthState(
            serverId = serverId,
            status = if (launched) "已在浏览器打开授权页，完成后会自动返回" else "无法打开浏览器",
            waiting = launched
        )
    }

    /** 处理 pocketagent://mcp/oauth 回调。 */
    fun handleMcpOAuthCallback(uri: android.net.Uri) {
        viewModelScope.launch {
            val serverId = readPendingOAuthServer()
            if (serverId == 0L) {
                _mcpAuthState.value = McpAuthState(status = "没有进行中的授权请求")
                return@launch
            }
            val server = features.getMcpServer(serverId) ?: return@launch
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
                        status = "授权成功，正在探测工具..."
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
                        status = err.message ?: "授权失败"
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
                _mcpAuthState.value = McpAuthState(
                    serverId = serverId,
                    waiting = false,
                    status = when {
                        state.success == true -> "授权成功，${state.message}"
                        else -> "授权已完成，但连接失败：${state.message ?: "未知错误"}"
                    }
                )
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
        return AgentPersona(
            emoji = role.emoji,
            name = role.name,
            greeting = role.greeting,
            replyStyle = role.replyStyle,
            temperature = role.temperature,
            allowClarify = role.allowClarify,
            quickPrompts = runCatching {
                kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
                    .decodeFromString<List<String>>(role.quickPromptsJson.ifBlank { "[]" })
            }.getOrDefault(emptyList())
        )
    }

    fun sendMessage(text: String) {
        val profile = activeProfile.value
        if (profile == null || profile.apiKey.isBlank() || profile.baseUrl.isBlank() || profile.model.isBlank()) {
            _uiNotice.value = "请先在「API 配置」中输入您的 Base URL、API Key 和模型名称"
            return
        }
        if (runState.value.isRunning) return

        // 交给 Application 级运行器：退到后台/Activity 重建都不会中断
        val app = getApplication<PocketAgentApp>()
        AgentRunService.start(app)
        viewModelScope.launch {
            val convId = _activeConversationId.value ?: repository.createConversation(
                profileId = profile.id,
                role = activeRole.value
            ).also { _activeConversationId.value = it }

            app.agentRunner.send(
                conversationId = convId,
                userText = text,
                profile = profile,
                persona = personaOf(activeRole.value),
                expertMode = _expertMode.value,
                allowDeviceInExpert = _expertAllowDevice.value,
                expertMaxSteps = _expertMaxSteps.value,
                onFinish = { AgentRunService.stop(app) }
            )
        }
    }

    fun stopGeneration() {
        val app = getApplication<PocketAgentApp>()
        app.agentRunner.cancel()
        AgentRunService.stop(app)
    }

    /** 监听悬浮窗发出的中断请求（点击悬浮窗「中断」按钮）。 */
    init {
        viewModelScope.launch {
            AgentActionBus.stopRequests.collect {
                if (runState.value.isRunning) stopGeneration()
            }
        }
    }

    fun deleteMessage(messageId: Long) {
        viewModelScope.launch { repository.deleteMessage(messageId) }
    }

    /**
     * 重新生成最后一条回复。
     * 参照 LibreChat / SillyTavern：不删除旧回复，而是把它与新生成为同一变体组，
     * 用户可用箭头在多个版本间切换。
     */
    fun regenerateResponse() {
        if (runState.value.isRunning) return
        val convId = _activeConversationId.value ?: return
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

            // 只删除工具/中间消息，保留助手回复作为旧变体
            messages.drop(lastUserIndex + 1)
                .filter { it.role == "tool" }
                .forEach { repository.deleteMessage(it.id) }

            val app = getApplication<PocketAgentApp>()
            AgentRunService.start(app)
            app.agentRunner.resume(
                conversationId = convId,
                profile = profile,
                systemPrompt = activeRole.value?.systemPrompt.orEmpty(),
                enableUtilityTools = conv.enableUtilityTools,
                enableDeviceTools = conv.enableDeviceTools,
                enableCustomTools = conv.enableCustomTools,
                enableMcpTools = conv.enableMcpTools,
                variantGroupId = groupId.takeIf { it > 0 },
                persona = personaOf(activeRole.value),
                onFinish = { AgentRunService.stop(app) }
            )
        }
    }

    // ------------------------------------------------------------ 变体 / 编辑

    // ------------------------------------------------------------ 语音输入

    private val voiceManager by lazy {
        com.pocketagent.app.voice.VoiceInputManager(getApplication())
    }

    val voiceState: StateFlow<com.pocketagent.app.voice.VoiceState> = voiceManager.state

    private val _voiceResult = MutableStateFlow<String?>(null)
    /** 识别到的最终文本，界面消费后置空。 */
    val voiceResult: StateFlow<String?> = _voiceResult.asStateFlow()

    fun startVoiceInput() {
        _voiceResult.value = null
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
            _miniAppView.value = MiniAppViewState(appId = app.id, loading = true, stateJson = raw)
            renderMiniApp(app, raw, action = "", payload = "")
        }
    }

    /** 处理小程序内的按钮点击：本机执行，不调用大模型。 */
    fun dispatchMiniAppAction(action: String, payload: String = "") {
        val current = _miniAppView.value
        val appId = current.appId
        if (appId == 0L) return
        viewModelScope.launch {
            val app = miniAppRepository.getApp(appId) ?: return@launch
            _miniAppView.value = current.copy(loading = true)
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
                error = result.error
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
                    val ts = call.arg.toLongOrNull()
                    if (ts != null && ts > 0) {
                        reminderRepository.create(
                            title = app.name,
                            triggerAt = ts,
                            note = "来自小程序「${app.name}」",
                            kind = "alarm"
                        )
                        _uiNotice.value = "已设置提醒"
                    }
                }
                "vibrate" -> {
                    val ms = call.arg.toLongOrNull() ?: 30L
                    runCatching {
                        val v = getApplication<android.app.Application>()
                            .getSystemService(android.content.Context.VIBRATOR_SERVICE)
                            as? android.os.Vibrator
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                            v?.vibrate(android.os.VibrationEffect.createOneShot(
                                ms, android.os.VibrationEffect.DEFAULT_AMPLITUDE
                            ))
                        } else {
                            @Suppress("DEPRECATION")
                            v?.vibrate(ms)
                        }
                    }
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
                            val conn = url.openConnection() as java.net.HttpURLConnection
                            conn.connectTimeout = 6000
                            conn.readTimeout = 8000
                            conn.requestMethod = "GET"
                            val body = conn.inputStream.bufferedReader().use { it.readText() }
                            conn.disconnect()
                            miniAppRepository.saveKv(app.id, "http:${call.arg}", body.take(200_000))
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

        val node = result.viewJson?.let { com.pocketagent.app.data.model.UiNodeParser.parse(it) }

        _miniAppView.value = MiniAppViewState(
            appId = app.id,
            loading = false,
            node = node,
            stateJson = result.stateJson ?: stateJson,
            error = if (node == null) "界面解析失败" else null,
            logs = result.logs
        )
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
            val v = getApplication<android.app.Application>()
                .getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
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
            val ctx = getApplication<android.app.Application>()
            ctx.startActivity(
                android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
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

    // ------------------------------------------------------------ 提醒

    fun reminderRepositoryForUi(): com.pocketagent.app.data.repository.ReminderRepository =
        reminderRepository

    val reminders: StateFlow<List<ReminderEntity>> = reminderRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addReminder(title: String, triggerAt: Long, note: String, kind: String, repeat: String) {
        viewModelScope.launch {
            reminderRepository.create(title, triggerAt, note, kind, repeat)
            _uiNotice.value = "已添加提醒「$title」"
        }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch { reminderRepository.delete(id) }
    }

    fun toggleReminder(id: Long, enabled: Boolean) {
        viewModelScope.launch { reminderRepository.setEnabled(id, enabled) }
    }

    fun addReminderToCalendar(reminder: ReminderEntity) {
        viewModelScope.launch {
            reminderRepository.addToSystemCalendar(reminder).fold(
                onSuccess = { _uiNotice.value = "已写入系统日历" },
                onFailure = { _uiNotice.value = "写入日历失败：${it.message}" }
            )
        }
    }

    /** 运行模块视图脚本，得到可渲染的界面 JSON。 */
    private val _moduleView = MutableStateFlow<ModuleViewState>(ModuleViewState())
    val moduleView: StateFlow<ModuleViewState> = _moduleView.asStateFlow()

    fun renderModuleView(module: CustomModuleEntity, inputs: Map<String, String> = emptyMap()) {
        if (module.viewScript.isBlank()) {
            _moduleView.value = ModuleViewState(moduleId = module.id, hasScript = false)
            return
        }
        viewModelScope.launch {
            _moduleView.value = ModuleViewState(moduleId = module.id, hasScript = true, loading = true)
            val result = moduleRepository.renderView(module, inputs)
            val node = result.json?.let { com.pocketagent.app.data.model.UiNodeParser.parse(it) }
            _moduleView.value = ModuleViewState(
                moduleId = module.id,
                hasScript = true,
                loading = false,
                node = node,
                error = result.error
            )
        }
    }

    // ------------------------------------------------------------ 自定义模块

    val customModules: StateFlow<List<CustomModuleEntity>> = moduleRepository.observeModules()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedModuleId = MutableStateFlow(0L)
    val selectedModuleId: StateFlow<Long> = _selectedModuleId.asStateFlow()

    val selectedModuleRecords: StateFlow<List<CustomModuleRecordEntity>> = _selectedModuleId
        .flatMapLatest { id ->
            if (id == 0L) flowOf(emptyList()) else moduleRepository.observeRecords(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectModule(id: Long) { _selectedModuleId.value = id }

    fun deleteModule(id: Long) {
        viewModelScope.launch {
            moduleRepository.deleteModule(id)
            if (_selectedModuleId.value == id) _selectedModuleId.value = 0L
        }
    }

    fun deleteModuleRecord(id: Long) {
        viewModelScope.launch { moduleRepository.deleteRecord(id) }
    }

    /** 手动录入一条模块记录（执行模块脚本）。 */
    fun addModuleRecord(module: CustomModuleEntity, values: Map<String, String>) {
        viewModelScope.launch {
            val (id, result) = moduleRepository.addRecordWithScript(module, values)
            _uiNotice.value = if (id > 0) "已保存记录" else (result.error ?: "保存失败")
        }
    }

    // ------------------------------------------------------------ 旅行计划

    val tripPlans: StateFlow<List<TripPlanEntity>> = tripRepository.observePlans()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedTripId = MutableStateFlow(0L)
    val selectedTripId: StateFlow<Long> = _selectedTripId.asStateFlow()

    val selectedTripStops: StateFlow<List<TripStopEntity>> = _selectedTripId
        .flatMapLatest { id ->
            if (id == 0L) flowOf(emptyList()) else tripRepository.observeStops(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectTrip(id: Long) { _selectedTripId.value = id }

    fun createTrip(title: String, destination: String, startDate: String, days: Int, budget: Double) {
        viewModelScope.launch {
            val id = tripRepository.createPlan(title, destination, startDate, days, budget)
            _selectedTripId.value = id
            _uiNotice.value = "已创建行程「${title}」"
        }
    }

    fun deleteTrip(id: Long) {
        viewModelScope.launch { tripRepository.deletePlan(id) }
    }

    fun toggleTripStop(stopId: Long) {
        viewModelScope.launch { tripRepository.toggleStopDone(stopId) }
    }

    fun deleteTripStop(stopId: Long, planId: Long) {
        viewModelScope.launch { tripRepository.deleteStop(stopId, planId) }
    }

    private val _refreshingVariants = MutableStateFlow(0L)
    val variantRefreshTick: StateFlow<Long> = _refreshingVariants.asStateFlow()

    /** 在变体组内切换显示版本。 */
    fun switchVariant(groupId: Long, messageId: Long) {
        viewModelScope.launch {
            repository.switchVariant(groupId, messageId)
            _refreshingVariants.value = System.currentTimeMillis()
        }
    }

    suspend fun loadVariants(groupId: Long): List<MessageEntity> =
        repository.getVariants(groupId)

    /** 编辑用户消息：更新内容并丢弃其后的全部回复，重新生成。 */
    fun editUserMessage(messageId: Long, newText: String) {
        if (runState.value.isRunning) return
        val convId = _activeConversationId.value ?: return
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
            messages.drop(targetIndex + 1).forEach { repository.deleteMessage(it.id) }

            val app = getApplication<PocketAgentApp>()
            AgentRunService.start(app)
            app.agentRunner.resume(
                conversationId = convId,
                profile = profile,
                systemPrompt = activeRole.value?.systemPrompt.orEmpty(),
                enableUtilityTools = conv.enableUtilityTools,
                enableDeviceTools = conv.enableDeviceTools,
                enableCustomTools = conv.enableCustomTools,
                enableMcpTools = conv.enableMcpTools,
                persona = personaOf(activeRole.value),
                onFinish = { AgentRunService.stop(app) }
            )
        }
    }

    fun saveApiProfile(profile: ApiProfile, onSaved: (() -> Unit)? = null) {
        viewModelScope.launch {
            val savedId = repository.saveProfile(profile)
            activeConversation.value?.let { conv ->
                if (conv.profileId == null || profile.isDefault) {
                    repository.updateConversation(conv.copy(profileId = savedId))
                }
            }
            _uiNotice.value = "API 配置「${profile.name}」已保存"
            onSaved?.invoke()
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

    fun saveNote(title: String, content: String) {
        viewModelScope.launch {
            repository.saveNote(title, content)
        }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch {
            repository.deleteNote(id)
        }
    }
}

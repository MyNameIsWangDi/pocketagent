package com.pocketagent.app

import android.app.Application
import com.pocketagent.app.agent.AgentOrchestrator
import com.pocketagent.app.agent.AgentRunner
import com.pocketagent.app.agent.tools.ToolRegistry
import com.pocketagent.app.data.local.AppDatabase
import com.pocketagent.app.data.remote.OpenAiClient
import com.pocketagent.app.data.repository.AgentRepository
import com.pocketagent.app.data.repository.FeatureRepository
import com.pocketagent.app.data.repository.MiniAppRepository
import com.pocketagent.app.data.repository.ShortcutRepository
import com.pocketagent.app.data.repository.UsageRepository
import com.pocketagent.app.data.security.KeystoreSecretCipher
import com.pocketagent.app.mcp.McpClient
import com.pocketagent.app.mcp.McpRegistryClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

class PocketAgentApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val oauthRefreshLocks = ConcurrentHashMap<Long, Mutex>()

    val cipher: KeystoreSecretCipher by lazy { KeystoreSecretCipher() }

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val repository: AgentRepository by lazy {
        AgentRepository(database, cipher)
    }
    val featureRepository: FeatureRepository by lazy { FeatureRepository(database) }
    val usageRepository: UsageRepository by lazy { UsageRepository(database) }
    val shortcutRepository: ShortcutRepository by lazy { ShortcutRepository(database) }
    val miniAppRepository: MiniAppRepository by lazy { MiniAppRepository(database) }
    val skillRepository: com.pocketagent.app.data.repository.SkillRepository by lazy {
        com.pocketagent.app.data.repository.SkillRepository(database)
    }
    val connectorRepository: com.pocketagent.app.data.repository.AppConnectorRepository by lazy {
        com.pocketagent.app.data.repository.AppConnectorRepository(database, this, cipher)
    }
    val goalRepository: com.pocketagent.app.data.repository.GoalRepository by lazy {
        com.pocketagent.app.data.repository.GoalRepository(database)
    }
    val hookRepository: com.pocketagent.app.data.repository.AgentHookRepository by lazy {
        com.pocketagent.app.data.repository.AgentHookRepository(database)
    }
    val openAiClient: OpenAiClient by lazy { OpenAiClient() }
    val mcpClient: McpClient by lazy {
        McpClient(
            tokenProvider = { serverId -> refreshOAuthToken(serverId) }
        )
    }
    val mcpRegistryClient: McpRegistryClient by lazy { McpRegistryClient() }

    /**
     * MCP OAuth 令牌：命中缓存直接返回，过期则按服务器加锁并用 refresh_token 续期。
     */
    private suspend fun refreshOAuthToken(serverId: Long): String? {
        val lock = oauthRefreshLocks.getOrPut(serverId) { Mutex() }
        return lock.withLock {
            val server = featureRepository.getMcpServer(serverId) ?: return@withLock null
            val stored = featureRepository.getMcpToken(serverId) ?: return@withLock null
            val access = cipher.decrypt(stored.accessTokenEnc)
            val now = System.currentTimeMillis()
            if (access.isNotBlank() && (stored.expiresAt == 0L || stored.expiresAt > now + 30_000)) {
                return@withLock access
            }
            val refresh = cipher.decrypt(stored.refreshTokenEnc)
            if (refresh.isBlank()) return@withLock access.takeIf { it.isNotBlank() }

            val result = com.pocketagent.app.mcp.McpOAuth.refresh(server, refresh)
            result.fold(
                onSuccess = { set ->
                    featureRepository.saveMcpToken(
                        com.pocketagent.app.data.local.McpOAuthTokenEntity(
                            serverId = serverId,
                            accessTokenEnc = cipher.encrypt(set.accessToken),
                            refreshTokenEnc = cipher.encrypt(set.refreshToken ?: refresh),
                            tokenType = set.tokenType,
                            scope = set.scope,
                            expiresAt = set.expiresAt
                        )
                    )
                    set.accessToken
                },
                onFailure = {
                    // 仅在原 token 尚未完全过期时兜底返回，否则返回 null 避免携带失效令牌循环 401
                    if (stored.expiresAt == 0L || stored.expiresAt > now) {
                        access.takeIf { it.isNotBlank() }
                    } else null
                }
            )
        }
    }
    val toolRegistry: ToolRegistry by lazy {
        ToolRegistry(
            this, repository, featureRepository,
            shortcutRepository, miniAppRepository, goalRepository, mcpClient,
            connectorRepository
        )
    }
    val orchestrator: AgentOrchestrator by lazy {
        AgentOrchestrator(
            repository, openAiClient, toolRegistry,
            usageRepository, shortcutRepository, goalRepository,
            hookRepository
        )
    }

    /** 应用级 Agent 运行器：生成任务不随 Activity 销毁而中断。 */
    val agentRunner: AgentRunner by lazy { AgentRunner(repository, orchestrator) }

    override fun onCreate() {
        super.onCreate()
        // 先装崩溃留痕：一次性闪退也能在下次启动时把栈交出来
        CrashGuard.install(this)
        // 给非 Composable 处（如卡片渲染里的复制按钮）提供全局 Context
        com.pocketagent.app.ui.components.AppContextHolder.context = applicationContext
        appScope.launch {
            // 每个初始化各管各的：任何一个失败都不该把整个进程带崩
            runCatching { repository.ensureBuiltInRoles() }
            runCatching { repository.ensureDefaultApiProfile(this@PocketAgentApp) }
            // 内置小程序（记账本 / 行程计划）：代码只读，AI 可操作数据
            runCatching { miniAppRepository.ensureBuiltInApps() }
            // 内置技能：正文只读，可启用/停用
            runCatching { skillRepository.ensureBuiltInSkills() }
            // 内置应用连接器（抖音等）
            runCatching { connectorRepository.ensureBuiltInConnectors() }
        }
        // 在 Application 作用域监听悬浮窗「中断」信号，避免 Activity 被销毁后中断按钮失灵
        appScope.launch {
            com.pocketagent.app.agent.AgentActionBus.stopRequests.collect { convId ->
                if (convId > 0L) agentRunner.cancel(convId) else agentRunner.cancelAll()
                com.pocketagent.app.agent.AgentRunService.stop(this@PocketAgentApp)
            }
        }
    }
}

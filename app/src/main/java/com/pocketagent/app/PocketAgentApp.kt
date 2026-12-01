package com.pocketagent.app

import android.app.Application
import com.pocketagent.app.agent.AgentOrchestrator
import com.pocketagent.app.agent.AgentRunner
import com.pocketagent.app.agent.tools.ToolRegistry
import com.pocketagent.app.data.local.AppDatabase
import com.pocketagent.app.data.remote.OpenAiClient
import com.pocketagent.app.data.repository.AgentRepository
import com.pocketagent.app.data.repository.CustomModuleRepository
import com.pocketagent.app.data.repository.FeatureRepository
import com.pocketagent.app.data.repository.MiniAppRepository
import com.pocketagent.app.data.repository.ReminderRepository
import com.pocketagent.app.data.repository.ShortcutRepository
import com.pocketagent.app.data.repository.TripRepository
import com.pocketagent.app.data.repository.UsageRepository
import com.pocketagent.app.data.security.KeystoreSecretCipher
import com.pocketagent.app.mcp.McpClient
import com.pocketagent.app.mcp.McpRegistryClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PocketAgentApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val cipher: KeystoreSecretCipher by lazy { KeystoreSecretCipher() }

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val repository: AgentRepository by lazy {
        AgentRepository(database, cipher)
    }
    val featureRepository: FeatureRepository by lazy { FeatureRepository(database) }
    val usageRepository: UsageRepository by lazy { UsageRepository(database) }
    val tripRepository: TripRepository by lazy { TripRepository(database) }
    val moduleRepository: CustomModuleRepository by lazy { CustomModuleRepository(database) }
    val reminderRepository: ReminderRepository by lazy { ReminderRepository(database, this) }
    val shortcutRepository: ShortcutRepository by lazy { ShortcutRepository(database) }
    val miniAppRepository: MiniAppRepository by lazy { MiniAppRepository(database) }
    val goalRepository: com.pocketagent.app.data.repository.GoalRepository by lazy {
        com.pocketagent.app.data.repository.GoalRepository(database)
    }
    val openAiClient: OpenAiClient by lazy { OpenAiClient() }
    val mcpClient: McpClient by lazy {
        McpClient(
            tokenProvider = { serverId -> refreshOAuthToken(serverId) }
        )
    }
    val mcpRegistryClient: McpRegistryClient by lazy { McpRegistryClient() }

    /**
     * MCP OAuth 令牌：命中缓存直接返回，过期则用 refresh_token 续期。
     */
    private suspend fun refreshOAuthToken(serverId: Long): String? {
        val server = featureRepository.getMcpServer(serverId) ?: return null
        val stored = featureRepository.getMcpToken(serverId) ?: return null
        val cipher = cipher
        val access = cipher.decrypt(stored.accessTokenEnc)
        val now = System.currentTimeMillis()
        if (access.isNotBlank() && (stored.expiresAt == 0L || stored.expiresAt > now + 30_000)) {
            return access
        }
        val refresh = cipher.decrypt(stored.refreshTokenEnc)
        if (refresh.isBlank()) return access.takeIf { it.isNotBlank() }

        val result = com.pocketagent.app.mcp.McpOAuth.refresh(server, refresh)
        return result.fold(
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
            onFailure = { access.takeIf { it.isNotBlank() } }
        )
    }
    val toolRegistry: ToolRegistry by lazy {
        ToolRegistry(
            this, repository, featureRepository,
            tripRepository, moduleRepository, reminderRepository,
            shortcutRepository, miniAppRepository, goalRepository, mcpClient
        )
    }
    val orchestrator: AgentOrchestrator by lazy {
        AgentOrchestrator(
            repository, openAiClient, toolRegistry,
            usageRepository, shortcutRepository, goalRepository
        )
    }

    /** 应用级 Agent 运行器：生成任务不随 Activity 销毁而中断。 */
    val agentRunner: AgentRunner by lazy { AgentRunner(repository, orchestrator) }

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            repository.ensureBuiltInRoles()
            repository.ensureDefaultApiProfile(this@PocketAgentApp)
        }
    }
}

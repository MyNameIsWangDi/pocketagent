package com.pocketagent.app.data.repository

import android.content.Context
import android.net.Uri
import com.pocketagent.app.data.connectors.BuiltInConnectors
import com.pocketagent.app.data.connectors.PlatformOAuthClient
import com.pocketagent.app.data.local.AppConnectorEntity
import com.pocketagent.app.data.local.AppConnectorTokenEntity
import com.pocketagent.app.data.local.AppDatabase
import com.pocketagent.app.data.security.SecretCipher
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 连接应用仓库（开放平台 OAuth）。
 *
 * 职责：
 *  - 播种内置连接器（抖音）；
 *  - 保存/读取 client_key、client_secret（加密）；
 *  - 发起 OAuth：生成授权 URL、处理回调换令牌、自动刷新过期令牌；
 *  - 执行动作：按 actionsJson 调官方 REST 接口。
 */
class AppConnectorRepository(
    private val db: AppDatabase,
    private val context: Context,
    private val cipher: SecretCipher
) {

    private val dao = db.appConnectorDao()
    private val json = Json { ignoreUnknownKeys = true }

    fun observeAll(): Flow<List<AppConnectorEntity>> = dao.observeAll()

    suspend fun getAll(): List<AppConnectorEntity> = dao.getAll()

    suspend fun getEnabled(): List<AppConnectorEntity> = dao.getEnabled()

    suspend fun getById(id: Long): AppConnectorEntity? = dao.getById(id)

    suspend fun findByKey(key: String): AppConnectorEntity? = dao.findByKey(key)

    suspend fun getByKeyOrName(keyOrName: String?): AppConnectorEntity? {
        val q = keyOrName?.trim().orEmpty()
        if (q.isBlank()) return null
        dao.findByKey(q.lowercase())?.let { return it }
        return dao.getAll().firstOrNull {
            it.name.equals(q, ignoreCase = true) ||
                it.key.equals(q, ignoreCase = true) ||
                it.name.contains(q, ignoreCase = true) ||
                it.key.contains(q.lowercase())
        }
    }

    /** 播种内置连接器：保留用户的 client_key/secret 与启用开关。 */
    suspend fun ensureBuiltInConnectors() {
        BuiltInConnectors.all.forEach { spec ->
            val existing = dao.findByKey(spec.key)
            if (existing == null) {
                dao.insert(spec)
            } else {
                val changed = existing.authorizeUrl != spec.authorizeUrl ||
                    existing.tokenUrl != spec.tokenUrl ||
                    existing.refreshUrl != spec.refreshUrl ||
                    existing.actionsJson != spec.actionsJson ||
                    existing.name != spec.name ||
                    existing.description != spec.description ||
                    existing.apiBase != spec.apiBase ||
                    !existing.builtIn
                if (changed) {
                    dao.insert(
                        existing.copy(
                            name = spec.name,
                            emoji = spec.emoji,
                            description = spec.description,
                            authType = spec.authType,
                            authorizeUrl = spec.authorizeUrl,
                            tokenUrl = spec.tokenUrl,
                            refreshUrl = spec.refreshUrl,
                            scopes = existing.scopes.ifBlank { spec.scopes },
                            redirectUri = existing.redirectUri.ifBlank { spec.redirectUri },
                            apiBase = spec.apiBase,
                            actionsJson = spec.actionsJson,
                            builtIn = true,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            }
        }
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) {
        val cur = dao.getById(id) ?: return
        dao.insert(cur.copy(enabled = enabled, updatedAt = System.currentTimeMillis()))
    }

    /** 保存配置（client_key / secret / scopes / redirect）。内置连接器允许改这些。 */
    suspend fun saveConfig(
        id: Long,
        clientKey: String,
        clientSecret: String,
        scopes: String,
        redirectUri: String
    ): Boolean {
        val cur = dao.getById(id) ?: return false
        val secretEnc = if (clientSecret.isBlank()) cur.clientSecretEnc
        else runCatching { cipher.encrypt(clientSecret) }.getOrDefault(cur.clientSecretEnc)
        dao.insert(
            cur.copy(
                clientKey = clientKey.trim(),
                clientSecretEnc = secretEnc,
                scopes = scopes.trim(),
                redirectUri = redirectUri.trim().ifBlank { BuiltInConnectors.DEFAULT_REDIRECT },
                updatedAt = System.currentTimeMillis()
            )
        )
        return true
    }

    fun clientSecretOf(connector: AppConnectorEntity): String =
        runCatching { cipher.decrypt(connector.clientSecretEnc) }.getOrDefault("")

    /** 是否已配置可发起授权的必要信息。 */
    fun isConfigured(connector: AppConnectorEntity): Boolean =
        connector.clientKey.isNotBlank() &&
            clientSecretOf(connector).isNotBlank() &&
            connector.authorizeUrl.isNotBlank()

    // ------------------------------------------------------------ OAuth

    private fun prefs() = context.getSharedPreferences("connector_oauth", Context.MODE_PRIVATE)

    /** 生成授权 URL，并暂存 state（回调时校验）。 */
    fun buildAuthUrl(connector: AppConnectorEntity): String? {
        if (!isConfigured(connector)) return null
        val state = PlatformOAuthClient.newState()
        val url = PlatformOAuthClient.buildAuthUrl(connector, state) ?: return null
        prefs().edit()
            .putString("state", state)
            .putLong("connector_id", connector.id)
            .apply()
        return url
    }

    /** 处理回调：校验 state → 用 code 换令牌 → 加密存库。 */
    suspend fun handleCallback(uri: Uri): Result<Long> {
        val expectedState = prefs().getString("state", null).orEmpty()
        val connectorId = prefs().getLong("connector_id", 0L)
        // 无论成败都清掉，避免重放
        prefs().edit().remove("state").remove("connector_id").apply()

        if (connectorId <= 0L) {
            return Result.failure(IllegalStateException("没有进行中的授权请求"))
        }
        val connector = dao.getById(connectorId)
            ?: return Result.failure(IllegalStateException("授权对应的连接器不存在"))

        val codeResult = PlatformOAuthClient.parseCallback(uri, expectedState)
        val code = codeResult.getOrElse { return Result.failure(it) }

        val tokenResult = PlatformOAuthClient.exchangeCode(
            connector,
            code,
            clientSecretOf(connector)
        )
        return tokenResult.mapCatching { set ->
            dao.saveToken(
                AppConnectorTokenEntity(
                    connectorId = connector.id,
                    accessTokenEnc = cipher.encrypt(set.accessToken),
                    refreshTokenEnc = cipher.encrypt(set.refreshToken.orEmpty()),
                    openId = set.openId,
                    scope = set.scope,
                    expiresAt = set.expiresAt
                )
            )
            dao.markConnected(connector.id, System.currentTimeMillis())
            connector.id
        }
    }

    /** 读取令牌，必要时自动刷新。返回 (accessToken, openId)。 */
    suspend fun validToken(connector: AppConnectorEntity): Result<Pair<String, String>> {
        val stored = dao.getToken(connector.id)
            ?: return Result.failure(IllegalStateException("尚未授权，请先在「连接应用」里点连接"))
        val access = runCatching { cipher.decrypt(stored.accessTokenEnc) }.getOrDefault("")
        val now = System.currentTimeMillis()
        val fresh = stored.expiresAt == 0L || stored.expiresAt > now + 60_000

        if (access.isNotBlank() && fresh) return Result.success(access to stored.openId)

        // 过期：尝试刷新
        val refresh = runCatching { cipher.decrypt(stored.refreshTokenEnc) }.getOrDefault("")
        if (refresh.isBlank()) {
            return Result.failure(IllegalStateException("授权已过期且无刷新令牌，请重新连接授权"))
        }
        val refreshed = PlatformOAuthClient.refresh(connector, refresh, clientSecretOf(connector))
        return refreshed.mapCatching { set ->
            dao.saveToken(
                stored.copy(
                    accessTokenEnc = cipher.encrypt(set.accessToken),
                    refreshTokenEnc = cipher.encrypt(set.refreshToken ?: refresh),
                    openId = set.openId.ifBlank { stored.openId },
                    scope = set.scope.ifBlank { stored.scope },
                    expiresAt = set.expiresAt,
                    updatedAt = System.currentTimeMillis()
                )
            )
            set.accessToken to set.openId.ifBlank { stored.openId }
        }
    }

    suspend fun disconnect(id: Long) {
        dao.clearToken(id)
        val cur = dao.getById(id)
        if (cur != null) {
            dao.insert(cur.copy(lastConnectedAt = 0, updatedAt = System.currentTimeMillis()))
        }
    }

    /** 是否已授权（有令牌且未过期，或有刷新令牌）。 */
    suspend fun isAuthorized(connector: AppConnectorEntity): Boolean {
        val t = dao.getToken(connector.id) ?: return false
        val access = runCatching { cipher.decrypt(t.accessTokenEnc) }.getOrDefault("")
        val refresh = runCatching { cipher.decrypt(t.refreshTokenEnc) }.getOrDefault("")
        return access.isNotBlank() || refresh.isNotBlank()
    }

    // ------------------------------------------------------------ 动作执行

    data class ActionInfo(
        val action: String,
        val label: String,
        val description: String,
        val method: String,
        val path: String,
        val needOpenId: Boolean,
        val params: List<String>
    )

    fun actionsOf(connector: AppConnectorEntity): List<ActionInfo> = runCatching {
        val arr = json.parseToJsonElement(connector.actionsJson) as JsonArray
        arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            fun s(k: String) = (o[k] as? JsonPrimitive)?.content
            val action = s("action") ?: return@mapNotNull null
            ActionInfo(
                action = action,
                label = s("label") ?: action,
                description = s("desc").orEmpty(),
                method = s("method") ?: "GET",
                path = s("path").orEmpty(),
                needOpenId = s("needOpenId")?.equals("true", true) == true,
                params = (o["params"] as? JsonArray)
                    ?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty()
            )
        }
    }.getOrDefault(emptyList())

    /**
     * 执行动作：自动带上 access_token / open_id，返回接口原始 JSON。
     */
    suspend fun runAction(
        connector: AppConnectorEntity,
        action: String,
        params: Map<String, String>
    ): Result<String> {
        val info = actionsOf(connector).firstOrNull { it.action.equals(action, true) }
            ?: return Result.failure(
                IllegalStateException(
                    "该应用没有「$action」动作。可用：" +
                        actionsOf(connector).joinToString("、") { it.action }
                )
            )

        val token = validToken(connector).getOrElse { return Result.failure(it) }
        val (accessToken, openId) = token

        val query = LinkedHashMap<String, String>()
        info.params.forEach { key ->
            params[key]?.takeIf { it.isNotBlank() }?.let { query[key] = it }
        }
        val path = if (info.path.isBlank()) {
            params["path"]?.takeIf { it.isNotBlank() }
                ?: return Result.failure(IllegalStateException("该动作需要 path 参数"))
        } else info.path
        // raw_api 允许把额外查询串塞进 query 参数
        params["query"]?.takeIf { it.isNotBlank() }?.let { extra ->
            extra.split("&").forEach { pair ->
                val k = pair.substringBefore("=", "")
                val v = pair.substringAfter("=", "")
                if (k.isNotBlank()) query[k] = v
            }
        }

        return PlatformOAuthClient.callApi(
            connector = connector,
            path = path,
            query = query,
            accessToken = accessToken,
            openId = if (info.needOpenId) openId else ""
        ).onSuccess {
            dao.markConnected(connector.id, System.currentTimeMillis())
        }
    }
}

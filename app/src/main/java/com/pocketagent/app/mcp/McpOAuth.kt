package com.pocketagent.app.mcp

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.pocketagent.app.data.local.McpServerEntity
import com.pocketagent.app.data.security.SecretCipher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.TimeUnit

/**
 * MCP 的 OAuth 2.0 授权码流程（带 PKCE）。
 * 用户在浏览器完成授权后，通过 pocketagent://mcp/oauth 回调带回 code。
 */
object McpOAuth {

    const val REDIRECT_URI = "pocketagent://mcp/oauth"

    private val prefs = "pocket_agent_oauth"
    private const val KEY_STATE = "pending_state"
    private const val KEY_VERIFIER = "pending_verifier"
    private const val KEY_SERVER_ID = "pending_server_id"

    private val http = com.pocketagent.app.data.remote.HttpClients.base.newBuilder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    data class AuthRequest(
        val url: String,
        val state: String,
        val verifier: String
    )

    /** 生成授权 URL 并保存 state / code_verifier。 */
    fun buildAuthRequest(
        context: Context,
        server: McpServerEntity,
        clientIdOverride: String? = null
    ): AuthRequest? {
        val authorizeUrl = server.oauthAuthorizeUrl.ifBlank { return null }
        val clientId = clientIdOverride?.takeIf { it.isNotBlank() } ?: server.oauthClientId
        if (clientId.isBlank()) return null

        val state = randomToken(24)
        val verifier = randomToken(48)
        val challenge = pkceChallenge(verifier)

        val uri = Uri.parse(authorizeUrl).buildUpon()
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("state", state)
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .apply {
                server.oauthScopes.takeIf { it.isNotBlank() }?.let {
                    appendQueryParameter("scope", it)
                }
            }
            .build()

        context.getSharedPreferences(prefs, Context.MODE_PRIVATE).edit()
            .putString(KEY_STATE, state)
            .putString(KEY_VERIFIER, verifier)
            .putLong(KEY_SERVER_ID, server.id)
            .apply()

        return AuthRequest(url = uri.toString(), state = state, verifier = verifier)
    }

    fun pendingServerId(context: Context): Long =
        context.getSharedPreferences(prefs, Context.MODE_PRIVATE).getLong(KEY_SERVER_ID, 0L)

    fun launchAuth(context: Context, url: String): Boolean = runCatching {
        val uri = Uri.parse(url)
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") return@runCatching false
        context.startActivity(
            Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    }.getOrDefault(false)

    /** 从回调 URI 中解析 code 并换取 token。 */
    suspend fun handleCallback(
        context: Context,
        callbackUri: Uri,
        server: McpServerEntity
    ): Result<TokenSet> = withContext(Dispatchers.IO) {
        val prefsStore = context.getSharedPreferences(prefs, Context.MODE_PRIVATE)
        try {
            runCatching {
                val expectedState = prefsStore.getString(KEY_STATE, null)
                val verifier = prefsStore.getString(KEY_VERIFIER, null)
                val expectedServerId = prefsStore.getLong(KEY_SERVER_ID, -1L)

                val error = callbackUri.getQueryParameter("error")
                if (!error.isNullOrBlank()) {
                    val desc = callbackUri.getQueryParameter("error_description").orEmpty()
                    throw IllegalStateException("授权被拒绝: $error $desc")
                }

                val code = callbackUri.getQueryParameter("code")
                    ?: throw IllegalStateException("回调中缺少 code 参数")
                val state = callbackUri.getQueryParameter("state")
                // Fail-closed：expectedState 缺失或与回调不一致、或服务器 ID 不匹配，一律拒绝
                if (expectedState.isNullOrBlank() || state != expectedState) {
                    throw IllegalStateException("state 校验失败，可能存在 CSRF 风险或授权会话已过期")
                }
                if (expectedServerId > 0L && expectedServerId != server.id) {
                    throw IllegalStateException("回调对应的服务器与当前授权目标不一致")
                }
                if (verifier.isNullOrBlank()) {
                    throw IllegalStateException("本地缺少 code_verifier，请重新发起授权")
                }
                if (server.oauthTokenUrl.isBlank()) {
                    throw IllegalStateException("该服务器未配置 token 端点")
                }

                val form = FormBody.Builder()
                    .add("grant_type", "authorization_code")
                    .add("code", code)
                    .add("redirect_uri", REDIRECT_URI)
                    .add("client_id", server.oauthClientId)
                    .add("code_verifier", verifier)
                    .apply {
                        if (server.oauthClientSecret.isNotBlank()) {
                            add("client_secret", server.oauthClientSecret)
                        }
                    }
                    .build()

                val request = Request.Builder()
                    .url(server.oauthTokenUrl)
                    .post(form)
                    .header("Accept", "application/json")
                    .build()

                http.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw IllegalStateException("换取令牌失败 HTTP ${response.code}: ${raw.take(240)}")
                    }
                    parseTokenResponse(raw)
                }
            }
        } finally {
            prefsStore.edit()
                .remove(KEY_STATE)
                .remove(KEY_VERIFIER)
                .remove(KEY_SERVER_ID)
                .apply()
        }
    }

    /** 使用 refresh_token 续期。 */
    suspend fun refresh(server: McpServerEntity, refreshToken: String): Result<TokenSet> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (server.oauthTokenUrl.isBlank()) {
                    throw IllegalStateException("未配置 token 端点")
                }
                val form = FormBody.Builder()
                    .add("grant_type", "refresh_token")
                    .add("refresh_token", refreshToken)
                    .add("client_id", server.oauthClientId)
                    .apply {
                        if (server.oauthClientSecret.isNotBlank()) {
                            add("client_secret", server.oauthClientSecret)
                        }
                    }
                    .build()

                val request = Request.Builder()
                    .url(server.oauthTokenUrl)
                    .post(form)
                    .header("Accept", "application/json")
                    .build()

                http.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw IllegalStateException("刷新令牌失败 HTTP ${response.code}: ${raw.take(240)}")
                    }
                    parseTokenResponse(raw)
                }
            }
        }

    data class TokenSet(
        val accessToken: String,
        val refreshToken: String?,
        val tokenType: String,
        val scope: String,
        val expiresAt: Long
    )

    private fun parseTokenResponse(raw: String): TokenSet {
        val obj = json.parseToJsonElement(raw) as? JsonObject
            ?: throw IllegalStateException("令牌响应不是 JSON 对象")
        fun str(key: String): String? = (obj[key] as? JsonPrimitive)?.content
        str("error")?.takeIf { it.isNotBlank() }?.let { err ->
            val desc = str("error_description").orEmpty()
            throw IllegalStateException("OAuth 返回错误: $err $desc".trim())
        }
        val access = str("access_token") ?: throw IllegalStateException("响应缺少 access_token")
        val expiresIn = str("expires_in")?.toLongOrNull() ?: 0L
        return TokenSet(
            accessToken = access,
            refreshToken = str("refresh_token"),
            tokenType = str("token_type") ?: "Bearer",
            scope = str("scope").orEmpty(),
            expiresAt = if (expiresIn > 0) System.currentTimeMillis() + expiresIn * 1000 else 0L
        )
    }

    /** 生成授权页 URL 的 query 编码小工具（供单元测试使用）。 */
    fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    fun pkceChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    fun randomToken(bytes: Int): String {
        val buffer = ByteArray(bytes)
        SecureRandom().nextBytes(buffer)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buffer)
    }
}

package com.pocketagent.app.data.connectors

import android.net.Uri
import com.pocketagent.app.data.local.AppConnectorEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.TimeUnit

/**
 * 开放平台 OAuth 客户端（当前适配抖音开放平台）。
 *
 * 流程：
 *  1. [buildAuthUrl] 生成授权页地址，带上 state（CSRF 防护）；
 *  2. 用户在浏览器/WebView 里登录并同意，回调 `pocketagent://connector/oauth?code=…&state=…`；
 *  3. [exchangeCode] 用 code 换 access_token + refresh_token + open_id；
 *  4. [refresh] 在过期前续期；
 *  5. [callApi] 带上 access_token（和 open_id）调官方 REST 接口。
 *
 * 抖音的 token 响应体形如：
 *   { "data": { "access_token": "...", "refresh_token": "...", "open_id": "...",
 *               "expires_in": 1296000, "scope": "..." }, "message": "success" }
 * 也兼容顶层直接给字段的写法。
 */
object PlatformOAuthClient {

    private val json = Json { ignoreUnknownKeys = true }

    private val http = com.pocketagent.app.data.remote.HttpClients.base.newBuilder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    data class TokenSet(
        val accessToken: String,
        val refreshToken: String?,
        val openId: String,
        val scope: String,
        val expiresAt: Long
    )

    /** 生成 state，用于回调校验。 */
    fun newState(): String {
        val buf = ByteArray(18)
        SecureRandom().nextBytes(buf)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buf)
    }

    /** 构造授权页 URL（纯字符串实现，便于单元测试）。 */
    fun buildAuthUrl(connector: AppConnectorEntity, state: String): String? {
        if (connector.authorizeUrl.isBlank() || connector.clientKey.isBlank()) return null
        val base = connector.authorizeUrl.toHttpUrlOrNull() ?: return null
        val builder = base.newBuilder()
            .addQueryParameter("response_type", "code")
            .addQueryParameter("client_key", connector.clientKey)
            .addQueryParameter("redirect_uri", connector.redirectUri)
            .addQueryParameter("state", state)
        connector.scopes.takeIf { it.isNotBlank() }?.let {
            builder.addQueryParameter("scope", it)
        }
        return builder.build().toString()
    }

    /** 从回调 URI 中取 code，并校验 state。 */
    fun parseCallback(uri: Uri, expectedState: String): Result<String> =
        parseCallbackQuery(uri.encodedQuery.orEmpty(), expectedState)

    /**
     * 从 query 串中解析 code 并校验 state（纯字符串实现，便于单元测试）。
     *
     * 注意：不能用 HttpUrl.Builder().query(...).build()，它要求 scheme/host，
     * 只给 query 会直接抛错。这里手工按 & 与 = 切分并做 URL 解码。
     */
    fun parseCallbackQuery(query: String, expectedState: String): Result<String> {
        val params = LinkedHashMap<String, String>()
        query.trim().removePrefix("?").split("&").forEach { pair ->
            if (pair.isBlank()) return@forEach
            val rawKey = pair.substringBefore("=", "")
            val rawValue = if (pair.contains("=")) pair.substringAfter("=") else ""
            if (rawKey.isBlank()) return@forEach
            val key = decodeComponent(rawKey)
            val value = decodeComponent(rawValue)
            if (key !in params) params[key] = value
        }

        params["error"]?.takeIf { it.isNotBlank() }?.let { err ->
            val desc = params["error_description"].orEmpty()
            return Result.failure(IllegalStateException("授权被拒绝：$err $desc"))
        }
        val state = params["state"]
        if (expectedState.isBlank() || state != expectedState) {
            return Result.failure(
                IllegalStateException("state 校验失败，可能存在 CSRF 风险或授权会话已过期")
            )
        }
        val code = params["code"] ?: params["authorization_code"]
        if (code.isNullOrBlank()) {
            return Result.failure(IllegalStateException("回调里没有 code 参数"))
        }
        return Result.success(code)
    }

    /** URL 解码：%XX 与 + 号。 */
    private fun decodeComponent(s: String): String = runCatching {
        java.net.URLDecoder.decode(s, "UTF-8")
    }.getOrDefault(s)

    /** 用授权码换取令牌。 */
    suspend fun exchangeCode(
        connector: AppConnectorEntity,
        code: String,
        clientSecret: String
    ): Result<TokenSet> = withContext(Dispatchers.IO) {
        runCatching {
            if (connector.tokenUrl.isBlank()) throw IllegalStateException("未配置 token 端点")
            val form = FormBody.Builder()
                .add("client_key", connector.clientKey)
                .add("client_secret", clientSecret)
                .add("code", code)
                .add("grant_type", "authorization_code")
                .build()
            postForm(connector.tokenUrl, form)
        }
    }

    /** 刷新令牌。 */
    suspend fun refresh(
        connector: AppConnectorEntity,
        refreshToken: String,
        clientSecret: String
    ): Result<TokenSet> = withContext(Dispatchers.IO) {
        runCatching {
            val url = connector.refreshUrl.ifBlank { connector.tokenUrl }
            if (url.isBlank()) throw IllegalStateException("未配置 refresh 端点")
            val form = FormBody.Builder()
                .add("client_key", connector.clientKey)
                .add("grant_type", "refresh_token")
                .add("refresh_token", refreshToken)
                .apply { if (clientSecret.isNotBlank()) add("client_secret", clientSecret) }
                .build()
            postForm(url, form)
        }
    }

    private fun postForm(url: String, form: FormBody): TokenSet {
        val req = Request.Builder()
            .url(url)
            .post(form)
            .header("Accept", "application/json")
            .build()
        http.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("换取令牌失败 HTTP ${resp.code}: ${raw.take(240)}")
            }
            return parseToken(raw)
        }
    }

    /** 兼容 `{data:{...}}` 与顶层字段两种返回。 */
    private fun parseToken(raw: String): TokenSet {
        val root = json.parseToJsonElement(raw).jsonObject
        val data = (root["data"] as? JsonObject) ?: root
        fun s(key: String): String? = (data[key] as? JsonPrimitive)?.content
        fun topStr(key: String): String? = (root[key] as? JsonPrimitive)?.content

        val errMsg = topStr("message") ?: s("description")
        val access = s("access_token") ?: topStr("access_token")
        if (access.isNullOrBlank()) {
            throw IllegalStateException("响应缺少 access_token：${errMsg ?: raw.take(200)}")
        }
        val expiresIn = (s("expires_in") ?: topStr("expires_in"))?.toLongOrNull() ?: 0L
        return TokenSet(
            accessToken = access,
            refreshToken = s("refresh_token") ?: topStr("refresh_token"),
            openId = s("open_id") ?: topStr("open_id").orEmpty(),
            scope = s("scope") ?: topStr("scope").orEmpty(),
            expiresAt = if (expiresIn > 0) System.currentTimeMillis() + expiresIn * 1000 else 0L
        )
    }

    /**
     * 调官方 REST 接口。
     *
     * @param path  以 / 开头的接口路径
     * @param query 额外 query 参数
     */
    suspend fun callApi(
        connector: AppConnectorEntity,
        path: String,
        query: Map<String, String>,
        accessToken: String,
        openId: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val base = connector.apiBase.ifBlank { "https://open.douyin.com" }.trimEnd('/')
            val p = if (path.startsWith("/")) path else "/$path"
            val builder = Uri.parse(base + p).buildUpon()
            builder.appendQueryParameter("access_token", accessToken)
            if (openId.isNotBlank()) builder.appendQueryParameter("open_id", openId)
            query.forEach { (k, v) -> if (v.isNotBlank()) builder.appendQueryParameter(k, v) }

            val req = Request.Builder()
                .url(builder.build().toString())
                .get()
                .header("Accept", "application/json")
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("HTTP ${resp.code}: ${raw.take(240)}")
                }
                // 抖音业务错误码放在 data.error_code
                val errCode = runCatching {
                    val root = json.parseToJsonElement(raw).jsonObject
                    val data = (root["data"] as? JsonObject) ?: root
                    (data["error_code"] as? JsonPrimitive)?.content?.toIntOrNull()
                }.getOrNull()
                if (errCode != null && errCode != 0) {
                    val msg = runCatching {
                        val root = json.parseToJsonElement(raw).jsonObject
                        val data = (root["data"] as? JsonObject) ?: root
                        (data["description"] as? JsonPrimitive)?.content
                    }.getOrNull()
                    throw IllegalStateException("接口返回错误 $errCode：${msg ?: raw.take(200)}")
                }
                raw
            }
        }
    }
}

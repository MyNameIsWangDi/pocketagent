package com.pocketagent.app.mcp

import com.pocketagent.app.data.local.McpServerEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * MCP 自动 OAuth 发现（对齐 MCP 规范 2025-06-18）：
 * 1) 无令牌请求 MCP 端点，读取 401 的 WWW-Authenticate: resource_metadata
 * 2) 拉取受保护资源元数据，取得 authorization_servers
 * 3) 拉取授权服务器元数据（/.well-known/oauth-authorization-server）
 * 4) 动态客户端注册（DCR）拿到 client_id
 * 用户无需手填任何端点或 Client ID。
 */
object McpOAuthDiscovery {

    private val json = Json { ignoreUnknownKeys = true }

    private val http = com.pocketagent.app.data.remote.HttpClients.base.newBuilder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    data class Result2(val server: McpServerEntity, val notes: List<String>)

    /** 发现并补全服务器的 OAuth 配置。 */
    suspend fun discover(server: McpServerEntity): Result<McpServerEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val notes = mutableListOf<String>()

                // 1. 探测受保护资源元数据地址
                val resourceMetaUrl = probeResourceMetadata(server.endpoint, notes)
                val asUrls = mutableListOf<String>()
                var scopesFromResource = ""

                if (resourceMetaUrl != null) {
                    val meta = getJson(resourceMetaUrl)
                    (meta["authorization_servers"] as? JsonArray)?.forEach { el ->
                        (el as? JsonPrimitive)?.content?.let { asUrls.add(it) }
                    }
                    scopesFromResource = (meta["scopes_supported"] as? JsonArray)
                        ?.mapNotNull { (it as? JsonPrimitive)?.content }
                        ?.joinToString(" ").orEmpty()
                }

                // 2. 回退：以端点自身推导授权服务器
                if (asUrls.isEmpty()) {
                    server.oauthAuthorizeUrl.takeIf { it.isNotBlank() }?.let {
                        val origin = originOf(it)
                        if (origin.isNotBlank()) asUrls.add(origin)
                    }
                    if (asUrls.isEmpty()) asUrls.add(originOf(server.endpoint))
                }

                var authEndpoint = ""
                var tokenEndpoint = ""
                var registrationEndpoint = ""
                var scopesSupported = scopesFromResource

                for (asUrl in asUrls.filter { it.isNotBlank() }) {
                    val meta = runCatching {
                        getJson("${trimSlash(asUrl)}/.well-known/oauth-authorization-server")
                    }.getOrNull() ?: runCatching {
                        getJson("${trimSlash(asUrl)}/.well-known/openid-configuration")
                    }.getOrNull() ?: continue

                    authEndpoint = str(meta, "authorization_endpoint").ifBlank { authEndpoint }
                    tokenEndpoint = str(meta, "token_endpoint").ifBlank { tokenEndpoint }
                    registrationEndpoint = str(meta, "registration_endpoint").ifBlank { registrationEndpoint }
                    val sc = (meta["scopes_supported"] as? JsonArray)
                        ?.mapNotNull { (it as? JsonPrimitive)?.content }
                        ?.joinToString(" ").orEmpty()
                    if (sc.isNotBlank()) scopesSupported = sc
                    if (authEndpoint.isNotBlank() && tokenEndpoint.isNotBlank()) break
                }

                if (authEndpoint.isBlank() || tokenEndpoint.isBlank()) {
                    throw IllegalStateException("未能发现 OAuth 授权端点，请检查该服务器是否支持标准 MCP 授权")
                }
                notes.add("已发现授权端点")

                // 3. 已有 client 则复用，否则动态注册
                var clientId = server.oauthClientId
                var clientSecret = server.oauthClientSecret

                if (clientId.isBlank() && registrationEndpoint.isNotBlank()) {
                    val registered = registerClient(registrationEndpoint)
                    clientId = registered.first
                    clientSecret = registered.second
                    notes.add("已动态注册客户端")
                }
                if (clientId.isBlank()) {
                    throw IllegalStateException("该服务器未提供动态注册端点，请稍后重试或联系服务商")
                }

                server.copy(
                    authType = "oauth",
                    oauthAuthorizeUrl = authEndpoint,
                    oauthTokenUrl = tokenEndpoint,
                    oauthClientId = clientId,
                    oauthClientSecret = clientSecret,
                    oauthScopes = server.oauthScopes.ifBlank { scopesSupported },
                    oauthRedirectUri = McpOAuth.REDIRECT_URI
                ).also { notes.forEach { n -> Unit } }
            }
        }

    // ---------------------------------------------------------------- helpers

    /** 无令牌访问 MCP 端点，从 401 响应头解析 resource_metadata。 */
    private fun probeResourceMetadata(endpoint: String, notes: MutableList<String>): String? {
        val body = buildJsonObject {
            put("jsonrpc", "2.0")
            put("id", 0)
            put("method", "initialize")
            put("params", buildJsonObject { })
        }.toString()

        val request = Request.Builder()
            .url(endpoint)
            .post(body.toRequestBody("application/json".toMediaType()))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json, text/event-stream")
            .build()

        return runCatching {
            http.newCall(request).execute().use { resp ->
                val header = resp.header("WWW-Authenticate")
                    ?: resp.header("www-authenticate")
                    ?: return@use null
                notes.add("收到授权质询 HTTP ${resp.code}")
                parseParam(header, "resource_metadata")
            }
        }.getOrNull()
    }

    private fun parseParam(header: String, key: String): String? {
        val regex = Regex("""$key\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE)
        return regex.find(header)?.groupValues?.get(1)
            ?: Regex("""$key\s*=\s*([^,\s]+)""", RegexOption.IGNORE_CASE)
                .find(header)?.groupValues?.get(1)
    }

    private fun registerClient(registrationEndpoint: String): Pair<String, String> {
        val payload = buildJsonObject {
            put("client_name", "PocketAgent")
            put("redirect_uris", buildJsonArray { add(JsonPrimitive(McpOAuth.REDIRECT_URI)) })
            put("grant_types", buildJsonArray {
                add(JsonPrimitive("authorization_code"))
                add(JsonPrimitive("refresh_token"))
            })
            put("response_types", buildJsonArray { add(JsonPrimitive("code")) })
            put("token_endpoint_auth_method", "none")
            put("application_type", "native")
        }.toString()

        val request = Request.Builder()
            .url(registrationEndpoint)
            .post(payload.toRequestBody("application/json".toMediaType()))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .build()

        return http.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("动态注册失败 HTTP ${resp.code}: ${raw.take(200)}")
            }
            val obj = json.parseToJsonElement(raw) as? JsonObject
                ?: throw IllegalStateException("动态注册响应异常")
            val clientId = str(obj, "client_id")
                ?: throw IllegalStateException("动态注册未返回 client_id")
            Pair(clientId, str(obj, "client_secret").orEmpty())
        }
    }

    private fun getJson(url: String): JsonObject {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .build()
        return http.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            json.parseToJsonElement(raw).jsonObject
        }
    }

    private fun str(obj: JsonObject, key: String): String =
        (obj[key] as? JsonPrimitive)?.content.orEmpty()

    private fun trimSlash(url: String): String = url.trimEnd('/')

    private fun originOf(url: String): String = runCatching {
        java.net.URI(url).let { "${it.scheme}://${it.authority}" }
    }.getOrDefault("")
}

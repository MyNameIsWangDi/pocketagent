package com.pocketagent.app.mcp

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * 远端 MCP 目录：从公开注册表拉取可用服务器清单，无需配置 AI 模型即可浏览。
 */
class McpRegistryClient(
    private val http: OkHttpClient = com.pocketagent.app.data.remote.HttpClients.base.newBuilder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }

    data class RegistryState(
        val loading: Boolean = false,
        val error: String? = null,
        val entries: List<McpCatalogEntry> = McpCatalog.entries,
        val remoteCount: Int = 0,
        val fetchedAt: Long = 0
    )

    /**
     * 拉取官方 MCP Registry（registry.modelcontextprotocol.io）的服务器列表。
     * 失败时回退到内置目录，保证始终可用。
     */
    suspend fun fetch(limit: Int = 40): RegistryState = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("https://registry.modelcontextprotocol.io/v0/servers?limit=$limit")
                .header("Accept", "application/json")
                .get()
                .build()

            http.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("HTTP ${response.code}")
                }
                val root = json.parseToJsonElement(raw) as? JsonObject
                    ?: throw IllegalStateException("响应格式异常")
                val servers = root["servers"]?.jsonArray
                    ?: throw IllegalStateException("响应缺少 servers 字段")

                val remote = servers.mapNotNull { element ->
                    val obj = element as? JsonObject ?: return@mapNotNull null
                    val server = obj["server"] as? JsonObject ?: obj
                    val name = (server["name"] as? JsonPrimitive)?.content ?: return@mapNotNull null
                    val description = (server["description"] as? JsonPrimitive)?.content.orEmpty()
                    val remotes = server["remotes"]?.jsonArray
                    val remoteUrl = remotes?.firstOrNull()?.let { r ->
                        val ro = r as? JsonObject
                        (ro?.get("url") as? JsonPrimitive)?.content
                    }
                    if (remoteUrl.isNullOrBlank()) return@mapNotNull null

                    val pkg = server["packages"]?.jsonArray?.firstOrNull() as? JsonObject
                    McpCatalogEntry(
                        id = "registry:$name",
                        name = name,
                        provider = "MCP Registry",
                        description = description.ifBlank { "来自官方注册表的 MCP 服务器" },
                        endpoint = remoteUrl,
                        authHint = "按服务要求填写静态令牌，或在其 OAuth 端点完成浏览器授权。",
                        headerTemplate = "{\"Authorization\":\"Bearer {token}\"}",
                        requiresToken = true,
                        docsUrl = (server["repository"] as? JsonObject)
                            ?.let { (it["url"] as? JsonPrimitive)?.content }.orEmpty(),
                        tags = listOfNotNull((pkg?.get("registryType") as? JsonPrimitive)?.content),
                        authType = "token"
                    )
                }

                RegistryState(
                    loading = false,
                    entries = McpCatalog.entries + remote,
                    remoteCount = remote.size,
                    fetchedAt = System.currentTimeMillis()
                )
            }
        }.getOrElse { err ->
            RegistryState(
                loading = false,
                error = err.message ?: "目录拉取失败",
                entries = McpCatalog.entries,
                remoteCount = 0,
                fetchedAt = System.currentTimeMillis()
            )
        }
    }
}

package com.pocketagent.app.mcp

import com.pocketagent.app.data.local.McpServerEntity
import com.pocketagent.app.data.remote.HttpClients
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** MCP 工具描述。 */
data class McpToolInfo(
    val name: String,
    val description: String,
    val inputSchema: JsonObject
) {
    /** 加前缀，避免与内置工具重名。 */
    fun qualifiedName(serverName: String): String =
        "mcp_${serverName.lowercase().replace(Regex("[^a-z0-9]"), "_")}_" +
            name.lowercase().replace(Regex("[^a-z0-9_]"), "_")
}

sealed class McpResult {
    data class Ok(val payload: String) : McpResult()
    data class Err(val message: String) : McpResult()
}

/**
 * MCP 客户端，同时支持两种传输：
 *  - Streamable HTTP（2025-06-18）：POST JSON-RPC，响应可为 JSON 或 SSE 流
 *  - 旧版 HTTP+SSE（2024-11-05）：先 GET 建立 SSE 通道取 endpoint，再向其 POST
 * 认证头支持 Bearer / 裸令牌（腾讯云 API Key 就是裸令牌）/ 不自动添加。
 */
class McpClient(
    private val httpClient: OkHttpClient = defaultClient(),
    private val json: Json = Json { ignoreUnknownKeys = true; explicitNulls = false },
    private val tokenProvider: (suspend (Long) -> String?)? = null
) {

    private val sessionTokens = ConcurrentHashMap<Long, String>()
    private val idGenerator = AtomicInteger(0)

    fun setAccessToken(serverId: Long, token: String?) {
        if (token.isNullOrBlank()) sessionTokens.remove(serverId) else sessionTokens[serverId] = token
    }

    private suspend fun resolveToken(server: McpServerEntity): String? {
        if (server.authType == "oauth" && tokenProvider != null) {
            // 始终优先走 tokenProvider（内部会检查 expiresAt 并在到期前自动 refresh）
            val fetched = tokenProvider.invoke(server.id)
            if (!fetched.isNullOrBlank()) {
                sessionTokens[server.id] = fetched
                return fetched
            }
            sessionTokens.remove(server.id)
            return null
        }
        sessionTokens[server.id]?.let { return it }
        return null
    }

    // ------------------------------------------------------------------ 对外

    suspend fun listTools(server: McpServerEntity): Result<List<McpToolInfo>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val transport = openTransport(server)
                try {
                    val result = transport.request("tools/list", buildJsonObject { })
                    val obj = result["result"]?.jsonObject
                        ?: throw IllegalStateException(extractError(result) ?: "tools/list 返回异常")
                    (obj["tools"] as? JsonArray).orEmpty().mapNotNull { element ->
                        val tool = element as? JsonObject ?: return@mapNotNull null
                        val name = (tool["name"] as? JsonPrimitive)?.content ?: return@mapNotNull null
                        McpToolInfo(
                            name = name,
                            description = (tool["description"] as? JsonPrimitive)?.content.orEmpty(),
                            inputSchema = (tool["inputSchema"] as? JsonObject) ?: buildJsonObject {
                                put("type", "object")
                                putJsonObject("properties") { }
                            }
                        )
                    }
                } finally {
                    transport.close()
                }
            }
        }

    suspend fun callTool(
        server: McpServerEntity,
        toolName: String,
        argumentsJson: String
    ): McpResult = withContext(Dispatchers.IO) {
        runCatching {
            val args: JsonObject = runCatching {
                json.parseToJsonElement(argumentsJson.ifBlank { "{}" }).jsonObject
            }.getOrElse { JsonObject(emptyMap()) }

            val transport = openTransport(server)
            try {
                val result = transport.request(
                    "tools/call",
                    buildJsonObject {
                        put("name", toolName)
                        put("arguments", args)
                    }
                )
                extractError(result)?.let { return@runCatching McpResult.Err(it) }
                val payload = result["result"]?.jsonObject
                    ?: return@runCatching McpResult.Err("工具调用返回格式异常")
                McpResult.Ok(flattenContent(payload))
            } finally {
                transport.close()
            }
        }.getOrElse { McpResult.Err("MCP 调用失败: ${it.message}") }
    }

    // ------------------------------------------------------------- transport

    private interface Transport {
        suspend fun request(method: String, params: JsonObject): JsonObject
        fun close()
    }

    private suspend fun openTransport(server: McpServerEntity): Transport {
        val preferSse = server.transportMode == "sse" ||
            (server.transportMode == "auto" && server.endpoint.contains("/sse"))

        if (preferSse) {
            val sse = runCatching { openLegacySse(server) }.getOrNull()
            if (sse != null) return sse
            if (server.transportMode == "sse") {
                throw IllegalStateException("SSE 传输建立失败：${server.endpoint}")
            }
        }

        // Streamable HTTP
        val streamable = StreamableHttpTransport(server)
        val init = streamable.request("initialize", initializeParams())
        extractError(init)?.let { throw IllegalStateException(it) }
        val negotiated = negotiatedVersion(init)
        streamable.protocolVersion = negotiated
        streamable.notifyInitialized()
        return streamable
    }

    private fun initializeParams(): JsonObject = buildJsonObject {
        put("protocolVersion", PROTOCOL_VERSION)
        putJsonObject("capabilities") { }
        putJsonObject("clientInfo") {
            put("name", "PocketAgent")
            put("version", "1.0.0")
        }
    }

    private fun negotiatedVersion(response: JsonObject): String =
        ((response["result"] as? JsonObject)?.get("protocolVersion") as? JsonPrimitive)?.content
            ?: PROTOCOL_VERSION

    /** Streamable HTTP：单端点 POST。 */
    private inner class StreamableHttpTransport(private val server: McpServerEntity) : Transport {
        var sessionId: String? = null
        var protocolVersion: String? = null

        override suspend fun request(method: String, params: JsonObject): JsonObject {
            val id = idGenerator.incrementAndGet()
            val body = buildJsonObject {
                put("jsonrpc", "2.0")
                put("id", id)
                put("method", method)
                put("params", params)
            }
            val request = buildRequest(server, body.toString(), sessionId, protocolVersion)
            httpClient.newCall(request).execute().use { response ->
                response.header("Mcp-Session-Id")?.let { sessionId = it }
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException(
                        "HTTP ${response.code}${hintForStatus(response.code)}: ${raw.take(300)}"
                    )
                }
                return parseRpcPayload(raw)
                    ?: throw IllegalStateException("响应无法解析：${raw.take(200)}")
            }
        }

        suspend fun notifyInitialized() {
            runCatching {
                val body = buildJsonObject {
                    put("jsonrpc", "2.0")
                    put("method", "notifications/initialized")
                }
                val request = buildRequest(server, body.toString(), sessionId, protocolVersion)
                httpClient.newCall(request).execute().close()
            }
        }

        override fun close() {
            // 无持久连接需要关闭
        }
    }

    /** 旧版 HTTP+SSE：先 GET 拿 endpoint，再向 endpoint POST，响应从 SSE 流读取。 */
    private suspend fun openLegacySse(server: McpServerEntity): Transport {
        val getRequest = buildRequest(
            server = server.copy(endpoint = server.endpoint),
            body = null,
            sessionId = null,
            protocolVersion = null,
            accept = "text/event-stream"
        )
        val response = httpClient.newCall(getRequest).execute()
        if (!response.isSuccessful) {
            response.close()
            throw IllegalStateException("SSE 连接失败 HTTP ${response.code}")
        }

        val body = response.body ?: run {
            response.close()
            throw IllegalStateException("SSE 无响应体")
        }
        val reader = BufferedReader(InputStreamReader(body.byteStream(), Charsets.UTF_8))

        // 读取首条 event: endpoint（异常时也保证关闭 response）
        var endpointUrl: String? = null
        try {
            var guard = 0
            while (guard++ < 60) {
                val line = reader.readLine() ?: break
                if (line.startsWith("data:")) {
                    val data = line.removePrefix("data:").trim()
                    if (data.startsWith("http") || data.startsWith("/")) {
                        endpointUrl = data
                        break
                    }
                }
            }
        } catch (t: Throwable) {
            runCatching { response.close() }
            throw t
        }

        if (endpointUrl.isNullOrBlank()) {
            response.close()
            throw IllegalStateException("SSE 未返回 endpoint")
        }

        val resolved = if (endpointUrl.startsWith("http")) endpointUrl
        else server.endpoint.substringBefore("/sse").trimEnd('/') + endpointUrl

        return LegacySseTransport(server, resolved, reader, response)
    }

    private inner class LegacySseTransport(
        private val server: McpServerEntity,
        private val messageEndpoint: String,
        private val reader: BufferedReader,
        private val sseResponse: okhttp3.Response
    ) : Transport {

        private var protocolVersion: String? = null

        override suspend fun request(method: String, params: JsonObject): JsonObject {
            // initialize 也要走 POST endpoint
            val id = idGenerator.incrementAndGet()
            val body = buildJsonObject {
                put("jsonrpc", "2.0")
                put("id", id)
                put("method", method)
                put("params", params)
            }

            val post = buildRequest(
                server = server.copy(endpoint = messageEndpoint),
                body = body.toString(),
                sessionId = null,
                protocolVersion = protocolVersion,
                accept = "application/json"
            )
            httpClient.newCall(post).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val raw = resp.body?.string().orEmpty()
                    throw IllegalStateException("HTTP ${resp.code}${hintForStatus(resp.code)}: ${raw.take(200)}")
                }
                // 有些实现直接在 POST 响应里返回结果
                val direct = resp.body?.string().orEmpty()
                parseRpcPayload(direct)?.let { if (it.containsKey("result")) return it }
            }

            // 否则从 SSE 流里等对应 id 的响应
            var guard = 0
            while (guard++ < 400) {
                val line = reader.readLine()
                    ?: throw IllegalStateException("SSE 流已关闭")
                if (!line.startsWith("data:")) continue
                val data = line.removePrefix("data:").trim()
                if (!data.startsWith("{")) continue
                val obj = runCatching { json.parseToJsonElement(data).jsonObject }.getOrNull() ?: continue

                if (method == "initialize") {
                    protocolVersion = negotiatedVersion(obj)
                }
                val msgId = (obj["id"] as? JsonPrimitive)?.content
                if (msgId != null && msgId == id.toString()) return obj
            }
            throw IllegalStateException("等待 SSE 响应超时")
        }

        override fun close() {
            runCatching { sseResponse.close() }
        }
    }

    // ---------------------------------------------------------------- helpers

    private suspend fun buildRequest(
        server: McpServerEntity,
        body: String?,
        sessionId: String?,
        protocolVersion: String?,
        accept: String = "application/json, text/event-stream"
    ): Request {
        val builder = Request.Builder()
            .url(server.endpoint)
            .header("Accept", accept)

        if (body == null) {
            builder.get()
        } else {
            builder.post(body.toRequestBody(JSON_MEDIA))
                .header("Content-Type", "application/json")
        }

        if (!sessionId.isNullOrBlank()) builder.header("Mcp-Session-Id", sessionId)
        if (!protocolVersion.isNullOrBlank()) builder.header("MCP-Protocol-Version", protocolVersion)

        // 认证头：按服务器配置决定格式（raw = 裸令牌，腾讯云 CloudBase 需要）
        val token = resolveToken(server)?.takeIf { it.isNotBlank() }
        when (server.authHeaderMode) {
            "none" -> Unit
            "raw" -> token?.let { builder.header("Authorization", it) }
            else -> token?.let { builder.header("Authorization", "Bearer $it") }
        }

        runCatching {
            val headers = json.parseToJsonElement(server.headersJson.ifBlank { "{}" })
            (headers as? JsonObject)?.forEach { (key, value) ->
                (value as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
                    ?.let { builder.header(key, it) }
            }
        }
        return builder.build()
    }

    /** 兼容 JSON 与 SSE 两种响应体。 */
    private fun parseRpcPayload(raw: String): JsonObject? {
        if (raw.isBlank()) return null
        val trimmed = raw.trimStart()
        if (trimmed.startsWith("{")) {
            return runCatching { json.parseToJsonElement(trimmed).jsonObject }.getOrNull()
        }
        var last: JsonObject? = null
        trimmed.lineSequence().forEach { line ->
            val content = line.trim()
            if (!content.startsWith("data:")) return@forEach
            val data = content.removePrefix("data:").trim()
            if (!data.startsWith("{")) return@forEach
            runCatching { json.parseToJsonElement(data).jsonObject }.getOrNull()?.let { obj ->
                if (obj.containsKey("result") || obj.containsKey("error")) last = obj
            }
        }
        return last
    }

    private fun hintForStatus(code: Int): String = when (code) {
        401 -> "（认证失败：请检查令牌是否正确，或该服务是否需要裸令牌 / 重新授权）"
        403 -> "（无权限：令牌缺少所需 scope）"
        404 -> "（端点不存在：该服务可能要求 /mcp 或 /sse 路径）"
        405 -> "（方法不允许：该端点可能只支持 SSE 传输）"
        406 -> "（Accept 不匹配：该服务要求 text/event-stream）"
        else -> ""
    }

    private fun extractError(response: JsonObject): String? {
        val error = response["error"] ?: return null
        return when (error) {
            is JsonObject -> {
                val message = (error["message"] as? JsonPrimitive)?.content ?: "未知错误"
                val code = (error["code"] as? JsonPrimitive)?.content
                if (code != null) "MCP 错误[$code]: $message" else "MCP 错误: $message"
            }
            is JsonPrimitive -> "MCP 错误: ${error.content}"
            else -> "MCP 错误: $error"
        }
    }

    /** tools/call 的 content 可能是 text / image / resource / resource_link。 */
    private fun flattenContent(result: JsonObject): String {
        val builder = StringBuilder()
        (result["content"] as? JsonArray)?.forEach { element ->
            val obj = element as? JsonObject ?: return@forEach
            when ((obj["type"] as? JsonPrimitive)?.content) {
                "text" -> {
                    val text = (obj["text"] as? JsonPrimitive)?.content.orEmpty()
                    if (text.isNotBlank()) {
                        if (builder.isNotEmpty()) builder.append("\n")
                        builder.append(text)
                    }
                }
                "image" -> builder.append("\n[图片内容已省略]")
                "resource_link" -> {
                    val uri = (obj["uri"] as? JsonPrimitive)?.content.orEmpty()
                    val name = (obj["name"] as? JsonPrimitive)?.content.orEmpty()
                    if (builder.isNotEmpty()) builder.append("\n")
                    builder.append("[资源] $name $uri".trim())
                }
                "resource" -> {
                    val resource = obj["resource"] as? JsonObject
                    val text = (resource?.get("text") as? JsonPrimitive)?.content
                    val uri = (resource?.get("uri") as? JsonPrimitive)?.content
                    val piece = text ?: uri
                    if (!piece.isNullOrBlank()) {
                        if (builder.isNotEmpty()) builder.append("\n")
                        builder.append(piece)
                    }
                }
            }
        }
        if (builder.isEmpty()) {
            val structured = result["structuredContent"] ?: result["content"]
            if (structured != null) builder.append(structured.toString())
        }
        val isError = (result["isError"] as? JsonPrimitive)?.content == "true"
        val text = builder.toString().trim()
            .ifBlank { "（工具已执行，服务器未返回文本内容）" }
            .take(14000)
        return if (isError) "工具返回错误：\n$text" else text
    }

    companion object {
        private const val PROTOCOL_VERSION = "2025-06-18"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = HttpClients.base.newBuilder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .build()
    }
}

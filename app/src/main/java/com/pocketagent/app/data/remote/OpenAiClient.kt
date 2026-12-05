package com.pocketagent.app.data.remote

import com.pocketagent.app.data.model.ApiProfile
import com.pocketagent.app.data.model.ToolCallRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

class OpenAiClient(
    private val httpClient: OkHttpClient = defaultHttpClient()
) {
    @OptIn(ExperimentalSerializationApi::class)
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun streamChatCompletion(
        profile: ApiProfile,
        messages: List<ChatMessageDto>,
        tools: List<ToolDefinitionDto>? = null
    ): Flow<StreamEvent> = callbackFlow {
        val url = resolveChatCompletionsUrl(profile.baseUrl)
        val requestPayload = ChatCompletionRequest(
            model = profile.model,
            messages = messages,
            temperature = profile.temperature,
            maxTokens = profile.maxTokens.takeIf { it > 0 },
            stream = true,
            tools = tools?.takeIf { it.isNotEmpty() && profile.supportsToolCalling },
            toolChoice = if (!tools.isNullOrEmpty() && profile.supportsToolCalling) "auto" else null,
            streamOptions = StreamOptionsDto(includeUsage = true)
        )

        val bodyString = json.encodeToString(requestPayload)
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${profile.apiKey}")
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream")
            .post(bodyString.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val call: Call = httpClient.newCall(request)
        // 协程一旦被取消（点「停止」），立刻取消 OkHttp Call 打断阻塞读写，不必等 300 秒超时
        val cancelHook = kotlin.coroutines.coroutineContext[Job]?.invokeOnCompletion {
            call.cancel()
        }
        var completed = false

        try {
            val response = withContext(Dispatchers.IO) { call.execute() }
            response.use { resp ->
                if (!resp.isSuccessful) {
                    val errBody = withContext(Dispatchers.IO) { resp.body?.string().orEmpty() }
                    val parsedMsg = extractErrorMessage(errBody)
                    trySend(StreamEvent.Error("HTTP ${resp.code}: ${parsedMsg.ifBlank { resp.message }}"))
                    completed = true
                    close()
                    return@callbackFlow
                }

                val body = resp.body ?: run {
                    trySend(StreamEvent.Error("服务器返回空响应体"))
                    completed = true
                    close()
                    return@callbackFlow
                }

                val contentType = resp.header("Content-Type").orEmpty()
                val contentBuilder = StringBuilder()
                val reasoningBuilder = StringBuilder()
                val toolAccumulator = mutableMapOf<Int, MutableToolCall>()
                var finishReason: String? = null
                var usageDto: UsageDto? = null

                if (contentType.contains("application/json", ignoreCase = true) &&
                    !contentType.contains("text/event-stream", ignoreCase = true)
                ) {
                    // Fallback for relays/models that ignore stream=true and return a single JSON response
                    val raw = withContext(Dispatchers.IO) { body.string() }
                    val parsed = json.decodeFromString<ChatStreamChunk>(raw)
                    if (parsed.error != null) {
                        trySend(StreamEvent.Error(parsed.error.message ?: "API 返回错误"))
                        completed = true
                        close()
                        return@callbackFlow
                    }
                    val choice = parsed.choices.firstOrNull()
                    val msg = choice?.message
                    val text = msg?.content.orEmpty()
                    val reasoning = msg?.reasoningContent.orEmpty()
                    if (reasoning.isNotEmpty()) {
                        reasoningBuilder.append(reasoning)
                        trySend(StreamEvent.ReasoningDelta(reasoning))
                    }
                    if (text.isNotEmpty()) {
                        contentBuilder.append(text)
                        trySend(StreamEvent.ContentDelta(text))
                    }
                    val records = msg?.toolCalls.orEmpty().map {
                        ToolCallRecord(id = it.id, name = it.function.name, argumentsJson = it.function.arguments)
                    }
                    parsed.usage?.let { u ->
                        if (u.totalTokens > 0) {
                            trySend(
                                StreamEvent.Usage(
                                    promptTokens = u.promptTokens,
                                    completionTokens = u.completionTokens,
                                    totalTokens = u.totalTokens,
                                    cachedTokens = u.promptDetails?.cachedTokens ?: 0,
                                    reasoningTokens = u.completionDetails?.reasoningTokens ?: 0
                                )
                            )
                        }
                    }
                    trySend(
                        StreamEvent.Completed(
                            fullContent = contentBuilder.toString(),
                            fullReasoning = reasoningBuilder.toString(),
                            toolCalls = records,
                            finishReason = choice?.finishReason
                        )
                    )
                    completed = true
                    close()
                    return@callbackFlow
                }

                val reader = BufferedReader(InputStreamReader(body.byteStream(), Charsets.UTF_8))
                // 是否真的收到过结束标记。服务端提前关连接时 readLine 返回 null，
                // 此时绝不能把半截内容当成完整回复。
                var doneReceived = false
                withContext(Dispatchers.IO) {
                    while (true) {
                        val line = reader.readLine() ?: break
                        val trimmed = line.trim()
                        if (trimmed.isEmpty() || trimmed.startsWith(":")) continue
                        if (!trimmed.startsWith("data:")) continue

                        val data = trimmed.removePrefix("data:").trim()
                        if (data == "[DONE]") {
                            doneReceived = true
                            break
                        }

                        val chunk = runCatching {
                            json.decodeFromString<ChatStreamChunk>(data)
                        }.getOrNull() ?: continue

                        if (chunk.error != null) {
                            trySend(StreamEvent.Error(chunk.error.message ?: "流式响应错误"))
                            completed = true
                            break
                        }

                        chunk.usage?.let { u ->
                            if (u.totalTokens > 0) usageDto = u
                        }

                        val choice = chunk.choices.firstOrNull() ?: continue
                        if (choice.finishReason != null) {
                            finishReason = choice.finishReason
                        }

                        val delta = choice.delta
                        if (delta != null) {
                            val reasoningPart = delta.reasoningContent ?: delta.reasoning
                            if (!reasoningPart.isNullOrEmpty()) {
                                reasoningBuilder.append(reasoningPart)
                                trySend(StreamEvent.ReasoningDelta(reasoningPart))
                            }
                            if (!delta.content.isNullOrEmpty()) {
                                contentBuilder.append(delta.content)
                                trySend(StreamEvent.ContentDelta(delta.content))
                            }
                            delta.toolCalls?.forEach { tcDelta ->
                                val acc = toolAccumulator.getOrPut(tcDelta.index) { MutableToolCall() }
                                if (!tcDelta.id.isNullOrEmpty()) acc.id = tcDelta.id
                                tcDelta.function?.let { fn ->
                                    if (!fn.name.isNullOrEmpty()) acc.name.append(fn.name)
                                    if (!fn.arguments.isNullOrEmpty()) acc.arguments.append(fn.arguments)
                                }
                            }
                        } else if (choice.message != null) {
                            val msg = choice.message
                            if (!msg.reasoningContent.isNullOrEmpty()) {
                                reasoningBuilder.append(msg.reasoningContent)
                                trySend(StreamEvent.ReasoningDelta(msg.reasoningContent))
                            }
                            if (!msg.content.isNullOrEmpty()) {
                                contentBuilder.append(msg.content)
                                trySend(StreamEvent.ContentDelta(msg.content))
                            }
                            msg.toolCalls?.forEachIndexed { idx, tc ->
                                val acc = toolAccumulator.getOrPut(idx) { MutableToolCall() }
                                acc.id = tc.id
                                acc.name.append(tc.function.name)
                                acc.arguments.append(tc.function.arguments)
                            }
                        }
                    }
                }

                if (!completed) {
                    usageDto?.let { u ->
                        trySend(
                            StreamEvent.Usage(
                                promptTokens = u.promptTokens,
                                completionTokens = u.completionTokens,
                                totalTokens = u.totalTokens,
                                cachedTokens = u.promptDetails?.cachedTokens ?: 0,
                                reasoningTokens = u.completionDetails?.reasoningTokens ?: 0
                            )
                        )
                    }
                    val toolCalls = toolAccumulator.entries
                        .sortedBy { it.key }
                        .mapIndexed { idx, entry ->
                            val acc = entry.value
                            ToolCallRecord(
                                id = acc.id.ifBlank { "call_${System.currentTimeMillis()}_$idx" },
                                name = acc.name.toString(),
                                argumentsJson = acc.arguments.toString().ifBlank { "{}" }
                            )
                        }
                        .filter { it.name.isNotBlank() }

                    val truncated = finishReason == "length"
                    val abnormalEnd = !doneReceived && !truncated

                    if (abnormalEnd && contentBuilder.isEmpty() &&
                        reasoningBuilder.isEmpty() && toolCalls.isEmpty() && !truncated
                    ) {
                        trySend(StreamEvent.Error("服务器未返回任何数据就断开了连接"))
                        completed = true
                    } else {
                        // finish_reason == "length" 也走 Completed，让 Orchestrator 保留已输出内容并决定是否续写
                        trySend(
                            StreamEvent.Completed(
                                fullContent = contentBuilder.toString(),
                                fullReasoning = reasoningBuilder.toString(),
                                toolCalls = toolCalls,
                                finishReason = finishReason ?: if (abnormalEnd) "interrupted" else "stop"
                            )
                        )
                        completed = true
                    }
                }
            }
        } catch (ce: CancellationException) {
            call.cancel()
            throw ce
        } catch (e: IOException) {
            if (!call.isCanceled() && !completed) {
                trySend(StreamEvent.Error("网络请求失败: ${e.message ?: "连接中断"}"))
            }
        } catch (e: Exception) {
            if (!call.isCanceled() && !completed) {
                trySend(StreamEvent.Error("请求异常: ${e.message ?: e.javaClass.simpleName}"))
            }
        } finally {
            cancelHook?.dispose()
        }

        close()
        awaitClose {
            cancelHook?.dispose()
            call.cancel()
        }
    }

    suspend fun testConnection(profile: ApiProfile): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val url = resolveChatCompletionsUrl(profile.baseUrl)
            val payload = ChatCompletionRequest(
                model = profile.model,
                messages = listOf(ChatMessageDto(role = "user", content = "hi")),
                temperature = 0.1f,
                maxTokens = 8,
                stream = false
            )
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer ${profile.apiKey}")
                .header("Content-Type", "application/json")
                .post(json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE))
                .build()

            httpClient.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errMsg = extractErrorMessage(raw)
                    throw IllegalStateException("HTTP ${resp.code}: ${errMsg.ifBlank { resp.message }}")
                }
                val parsed = runCatching { json.decodeFromString<ChatStreamChunk>(raw) }.getOrNull()
                if (parsed?.error != null) {
                    throw IllegalStateException(parsed.error.message ?: "API 错误")
                }
                val reply = parsed?.choices?.firstOrNull()?.message?.content.orEmpty().trim()
                if (reply.isNotEmpty()) "连接成功！模型回复: $reply" else "连接成功！接口响应正常"
            }
        }
    }

    suspend fun fetchModels(baseUrl: String, apiKey: String): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = resolveModelsUrl(baseUrl)
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $apiKey")
                .get()
                .build()

            httpClient.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errMsg = extractErrorMessage(raw)
                    throw IllegalStateException("HTTP ${resp.code}: ${errMsg.ifBlank { resp.message }}")
                }
                val parsed = json.decodeFromString<ModelsListResponse>(raw)
                parsed.data.map { it.id }.sorted()
            }
        }
    }

    private fun extractErrorMessage(raw: String): String {
        if (raw.isBlank()) return ""
        return runCatching {
            val err = json.decodeFromString<ApiErrorResponse>(raw)
            err.error?.message ?: err.message ?: raw.take(240)
        }.getOrElse { raw.take(240) }
    }

    private class MutableToolCall {
        var id: String = ""
        val name = StringBuilder()
        val arguments = StringBuilder()
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun resolveChatCompletionsUrl(baseUrl: String): String {
            val trimmed = baseUrl.trim().trimEnd('/')
            return if (trimmed.endsWith("/chat/completions")) {
                trimmed
            } else {
                "$trimmed/chat/completions"
            }
        }

        fun resolveModelsUrl(baseUrl: String): String {
            val trimmed = baseUrl.trim().trimEnd('/')
            return when {
                trimmed.endsWith("/chat/completions") -> trimmed.removeSuffix("/chat/completions") + "/models"
                trimmed.endsWith("/models") -> trimmed
                else -> "$trimmed/models"
            }
        }

        fun defaultHttpClient(): OkHttpClient = HttpClients.base.newBuilder()
            .connectTimeout(30, TimeUnit.SECONDS)
            // 推理型模型首字可能很久，读取超时放宽到 5 分钟，避免"思考到一半"被掐断
            .readTimeout(300, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }
}

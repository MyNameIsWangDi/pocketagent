package com.pocketagent.app.voice

import com.pocketagent.app.data.model.DefaultVoiceApiConfig
import com.pocketagent.app.data.model.VoiceConfig
import com.pocketagent.app.data.remote.HttpClients
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Base64
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * 天翼 AI（TeleAI）短语音识别客户端，严格对齐「短语音识别(2202011)」文档：
 *  - POST /aipaas/voice/v1/asr/short；
 *  - 请求体字段为 req_id + audio_data（Base64 单轨 PCM）+ sample_rate + enable_punc + enable_itn；
 *  - 响应文本在 result.sentences[].texts。
 *
 * 这里只发起一次请求，不做 Whisper/表单兜底，避免一次录音重复消耗额度。
 */
class TeleAiAsrClient(
    private val httpClient: OkHttpClient = HttpClients.base.newBuilder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }

    /** 用已录制的 16kHz / 16-bit / 单声道 PCM 调用短语音接口。 */
    suspend fun transcribeShortAudio(config: VoiceConfig, pcmBytes: ByteArray): Result<String> =
        withContext(Dispatchers.IO) {
            if (pcmBytes.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("未采集到有效语音"))
            }
            val audioBase64 = Base64.getEncoder().encodeToString(pcmBytes)
            if (audioBase64.length > MAX_BASE64_CHARS) {
                return@withContext Result.failure(
                    IllegalStateException("录音过长，天翼短语音接口要求 Base64 后不超过 4MB 且时长不超过 1 分钟")
                )
            }

            val payload = buildJsonObject {
                put("req_id", UUID.randomUUID().toString())
                put("audio_data", audioBase64)
                put("sample_rate", SAMPLE_RATE)
                put("enable_punc", true)
                put("enable_itn", true)
                put("enable_s2t", false)
                putJsonArray("hotwords") {}
            }.toString()

            val request = Request.Builder()
                .url(normalizeShortEndpoint(config.endpoint))
                .header("Authorization", "Bearer ${config.apiKey.trim()}")
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .build()

            try {
                val text = httpClient.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw IllegalStateException("天翼语音接口 HTTP ${response.code}：${raw.take(300)}")
                    }
                    parseShortResponse(raw).getOrThrow()
                }
                Result.success(text)
            } catch (e: IllegalStateException) {
                Result.failure(e)
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException("天翼语音接口请求失败：${e.message ?: e.javaClass.simpleName}", e)
                )
            }
        }

    internal fun parseShortResponse(raw: String): Result<String> {
        val root = runCatching {
            json.parseToJsonElement(raw) as? JsonObject
        }.getOrNull() ?: return Result.failure(
            IllegalStateException("天翼语音接口返回异常：${raw.take(120)}")
        )

        val code = (root["code"] as? JsonPrimitive)?.content?.toIntOrNull()
        val message = (root["message"] as? JsonPrimitive)?.content
            ?: (root["msg"] as? JsonPrimitive)?.content
            ?: ""
        if (code != null && code !in OK_CODES) {
            val suffix = if (message.isNotBlank()) "：$message" else ""
            return Result.failure(IllegalStateException("天翼语音识别失败（$code）$suffix"))
        }

        val error = root["error"]
        if (error is JsonObject) {
            val msg = (error["message"] as? JsonPrimitive)?.content ?: error.toString()
            return Result.failure(IllegalStateException("天翼语音识别失败：$msg"))
        }
        if (error is JsonPrimitive && error.content.isNotBlank()) {
            return Result.failure(IllegalStateException("天翼语音识别失败：${error.content}"))
        }

        val text = extractText(root["result"])?.trim()
            ?: extractText(root["data"])?.trim()
            ?: ""
        if (text.isBlank()) {
            val suffix = if (message.isNotBlank()) "（$message）" else ""
            return Result.failure(IllegalStateException("天翼语音接口未返回识别文本$suffix"))
        }
        return Result.success(text)
    }

    private fun extractText(element: JsonElement?): String? = when (element) {
        is JsonPrimitive -> element.content.takeIf { it.isNotBlank() }
        is JsonArray -> element.mapNotNull { extractText(it) }
            .joinToString("")
            .takeIf { it.isNotBlank() }
        is JsonObject -> {
            (element["texts"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
                ?: extractText(element["texts"])
                ?: (element["text"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
                ?: (element["asr_text"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
                ?: (element["sentence"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
                ?: extractText(element["sentences"])
                ?: extractText(element["data"])
                ?: extractText(element["result"])
                ?: (element["transcript"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
                ?: extractText(element["nbest"])
                ?: extractText(element["sentence_info"])
                ?: extractText(element["ws"])
                ?: extractText(element["cw"])
                ?: (element["w"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
        }
        null -> null
    }

    companion object {
        private const val SAMPLE_RATE = 16000
        private const val MAX_BASE64_CHARS = 4 * 1024 * 1024
        private val OK_CODES = setOf(0, 10000)
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        /**
         * 把用户填写的地址统一收敛到文档中的短语音接入点。
         * 兼容只填域名、填成实时 WebSocket 地址、或直接填完整短语音地址。
         */
        fun normalizeShortEndpoint(endpoint: String): String {
            val trimmed = endpoint.trim()
            if (trimmed.isBlank()) return DefaultVoiceApiConfig.SHORT_ASR_ENDPOINT

            val withScheme = if (trimmed.contains("://")) trimmed else "https://$trimmed"
            val httpUrl = withScheme
                .replaceFirst(Regex("^wss://", RegexOption.IGNORE_CASE), "https://")
                .replaceFirst(Regex("^ws://", RegexOption.IGNORE_CASE), "http://")

            if (httpUrl.contains("/asr/short", ignoreCase = true)) return httpUrl
            val origin = endpointOrigin(httpUrl) ?: return DefaultVoiceApiConfig.SHORT_ASR_ENDPOINT
            return "$origin/aipaas/voice/v1/asr/short"
        }

        private fun endpointOrigin(url: String): String? {
            val schemeIdx = url.indexOf("://")
            if (schemeIdx < 0) return null
            val pathIdx = url.indexOf('/', schemeIdx + 3)
            return if (pathIdx > 0) url.substring(0, pathIdx) else url
        }
    }
}

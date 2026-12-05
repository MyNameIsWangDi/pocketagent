package com.pocketagent.app.data.social

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * 云端 social 函数的 HTTP 客户端。
 *
 * 协议：POST JSON { action, token, ...参数 }，返回 { ok:true, ... } 或 { ok:false, reason, message }。
 * 身份靠自建 token（不是微信 openid），首次调用 auth.register 拿 uid + token。
 */
class SocialApi(
    private val endpoint: String = SocialConfig.ENDPOINT,
    private val client: OkHttpClient = defaultClient()
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    class ApiException(val reason: String, override val message: String) : Exception(message)

    suspend fun call(
        action: String,
        token: String? = null,
        payload: Map<String, Any?> = emptyMap()
    ): JsonObject = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("action", action)
            if (!token.isNullOrBlank()) put("token", token)
            payload.forEach { (key, value) -> put(key, value.toJson()) }
        }.toString()

        val request = Request.Builder()
            .url(endpoint)
            .post(body.toRequestBody(JSON_MEDIA))
            .header("Accept", "application/json")
            .build()

        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            val root = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
                ?: throw ApiException("BAD_RESPONSE", "服务返回异常（HTTP ${response.code}）")

            if (!response.isSuccessful) {
                val code = root["code"]?.jsonPrimitive?.contentOrNullSafe()
                val message = root["message"]?.jsonPrimitive?.contentOrNullSafe()
                throw ApiException(
                    code ?: "HTTP_${response.code}",
                    when {
                        !message.isNullOrBlank() && message.contains("InsufficientBalance") ->
                            "云开发资源点已用尽，云函数暂时无法调用"
                        !message.isNullOrBlank() -> message
                        else -> "请求失败（HTTP ${response.code}）"
                    }
                )
            }

            if (root["ok"]?.jsonPrimitive?.booleanOrNull != true) {
                throw ApiException(
                    root["reason"]?.jsonPrimitive?.contentOrNullSafe() ?: "FAIL",
                    root["message"]?.jsonPrimitive?.contentOrNullSafe().orEmpty().ifBlank { "请求失败" }
                )
            }
            root
        }
    }

    private fun Any?.toJson(): JsonElement = when (this) {
        null -> JsonNull
        is JsonElement -> this
        is Boolean -> JsonPrimitive(this)
        is Number -> JsonPrimitive(this)
        is String -> JsonPrimitive(this)
        is List<*> -> JsonArray(map { it.toJson() })
        else -> JsonPrimitive(toString())
    }

    private fun JsonPrimitive.contentOrNullSafe(): String? =
        runCatching { content }.getOrNull()

    companion object {
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }
}

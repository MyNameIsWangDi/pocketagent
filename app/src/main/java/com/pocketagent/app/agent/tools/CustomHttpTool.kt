package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.local.CustomToolEntity
import com.pocketagent.app.data.model.CustomToolParam
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * 把用户自定义的 HTTP 端点包装成 Agent 工具。
 * 通过 {{param}} 占位符把模型参数注入 url / body。
 */
class CustomHttpTool(
    private val entity: CustomToolEntity,
    private val httpClient: OkHttpClient = defaultClient()
) : AgentTool {

    override val name: String = entity.name
    override val description: String = entity.description.ifBlank { "自定义工具 ${entity.name}" }
    override val category = ToolCategory.CUSTOM

    private val params: List<CustomToolParam> = runCatching {
        json.decodeFromString<List<CustomToolParam>>(entity.parametersJson)
    }.getOrDefault(emptyList())

    override val parametersSchema: JsonObject = buildJsonObject {
        put("type", "object")
        putJsonObject("properties") {
            params.forEach { param ->
                putJsonObject(param.name) {
                    put("type", param.type.takeIf {
                        it in setOf("number", "integer", "boolean", "array", "object")
                    } ?: "string")
                    if (param.description.isNotBlank()) put("description", param.description)
                    if (param.enumValues.isNotEmpty()) {
                        put("enum", buildJsonArray {
                            param.enumValues.forEach { add(JsonPrimitive(it)) }
                        })
                    }
                    if (param.type == "array" && param.itemType != null) {
                        putJsonObject("items") { put("type", param.itemType) }
                    }
                    param.defaultValue?.let { put("default", it) }
                }
            }
        }
        val required = params.filter { it.required }.map { it.name }
        if (required.isNotEmpty()) {
            put("required", buildJsonArray { required.forEach { add(JsonPrimitive(it)) } })
        }
    }

    override suspend fun execute(args: JsonObject): String = withContext(Dispatchers.IO) {
        val missing = params.filter { it.required && args.stringArg(it.name).isNullOrBlank() }
        if (missing.isNotEmpty()) {
            return@withContext "错误: 缺少必填参数 ${missing.joinToString(", ") { it.name }}"
        }

        // 脚本型工具：本地执行，不发网络请求
        if (entity.kind == "script") {
            val r = com.pocketagent.app.data.script.ScriptToolRuntime.run(
                code = entity.script,
                args = args
            )
            return@withContext if (r.ok) {
                r.output.ifBlank { "（脚本返回空）" }
            } else {
                "工具执行失败：${r.error}"
            }
        }

        val replacedUrl = replacePlaceholders(entity.urlTemplate, args)
        if (!replacedUrl.startsWith("http")) {
            return@withContext "错误: URL 模板必须以 http:// 或 https:// 开头"
        }

        runCatching {
            val method = entity.httpMethod.uppercase()
            val bodyText = replacePlaceholders(entity.bodyTemplate, args)
            val builder = Request.Builder().url(replacedUrl)

            runCatching {
                val headersJson = json.parseToJsonElement(entity.headersJson).jsonObjectOrEmpty()
                headersJson.forEach { (key, value) ->
                    val raw = (value as? JsonPrimitive)?.content ?: return@forEach
                    builder.header(key, replacePlaceholders(raw, args))
                }
            }

            when (method) {
                "POST", "PUT", "PATCH" -> {
                    val media = "application/json; charset=utf-8".toMediaType()
                    val body = bodyText.ifBlank { "{}" }.toRequestBody(media)
                    builder.method(method, body)
                }
                "DELETE" -> builder.delete()
                else -> builder.get()
            }

            httpClient.newCall(builder.build()).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    "HTTP ${response.code} ${response.message}\n${raw.take(800)}"
                } else {
                    raw.take(6000).ifBlank { "（接口返回空内容，HTTP ${response.code}）" }
                }
            }
        }.getOrElse { "调用失败: ${it.message}" }
    }

    private fun replacePlaceholders(template: String, args: JsonObject): String {
        var result = template
        params.forEach { param ->
            val value = args.stringArg(param.name).orEmpty()
            result = result.replace("{{${param.name}}}", value)
        }
        return result
    }

    private fun kotlinx.serialization.json.JsonElement.jsonObjectOrEmpty(): JsonObject =
        this as? JsonObject ?: JsonObject(emptyMap())

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}

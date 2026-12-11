package com.pocketagent.app.data.model

import kotlinx.serialization.Serializable

data class ApiProfile(
    val id: Long = 0,
    val name: String,
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val temperature: Float = 0.7f,
    val maxTokens: Int = 8192,
    val supportsToolCalling: Boolean = true,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun maskedApiKey(): String {
        if (apiKey.isBlank()) return "未配置"
        if (apiKey.length <= 8) return "****"
        return "${apiKey.take(4)}****${apiKey.takeLast(4)}"
    }
}

data class ApiPreset(
    val name: String,
    val baseUrl: String,
    val defaultModel: String,
    val hint: String,
    /** 自建中继不校验 Key：客户端会用占位值填上，避免被当成「走云端网关」。 */
    val keyless: Boolean = false,
    /** 该接口是否支持 function calling / tools。 */
    val supportsTools: Boolean = true,
    /** 预设自带的输出上限；null 保留编辑框默认值。 */
    val defaultMaxTokens: Int? = null
)

object DefaultApiConfig {
    const val NAME = "TeleAI (Xing4.1-Preview)"
    const val PLATFORM_NAME = "云端默认 AI"
    const val BASE_URL = "https://api-maas.teleai.com.cn/v1/chat/completions"
    /** No shared key is shipped in the APK. Users must configure their own key or use the platform gateway. */
    const val API_KEY = ""
    const val MODEL = "Xing4.1-Preview"

    /** 自建 Qwen 中继（阿里云 101.201.51.220/qwen）地址与模型。 */
    const val RELAY_NAME = "自建 Qwen (我的服务器)"
    const val RELAY_BASE_URL = "http://101.201.51.220/qwen/v1"
    const val RELAY_MODEL = "strata/qwen4-35b-a3b-compact"
    /**
     * 中继不做鉴权，但 OpenAiClient 把「空 Key」解释为走平台网关，
     * 所以这里给一个占位 Key，让请求按自带 Key 直连中继。
     */
    const val RELAY_PLACEHOLDER_KEY = "relay-no-key"
}

/** 天翼 AI（TeleAI）语音识别默认配置（对齐 2202011 短语音识别文档）。 */
object DefaultVoiceApiConfig {
    const val SHORT_ASR_ENDPOINT = "https://api-maas.teleai.com.cn/aipaas/voice/v1/asr/short"
    const val ENDPOINT = SHORT_ASR_ENDPOINT
    /** 不再内置任何密钥：避免 APK 被反编译后公用同一份额度，也避免误用已失效的 Key。 */
    const val API_KEY = ""
    const val MODEL = "TeleSpeech-ASR"
}

data class VoiceConfig(
    val useTeleAi: Boolean = true,
    val endpoint: String = DefaultVoiceApiConfig.ENDPOINT,
    val apiKey: String = DefaultVoiceApiConfig.API_KEY,
    val model: String = DefaultVoiceApiConfig.MODEL
) {
    fun maskedKey(): String = when {
        apiKey.isBlank() -> "未配置"
        apiKey.length <= 8 -> "****"
        else -> "${apiKey.take(4)}****${apiKey.takeLast(4)}"
    }
}

object ApiPresets {
    val list = listOf(
        ApiPreset(
            name = "TeleAI (星辰)",
            baseUrl = DefaultApiConfig.BASE_URL,
            defaultModel = DefaultApiConfig.MODEL,
            hint = "默认星辰大模型接口"
        ),
        ApiPreset(
            name = DefaultApiConfig.RELAY_NAME,
            baseUrl = DefaultApiConfig.RELAY_BASE_URL,
            defaultModel = DefaultApiConfig.RELAY_MODEL,
            hint = "走自己的阿里云中继，不用填 Key；单请求排队，首字约 5-20 秒",
            keyless = true,
            supportsTools = false,
            defaultMaxTokens = 1024
        ),
        ApiPreset(
            name = "DeepSeek",
            baseUrl = "https://api.deepseek.com/v1",
            defaultModel = "deepseek-chat",
            hint = "支持 deepseek-chat / deepseek-reasoner"
        ),
        ApiPreset(
            name = "OpenAI",
            baseUrl = "https://api.openai.com/v1",
            defaultModel = "gpt-4o-mini",
            hint = "支持 gpt-4o / gpt-4o-mini / o3-mini"
        ),
        ApiPreset(
            name = "通义千问 (DashScope)",
            baseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1",
            defaultModel = "qwen-plus",
            hint = "阿里云百炼 OpenAI 兼容接口"
        ),
        ApiPreset(
            name = "硅基流动 (SiliconFlow)",
            baseUrl = "https://api.siliconflow.cn/v1",
            defaultModel = "Qwen/Qwen2.5-72B-Instruct",
            hint = "支持各类开源模型与 DeepSeek"
        ),
        ApiPreset(
            name = "月之暗面 (Kimi)",
            baseUrl = "https://api.moonshot.cn/v1",
            defaultModel = "moonshot-v1-8k",
            hint = "Kimi OpenAI 兼容接口"
        ),
        ApiPreset(
            name = "智谱 AI (GLM)",
            baseUrl = "https://open.bigmodel.cn/api/paas/v4",
            defaultModel = "glm-4-flash",
            hint = "智谱开放平台 v4 接口"
        ),
        ApiPreset(
            name = "自定义兼容接口",
            baseUrl = "https://",
            defaultModel = "",
            hint = "填写任意支持 /chat/completions 的中转站或本地 Ollama/vLLM 地址"
        )
    )
}

@Serializable
data class ToolCallRecord(
    val id: String,
    val name: String,
    val argumentsJson: String
)

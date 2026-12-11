package com.pocketagent.app.ui.screens

/**
 * 根据模型名推断上下文窗口大小（token）。用于聊天输入栏的上下文占用圆环。
 * 未识别的模型返回一个保守默认值，避免进度条出现无意义的分母。
 */
fun contextWindowOf(model: String): Long {
    val m = model.lowercase()
    return when {
        // Claude
        m.contains("claude") -> 200_000L

        // Gemini
        m.contains("gemini-1.5-pro") -> 2_000_000L
        m.contains("gemini") -> 1_000_000L

        // DeepSeek
        m.contains("deepseek-reasoner") -> 128_000L
        m.contains("deepseek") -> 128_000L

        // 自建 STRATA Qwen4-35B-A3B Compact：8K 上下文
        m.contains("strata") || m.contains("compact") -> 8_192L

        // Qwen
        m.contains("qwen2.5") || m.contains("qwen-max") -> 128_000L
        m.contains("qwen") -> 32_000L

        // Kimi / Moonshot
        m.contains("moonshot-v1-128k") -> 128_000L
        m.contains("moonshot-v1-32k") -> 32_000L
        m.contains("moonshot") -> 8_000L
        m.contains("kimi") -> 128_000L

        // GLM
        m.contains("glm-4") && m.contains("long") -> 1_000_000L
        m.contains("glm") -> 128_000L

        // Yi / Baichuan / others
        m.contains("yi-") -> 200_000L

        // OpenAI
        m.contains("gpt-4.1") || m.contains("gpt-4o") -> 128_000L
        m.contains("gpt-4-turbo") -> 128_000L
        m.contains("gpt-4") -> 8_192L
        m.contains("gpt-3.5") -> 16_385L
        m.contains("o1") || m.contains("o3") || m.contains("o4") -> 200_000L

        // 星辰 / 其他国产
        m.contains("xing") -> 32_000L

        else -> 32_000L
    }
}

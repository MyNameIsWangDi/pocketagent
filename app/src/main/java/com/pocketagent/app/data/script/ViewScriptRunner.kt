package com.pocketagent.app.data.script

import kotlinx.serialization.json.Json

/**
 * 运行 AI 编写的「视图脚本」：返回界面 JSON 字符串。
 * 与 ScriptRunner 共用同一沙箱（独立线程 + 超时）。
 */
object ViewScriptRunner {

    data class ViewResult(
        val ok: Boolean,
        val json: String? = null,
        val error: String? = null
    )

    fun run(
        viewScript: String,
        values: Map<String, String> = emptyMap(),
        records: List<Map<String, String>> = emptyList(),
        state: Map<String, String> = emptyMap(),
        now: Long = System.currentTimeMillis(),
        timeoutMs: Long = 1500
    ): ViewResult {
        if (viewScript.isBlank()) return ViewResult(ok = false, error = "未提供视图脚本")

        // 复用 ScriptRunner 的沙箱：脚本返回 JSON.stringify(...) 的字符串
        val result = ScriptRunner.runRaw(
            script = viewScript,
            values = values,
            records = records,
            extra = state,
            now = now,
            timeoutMs = timeoutMs
        )

        if (!result.ok) return ViewResult(ok = false, error = result.error)

        val raw = result.rawString?.trim().orEmpty()
        if (raw.isBlank()) return ViewResult(ok = false, error = "视图脚本没有返回内容")

        // 校验是否为合法 JSON
        val valid = runCatching {
            Json.parseToJsonElement(raw)
            true
        }.getOrDefault(false)

        return if (valid) ViewResult(ok = true, json = raw)
        else ViewResult(ok = false, error = "视图脚本返回的不是合法 JSON")
    }
}

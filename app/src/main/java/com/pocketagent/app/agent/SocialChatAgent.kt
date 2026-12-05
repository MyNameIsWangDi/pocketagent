package com.pocketagent.app.agent

import com.pocketagent.app.agent.tools.ToolRegistry
import com.pocketagent.app.agent.tools.ToolResult
import com.pocketagent.app.data.model.ApiProfile
import com.pocketagent.app.data.model.ToolCallRecord
import com.pocketagent.app.data.remote.ChatMessageDto
import com.pocketagent.app.data.remote.FunctionCallDto
import com.pocketagent.app.data.remote.OpenAiClient
import com.pocketagent.app.data.remote.StreamEvent
import com.pocketagent.app.data.remote.ToolCallDto
import com.pocketagent.app.data.remote.ToolDefinitionDto

data class SocialAgentReply(
    val text: String,
    /** 这一轮实际用到的工具名，界面可以拿去显示「查了资料」 */
    val usedTools: List<String> = emptyList()
)

/**
 * 社交聊天里的「小助手」运行器。
 *
 * 跟主对话共用同一套 [ToolRegistry]：联网搜索、抓网页、算数、时间、文件、小程序、MCP 都能用。
 * 区别只是它没有 Room 对话、不排队、不落卡片 —— 跑完把最终文本交给服务端落成一条 bot 消息，
 * 这样会话双方都能看到（公开型）。
 */
class SocialChatAgent(
    private val profile: ApiProfile,
    private val tools: ToolRegistry,
    private val client: OpenAiClient
) {
    companion object {
        /** 一轮对话里最多调几轮工具，防止模型绕圈烧 token */
        private const val MAX_STEPS = 5

        private const val SYSTEM_PROMPT =
            "你是聊天里的 AI 助手「小助手」。你正待在一个聊天会话里，别人会 @你 提问。\n" +
                "你可以调用工具：联网搜索、读取网页、算数、查时间、读写本机文件、调用小程序和外部服务。\n" +
                "要求：回答短、口语、中文；先给结论，再补一两句必要的说明；不要复述对方原话；" +
                "能用工具查证的就查，别猜。只有确实需要时才调用工具，不要为了显得努力而乱调。"
    }

    suspend fun run(
        prompt: String,
        history: List<Pair<String, String>>,
        onStatus: (String) -> Unit = {}
    ): SocialAgentReply {
        val definitions: List<ToolDefinitionDto> = if (profile.supportsToolCalling) {
            runCatching {
                tools.getDefinitions(
                    enableUtility = true,
                    enableDevice = false,
                    enableCustom = true,
                    enableMcp = true
                )
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val messages = mutableListOf<ChatMessageDto>()
        messages += ChatMessageDto("system", SYSTEM_PROMPT)

        val historyText = history.takeLast(16)
            .filter { it.second.isNotBlank() }
            .joinToString("\n") { (who, text) -> "$who：$text" }
        messages += ChatMessageDto(
            role = "user",
            content = buildString {
                if (historyText.isNotBlank()) {
                    append("最近的聊天记录：\n").append(historyText).append("\n\n")
                }
                append("我的问题：").append(prompt)
            }
        )

        val used = mutableListOf<String>()
        var defs = definitions

        repeat(MAX_STEPS) { step ->
            onStatus(if (step == 0) "正在想…" else "正在整理…")
            val (content, calls) = try {
                once(messages, defs)
            } catch (e: Throwable) {
                // 有些兼容接口不认 tools 字段（400），降级成纯文本再问一次
                if (defs.isNotEmpty()) {
                    defs = emptyList()
                    once(messages, emptyList())
                } else {
                    throw e
                }
            }

            if (calls.isEmpty()) {
                val text = content.trim().ifBlank { "这次没想出啥，换个问法试试？" }
                return SocialAgentReply(text, used)
            }

            messages += ChatMessageDto(
                role = "assistant",
                content = content.ifBlank { null },
                toolCalls = calls.map {
                    ToolCallDto(id = it.id, type = "function", function = FunctionCallDto(it.name, it.argumentsJson))
                }
            )

            calls.forEach { call ->
                used += call.name
                onStatus(statusFor(call.name))
                val output = runCatching {
                    when (val r = tools.execute(call.name, call.argumentsJson).result) {
                        is ToolResult.Text -> r.text
                        is ToolResult.Rich -> r.text
                    }
                }.getOrElse { "工具执行失败：${it.message.orEmpty()}" }
                messages += ChatMessageDto(
                    role = "tool",
                    content = output.take(4000),
                    toolCallId = call.id
                )
            }
        }

        // 工具调太多轮了，收个尾
        onStatus("正在收尾…")
        messages += ChatMessageDto("user", "直接给出最终回答，不要再调用工具。")
        val (finalText, _) = once(messages, emptyList())
        return SocialAgentReply(
            finalText.trim().ifBlank { "查了半天没结果，换个说法再问我一次？" },
            used
        )
    }

    private suspend fun once(
        messages: List<ChatMessageDto>,
        definitions: List<ToolDefinitionDto>
    ): Pair<String, List<ToolCallRecord>> {
        var content = ""
        var calls: List<ToolCallRecord> = emptyList()
        client.streamChatCompletion(
            profile = profile,
            messages = messages,
            tools = definitions.takeIf { it.isNotEmpty() }
        ).collect { event ->
            when (event) {
                is StreamEvent.ContentDelta -> content += event.text
                is StreamEvent.Completed -> {
                    if (event.fullContent.isNotBlank()) content = event.fullContent
                    calls = event.toolCalls
                }
                is StreamEvent.Error -> throw IllegalStateException(event.message)
                else -> Unit
            }
        }
        return content to calls
    }

    private fun statusFor(name: String): String = when {
        name.startsWith("web_search") -> "正在联网搜索…"
        name.startsWith("web_fetch") -> "正在读网页…"
        name.startsWith("calculate") || name == "math_eval" -> "正在算…"
        name.startsWith("get_current_time") -> "正在看时间…"
        name.startsWith("save_file") || name.startsWith("read_file") -> "正在处理文件…"
        name.startsWith("mcp_") -> "正在调外部服务…"
        name.startsWith("app_") || name.startsWith("mini_app") -> "正在用小程序…"
        name.startsWith("goal") -> "正在看目标…"
        else -> "正在用「$name」…"
    }
}

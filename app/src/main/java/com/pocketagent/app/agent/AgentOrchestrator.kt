package com.pocketagent.app.agent

import com.pocketagent.app.agent.tools.ToolRegistry
import com.pocketagent.app.agent.tools.ToolResult
import com.pocketagent.app.data.local.MessageEntity
import com.pocketagent.app.data.local.UsageRecordEntity
import com.pocketagent.app.data.model.ApiProfile
import com.pocketagent.app.data.model.AgentPersona
import com.pocketagent.app.data.model.ToolCallRecord
import com.pocketagent.app.data.remote.ChatMessageDto
import com.pocketagent.app.data.remote.FunctionCallDto
import com.pocketagent.app.data.remote.OpenAiClient
import com.pocketagent.app.data.remote.StreamEvent
import com.pocketagent.app.data.remote.ToolCallDto
import com.pocketagent.app.data.repository.AgentRepository
import com.pocketagent.app.data.repository.ShortcutRepository
import com.pocketagent.app.data.repository.ShortcutStep
import com.pocketagent.app.data.repository.UsageRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

data class AgentRunState(
    val isRunning: Boolean = false,
    val activeConversationId: Long? = null,
    val streamingContent: String = "",
    val streamingReasoning: String = "",
    val statusText: String = "",
    /** 本次会话累计消耗的 token（输入+输出） */
    val sessionTokens: Long = 0,
    /** 最近一次请求的上下文占用（prompt tokens） */
    val contextTokens: Long = 0,
    /** 最近一次请求的输出 token */
    val lastCompletionTokens: Long = 0,
    /** 本次会话请求轮次 */
    val requestCount: Int = 0
)

class AgentOrchestrator(
    private val repository: AgentRepository,
    private val openAiClient: OpenAiClient,
    private val toolRegistry: ToolRegistry,
    private val usageRepository: UsageRepository? = null,
    private val shortcuts: ShortcutRepository? = null,
    /** 用于把「进行中的计划」注入上下文，实现跨轮次续接。 */
    private val goals: com.pocketagent.app.data.repository.GoalRepository? = null
) {
    private val json = Json { ignoreUnknownKeys = true }

    private val _runState = MutableStateFlow(AgentRunState())
    val runState: StateFlow<AgentRunState> = _runState.asStateFlow()

    suspend fun sendUserMessage(
        conversationId: Long,
        userText: String,
        profile: ApiProfile,
        persona: AgentPersona? = null,
        /** 专家模式：允许更多推理步数并强制多步校验。 */
        expertMode: Boolean = false,
        /** 专家模式下是否允许执行手机操控（关闭时强制屏蔽 device_* 工具）。 */
        allowDeviceInExpert: Boolean = false,
        /** 专家模式单轮最大步数。 */
        expertMaxSteps: Int = 24
    ) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty()) return

        // 新的一轮对话：重置本会话 token 统计
        _runState.value = _runState.value.copy(
            sessionTokens = 0,
            contextTokens = 0,
            lastCompletionTokens = 0,
            requestCount = 0
        )

        val conv = repository.getConversation(conversationId) ?: return
        val role = conv.roleId?.let { repository.getRoleById(it) }
        val existingMessages = repository.getMessages(conversationId)

        // Update conversation title from first user message
        if (existingMessages.none { it.role == "user" } && conv.title == "新对话") {
            val autoTitle = trimmed.replace("\n", " ").take(20)
            repository.updateConversation(conv.copy(title = autoTitle))
        }

        repository.insertMessage(
            MessageEntity(
                conversationId = conversationId,
                role = "user",
                content = trimmed
            )
        )

        runAgentLoop(
            conversationId = conversationId,
            profile = profile,
            systemPrompt = role?.systemPrompt.orEmpty(),
            enableUtilityTools = conv.enableUtilityTools,
            // 专家模式默认不放开手机操控，避免误触
            enableDeviceTools = if (expertMode) allowDeviceInExpert else conv.enableDeviceTools,
            enableCustomTools = conv.enableCustomTools,
            enableMcpTools = conv.enableMcpTools,
            persona = persona,
            expertMode = expertMode,
            expertMaxSteps = expertMaxSteps
        )
    }

    suspend fun runAgentLoop(
        conversationId: Long,
        profile: ApiProfile,
        systemPrompt: String,
        enableUtilityTools: Boolean,
        enableDeviceTools: Boolean,
        enableCustomTools: Boolean = true,
        enableMcpTools: Boolean = true,
        /** 重新生成时传入原消息的 variantGroupId，使新回复并入同一变体组。 */
        variantGroupId: Long? = null,
        /** 角色个性化配置（emoji/风格/是否允许追问/温度覆盖） */
        persona: AgentPersona? = null,
        /** 专家模式：更多推理步数、更完整的任务规划。 */
        expertMode: Boolean = false,
        /** 专家模式单轮最大步数。 */
        expertMaxSteps: Int = 24
    ) {
        AgentActionBus.begin(systemPrompt.ifBlank { profile.model })

        // 预热 MCP：确保首轮请求就能带上远端工具
        if (enableMcpTools) {
            AgentActionBus.phaseStep(AgentPhase.PLAN, ActionKind.THINKING, "加载 MCP 工具")
            toolRegistry.warmupMcpTools()
        }

        val toolDefs = if (profile.supportsToolCalling) {
            toolRegistry.getDefinitions(
                enableUtility = enableUtilityTools,
                enableDevice = enableDeviceTools,
                enableCustom = enableCustomTools,
                enableMcp = enableMcpTools
            )
        } else {
            emptyList()
        }

        val mcpToolDefs = toolDefs.filter { it.function.name.startsWith("mcp_") }
        val mcpStatuses = toolRegistry.mcpStatuses()
        val brokenServers = mcpStatuses.filter { !it.connected }
        val connectedServers = mcpStatuses.filter { it.connected }

        val effectivePrompt = buildString {
            append(systemPrompt)

            // 进行中的计划：跨轮次续接的关键。用户说「继续」时 AI 能接上原来的步骤。
            runCatching {
                val active = goals?.activePlanSnapshot()
                if (active != null) {
                    val tasks = goals?.activePlanTasks(active.id).orEmpty().sortedBy { it.id }
                    val done = tasks.count { it.done }
                    if (tasks.isNotEmpty() && done < tasks.size) {
                        if (isNotEmpty()) append("\n\n")
                        append("【进行中的计划】${active.title}（$done/${tasks.size}）\n")
                        tasks.forEachIndexed { i, t ->
                            append(if (t.done) "✅ " else "⬜ ").append("${i + 1}. ${t.title}\n")
                        }
                        append(
                            "若本轮是在继续该计划，直接用 step_done 推进下一个未完成步骤，" +
                                "不要重新 set_plan。"
                        )
                    }
                }
            }

            // 角色个性化：风格、追问策略、展示偏好
            persona?.let { p ->
                if (isNotEmpty()) append("\n\n")
                append("【回复风格】\n")
                append(p.styleInstruction())
                append("\n")
                if (p.allowClarify) {
                    append("当信息不足以给出准确结果时，先简短追问关键信息，不要猜测。\n")
                } else {
                    append("不要反问用户，直接基于现有信息给出最合理的答案并说明假设。\n")
                }
                append(
                    "当需要用户确认、选择或补充信息时，优先用 show_card 的 confirm 卡或 list 卡呈现选项，" +
                        "而不是只发一段纯文字问题。"
                )
            }

            if (expertMode) {
                if (isNotEmpty()) append("\n\n")
                append(
                    "【专家模式】\n" +
                        "先在脑内完整拆解任务，再逐步执行；允许连续多步工具调用与自我校验。\n" +
                        "复杂任务先列出计划（用 show_card 的 steps 卡），每完成一步核对结果再继续。\n" +
                        "遇到不确定的地方，用工具验证而不是凭记忆断言；最终给出结论前自查一遍数据与结论是否一致。\n" +
                        "本轮最多可进行 $expertMaxSteps 步推理与工具调用，请合理安排。"
                )
            }

            if (mcpStatuses.isNotEmpty()) {
                if (isNotEmpty()) append("\n\n")
                append("【已安装的 MCP 服务器】\n")
                if (connectedServers.isNotEmpty()) {
                    append("已连接：")
                    append(connectedServers.joinToString("、") { "${it.name}（${it.toolCount} 个工具）" })
                    append("\n")
                }
                if (brokenServers.isNotEmpty()) {
                    append("未连接的服务器：")
                    append(brokenServers.joinToString("、") { it.name })
                    append("\n")
                    append(
                        "注意：这些服务器在你这次会话中**确实无法使用**，原因是连接或授权失败，" +
                            "不是你「没有这个功能」。当用户要求使用它们时，请明确说明：" +
                            "该 MCP 服务器连接失败（附上错误原因），需要用户到「MCP 工具 → 已安装」点「重新授权」。" +
                            "禁止声称自己不具备某种能力，也不要建议用户改用本地备忘录替代。\n"
                    )
                }
            }

            if (mcpToolDefs.isNotEmpty()) {
                append("\n【可调用的 MCP 工具】\n")
                mcpToolDefs.take(MAX_PROMPT_TOOLS).forEach { def ->
                    append("- ${def.function.name}")
                    val desc = def.function.description
                        .replace("\n", " ")
                        .removePrefix("[MCP·")
                    if (desc.isNotBlank()) append("：${desc.take(160)}")
                    append("\n")
                }
                append(
                    "使用规则：\n" +
                        "1. 用户的需求只要与这些工具相关（云端资源、代码仓库、笔记、项目管理等），" +
                        "必须调用工具获取真实结果，禁止编造或凭记忆回答。\n" +
                        "2. 每个服务器都有一个以 _invoke 结尾的通用工具：不确定具体工具名时，" +
                        "先调用它并留空 tool 获取工具清单，再带上 tool 与 arguments 重试。\n" +
                        "3. 写操作（创建、修改、删除）执行前先向用户确认目标对象；" +
                        "只读查询可直接执行。\n" +
                        "4. 工具返回错误时，把原始错误信息如实转述给用户，不要假装成功。\n" +
                        "5. 需要确认某个 MCP 是否连上时，可调用 mcp_status。"
                )
            }
            if (enableUtilityTools) {
                if (isNotEmpty()) append("\n")
                append(
                    "需要把结果直观呈现给用户时，优先调用 show_card 展示卡片：" +
                        "列表用 list、数据用 stat、流程用 steps、链接用 links、网页用 web；" +
                        "需要用户确认操作时用 confirm 卡（带 action_prompt，用户点击后会把该指令发回给你）。\n" +
                        "【任务计划】处理需要多步完成的复杂任务（检索+整理+生成、多工具串联、长流程）时，" +
                        "先用 goal 工具 set_plan 声明目标与步骤，让用户看到你要怎么做；" +
                        "每完成一步立刻 step_done，全部结束后 finish。" +
                        "简单问答、单次工具调用不要用 goal。\n" +
                        "如果用户说「继续 / 接着做 / 下一步」这类话，先用 goal 的 plan_status 查当前计划，" +
                        "从中断处接着执行，不要重新制定计划。"
                )
            }
        }

        try {
            var sessionTokens = 0L
            var contextTokens = 0L
            var lastCompletionTokens = 0L
            var requestCount = 0
            val executedTrace = mutableListOf<ShortcutStep>()
            var traceBroken = false
            /** 上下文超限只自动压缩重试一次，避免死循环。 */
            var ctxRetried = false
            /** 动态窗口：超限后收紧，本轮后续请求沿用。 */
            var historyWindow = MAX_HISTORY_MESSAGES
            val maxSteps = if (expertMode) expertMaxSteps.coerceIn(6, 60) else MAX_AGENT_STEPS
            for (step in 1..maxSteps) {
                val history = repository.getMessages(conversationId)
                val apiMessages = buildApiMessages(effectivePrompt, history, historyWindow)

                _runState.value = AgentRunState(
                    isRunning = true,
                    activeConversationId = conversationId,
                    streamingContent = "",
                    streamingReasoning = "",
                    statusText = when {
                        step == 1 -> "正在思考..."
                        step == maxSteps -> "已到本轮最后一步，即将收尾…"
                        step == maxSteps - 1 -> "接近本轮步数上限（$step/$maxSteps）…"
                        else -> "正在继续第 $step 步推理..."
                    },
                    sessionTokens = sessionTokens,
                    contextTokens = contextTokens,
                    lastCompletionTokens = lastCompletionTokens,
                    requestCount = requestCount
                )

                var completedEvent: StreamEvent.Completed? = null
                var errorMessage: String? = null
                var errorIsTransient = false
                var tokenUsage: StreamEvent.Usage? = null
                val contentBuf = StringBuilder()
                val reasoningBuf = StringBuilder()

                try {
                    openAiClient.streamChatCompletion(
                        profile = profile,
                        messages = apiMessages,
                        tools = toolDefs
                    ).collect { event ->
                        when (event) {
                            is StreamEvent.ReasoningDelta -> {
                                reasoningBuf.append(event.text)
                                _runState.value = _runState.value.copy(
                                    streamingReasoning = reasoningBuf.toString(),
                                    statusText = "深度思考中..."
                                )
                            }
                            is StreamEvent.ContentDelta -> {
                                if (contentBuf.isEmpty()) {
                                    AgentActionBus.phaseStep(
                                        AgentPhase.PLAN, ActionKind.GENERATING, "规划与撰写"
                                    )
                                }
                                contentBuf.append(event.text)
                                _runState.value = _runState.value.copy(
                                    streamingContent = contentBuf.toString(),
                                    statusText = "正在生成回复..."
                                )
                            }
                            is StreamEvent.Completed -> {
                                completedEvent = event
                            }
                            is StreamEvent.Usage -> {
                                tokenUsage = event
                            }
                            is StreamEvent.Error -> {
                                errorMessage = event.message
                                errorIsTransient = isTransientError(event.message)
                            }
                        }
                    }
                } catch (ce: CancellationException) {
                    if (contentBuf.isNotEmpty() || reasoningBuf.isNotEmpty()) {
                        withContext(NonCancellable) {
                            repository.insertMessage(
                                MessageEntity(
                                    conversationId = conversationId,
                                    role = "assistant",
                                    content = contentBuf.toString().ifEmpty { "(已停止生成)" },
                                    reasoningContent = reasoningBuf.toString().takeIf { it.isNotBlank() }
                                )
                            )
                        }
                    }
                    throw ce
                }

                if (errorMessage != null) {
                    // 网络类瞬时错误：自动重试，避免用户切后台时误报失败
                    if (errorIsTransient && step < maxSteps) {
                        _runState.value = _runState.value.copy(statusText = "网络波动，正在重试...")
                        AgentActionBus.step(ActionKind.THINKING, "网络波动，自动重试")
                        delay(1200L * step)
                        continue
                    }
                    // 上下文超限：压缩历史后重试一次
                    val ctxOverflow = errorMessage.contains("context length", true) ||
                        errorMessage.contains("context_length", true) ||
                        errorMessage.contains("too long", true) ||
                        errorMessage.contains("maximum context", true) ||
                        errorMessage.contains("token limit", true)
                    if (ctxOverflow && step < maxSteps && !ctxRetried) {
                        ctxRetried = true
                        // 收紧窗口：保留系统提示 + 最近 24 条（约原来的一半）
                        historyWindow = (historyWindow / 2).coerceAtLeast(16)
                        AgentActionBus.step(ActionKind.THINKING, "上下文过长，正在压缩后重试")
                        _runState.value = _runState.value.copy(statusText = "上下文过长，压缩后重试…")
                        continue
                    }
                    AgentActionBus.fail(errorMessage ?: "未知错误")
                    repository.insertMessage(
                        MessageEntity(
                            conversationId = conversationId,
                            role = "assistant",
                            content = errorMessage ?: "未知错误",
                            reasoningContent = reasoningBuf.toString().takeIf { it.isNotBlank() },
                            isError = true
                        )
                    )
                    break
                }

                val done = completedEvent
                if (done == null) {
                    // 流没有正常结束（服务端提前断开/连接被掐），必须明确告知用户，
                    // 不能静默 break —— 否则表现为「思考到一半就停」。
                    val partial = contentBuf.toString().trim()
                    val reason = errorMessage ?: "响应流意外中断"
                    AgentActionBus.fail(reason)
                    repository.insertMessage(
                        MessageEntity(
                            conversationId = conversationId,
                            role = "assistant",
                            content = buildString {
                                if (partial.isNotEmpty()) {
                                    append(partial).append("\n\n")
                                }
                                append("⚠️ 本次生成中断：$reason")
                                append("\n\n可以点「重新生成」，或说「继续」让我接着做。")
                            },
                            reasoningContent = reasoningBuf.toString().takeIf { it.isNotBlank() },
                            isError = true
                        )
                    )
                    break
                }

                // 连接中断但仍有内容：明确标注，不假装成功
                if (done.finishReason == "interrupted") {
                    val partial = done.fullContent.trim()
                    val partialReasoning = done.fullReasoning.trim()
                    AgentActionBus.fail("连接中断，内容不完整")
                    repository.insertMessage(
                        MessageEntity(
                            conversationId = conversationId,
                            role = "assistant",
                            content = buildString {
                                if (partial.isNotEmpty()) append(partial).append("\n\n")
                                append("⚠️ 连接中途断开，上面的内容可能不完整。")
                                append("\n\n说「继续」我会接着往下写。")
                            },
                            reasoningContent = partialReasoning.takeIf { it.isNotBlank() },
                            toolCallsJson = if (done.toolCalls.isNotEmpty()) {
                                json.encodeToString(done.toolCalls)
                            } else null,
                            isError = true
                        )
                    )
                    break
                }

                tokenUsage?.let { usage ->
                    sessionTokens += usage.totalTokens.toLong()
                    contextTokens = usage.promptTokens.toLong()
                    lastCompletionTokens = usage.completionTokens.toLong()
                    requestCount += 1
                    _runState.value = _runState.value.copy(
                        sessionTokens = sessionTokens,
                        contextTokens = contextTokens,
                        lastCompletionTokens = lastCompletionTokens,
                        requestCount = requestCount
                    )
                    usageRepository?.record(
                        UsageRecordEntity(
                            profileId = profile.id,
                            providerName = profile.name,
                            modelName = profile.model,
                            promptTokens = usage.promptTokens,
                            completionTokens = usage.completionTokens,
                            totalTokens = usage.totalTokens,
                            cachedTokens = usage.cachedTokens,
                            reasoningTokens = usage.reasoningTokens,
                            conversationId = conversationId
                        )
                    )
                }
                val toolCallsJson = if (done.toolCalls.isNotEmpty()) {
                    json.encodeToString(done.toolCalls)
                } else {
                    null
                }

                repository.insertMessage(
                    MessageEntity(
                        conversationId = conversationId,
                        role = "assistant",
                        content = done.fullContent,
                        reasoningContent = done.fullReasoning.takeIf { it.isNotBlank() },
                        toolCallsJson = toolCallsJson,
                        variantGroupId = variantGroupId ?: 0L
                    )
                )

                if (done.toolCalls.isEmpty()) {
                    break
                }

                for (tc in done.toolCalls) {
                    _runState.value = _runState.value.copy(
                        streamingContent = "",
                        streamingReasoning = "",
                        statusText = "正在执行工具: ${tc.name}..."
                    )
                    AgentActionBus.phaseStep(
                        AgentPhase.ACT, ActionKind.TOOL, "执行 ${tc.name}", tc.argumentsJson
                    )
                    _runState.value = _runState.value.copy(statusText = "正在执行 ${tc.name}...")
                    val execution = toolRegistry.execute(tc.name, tc.argumentsJson)
                    val resultText = when (val r = execution.result) {
                        is ToolResult.Text -> r.text
                        is ToolResult.Rich -> r.text
                    }
                    val cardJson = (execution.result as? ToolResult.Rich)?.let { rich ->
                        runCatching { json.encodeToString(rich.card) }.getOrNull()
                    }

                    // 校验阶段（Reflector）：判断这次调用是否真的成功
                    val failed = resultText.startsWith("错误") ||
                        resultText.startsWith("工具执行异常") ||
                        resultText.startsWith("工具返回错误") ||
                        resultText.contains("失败") && resultText.length < 200
                    AgentActionBus.phaseStep(
                        phase = AgentPhase.REFLECT,
                        kind = if (failed) ActionKind.ERROR else ActionKind.DONE,
                        text = if (failed) "校验：${tc.name} 失败" else "校验：${tc.name} 成功",
                        detail = resultText.take(160)
                    )

                    repository.insertMessage(
                        MessageEntity(
                            conversationId = conversationId,
                            role = "tool",
                            content = resultText,
                            toolCallId = tc.id,
                            toolName = tc.name,
                            cardJson = cardJson
                        )
                    )

                    // 记录执行轨迹，供成功后沉淀为捷径
                    executedTrace.add(ShortcutStep(tc.name, parseArgs(tc.argumentsJson)))
                    if (failed) traceBroken = true
                }

                // 本轮成功完成且有设备操作：沉淀为捷径
                if (!traceBroken && executedTrace.any { it.tool.startsWith("device_") }) {
                    val lastUser = repository.getMessages(conversationId)
                        .lastOrNull { it.role == "user" }?.content.orEmpty()
                    if (lastUser.isNotBlank()) {
                        val appName = executedTrace
                            .firstOrNull { it.tool == "device_open_app" }
                            ?.args?.get("app_name").orEmpty()
                        runCatching {
                            shortcuts?.remember(lastUser, appName, executedTrace)
                            AgentActionBus.phaseStep(
                                AgentPhase.REMEMBER, ActionKind.DONE,
                                "已记住操作路径（${executedTrace.size} 步）"
                            )
                        }
                    }
                }
            }
        } finally {
            // 保留 token 统计，只把运行标记关掉，供输入栏仪表盘展示
            _runState.value = _runState.value.copy(
                isRunning = false,
                streamingContent = "",
                streamingReasoning = "",
                statusText = ""
            )
            if (AgentActionBus.state.value.running) {
                AgentActionBus.finish()
            }
        }
    }

    private fun buildApiMessages(
        systemPrompt: String,
        history: List<MessageEntity>,
        window: Int = MAX_HISTORY_MESSAGES
    ): List<ChatMessageDto> {
        val result = mutableListOf<ChatMessageDto>()
        if (systemPrompt.isNotBlank()) {
            result.add(ChatMessageDto(role = "system", content = systemPrompt))
        }
        // 智能截断：直接 takeLast 会把 assistant(tool_calls) 与 tool 结果切散，
        // 导致 API 返回 400（tool 消息找不到对应的 tool_call）。这里按"轮"截断。
        val recent = trimHistorySafely(history, window)
        for (msg in recent) {
            if (msg.isError) continue
            when (msg.role) {
                "user" -> result.add(ChatMessageDto(role = "user", content = msg.content))
                "assistant" -> {
                    val toolCalls = msg.toolCallsJson?.let { raw ->
                        runCatching { json.decodeFromString<List<ToolCallRecord>>(raw) }.getOrNull()
                    }?.map { rec ->
                        ToolCallDto(
                            id = rec.id,
                            type = "function",
                            function = FunctionCallDto(
                                name = rec.name,
                                arguments = rec.argumentsJson
                            )
                        )
                    }
                    result.add(
                        ChatMessageDto(
                            role = "assistant",
                            content = msg.content.takeIf { it.isNotEmpty() || toolCalls.isNullOrEmpty() },
                            toolCalls = toolCalls?.takeIf { it.isNotEmpty() }
                        )
                    )
                }
                "tool" -> {
                    if (!msg.toolCallId.isNullOrBlank()) {
                        result.add(
                            ChatMessageDto(
                                role = "tool",
                                content = msg.content,
                                toolCallId = msg.toolCallId,
                                name = msg.toolName
                            )
                        )
                    }
                }
            }
        }
        return result
    }

    private fun parseArgs(jsonText: String): Map<String, String> = runCatching {
        (json.parseToJsonElement(jsonText) as? JsonObject)?.mapValues { (_, v) ->
            (v as? JsonPrimitive)?.content.orEmpty()
        }.orEmpty()
    }.getOrDefault(emptyMap())

    /**
     * 安全截断历史。
     *
     * 为什么不能直接 takeLast：OpenAI 协议要求每条 `tool` 消息必须紧跟在
     * 带对应 `tool_calls` 的 `assistant` 消息之后。如果窗口边界正好切在
     * 两者之间，服务端会返回 400，表现为「思考到一半就停」。
     *
     * 策略：
     *  1. 从尾部向前收集，直到凑够 [MAX_HISTORY_MESSAGES] 条；
     *  2. 若窗口首条是 `tool` 消息，则继续向前扩展，把它的 assistant 一并纳入；
     *  3. 若扩展后仍以孤立的 tool 开头（对应 assistant 更早），则丢弃这些 tool。
     */
    private fun trimHistorySafely(
        history: List<MessageEntity>,
        maxMessages: Int = MAX_HISTORY_MESSAGES
    ): List<MessageEntity> {
        if (history.size <= maxMessages) return history

        var start = history.size - maxMessages
        // 向前回溯：只要窗口首条是 tool，就把产生它的 assistant 也包进来
        var guard = 0
        while (start > 0 && history[start].role == "tool" && guard < 60) {
            start--
            guard++
        }
        // 此时 start 可能落在 assistant(tool_calls) 上；再退一条确保是完整的一轮
        if (start > 0 && history[start].role == "assistant" && history[start].toolCallsJson != null) {
            // 保留该 assistant 即可，无需再退
        }

        val window = history.subList(start, history.size).toList()

        // 兜底：窗口内若存在「找不到对应 assistant」的 tool 消息，直接剔除，
        // 避免服务端 400。assistant 的 tool_calls id 集合用于校验。
        val knownCallIds = HashSet<String>()
        val cleaned = mutableListOf<MessageEntity>()
        for (msg in window) {
            when (msg.role) {
                "assistant" -> {
                    msg.toolCallsJson?.let { raw ->
                        runCatching { json.decodeFromString<List<ToolCallRecord>>(raw) }
                            .getOrNull()
                            ?.forEach { knownCallIds.add(it.id) }
                    }
                    cleaned.add(msg)
                }
                "tool" -> {
                    val id = msg.toolCallId
                    if (id != null && knownCallIds.contains(id)) cleaned.add(msg)
                    // 孤立 tool：丢弃
                }
                else -> cleaned.add(msg)
            }
        }
        // 清理后若首条是 tool（理论上不会），再去一次
        while (cleaned.isNotEmpty() && cleaned.first().role == "tool") {
            cleaned.removeAt(0)
        }
        return cleaned
    }

    companion object {
        private const val MAX_AGENT_STEPS = 30
        private const val MAX_PROMPT_TOOLS = 30
        /** 单次请求携带的历史消息上限（按条计，超出后安全截断）。 */
        private const val MAX_HISTORY_MESSAGES = 60

        /**
         * 判断是否为可重试的瞬时网络错误。
         * 切后台、息屏、网络切换都会触发这几类，不应直接判定失败。
         */
        fun isTransientError(message: String?): Boolean {
            if (message.isNullOrBlank()) return false
            val m = message.lowercase()
            val transientKeywords = listOf(
                "network", "timeout", "timed out", "connect", "connection",
                "unreachable", "reset", "broken pipe", "socket", "eof",
                "temporarily", "try again", "dns", "ssl",
                // 中文提示
                "网络", "连接", "超时", "中断", "重试", "断流"
            )
            val permanent = m.contains("401") || m.contains("403") ||
                m.contains("api key") || m.contains("unauthorized") ||
                m.contains("forbidden") || m.contains("not found") ||
                m.contains("模型不存在")
            return !permanent && transientKeywords.any { m.contains(it) }
        }
    }
}

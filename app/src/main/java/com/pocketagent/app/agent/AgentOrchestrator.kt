package com.pocketagent.app.agent

import com.pocketagent.app.agent.tools.AgentConversationContext
import com.pocketagent.app.agent.tools.ToolRegistry
import com.pocketagent.app.agent.tools.ToolResult
import com.pocketagent.app.data.local.MessageEntity
import com.pocketagent.app.data.local.attachedImagePaths
import com.pocketagent.app.data.local.UsageRecordEntity
import com.pocketagent.app.data.model.ApiProfile
import com.pocketagent.app.data.model.AgentPersona
import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.model.ToolCallRecord
import com.pocketagent.app.data.model.UiNode
import com.pocketagent.app.data.remote.ChatMessageDto
import com.pocketagent.app.data.remote.FunctionCallDto
import com.pocketagent.app.data.remote.OpenAiClient
import com.pocketagent.app.data.remote.StreamEvent
import com.pocketagent.app.data.remote.ToolCallDto
import com.pocketagent.app.data.repository.AgentRepository
import com.pocketagent.app.data.repository.CompanionRepository
import com.pocketagent.app.data.repository.ShortcutRepository
import com.pocketagent.app.data.repository.ShortcutStep
import com.pocketagent.app.data.repository.UsageRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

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
    /** 最近一次状态变化时间，用于挑选「最近活跃」的对话。 */
    val updatedAt: Long = 0L,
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
    private val goals: com.pocketagent.app.data.repository.GoalRepository? = null,
    /** 流程钩子：允许用户用 JS 干预请求/响应/工具/循环 */
    private val hooks: com.pocketagent.app.data.repository.AgentHookRepository? = null,
    /** 私有 AI 伙伴：成长阶段、语气和长期记忆注入主对话 */
    private val companion: CompanionRepository? = null
) {
    private val json = Json { ignoreUnknownKeys = true }

    private val _runStates = MutableStateFlow<Map<Long, AgentRunState>>(emptyMap())

    /** 兼容旧调用方：返回「最近活跃」那个对话的状态。 */
    val runState: StateFlow<AgentRunState> = _runStates
        .map { states -> states.values.maxByOrNull { it.updatedAt } ?: AgentRunState() }
        .stateIn(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AgentRunState()
        )

    /** 所有对话的运行状态。 */
    val runStates: StateFlow<Map<Long, AgentRunState>> = _runStates.asStateFlow()

    /** 读取某个对话的状态。 */
    fun stateOf(conversationId: Long?): AgentRunState =
        conversationId?.let { _runStates.value[it] } ?: AgentRunState()

    private fun updateState(conversationId: Long, transform: (AgentRunState) -> AgentRunState) {
        _runStates.update { current ->
            val old = current[conversationId] ?: AgentRunState(activeConversationId = conversationId)
            current + (conversationId to transform(old).copy(updatedAt = System.currentTimeMillis()))
        }
    }

    private fun clearState(conversationId: Long) {
        _runStates.update { it - conversationId }
    }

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
        expertMaxSteps: Int = 24,
        /** 计划模式：AUTO / ALWAYS / OFF */
        planMode: String = "AUTO",
        /** 响应档位：TURBO / FAST / EXPERT */
        speedMode: String = if (expertMode) "EXPERT" else "FAST",
        /** 本轮挂载的 skill 正文（已拼好的提示词片段），为空则不注入 */
        skillPrompt: String = "",
        /** 用户附加的本地图片路径列表（用于多模态看图） */
        imagePaths: List<String> = emptyList(),
        /** 功能位：区分 AI 对话 / 小程序生成 / 摘要等，用量统计按它分类 */
        feature: String = "chat"
    ) {
        val cleanImages = imagePaths.filter { it.isNotBlank() }
        val trimmed = userText.trim().ifEmpty {
            if (cleanImages.size > 1) "请帮我看看这些图片"
            else if (cleanImages.size == 1) "请帮我看看这张图片"
            else ""
        }
        if (trimmed.isEmpty() && cleanImages.isEmpty()) return

        // 新的一轮对话：重置本会话 token 统计
        updateState(conversationId) {
            it.copy(sessionTokens = 0, contextTokens = 0, lastCompletionTokens = 0, requestCount = 0)
        }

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
                content = trimmed,
                imagePathsJson = cleanImages.takeIf { it.isNotEmpty() }?.let { json.encodeToString(it) }
            )
        )

        runAgentLoop(
            conversationId = conversationId,
            profile = profile,
            systemPrompt = role?.systemPrompt.orEmpty() + skillPrompt,
            enableUtilityTools = conv.enableUtilityTools,
            // 专家模式默认不放开手机操控，避免误触
            enableDeviceTools = if (expertMode) allowDeviceInExpert else conv.enableDeviceTools,
            enableCustomTools = conv.enableCustomTools,
            enableMcpTools = conv.enableMcpTools,
            persona = persona,
            expertMode = expertMode,
            expertMaxSteps = expertMaxSteps,
            planMode = planMode,
            speedMode = speedMode,
            feature = feature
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
        expertMaxSteps: Int = 24,
        /** 计划模式：AUTO / ALWAYS / OFF */
        planMode: String = "AUTO",
        /** 响应档位：TURBO / FAST / EXPERT */
        speedMode: String = if (expertMode) "EXPERT" else "FAST",
        /** 本轮挂载的 skill 正文（已拼好的提示词片段），为空则不注入 */
        skillPrompt: String = "",
        /** 功能位：决定用量统计归到哪一类（chat / mini_app / summary …） */
        feature: String = "chat"
    ) {
        AgentActionBus.begin(systemPrompt.ifBlank { profile.model }, conversationId)

        // 预热 MCP：确保首轮请求就能带上远端工具
        if (enableMcpTools) {
            AgentActionBus.phaseStep(AgentPhase.PLAN, ActionKind.THINKING, "加载 MCP 工具", conversationId = conversationId)
            toolRegistry.warmupMcpTools()
        }

        var toolDefs = if (profile.supportsToolCalling) {
            toolRegistry.getDefinitions(
                enableUtility = enableUtilityTools,
                enableDevice = enableDeviceTools,
                enableCustom = enableCustomTools,
                enableMcp = enableMcpTools,
                enableCompanion = true,
                allowedTools = persona?.allowedTools ?: emptySet(),
                deniedTools = persona?.deniedTools ?: emptySet()
            )
        } else {
            emptyList()
        }

        val mcpToolDefs = toolDefs.filter { it.function.name.startsWith("mcp_") }
        /** 小程序派生工具：app_<id>_<slug>，写进提示词让模型知道「有这些工具」 */
        val miniAppToolDefs = toolDefs.filter { it.function.name.startsWith("app_") }
        /** 最近一条用户消息，用于复杂度检测。 */
        val lastUserText = repository.getMessages(conversationId)
            .lastOrNull { it.role == "user" }?.content.orEmpty()
        val mcpStatuses = toolRegistry.mcpStatuses()
        val brokenServers = mcpStatuses.filter { !it.connected }
        val connectedServers = mcpStatuses.filter { it.connected }

        val companionPrompt = runCatching { companion?.promptBlock().orEmpty() }
            .getOrDefault("")
        val effectivePrompt = buildString {
            append(systemPrompt)
            if (companionPrompt.isNotBlank()) {
                if (isNotEmpty()) append("\n\n")
                append(companionPrompt)
            }

            // 进行中的计划：跨轮次续接的关键。用户说「继续」时 AI 能接上原来的步骤。
            runCatching {
                val active = goals?.activePlanSnapshot(conversationId)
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
                // 角色级补充指令
                if (p.extraPrompt.isNotBlank()) {
                    append("\n\n【角色专属要求】\n")
                    append(p.extraPrompt.trim())
                }
                // 小程序模式偏好
                if (p.miniAppModePreference.isNotBlank()) {
                    append("\n\n【小程序偏好】做小程序时默认使用 ")
                    append(
                        when (p.miniAppModePreference) {
                            "web" -> "web（网页）模式"
                            "wechat" -> "wechat（微信小程序风）模式"
                            else -> "native（原生）模式"
                        }
                    )
                    append("，除非用户明确要求换。")
                }
            }

            val effectiveSpeed = speedMode.uppercase().ifBlank {
                if (expertMode) "EXPERT" else "FAST"
            }
            val isTurbo = effectiveSpeed == "TURBO"
            val isExpert = effectiveSpeed == "EXPERT" || expertMode
            val effectivePlanMode = if (isTurbo) "OFF" else planMode

            when {
                isExpert -> {
                    if (isNotEmpty()) append("\n\n")
                    append(
                        "【专家模式】\n" +
                            "先在脑内完整拆解任务，再逐步执行；允许连续多步工具调用与自我校验。\n" +
                            "复杂任务先列出计划（用 show_card 的 steps 卡），每完成一步核对结果再继续。\n" +
                            "遇到不确定的地方，用工具验证而不是凭记忆断言；最终给出结论前自查一遍数据与结论是否一致。\n" +
                            "本轮最多可进行 $expertMaxSteps 步推理与工具调用，请合理安排。"
                    )
                }
                isTurbo -> {
                    if (isNotEmpty()) append("\n\n")
                    append(
                        "【极速模式】\n" +
                            "优先追求最快直出回复：跳过冗长思考与步骤拆解，能直接回答就一次给出简短清晰的结论；\n" +
                            "若必须查实时数据，只调用最关键的工具直接拿结果，不写客套和多余过程说明。"
                    )
                }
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
                    append(brokenServers.joinToString("、") { "${it.name}(id=${it.serverId})" })
                    append("\n")
                    append(
                        "注意：这些服务器暂时未连上（通常因未授权或令牌失效），不是你「没有这个功能」。" +
                            "当用户需要使用或连接某个 MCP 时，请主动调用 mcp_connect(action=\"connect\", ...) 帮用户发起连接：" +
                            "OAuth 服务会自动在对话里弹出 App 内 Web 授权卡片让用户直接登录授权，无需跳出 App。\n"
                    )
                }
            }

            if (miniAppToolDefs.isNotEmpty()) {
                append("\n【可调用的小程序工具】\n")
                append(
                    "每个小程序都自带一个工具，用户让你「用某个小程序做点什么」时直接调用它，" +
                        "不要回答「我不能操作小程序」。\n"
                )
                miniAppToolDefs.take(MAX_PROMPT_TOOLS).forEach { def ->
                    append("- ${def.function.name}")
                    val desc = def.function.description.replace("\n", " ")
                    if (desc.isNotBlank()) append("：${desc.take(120)}")
                    append("\n")
                }
                append(
                    "用法：action=summary 先看现有数据；action=set 需要 key + value 直接写入（用户打开小程序即可看到）；" +
                        "action=get / list 读取；网页小程序没有界面指令，只用 get/set/list；" +
                        "内置小程序（记账本 / 行程计划）写数据请改用 mini_app_data。\n"
                )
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
                        "4. 工具返回错误时，把原始错误信息如实转述给用户，不要假装成功；若需要授权可调用 mcp_connect 发起 App 内授权。\n" +
                        "5. 需要确认某个 MCP 是否连上时，可调用 mcp_status；需要安装/连接新 MCP 时，调用 mcp_connect。"
                )
            }
            if (enableUtilityTools) {
                if (isNotEmpty()) append("\n")
                append(
                    "【展示优先】只要回答里包含列表、多项数据、对比、表格、步骤、统计、链接集合、图片，" +
                        "必须先调用展示工具把信息渲染成卡片，再补一句简短说明；不要只用纯文字罗列。\n" +
                        "  · 常规信息用 show_info：填 title / summary / stats / items / sections / table / links / images / actions，" +
                        "字段填多少算多少，排版自动完成（items 带 image 时自动左图右文）。\n" +
                        "  · 需要自定义排版（嵌套卡片、左右分栏、表单、网页、图表、进度、时间线）用 show_card：" +
                        "type=ui 可卡片套卡片，也可直接传 type=widget 或控件名（button/switch/slider/qr/video/audio/chart/code/alert 等）单独调用控件。\n" +
                        "  · 卡片已经展示过的内容不要在正文重复，正文只做补充、结论或下一步提示。\n" +
                        "  · 遇到不确定条件、多选项需要用户拍板或高风险确认操作时，" +
                        "立即停止继续调其他工具，改用 show_card 的 confirm（左右按钮分别填 action_prompt / dismiss_action_prompt）" +
                        "或 choice（items 填 action_prompt）向用户展示选项并结束本轮等待点击。\n"
                )

                // ---------- 计划模式策略
                when (effectivePlanMode.uppercase()) {
                    "ALWAYS" -> append(
                        "【计划模式：强制】本轮必须先用 goal 的 set_plan 声明目标与步骤，" +
                            "再逐步执行。哪怕看起来简单，也要先拆解——用户明确要求按计划执行。\n"
                    )

                    "OFF" -> append(
                        "【计划模式：关闭】不要调用 goal 工具，直接回答或直接调工具完成任务。\n"
                    )

                    else -> {
                        // AUTO：代码检测复杂度，必要时主动提醒
                        val hint = detectMultiStepHint(lastUserText)
                        if (hint != null) {
                            append(
                                "【检测到多步任务】$hint\n" +
                                    "请先用 goal 的 set_plan 把任务拆成 3~6 步，再逐条执行；" +
                                    "每完成一步用 step_done 标记。\n"
                            )
                        }
                        append(
                            "【任务计划】处理需要多步完成的复杂任务（检索+整理+生成、多工具串联、长流程）时，" +
                                "先用 goal 工具 set_plan 声明目标与步骤，让用户看到你要怎么做；" +
                                "每完成一步立刻 step_done，全部结束后 finish。" +
                                "简单问答、单次工具调用不要用 goal。\n" +
                                "如果用户说「继续 / 接着做 / 下一步」这类话，先用 goal 的 plan_status 查当前计划，" +
                                "从中断处接着执行，不要重新制定计划。"
                        )
                    }
                }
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
            val narrowContext = profile.model.lowercase().let { m ->
                m.contains("strata") || m.contains("compact")
            }
            var historyWindow = if (narrowContext) 16 else MAX_HISTORY_MESSAGES
            val effectiveSpeedLoop = speedMode.uppercase().ifBlank {
                if (expertMode) "EXPERT" else "FAST"
            }
            val isTurboLoop = effectiveSpeedLoop == "TURBO"
            val isExpertLoop = effectiveSpeedLoop == "EXPERT" || expertMode
            val maxSteps = when {
                isExpertLoop -> expertMaxSteps.coerceIn(6, 60)
                isTurboLoop -> MAX_TURBO_STEPS
                else -> MAX_AGENT_STEPS
            }
            /** 连续无进展计数：既无工具调用、文本也没推进，达到阈值才停。 */
            var noProgress = 0
            /** 上一轮的内容长度，用于判断"文本是否推进"。 */
            var lastContentLen = -1
            /** length 截断续跑次数上限，防止无限续写。 */
            var lengthRetries = 0
            /** 一旦用 show_card 弹出询问/确认卡，立即停下等待用户点击。 */
            var askedUserViaCard = false
            val diag = StringBuilder()

            // 埋点：本次实际生效的步数（用户最想确认的第一件事）
            val modeTag = when {
                isExpertLoop -> "（专家）"
                isTurboLoop -> "（极速）"
                else -> "（快速）"
            }
            AgentActionBus.step(
                ActionKind.THINKING,
                "本轮最多 $maxSteps 步$modeTag",
                conversationId = conversationId
            )
            diag.append("max_steps=$maxSteps speed=$effectiveSpeedLoop\n")
            val roleIdForHook = repository.getConversation(conversationId)?.roleId ?: 0L

            for (step in 1..maxSteps) {
                val history = repository.getMessages(conversationId)

                // ---------- 钩子：beforeRequest（可改写 prompt / 工具清单 / 中止）
                var promptForRequest = effectivePrompt
                var toolsForRequest = toolDefs
                var hookAborted = false
                var hookAbortReason = ""
                hooks?.fire(
                    event = "beforeRequest",
                    roleId = roleIdForHook,
                    payload = buildJsonObject {
                        put("systemPrompt", effectivePrompt)
                        put("step", step)
                        put("maxSteps", maxSteps)
                        put("model", profile.model)
                        put("historyCount", history.size)
                        put("lastUserMessage",
                            history.lastOrNull { it.role == "user" }?.content.orEmpty())
                        // 当前可用工具名清单（可读、可改写）
                        put("tools", buildJsonArray {
                            toolDefs.forEach { d -> add(JsonPrimitive(d.function.name)) }
                        })
                        put("toolCount", toolDefs.size)
                    }
                )?.let { r ->
                    if (r.aborted) {
                        hookAborted = true
                        hookAbortReason = (r.payload["abortReason"] as? JsonPrimitive)
                            ?.content.orEmpty()
                    } else {
                        (r.payload["systemPrompt"] as? JsonPrimitive)?.content?.let {
                            if (it.isNotBlank()) promptForRequest = it
                        }
                        // 钩子可以返回新的工具名数组，只保留其中存在的工具
                        (r.payload["tools"] as? JsonArray)?.let { arr ->
                            val wanted = arr.mapNotNull { (it as? JsonPrimitive)?.content }
                                .filter { it.isNotBlank() }
                                .toSet()
                            if (wanted.isNotEmpty()) {
                                toolsForRequest = toolDefs.filter { it.function.name in wanted }
                            }
                        }
                        // 也可用 removeTools 删除
                        (r.payload["removeTools"] as? JsonArray)?.let { arr ->
                            val drop = arr.mapNotNull { (it as? JsonPrimitive)?.content }.toSet()
                            if (drop.isNotEmpty()) {
                                toolsForRequest = toolsForRequest.filter { it.function.name !in drop }
                            }
                        }
                        r.logs.forEach { AgentActionBus.step(ActionKind.THINKING, it, conversationId = conversationId) }
                    }
                }
                if (hookAborted) {
                    // 中止必须带原因，并回显给用户（否则又是一次静默失败）
                    val abortMsg = if (hookAbortReason.isNotBlank()) {
                        "流程钩子中止了本次请求：$hookAbortReason"
                    } else {
                        "流程钩子中止了本次请求（未说明原因，请检查「流程钩子」里的判断条件）"
                    }
                    AgentActionBus.fail(abortMsg, conversationId = conversationId)
                    repository.insertMessage(
                        MessageEntity(
                            conversationId = conversationId,
                            role = "assistant",
                            content = "⚠️ $abortMsg",
                            isError = true
                        )
                    )
                    break
                }

                if (askedUserViaCard) {
                    // 已弹出选择/确认卡片：禁止再调用任何工具，只让模型补一句简洁提示并立刻等待用户点击
                    toolsForRequest = emptyList()
                    promptForRequest += "\n\n【等待确认】你已通过卡片向用户提问或请求确认。现在只输出一句简短提示请用户点击卡片选项，绝对不要再规划或调用任何工具。"
                }

                val apiMessages = buildApiMessages(promptForRequest, history, historyWindow)

                updateState(conversationId) { AgentRunState(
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
                }

                var completedEvent: StreamEvent.Completed? = null
                var errorMessage: String? = null
                var errorIsTransient = false
                var tokenUsage: StreamEvent.Usage? = null
                val contentBuf = StringBuilder()
                val reasoningBuf = StringBuilder()

                var lastStreamUiEmit = 0L
                try {
                    openAiClient.streamChatCompletion(
                        profile = profile,
                        messages = apiMessages,
                        tools = toolsForRequest,
                        feature = com.pocketagent.app.data.model.AiFeature.CHAT
                    ).collect { event ->
                        when (event) {
                            is StreamEvent.ReasoningDelta -> {
                                reasoningBuf.append(event.text)
                                val nowMs = System.currentTimeMillis()
                                if (nowMs - lastStreamUiEmit >= 45L) {
                                    lastStreamUiEmit = nowMs
                                    updateState(conversationId) { it.copy(
                                        streamingReasoning = reasoningBuf.toString(),
                                        statusText = "深度思考中..."
                                    )
                                    }
                                }
                            }
                            is StreamEvent.ContentDelta -> {
                                if (contentBuf.isEmpty()) {
                                    AgentActionBus.phaseStep(
                                        AgentPhase.PLAN, ActionKind.GENERATING, "规划与撰写",
                                        conversationId = conversationId
                                    )
                                }
                                contentBuf.append(event.text)
                                val nowMs = System.currentTimeMillis()
                                if (nowMs - lastStreamUiEmit >= 45L) {
                                    lastStreamUiEmit = nowMs
                                    updateState(conversationId) { it.copy(
                                        streamingContent = contentBuf.toString(),
                                        statusText = "正在生成回复..."
                                    )
                                    }
                                }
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
                    val failureText = errorMessage ?: "未知错误"
                    // 网络类瞬时错误：自动重试，避免用户切后台时误报失败
                    if (errorIsTransient && step < maxSteps) {
                        updateState(conversationId) { it.copy(statusText = "网络波动，正在重试...") }
                        AgentActionBus.step(ActionKind.THINKING, "网络波动，自动重试", conversationId = conversationId)
                        delay(1200L * step)
                        continue
                    }
                    // 上下文超限：压缩历史后重试一次
                    val ctxOverflow = failureText.contains("context length", true) ||
                        failureText.contains("context_length", true) ||
                        failureText.contains("too long", true) ||
                        failureText.contains("maximum context", true) ||
                        failureText.contains("token limit", true) ||
                        failureText.contains("exceeds the context window", true) ||
                        failureText.contains("context window", true) ||
                        failureText.contains("token context", true)
                    if (ctxOverflow && step < maxSteps && !ctxRetried) {
                        ctxRetried = true
                        // 收紧窗口：保留系统提示 + 最近 24 条（约原来的一半）
                        historyWindow = (historyWindow / 2).coerceAtLeast(16)
                        AgentActionBus.step(ActionKind.THINKING, "上下文过长，正在压缩后重试", conversationId = conversationId)
                        updateState(conversationId) { it.copy(statusText = "上下文过长，压缩后重试…") }
                        continue
                    }
                    AgentActionBus.fail(failureText, conversationId = conversationId)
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
                    AgentActionBus.fail(reason, conversationId = conversationId)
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
                    AgentActionBus.fail("连接中断，内容不完整", conversationId = conversationId)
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

                // ---------- 关键：finish_reason == "length" 不能当结束
                // 典型症状：reasoning 吃掉全部 token，content 为空、无 tool_calls，
                // 之前会被误判为"没有动作"而静默 break —— 这就是「思考到一半就停」。
                val truncatedByLength = done.finishReason == "length"
                val pureReasoningTruncated = truncatedByLength &&
                    done.fullContent.isBlank() && done.toolCalls.isEmpty()

                diag.append(
                    "round=$step finish=${done.finishReason} " +
                        "reasoning_len=${done.fullReasoning.length} " +
                        "content_len=${done.fullContent.length} " +
                        "tool_calls=${done.toolCalls.size}\n"
                )

                if (truncatedByLength) {
                    if (lengthRetries < MAX_LENGTH_RETRIES && step < maxSteps) {
                        lengthRetries++
                        // 把已产出的内容存下来（保留思考，便于续写）
                        if (done.fullContent.isNotBlank() || done.fullReasoning.isNotBlank()) {
                            repository.insertMessage(
                                MessageEntity(
                                    conversationId = conversationId,
                                    role = "assistant",
                                    content = done.fullContent,
                                    reasoningContent = done.fullReasoning
                                        .takeIf { it.isNotBlank() }
                                )
                            )
                        }
                        AgentActionBus.step(
                            ActionKind.THINKING,
                            if (pureReasoningTruncated) "思考超出 token 上限，继续…"
                            else "输出被截断，继续生成…",
                            conversationId = conversationId
                        )
                        updateState(conversationId) { it.copy(
                            statusText = if (pureReasoningTruncated)
                                "思考超出上限，正在继续…" else "输出被截断，继续生成…"
                        )
                        }
                        // 插入"继续"指令推动下一轮，而不是结束
                        repository.insertMessage(
                            MessageEntity(
                                conversationId = conversationId,
                                role = "user",
                                content = if (pureReasoningTruncated)
                                    "继续（上次思考被 token 上限截断，请直接给出结论或继续推进，不要重复已说过的内容）"
                                else
                                    "继续（上次输出被截断，请接着往下写，不要重复已说过的内容）"
                            )
                        )
                        continue
                    }
                    // 重试用尽：明确告知，而不是静默结束
                    AgentActionBus.fail("输出被 max_tokens 截断", conversationId = conversationId)
                    repository.insertMessage(
                        MessageEntity(
                            conversationId = conversationId,
                            role = "assistant",
                            content = buildString {
                                if (done.fullContent.isNotBlank()) {
                                    append(done.fullContent).append("\n\n")
                                }
                                append("⚠️ 输出被 max_tokens 截断，已重试 $lengthRetries 次仍不够。")
                                append("\n\n请在「API 配置」里把 Max Tokens 调到 16384 以上，")
                                append("或说「继续」让我分段写完。")
                            },
                            reasoningContent = done.fullReasoning.takeIf { it.isNotBlank() },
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
                    updateState(conversationId) { it.copy(
                        sessionTokens = sessionTokens,
                        contextTokens = contextTokens,
                        lastCompletionTokens = lastCompletionTokens,
                        requestCount = requestCount
                    )
                    }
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
                            conversationId = conversationId,
                            feature = feature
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
                    // 刚弹出确认/选择卡片：立刻停止本轮，不能被待完成计划继续推着跑
                    if (askedUserViaCard) {
                        AgentActionBus.step(
                            ActionKind.THINKING,
                            "已展示选择卡片，等待用户点击",
                            conversationId = conversationId
                        )
                        break
                    }
                    // ---------- 钩子：shouldContinue（模型已给最终答案，钩子仍可要求继续）
                    val cont = hooks?.fire(
                        event = "shouldContinue",
                        roleId = roleIdForHook,
                        payload = buildJsonObject {
                            put("step", step)
                            put("maxSteps", maxSteps)
                            put("content", done.fullContent)
                            put("toolCallCount", 0)
                        }
                    )
                    cont?.logs?.forEach { AgentActionBus.step(ActionKind.THINKING, it, conversationId = conversationId) }
                    val hookWantsContinue =
                        (cont?.payload?.get("continue") as? JsonPrimitive)?.content == "true"

                    // 未完成计划：goal 里还有 active 且未做完的步骤
                    val pendingSteps = runCatching {
                        val active = goals?.activePlanSnapshot(conversationId)
                        if (active == null) 0 else {
                            val tasks = goals?.activePlanTasks(active.id).orEmpty()
                            tasks.count { !it.done }
                        }
                    }.getOrDefault(0)

                    // 文本是否推进（内容长度是否增长）
                    val progressed = done.fullContent.length > lastContentLen &&
                        done.fullContent.isNotBlank()
                    lastContentLen = done.fullContent.length
                    if (progressed) noProgress = 0 else noProgress++

                    diag.append(
                        "  → no_tool_calls pending=$pendingSteps noProgress=$noProgress " +
                            "hookContinue=$hookWantsContinue\n"
                    )

                    if (hookWantsContinue && step < maxSteps) {
                        (cont?.payload?.get("continuePrompt") as? JsonPrimitive)?.content
                            ?.takeIf { it.isNotBlank() }
                            ?.let { prompt ->
                                repository.insertMessage(
                                    MessageEntity(
                                        conversationId = conversationId,
                                        role = "user",
                                        content = prompt
                                    )
                                )
                            }
                        continue
                    }

                    // 计划还有未完成步骤 → 继续（明确告知模型该做什么）
                    if (pendingSteps > 0 && step < maxSteps) {
                        AgentActionBus.step(
                            ActionKind.THINKING,
                            "计划还有 $pendingSteps 步未完成，继续执行",
                            conversationId = conversationId
                        )
                        repository.insertMessage(
                            MessageEntity(
                                conversationId = conversationId,
                                role = "user",
                                content = "计划里还有 $pendingSteps 步没完成，请继续推进，" +
                                    "完成后用 goal 的 step_done 标记。"
                            )
                        )
                        continue
                    }

                    // 连续无进展达到阈值 → 停，但必须告诉用户卡在哪
                    if (noProgress >= NO_PROGRESS_LIMIT && step < maxSteps) {
                        AgentActionBus.fail("连续 $noProgress 轮没有进展", conversationId = conversationId)
                        repository.insertMessage(
                            MessageEntity(
                                conversationId = conversationId,
                                role = "assistant",
                                content = buildString {
                                    if (done.fullContent.isNotBlank()) {
                                        append(done.fullContent).append("\n\n")
                                    }
                                    append("⚠️ 我连续 $noProgress 轮没有取得进展（第 $step/$maxSteps 步），先停下。")
                                    append("\n\n可能原因：")
                                    append("\n· 需要的工具不可用或被禁用")
                                    append("\n· 任务描述不够具体")
                                    append("\n\n你可以补充信息，或说「继续」让我再试一次。")
                                    if (diag.isNotBlank()) {
                                        append("\n\n诊断：\n").append(diag.toString().trim())
                                    }
                                },
                                reasoningContent = done.fullReasoning.takeIf { it.isNotBlank() },
                                isError = true
                            )
                        )
                        break
                    }
                    break
                }

                for (tc in done.toolCalls) {
                    if (askedUserViaCard) {
                        // 本批次前面已经弹出确认/选择卡：跳过后续工具，保持 tool_call_id 配对完整后立即等待用户选择
                        repository.insertMessage(
                            MessageEntity(
                                conversationId = conversationId,
                                role = "tool",
                                content = "已展示确认/选择卡片等待用户操作，跳过后续工具执行。",
                                toolCallId = tc.id,
                                toolName = tc.name
                            )
                        )
                        continue
                    }
                    updateState(conversationId) { it.copy(
                        streamingContent = "",
                        streamingReasoning = "",
                        statusText = "正在执行工具: ${tc.name}..."
                    )
                    }
                    AgentActionBus.phaseStep(
                        AgentPhase.ACT, ActionKind.TOOL, "执行 ${tc.name}", tc.argumentsJson,
                        conversationId = conversationId
                    )
                    updateState(conversationId) { it.copy(statusText = "正在执行 ${tc.name}...") }

                    // ---------- 钩子：beforeTool（可改参数 / 跳过 / 直接返回结果）
                    var argsForCall = tc.argumentsJson
                    var skipTool = false
                    var overrideResult: String? = null
                    hooks?.fire(
                        event = "beforeTool",
                        roleId = roleIdForHook,
                        toolName = tc.name,
                        payload = buildJsonObject {
                            put("toolName", tc.name)
                            put("arguments", tc.argumentsJson)
                            put("step", step)
                        }
                    )?.let { r ->
                        (r.payload["arguments"] as? JsonPrimitive)?.content?.let {
                            if (it.isNotBlank()) argsForCall = it
                        }
                        if ((r.payload["skip"] as? JsonPrimitive)?.content == "true") {
                            skipTool = true
                        }
                        (r.payload["result"] as? JsonPrimitive)?.content?.let {
                            overrideResult = it
                        }
                        r.logs.forEach { AgentActionBus.step(ActionKind.THINKING, it, conversationId = conversationId) }
                    }

                    // ---------- 工具执行：异常/超时都不能往外冒，要变成结构化错误喂回模型
                    val execution = if (skipTool || overrideResult != null) {
                        com.pocketagent.app.agent.tools.ToolExecution(
                            result = ToolResult.Text(overrideResult ?: "（该工具被流程钩子跳过）"),
                            toolName = tc.name
                        )
                    } else {
                        // 参数 JSON 校验：分片累积可能拼出半截 JSON
                        val argsOk = runCatching {
                            json.parseToJsonElement(argsForCall.ifBlank { "{}" })
                        }.isSuccess
                        if (!argsOk) {
                            com.pocketagent.app.agent.tools.ToolExecution(
                                result = ToolResult.Text(
                                    "工具参数不是合法 JSON（可能被截断）。原始参数：${argsForCall.take(300)}\n" +
                                        "请重新调用并确保 arguments 是完整 JSON。"
                                ),
                                toolName = tc.name
                            )
                        } else {
                            val outcome = runCatching {
                                kotlinx.coroutines.withTimeoutOrNull(TOOL_TIMEOUT_MS) {
                                    withContext(AgentConversationContext(conversationId)) {
                                        toolRegistry.execute(tc.name, argsForCall)
                                    }
                                }
                            }
                            when {
                                outcome.isFailure -> {
                                    val e = outcome.exceptionOrNull()
                                    com.pocketagent.app.agent.tools.ToolExecution(
                                        result = ToolResult.Text(
                                            "工具执行异常：${e?.message ?: e?.javaClass?.simpleName}\n" +
                                                "（这是工具内部错误，你可以换个方式重试或改用其他工具）"
                                        ),
                                        toolName = tc.name
                                    )
                                }
                                outcome.getOrNull() == null -> {
                                    com.pocketagent.app.agent.tools.ToolExecution(
                                        result = ToolResult.Text(
                                            "工具执行超时（超过 ${TOOL_TIMEOUT_MS / 1000} 秒）。" +
                                                "可能是网络或目标无响应，请换个参数重试。"
                                        ),
                                        toolName = tc.name
                                    )
                                }
                                else -> outcome.getOrNull()!!
                            }
                        }
                    }
                    var resultText = when (val r = execution.result) {
                        is ToolResult.Text -> r.text
                        is ToolResult.Rich -> r.text
                    }
                    // 超长结果截断，避免撑爆上下文
                    if (resultText.length > MAX_TOOL_RESULT_CHARS) {
                        val head = resultText.take(MAX_TOOL_RESULT_CHARS)
                        resultText = head +
                            "\n\n（结果过长已截断，原文 ${resultText.length} 字，只保留前 " +
                            "$MAX_TOOL_RESULT_CHARS 字）"
                    }
                    val cardJson = (execution.result as? ToolResult.Rich)?.let { rich ->
                        val isCardWait = (tc.name == "show_card" && isClarifyingCard(rich.card)) ||
                            (tc.name == "mcp_connect" &&
                                ((rich.card.type == "web" && rich.card.mcpServerId != null) ||
                                    rich.card.type == "ui"))
                        if (isCardWait) {
                            askedUserViaCard = true
                        }
                        runCatching { json.encodeToString(rich.card) }.getOrNull()
                    }
                    // 新建/修改/删除小程序后，派生工具（app_<id>_*）要到下一次取定义才更新，
                    // 不刷新的话同一轮里模型看不到它，就会回答「我无法调用」。
                    val needsToolRefresh = tc.name == "mini_app" ||
                        (tc.name == "mcp_connect" && !askedUserViaCard)
                    if (needsToolRefresh && profile.supportsToolCalling) {
                        // MCP / 小程序就绪后立即刷新本轮工具列表供下一步调用
                        runCatching {
                            toolDefs = toolRegistry.getDefinitions(
                                enableUtility = enableUtilityTools,
                                enableDevice = enableDeviceTools,
                                enableCustom = enableCustomTools,
                                enableMcp = enableMcpTools,
                                enableCompanion = true,
                                allowedTools = persona?.allowedTools ?: emptySet(),
                                deniedTools = persona?.deniedTools ?: emptySet()
                            )
                        }
                    }

                    // ---------- 钩子：afterTool（可加工结果：脱敏/截断/改写）
                    hooks?.fire(
                        event = "afterTool",
                        roleId = roleIdForHook,
                        toolName = tc.name,
                        payload = buildJsonObject {
                            put("toolName", tc.name)
                            put("arguments", argsForCall)
                            put("result", resultText)
                            put("step", step)
                        }
                    )?.let { r ->
                        (r.payload["result"] as? JsonPrimitive)?.content?.let {
                            resultText = it
                        }
                        r.logs.forEach { AgentActionBus.step(ActionKind.THINKING, it, conversationId = conversationId) }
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
                        detail = resultText.take(160),
                        conversationId = conversationId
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
                                "已记住操作路径（${executedTrace.size} 步）",
                                conversationId = conversationId
                            )
                        }
                    }
                }
            }
        } finally {
            // 保留 token 统计，只把运行标记关掉，供输入栏仪表盘展示
            updateState(conversationId) { it.copy(
                isRunning = false,
                streamingContent = "",
                streamingReasoning = "",
                statusText = ""
            )
            }
            if (AgentActionBus.stateOf(conversationId).running) {
                AgentActionBus.finish(conversationId)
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
        // 为避免超长对话请求体过大，仅对最近 3 条含图用户消息注入完整 Base64 图像，更早的轮次保留文字占位说明
        val visionMsgIds = recent
            .filter { !it.isError && it.role == "user" && it.attachedImagePaths().isNotEmpty() }
            .takeLast(3)
            .map { it.id }
            .toSet()
        for (msg in recent) {
            if (msg.isError) continue
            when (msg.role) {
                "user" -> {
                    val imgs = msg.attachedImagePaths()
                    if (imgs.isEmpty()) {
                        result.add(ChatMessageDto(role = "user", content = msg.content))
                    } else if (msg.id in visionMsgIds) {
                        val dataUrls = imgs.mapNotNull { encodeImageAsDataUrl(it) }
                        if (dataUrls.isEmpty()) {
                            result.add(ChatMessageDto(role = "user", content = msg.content))
                        } else {
                            val parts = buildJsonArray {
                                add(
                                    buildJsonObject {
                                        put("type", "text")
                                        put("text", msg.content.ifBlank { "请帮我看看这张图片" })
                                    }
                                )
                                dataUrls.forEach { dataUrl ->
                                    add(
                                        buildJsonObject {
                                            put("type", "image_url")
                                            put(
                                                "image_url",
                                                buildJsonObject {
                                                    put("url", dataUrl)
                                                }
                                            )
                                        }
                                    )
                                }
                            }
                            result.add(ChatMessageDto(role = "user", content = parts))
                        }
                    } else {
                        val suffix = "\n[附带 ${imgs.size} 张历史图片]"
                        result.add(ChatMessageDto(role = "user", content = msg.content + suffix))
                    }
                }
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

    /** 将本地图片缩放至最长边 ≤ 1280px 并压缩为 JPEG Base64 Data URL，兼容 OpenAI Vision 标准协议。 */
    private fun encodeImageAsDataUrl(path: String, maxDim: Int = 1280, quality: Int = 80): String? = runCatching {
        val file = java.io.File(path)
        if (!file.exists() || !file.isFile) return null
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
            sample *= 2
        }
        val decoded = android.graphics.BitmapFactory.decodeFile(
            file.absolutePath,
            android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return null
        val scaled = try {
            val longest = maxOf(decoded.width, decoded.height)
            if (longest > maxDim) {
                val ratio = maxDim.toFloat() / longest.toFloat()
                val w = (decoded.width * ratio).toInt().coerceAtLeast(1)
                val h = (decoded.height * ratio).toInt().coerceAtLeast(1)
                android.graphics.Bitmap.createScaledBitmap(decoded, w, h, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }
        } catch (e: Throwable) {
            decoded.recycle()
            throw e
        }
        val bytes = try {
            java.io.ByteArrayOutputStream().use { out ->
                scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, out)
                out.toByteArray()
            }
        } finally {
            scaled.recycle()
        }
        val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
        "data:image/jpeg;base64,$b64"
    }.getOrNull()

    private fun parseArgs(jsonText: String): Map<String, String> = runCatching {
        (json.parseToJsonElement(jsonText) as? JsonObject)?.mapValues { (_, v) ->
            (v as? JsonPrimitive)?.content.orEmpty()
        }.orEmpty()
    }.getOrDefault(emptyMap())

    /**
     * 检测「多步任务」信号。命中返回提示文案，否则 null。
     *
     * 只看用户最新一条消息，避免历史消息误触发。
     */
    private fun detectMultiStepHint(text: String): String? {
        val t = text.trim()
        if (t.length < 8) return null

        // 1. 显式编号列表（至少两项）
        val numbered = Regex("(?m)^\\s*(\\d+[.、)]|[①②③④⑤⑥⑦⑧⑨]|[-*·])\\s*\\S")
            .findAll(t).count()
        if (numbered >= 2) return "消息里有 $numbered 项并列任务"

        // 2. 并列连接词
        val connectors = listOf(
            "并且", "然后", "同时", "以及", "顺便", "再帮我", "接着", "之后",
            "第一", "第二", "首先", "其次", "最后",
            " and ", " then ", " also "
        )
        val hits = connectors.filter { t.contains(it, ignoreCase = true) }
        if (hits.size >= 2) return "消息里有多个并列动作（${hits.joinToString("、")}）"

        // 3. 多个动词组合
        val verbs = listOf(
            "查", "搜", "整理", "分析", "总结", "生成", "写", "做", "建", "画",
            "对比", "比较", "规划", "安排", "翻译", "润色", "统计", "导出"
        )
        val verbHits = verbs.filter { t.contains(it) }
        if (verbHits.size >= 3) return "消息里包含多个动作（${verbHits.take(4).joinToString("、")}）"

        // 4. 长句 + 多个逗号分句
        if (t.length > 60 && t.count { it == '，' || it == ',' } >= 3) {
            return "消息较长且包含多个分句"
        }

        return null
    }

    /**
     * 安全截断历史 —— 按「消息块」切，不按条切。
     *
     * 一个块 = 一条 user 消息，或一条 assistant 消息 + 它引发的全部 tool 消息。
     * **assistant(tool_calls) 与对应的 tool 结果永远绑在一起，绝不拆开**，
     * 否则下一轮请求会因缺少配对而 400，或模型忘记自己调过什么。
     *
     * 超出窗口时在头部插入一条摘要说明（而不是静默丢弃），让模型知道有历史被省略。
     */
    private fun trimHistorySafely(
        history: List<MessageEntity>,
        maxMessages: Int = MAX_HISTORY_MESSAGES
    ): List<MessageEntity> {
        val valid = history.filter { !it.isError }
        if (valid.size <= maxMessages) return valid

        // 1. 切成块
        val blocks = mutableListOf<MutableList<MessageEntity>>()
        var current = mutableListOf<MessageEntity>()
        for (msg in valid) {
            when (msg.role) {
                "tool" -> {
                    // tool 归属同一个 assistant 块（即使一次调用了多个工具，firstOrNull().role 仍为 assistant）
                    if (current.isNotEmpty() && current.firstOrNull()?.role == "assistant") {
                        current.add(msg)
                    } else {
                        if (current.isNotEmpty()) blocks.add(current)
                        current = mutableListOf(msg)
                    }
                }
                "assistant" -> {
                    // 新 assistant 开始新块（前一块的 tool 已收完）
                    if (current.isNotEmpty()) blocks.add(current)
                    current = mutableListOf(msg)
                }
                else -> { // user / system
                    if (current.isNotEmpty()) blocks.add(current)
                    current = mutableListOf(msg)
                }
            }
        }
        if (current.isNotEmpty()) blocks.add(current)

        // 2. 从尾部往前累加，直到超过 maxMessages
        val kept = mutableListOf<MutableList<MessageEntity>>()
        var count = 0
        for (i in blocks.indices.reversed()) {
            val b = blocks[i]
            if (count + b.size > maxMessages && kept.isNotEmpty()) break
            kept.add(0, b)
            count += b.size
        }

        val result = kept.flatten().toMutableList()

        // 3. 首块若不是 user 开头（被切掉了），补一条摘要说明
        if (result.isNotEmpty() && result.first().role != "user") {
            val omitted = history.size - result.size
            result.add(
                0,
                MessageEntity(
                    conversationId = result.first().conversationId,
                    role = "user",
                    content = "（更早的 $omitted 条历史因长度限制已省略，" +
                        "如需回溯请让用户补充信息。）"
                )
            )
        }

        // 4. 兜底：剔除找不到配对的 tool 消息
        val knownCallIds = HashSet<String>()
        val cleaned = mutableListOf<MessageEntity>()
        for (msg in result) {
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
                }
                else -> cleaned.add(msg)
            }
        }
        return cleaned
    }

    private fun isClarifyingCard(card: CardPayload): Boolean =
        card.type == "confirm" ||
            card.type == "choice" ||
            card.items.any { !it.actionPrompt.isNullOrBlank() } ||
            ((card.type == "ui" || card.type == "widget") && card.ui != null && hasClarifyingUiNode(card.ui))

    private fun hasClarifyingUiNode(node: UiNode): Boolean {
        val t = node.type.lowercase()
        if (t == "radio" || t == "select") return true
        return node.children.any { hasClarifyingUiNode(it) }
    }

    companion object {
        private const val MAX_TURBO_STEPS = 5
        private const val MAX_AGENT_STEPS = 30
        private const val MAX_PROMPT_TOOLS = 30
        /** 单次请求携带的历史消息上限（按条计，超出后安全截断）。 */
        private const val MAX_HISTORY_MESSAGES = 60
        /** finish_reason=length 时最多自动续写几次。 */
        private const val MAX_LENGTH_RETRIES = 3
        /** 连续多少轮无进展就停（且必须告知用户）。 */
        private const val NO_PROGRESS_LIMIT = 2
        /** 单个工具执行超时（毫秒）。 */
        private const val TOOL_TIMEOUT_MS = 30_000L
        /** 工具结果最大字符数，超出截断避免撑爆上下文。 */
        private const val MAX_TOOL_RESULT_CHARS = 12_000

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

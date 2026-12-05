package com.pocketagent.app.agent

import com.pocketagent.app.data.model.AgentPersona
import com.pocketagent.app.data.model.ApiProfile
import com.pocketagent.app.data.repository.AgentRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 一条排队中的消息：同一对话正在跑时，新消息进这里，等上一轮结束后自动发出。 */
data class QueuedMessage(
    val id: Long,
    val conversationId: Long,
    val text: String,
    val createdAt: Long = System.currentTimeMillis()
)

/** 单个对话的运行快照，供侧栏徽标与顶栏汇总使用。 */
data class ConversationRun(
    val conversationId: Long,
    val startedAt: Long,
    val statusText: String = ""
)

/**
 * 应用级 Agent 运行器。
 *
 * 架构要点（对齐 Claude.ai 的对话级隔离 + Claude Code 的排队）：
 *  - 每个 conversationId 一个独立 Job，互不影响；
 *  - 同一对话再次发送不会丢弃，而是进入该对话的队列，上一轮结束后自动发出；
 *  - 并发上限可在设置里配置，0 表示无上限（默认）。
 */
class AgentRunner(
    private val repository: AgentRepository,
    private val orchestrator: AgentOrchestrator
) {
    /** 与 Activity 生命周期无关的作用域。 */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val lock = Any()

    /** conversationId -> 正在跑的 Job */
    private val jobs = mutableMapOf<Long, Job>()

    /** conversationId -> 排队中的消息（FIFO） */
    private val queues = mutableMapOf<Long, ArrayDeque<QueuedMessage>>()

    private var nextQueueId = 1L

    private val _running = MutableStateFlow<Map<Long, ConversationRun>>(emptyMap())
    /** 正在运行的对话快照。 */
    val running: StateFlow<Map<Long, ConversationRun>> = _running.asStateFlow()

    private val _queued = MutableStateFlow<Map<Long, List<QueuedMessage>>>(emptyMap())
    /** 排队中的消息快照。 */
    val queued: StateFlow<Map<Long, List<QueuedMessage>>> = _queued.asStateFlow()

    /** 并发上限：0 = 无上限。 */
    private val _limit = MutableStateFlow(0)
    val limit: StateFlow<Int> = _limit.asStateFlow()

    fun setLimit(value: Int) {
        _limit.value = value.coerceAtLeast(0)
    }

    private fun publish() {
        _running.update { current ->
            val ids = synchronized(lock) { jobs.keys.toSet() }
            current.filterKeys { it in ids }
        }
        _queued.value = synchronized(lock) { queues.mapValues { it.value.toList() } }
    }

    fun isConversationRunning(conversationId: Long): Boolean =
        synchronized(lock) { jobs[conversationId]?.isActive == true }

    fun isAnyRunning(): Boolean = synchronized(lock) { jobs.values.any { it.isActive } }

    /**
     * 发送一条用户消息。
     *
     * @return true 表示已开始运行；false 表示被并发上限拒绝。
     *         同一对话已有任务时不会返回 false——消息会进队列。
     */
    fun send(
        conversationId: Long,
        userText: String,
        profile: ApiProfile,
        persona: AgentPersona? = null,
        expertMode: Boolean = false,
        allowDeviceInExpert: Boolean = false,
        expertMaxSteps: Int = 24,
        planMode: String = "AUTO",
        speedMode: String = if (expertMode) "EXPERT" else "FAST",
        /** 本轮挂载的 skill 正文 */
        skillPrompt: String = "",
        onStart: () -> Unit = {},
        onFinish: () -> Unit = {}
    ): Boolean {
        val started = synchronized(lock) {
            if (jobs[conversationId]?.isActive == true) {
                // 同一对话：进队列（对齐 Claude Code）
                if (userText.isNotBlank()) {
                    val q = queues.getOrPut(conversationId) { ArrayDeque() }
                    q.addLast(QueuedMessage(id = nextQueueId++, conversationId = conversationId, text = userText))
                }
                return@synchronized true
            }
            val limit = _limit.value
            if (limit in 1..Int.MAX_VALUE && jobs.values.count { it.isActive } >= limit) {
                return@synchronized false
            }
            // 记住参数，供队列续发时复用
            lastParams[conversationId] = RunParams(
                profile, persona, expertMode, allowDeviceInExpert, expertMaxSteps, planMode, speedMode
            )
            launchLocked(conversationId, onStart, onFinish) {
                orchestrator.sendUserMessage(
                    conversationId = conversationId,
                    userText = userText,
                    profile = profile,
                    persona = persona,
                    expertMode = expertMode,
                    allowDeviceInExpert = allowDeviceInExpert,
                    expertMaxSteps = expertMaxSteps,
                    planMode = planMode,
                    speedMode = speedMode,
                    skillPrompt = skillPrompt
                )
            }
            true
        }
        publish()
        return started
    }

    /** 续跑（重新生成 / 继续计划）。同一对话已运行时忽略而不是并发重复启动。 */
    fun resume(
        conversationId: Long,
        profile: ApiProfile,
        systemPrompt: String,
        enableUtilityTools: Boolean,
        enableDeviceTools: Boolean,
        enableCustomTools: Boolean,
        enableMcpTools: Boolean,
        variantGroupId: Long? = null,
        persona: AgentPersona? = null,
        expertMode: Boolean = false,
        expertMaxSteps: Int = 24,
        planMode: String = "AUTO",
        speedMode: String = if (expertMode) "EXPERT" else "FAST",
        onStart: () -> Unit = {},
        onFinish: () -> Unit = {}
    ) {
        val launched = synchronized(lock) {
            if (jobs[conversationId]?.isActive == true) return@synchronized false
            val limit = _limit.value
            if (limit in 1..Int.MAX_VALUE && jobs.values.count { it.isActive } >= limit) {
                return@synchronized false
            }
            val prevAllowDevice = lastParams[conversationId]?.allowDeviceInExpert ?: enableDeviceTools
            lastParams[conversationId] = RunParams(
                profile, persona, expertMode, prevAllowDevice, expertMaxSteps, planMode, speedMode
            )
            launchLocked(conversationId, onStart, onFinish) {
                orchestrator.runAgentLoop(
                    conversationId = conversationId,
                    profile = profile,
                    systemPrompt = systemPrompt,
                    enableUtilityTools = enableUtilityTools,
                    enableDeviceTools = enableDeviceTools,
                    enableCustomTools = enableCustomTools,
                    enableMcpTools = enableMcpTools,
                    variantGroupId = variantGroupId,
                    persona = persona,
                    expertMode = expertMode,
                    expertMaxSteps = expertMaxSteps,
                    planMode = planMode,
                    speedMode = speedMode
                )
            }
            true
        }
        if (launched) publish()
    }

    /** 必须在持有 [lock] 时调用：先注册 jobs[conversationId] 再 start，杜绝极快完成时的竞态残留。 */
    private fun launchLocked(
        conversationId: Long,
        onStart: () -> Unit,
        onFinish: () -> Unit,
        block: suspend () -> Unit
    ) {
        onStart()
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                block()
            } finally {
                var nextItem: QueuedMessage? = null
                var params: RunParams? = null
                var shouldCallFinish = false
                synchronized(lock) {
                    jobs.remove(conversationId)
                    val q = queues[conversationId]
                    nextItem = q?.removeFirstOrNull()
                    if (q != null && q.isEmpty()) queues.remove(conversationId)
                    params = lastParams[conversationId]
                    if (nextItem == null) {
                        shouldCallFinish = !jobs.values.any { it.isActive }
                    }
                }
                publish()
                val next = nextItem
                val p = params
                if (next != null && p != null) {
                    val sent = send(
                        conversationId = conversationId,
                        userText = next.text,
                        profile = p.profile,
                        persona = p.persona,
                        expertMode = p.expertMode,
                        allowDeviceInExpert = p.allowDeviceInExpert,
                        expertMaxSteps = p.expertMaxSteps,
                        planMode = p.planMode,
                        speedMode = p.speedMode,
                        onStart = onStart,
                        onFinish = onFinish
                    )
                    if (!sent) {
                        // 被并发上限拒发时把消息放回队头，不静默丢失
                        synchronized(lock) {
                            queues.getOrPut(conversationId) { ArrayDeque() }.addFirst(next)
                        }
                        publish()
                        onFinish()
                    }
                } else if (shouldCallFinish) {
                    onFinish()
                }
            }
        }
        jobs[conversationId] = job
        _running.update { it + (conversationId to ConversationRun(conversationId, System.currentTimeMillis())) }
        job.start()
    }

    /** 记住每个对话最近一次的运行参数，供队列续发时复用。 */
    private data class RunParams(
        val profile: ApiProfile,
        val persona: AgentPersona?,
        val expertMode: Boolean,
        val allowDeviceInExpert: Boolean,
        val expertMaxSteps: Int,
        val planMode: String,
        val speedMode: String
    )

    private val lastParams = mutableMapOf<Long, RunParams>()

    fun rememberParams(
        conversationId: Long,
        profile: ApiProfile,
        persona: AgentPersona?,
        expertMode: Boolean,
        allowDeviceInExpert: Boolean,
        expertMaxSteps: Int,
        planMode: String,
        speedMode: String = if (expertMode) "EXPERT" else "FAST"
    ) {
        synchronized(lock) {
            lastParams[conversationId] = RunParams(
                profile, persona, expertMode, allowDeviceInExpert, expertMaxSteps, planMode, speedMode
            )
        }
    }

    // ------------------------------------------------------------ 队列

    fun enqueue(conversationId: Long, text: String) {
        if (text.isBlank()) return
        synchronized(lock) {
            val q = queues.getOrPut(conversationId) { ArrayDeque() }
            q.addLast(QueuedMessage(id = nextQueueId++, conversationId = conversationId, text = text))
        }
        publish()
    }

    fun removeQueued(conversationId: Long, messageId: Long) {
        synchronized(lock) {
            queues[conversationId]?.removeAll { it.id == messageId }
            if (queues[conversationId]?.isEmpty() == true) queues.remove(conversationId)
        }
        publish()
    }

    fun updateQueued(conversationId: Long, messageId: Long, newText: String) {
        synchronized(lock) {
            val q = queues[conversationId] ?: return
            val idx = q.indexOfFirst { it.id == messageId }
            if (idx >= 0) q[idx] = q[idx].copy(text = newText)
        }
        publish()
    }

    /** 立刻发送队列首条（用户主动「立即发送」）。 */
    fun flushNext(conversationId: Long) {
        val (next, params) = synchronized(lock) {
            queues[conversationId]?.removeFirstOrNull() to lastParams[conversationId]
        }
        if (next != null && params != null) {
            send(
                conversationId = conversationId,
                userText = next.text,
                profile = params.profile,
                persona = params.persona,
                expertMode = params.expertMode,
                allowDeviceInExpert = params.allowDeviceInExpert,
                expertMaxSteps = params.expertMaxSteps,
                planMode = params.planMode,
                speedMode = params.speedMode
            )
        } else {
            publish()
        }
    }

    // ------------------------------------------------------------ 取消

    /** 只停指定对话；先清队列再取消协程，防止 finally 抢先续发下一条。 */
    fun cancel(conversationId: Long) {
        val job = synchronized(lock) {
            queues.remove(conversationId)
            jobs.remove(conversationId)
        }
        job?.cancel()
        publish()
    }

    fun cancelAll() {
        val all = synchronized(lock) {
            val v = jobs.values.toList()
            jobs.clear()
            queues.clear()
            v
        }
        all.forEach { it.cancel() }
        publish()
    }

    fun isActive(): Boolean = isAnyRunning()
}

package com.pocketagent.app.agent

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** Agent 执行阶段，用于悬浮窗与时间线的着色与图标。 */
enum class ActionKind { THINKING, GENERATING, TOOL, DONE, ERROR }

data class AgentActionStep(
    val kind: ActionKind,
    val text: String,
    val detail: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    /** 多智能体阶段（规划/执行/校验/记录），用于界面分组 */
    val phase: AgentPhase = AgentPhase.ACT
)

data class AgentActionState(
    val running: Boolean = false,
    val title: String = "",
    val steps: List<AgentActionStep> = emptyList()
) {
    val current: AgentActionStep? get() = steps.lastOrNull()
}

data class NativePopupRequest(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val message: String,
    val confirmLabel: String = "确定",
    val cancelLabel: String? = null,
    val copyText: String? = null,
    val actionPrompt: String? = null
)

/**
 * 进程内事件总线：Agent 执行过程 -> 悬浮窗 / 界面。
 *
 * 按 conversationId 隔离，避免两个对话同时跑时步骤串台。
 * 悬浮窗与「最近活跃对话」仍可通过 [state] 读取聚合视图。
 */
object AgentActionBus {

    private const val MAX_STEPS = 64

    /** 每个对话独立一份状态。 */
    private val _states = MutableStateFlow<Map<Long, AgentActionState>>(emptyMap())
    val states: StateFlow<Map<Long, AgentActionState>> = _states.asStateFlow()

    /** 兼容旧调用方：永不变化的空状态，真正的读取请用 [stateOf] / [latest]。 */
    val state: StateFlow<AgentActionState> = _states
        .map { m -> m.values.maxByOrNull { s -> s.steps.lastOrNull()?.timestamp ?: 0L } ?: AgentActionState() }
        .stateIn(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AgentActionState()
        )

    fun stateOf(conversationId: Long?): AgentActionState =
        conversationId?.let { _states.value[it] } ?: AgentActionState()

    private val _stopRequests = MutableSharedFlow<Long>(extraBufferCapacity = 4)
    /** 请求停止某个对话。 */
    val stopRequests: SharedFlow<Long> = _stopRequests.asSharedFlow()

    private val _popupRequests = MutableStateFlow<NativePopupRequest?>(null)
    /** 原生弹窗请求（由 android_popup / NativeCapabilities 触发，UI 全局监听展示）。 */
    val popupRequests: StateFlow<NativePopupRequest?> = _popupRequests.asStateFlow()

    fun showPopup(request: NativePopupRequest) {
        _popupRequests.value = request
    }

    fun dismissPopup() {
        _popupRequests.value = null
    }

    fun begin(title: String, conversationId: Long = 0L) {
        _states.update {
            it + (conversationId to AgentActionState(
                running = true,
                title = title,
                steps = listOf(AgentActionStep(ActionKind.THINKING, "开始理解你的需求"))
            ))
        }
    }

    fun push(step: AgentActionStep, conversationId: Long = 0L) {
        _states.update { current ->
            val old = current[conversationId] ?: AgentActionState()
            current + (conversationId to old.copy(
                running = true,
                steps = (old.steps + step).takeLast(MAX_STEPS)
            ))
        }
    }

    fun step(
        kind: ActionKind,
        text: String,
        detail: String? = null,
        conversationId: Long = 0L
    ) {
        push(AgentActionStep(kind, text, detail), conversationId)
    }

    /** 带阶段的步骤。 */
    fun phaseStep(
        phase: AgentPhase,
        kind: ActionKind,
        text: String,
        detail: String? = null,
        conversationId: Long = 0L
    ) {
        push(
            AgentActionStep(kind = kind, text = text, detail = detail, phase = phase),
            conversationId
        )
    }

    fun finish(conversationId: Long = 0L) {
        _states.update { current ->
            val old = current[conversationId] ?: AgentActionState()
            current + (conversationId to old.copy(
                running = false,
                steps = (old.steps + AgentActionStep(ActionKind.DONE, "任务结束")).takeLast(MAX_STEPS)
            ))
        }
    }

    fun fail(message: String, conversationId: Long = 0L) {
        _states.update { current ->
            val old = current[conversationId] ?: AgentActionState()
            current + (conversationId to old.copy(
                running = false,
                steps = (old.steps + AgentActionStep(ActionKind.ERROR, "执行失败", message)).takeLast(MAX_STEPS)
            ))
        }
    }

    fun requestStop(conversationId: Long = 0L) {
        _stopRequests.tryEmit(conversationId)
    }

    fun clear(conversationId: Long = 0L) {
        _states.update { it - conversationId }
    }

    fun clearAll() {
        _states.value = emptyMap()
    }
}

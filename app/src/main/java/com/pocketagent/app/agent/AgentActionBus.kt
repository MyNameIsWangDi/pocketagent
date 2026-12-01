package com.pocketagent.app.agent

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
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

/**
 * 进程内单例事件总线：Agent 执行过程 -> 悬浮窗 / 界面。
 */
object AgentActionBus {

    private const val MAX_STEPS = 24

    private val _state = MutableStateFlow(AgentActionState())
    val state: StateFlow<AgentActionState> = _state.asStateFlow()

    private val _stopRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val stopRequests: SharedFlow<Unit> = _stopRequests.asSharedFlow()

    fun begin(title: String) {
        _state.value = AgentActionState(running = true, title = title, steps = emptyList())
        push(AgentActionStep(ActionKind.THINKING, "开始理解你的需求"))
    }

    fun push(step: AgentActionStep) {
        _state.update { current ->
            current.copy(
                running = true,
                steps = (current.steps + step).takeLast(MAX_STEPS)
            )
        }
    }

    fun step(kind: ActionKind, text: String, detail: String? = null) {
        push(AgentActionStep(kind, text, detail))
    }

    /** 带阶段的步骤。 */
    fun phaseStep(
        phase: AgentPhase,
        kind: ActionKind,
        text: String,
        detail: String? = null
    ) {
        push(AgentActionStep(kind = kind, text = text, detail = detail, phase = phase))
    }

    fun finish() {
        _state.update { current ->
            current.copy(
                running = false,
                steps = current.steps + AgentActionStep(ActionKind.DONE, "任务结束")
            )
        }
    }

    fun fail(message: String) {
        _state.update { current ->
            current.copy(
                running = false,
                steps = current.steps + AgentActionStep(ActionKind.ERROR, "执行失败", message)
            )
        }
    }

    fun requestStop() {
        _stopRequests.tryEmit(Unit)
    }

    fun clear() {
        _state.value = AgentActionState()
    }
}

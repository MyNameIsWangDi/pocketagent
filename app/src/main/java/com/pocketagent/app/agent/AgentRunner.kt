package com.pocketagent.app.agent

import com.pocketagent.app.data.model.ApiProfile
import com.pocketagent.app.data.repository.AgentRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 应用级 Agent 运行器：
 * 生成任务挂在 Application 作用域里，而不是 ViewModel 作用域。
 * 这样用户退到桌面、Activity 被回收、屏幕旋转，都不会中断正在进行的回复。
 */
class AgentRunner(
    private val repository: AgentRepository,
    private val orchestrator: AgentOrchestrator
) {
    /** 与 Activity 生命周期无关的作用域。 */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var runningJob: Job? = null

    private val _foreground = MutableStateFlow(false)
    /** 是否有正在进行的生成任务（供前台服务与界面观察）。 */
    val isRunning: StateFlow<Boolean> = _foreground.asStateFlow()

    fun send(
        conversationId: Long,
        userText: String,
        profile: ApiProfile,
        persona: com.pocketagent.app.data.model.AgentPersona? = null,
        expertMode: Boolean = false,
        /** 专家模式下是否允许执行手机操控工具（默认否，更安全）。 */
        allowDeviceInExpert: Boolean = false,
        /** 专家模式单轮最大步数。 */
        expertMaxSteps: Int = 24,
        onStart: () -> Unit = {},
        onFinish: () -> Unit = {}
    ) {
        if (runningJob?.isActive == true) return
        _foreground.value = true
        onStart()
        runningJob = scope.launch {
            try {
                orchestrator.sendUserMessage(
                    conversationId = conversationId,
                    userText = userText,
                    profile = profile,
                    persona = persona,
                    expertMode = expertMode,
                    allowDeviceInExpert = allowDeviceInExpert,
                    expertMaxSteps = expertMaxSteps
                )
            } finally {
                _foreground.value = false
                onFinish()
            }
        }
    }

    fun resume(
        conversationId: Long,
        profile: ApiProfile,
        systemPrompt: String,
        enableUtilityTools: Boolean,
        enableDeviceTools: Boolean,
        enableCustomTools: Boolean,
        enableMcpTools: Boolean,
        variantGroupId: Long? = null,
        persona: com.pocketagent.app.data.model.AgentPersona? = null,
        onStart: () -> Unit = {},
        onFinish: () -> Unit = {}
    ) {
        if (runningJob?.isActive == true) return
        _foreground.value = true
        onStart()
        runningJob = scope.launch {
            try {
                orchestrator.runAgentLoop(
                    conversationId = conversationId,
                    profile = profile,
                    systemPrompt = systemPrompt,
                    enableUtilityTools = enableUtilityTools,
                    enableDeviceTools = enableDeviceTools,
                    enableCustomTools = enableCustomTools,
                    enableMcpTools = enableMcpTools,
                    variantGroupId = variantGroupId,
                    persona = persona
                )
            } finally {
                _foreground.value = false
                onFinish()
            }
        }
    }

    fun cancel() {
        runningJob?.cancel()
        runningJob = null
        _foreground.value = false
    }

    fun isActive(): Boolean = runningJob?.isActive == true
}

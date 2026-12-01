package com.pocketagent.app.agent

/**
 * 多智能体流水线阶段（参考 Mobile-Agent-v3 的 Planner / Executor / Reflector）。
 * 用于界面分组展示，让用户看清 Agent 在「想什么、做了什么、验证结果」。
 */
enum class AgentPhase(val label: String) {
    /** 规划：拆解任务 */
    PLAN("规划"),
    /** 执行：调用工具/操作 */
    ACT("执行"),
    /** 校验：确认上一步是否成功 */
    REFLECT("校验"),
    /** 沉淀：记住成功路径 */
    REMEMBER("记录"),
    /** 最终答复 */
    ANSWER("回复")
}

/** 一条带阶段归属的执行记录，供时间线与卡片展示。 */
data class PhaseStep(
    val phase: AgentPhase,
    val title: String,
    val detail: String? = null,
    val ok: Boolean? = null,
    val at: Long = System.currentTimeMillis()
)

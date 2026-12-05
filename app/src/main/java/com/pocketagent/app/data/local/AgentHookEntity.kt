package com.pocketagent.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Agent 流程钩子。
 *
 * 允许用户（或 AI）用 JS 脚本插手 Agent 循环的每个关键节点，
 * 实现「整个过程可自定义」：
 *
 *  - `beforeRequest`  请求前：可改写 system prompt / messages / 工具清单，
 *                     或直接返回 { abort: true } 中止
 *  - `afterResponse`  模型回复后：可改写内容、追加工具调用、强制结束
 *  - `beforeTool`     工具执行前：可改写参数、跳过执行、直接返回结果
 *  - `afterTool`      工具执行后：可加工结果文本（脱敏、截断、格式化）
 *  - `shouldContinue` 每轮循环结束时：决定是否继续（false = 停止）
 *  - `onError`        发生错误时：可决定是否重试、改写错误信息
 *
 * 脚本约定：函数体内部可用 `ctx`，返回 JSON 字符串或直接返回对象。
 */
@Entity(
    tableName = "agent_hooks",
    indices = [Index(value = ["enabled", "event", "roleId"])]
)
data class AgentHookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** 钩子名，便于识别 */
    val name: String,
    /** 触发点：beforeRequest / afterResponse / beforeTool / afterTool / shouldContinue / onError */
    val event: String,
    /** JS 源码。可读 ctx，可 return 修改后的对象 */
    val code: String = "",
    /** 只对该角色生效；0 = 全局 */
    val roleId: Long = 0,
    /** 只对匹配的工具名生效（beforeTool / afterTool 用）；空 = 全部 */
    val toolPattern: String = "",
    val enabled: Boolean = true,
    /** 执行顺序，越小越先 */
    val priority: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

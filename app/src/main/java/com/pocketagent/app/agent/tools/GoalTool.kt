package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.local.GoalEntity
import com.pocketagent.app.data.model.CardItem
import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.model.CardStat
import com.pocketagent.app.data.repository.GoalRepository
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext

/** 在协程上下文中传递当前执行的对话 ID，使 GoalTool 的计划按对话隔离。 */
data class AgentConversationContext(
    val conversationId: Long
) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<AgentConversationContext>
}

/**
 * Agent 的「目标 / 计划」工具。
 *
 * 这不是给用户的功能页，而是**给 AI 自己用的工作台**：
 *  - 复杂任务开始时，AI 先 set_plan 声明目标和步骤 → 界面出现计划卡，用户能看到进度
 *  - 每完成一步 step_done → 进度前进，用户实时知道做到哪了
 *  - 全部完成 finish → 计划标记完成
 * 简单的一问一答不应该调用本工具。
 */
class GoalTool(
    private val goals: GoalRepository
) : AgentTool {

    override val name = "goal"
    override val description =
        "给自己设定并跟踪任务计划（不是给用户的功能）。处理复杂/多步任务时：" +
            "先用 action=set_plan 一次性声明目标与步骤（会渲染成计划卡，用户能看到进度）；" +
            "每完成一步用 action=step_done 标记（step 填步骤序号，从 1 开始）；" +
            "全部完成后用 action=finish。" +
            "action=plan_status 查看当前计划进度。简单问答不要调用本工具。"
    override val category = ToolCategory.UTILITY

    override val parametersSchema: JsonObject = schemaObject(required = listOf("action")) {
        putJsonObject("action") {
            put("type", "string")
            put("enum", buildJsonArray {
                listOf("set_plan", "step_done", "finish", "plan_status")
                    .forEach { add(JsonPrimitive(it)) }
            })
            put("description", "操作类型")
        }
        putJsonObject("title") {
            put("type", "string")
            put("description", "本次任务目标，一句话说清要达成什么")
        }
        putJsonObject("steps") {
            put("type", "string")
            put("description", "set_plan 用：步骤列表，用换行或 | 分隔，按执行顺序")
        }
        putJsonObject("step") {
            put("type", "integer")
            put("description", "step_done 用：第几步（从 1 开始）")
        }
        putJsonObject("note") {
            put("type", "string")
            put("description", "某一步的结果或备注")
        }
    }

    override suspend fun execute(args: JsonObject): String =
        when (val r = executeRich(args)) {
            is ToolResult.Text -> r.text
            is ToolResult.Rich -> r.text
        }

    override suspend fun executeRich(args: JsonObject): ToolResult =
        when (args.stringArg("action")?.lowercase()) {
            "set_plan" -> setPlan(args)
            "step_done" -> stepDone(args)
            "finish" -> finish()
            "plan_status" -> planStatus()
            else -> ToolResult.Text("不支持的 action，可选：set_plan / step_done / finish / plan_status")
        }

    /** 当前正在执行的那份计划：优先取本对话最近更新且未完成的。 */
    private suspend fun currentPlan(): GoalEntity? {
        val convId = coroutineContext[AgentConversationContext]?.conversationId ?: 0L
        return goals.activePlanSnapshot(convId)
    }

    private fun todayStr(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

    // ------------------------------------------------------------ set_plan

    private suspend fun setPlan(args: JsonObject): ToolResult {
        val title = args.stringArg("title")?.trim().orEmpty()
        if (title.isBlank()) return ToolResult.Text("错误：set_plan 需要 title（本次要达成的目标）")

        val steps = args.stringArg("steps").orEmpty()
            .split("\n", "|")
            .map { it.trim() }
            .map { line ->
                // 去掉「1. 」「- 」「(1)」这类前缀
                line.trimStart('-', '·', '*', '•', ' ')
                    .replace(Regex("^[\\(（]?\\d+[\\)）.、:：]\\s*"), "")
                    .trim()
            }
            .filter { it.isNotBlank() }

        if (steps.isEmpty()) return ToolResult.Text("错误：set_plan 需要 steps（按顺序列出步骤）")

        val convId = coroutineContext[AgentConversationContext]?.conversationId ?: 0L
        // 本对话同标题或进行中的旧计划先归档，避免重复堆积
        goals.activePlanSnapshot(convId)?.let { old ->
            if (old.status == "active") goals.setGoalStatus(old.id, "archived")
        }
        val goalId = goals.saveGoal(
            GoalEntity(conversationId = convId, title = title, category = "work", emoji = "🧭", note = "由 AI 制定")
        )
        steps.forEachIndexed { i, s ->
            goals.addTask(
                goalId = goalId,
                title = s,
                planDate = todayStr(),
                priority = if (i == 0) "high" else "normal"
            )
        }

        return ToolResult.Rich(
            text = "已制定计划「$title」，共 ${steps.size} 步。现在开始执行第 1 步。",
            card = CardPayload(
                type = "steps",
                title = "执行计划 · $title",
                subtitle = "PLAN:$goalId:0:${steps.size}",
                emoji = "🧭",
                stats = listOf(CardStat("步骤", "${steps.size}")),
                items = steps.mapIndexed { i, s -> CardItem(label = "⬜ ${i + 1}. $s") }
            )
        )
    }

    // ------------------------------------------------------------ step_done

    private suspend fun stepDone(args: JsonObject): ToolResult {
        val plan = currentPlan()
            ?: return ToolResult.Text("当前没有进行中的计划，先调用 set_plan。")
        val step = args.intArg("step")
            ?: return ToolResult.Text("错误：step_done 需要 step（从 1 开始）")

        val tasks = goals.observeTasksOf(plan.id).first().sortedBy { it.id }
        val target = tasks.getOrNull(step - 1)
            ?: return ToolResult.Text("错误：计划只有 ${tasks.size} 步，没有第 $step 步。")

        goals.toggleTask(target.id, true)
        val updated = goals.observeTasksOf(plan.id).first().sortedBy { it.id }
        val done = updated.count { it.done }
        val total = updated.size
        val percent = if (total == 0) 0 else done * 100 / total
        val note = args.stringArg("note").orEmpty()

        return ToolResult.Rich(
            text = "第 $step 步「${target.title}」已完成（$done/$total）。",
            card = CardPayload(
                type = "steps",
                title = "执行计划 · ${plan.title}",
                subtitle = "PLAN:${plan.id}:$done:$total",
                emoji = "🧭",
                stats = listOf(CardStat("进度", "$percent%")),
                items = updated.mapIndexed { i, t ->
                    CardItem(
                        label = (if (t.done) "✅ " else "⬜ ") + "${i + 1}. ${t.title}",
                        hint = if (i + 1 == step && note.isNotBlank()) note else null
                    )
                }
            )
        )
    }

    // ------------------------------------------------------------ finish

    private suspend fun finish(): ToolResult {
        val plan = currentPlan() ?: return ToolResult.Text("当前没有进行中的计划。")
        goals.markAllTasksDoneAndFinish(plan.id)
        val ordered = goals.observeTasksOf(plan.id).first().sortedBy { it.id }
        return ToolResult.Rich(
            text = "计划「${plan.title}」已全部完成。",
            card = CardPayload(
                type = "steps",
                title = "计划完成 · ${plan.title}",
                subtitle = "PLAN:${plan.id}:${ordered.size}:${ordered.size}",
                emoji = "✅",
                items = ordered.mapIndexed { i, t -> CardItem(label = "✅ ${i + 1}. ${t.title}") }
            )
        )
    }

    // ------------------------------------------------------------ plan_status

    private suspend fun planStatus(): ToolResult {
        val plan = currentPlan() ?: return ToolResult.Text("当前没有进行中的计划。")
        val tasks = goals.observeTasksOf(plan.id).first().sortedBy { it.id }
        val done = tasks.count { it.done }
        return ToolResult.Text(
            "计划「${plan.title}」进度 $done/${tasks.size}：\n" +
                tasks.mapIndexed { i, t ->
                    (if (t.done) "✅" else "⬜") + " ${i + 1}. ${t.title}"
                }.joinToString("\n")
        )
    }
}

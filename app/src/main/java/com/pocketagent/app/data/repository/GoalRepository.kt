package com.pocketagent.app.data.repository

import com.pocketagent.app.data.local.AppDatabase
import com.pocketagent.app.data.local.GoalEntity
import com.pocketagent.app.data.local.GoalTaskEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * 目标与任务（计划）。
 *
 * 规则：任务勾选状态变化后，自动回算所属目标的进度，
 * 让「目标 60%」这类数字始终跟任务列表一致，不需要用户手动改。
 */
class GoalRepository(private val db: AppDatabase) {

    private val dao = db.goalDao()

    fun observeGoals(): Flow<List<GoalEntity>> = dao.observeAll()

    fun observeAllTasks(): Flow<List<GoalTaskEntity>> = dao.observeAllTasks()

    fun observeTasksOf(goalId: Long): Flow<List<GoalTaskEntity>> = dao.observeTasksOf(goalId)

    fun observeTasksOfDate(date: String): Flow<List<GoalTaskEntity>> = dao.observeTasksOfDate(date)

    suspend fun getGoal(id: Long): GoalEntity? = dao.getById(id)

    suspend fun findGoalByTitle(title: String): GoalEntity? = dao.findByTitle(title)

    suspend fun saveGoal(goal: GoalEntity): Long {
        val existing = if (goal.id > 0) dao.getById(goal.id) else dao.findByTitle(goal.title)
        val now = System.currentTimeMillis()
        val id = if (existing != null) {
            dao.update(
                goal.copy(
                    id = existing.id,
                    createdAt = existing.createdAt,
                    updatedAt = now
                )
            )
            existing.id
        } else {
            dao.insert(
                goal.copy(
                    id = 0,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        recalcProgress(id)
        return id
    }

    suspend fun deleteGoal(id: Long) {
        dao.deleteGoalAndTasks(id)
    }

    suspend fun markAllTasksDoneAndFinish(goalId: Long) {
        val now = System.currentTimeMillis()
        dao.markAllTasksDone(goalId, now)
        val goal = dao.getById(goalId) ?: return
        val total = dao.countTasks(goalId)
        val progress = if (total > 0) 100 else goal.progress
        dao.update(
            goal.copy(
                progress = progress,
                status = "done",
                updatedAt = now,
                completedAt = now
            )
        )
    }

    suspend fun setGoalStatus(id: Long, status: String) {
        val goal = dao.getById(id) ?: return
        dao.update(
            goal.copy(
                status = status,
                updatedAt = System.currentTimeMillis(),
                completedAt = if (status == "done") System.currentTimeMillis() else 0
            )
        )
    }

    // ---------------------------------------------------------------- 任务

    suspend fun addTask(
        goalId: Long,
        title: String,
        planDate: String = "",
        priority: String = "normal",
        note: String = "",
        estimateMinutes: Int = 0
    ): Long {
        val order = dao.countTasks(goalId)
        val id = dao.insertTask(
            GoalTaskEntity(
                goalId = goalId,
                title = title.trim(),
                planDate = planDate,
                priority = priority,
                note = note,
                estimateMinutes = estimateMinutes,
                sortOrder = order
            )
        )
        recalcProgress(goalId)
        return id
    }

    suspend fun toggleTask(id: Long, done: Boolean) {
        val task = dao.getTask(id) ?: return
        dao.updateTask(
            task.copy(
                done = done,
                updatedAt = System.currentTimeMillis(),
                completedAt = if (done) System.currentTimeMillis() else 0
            )
        )
        recalcProgress(task.goalId)
    }

    suspend fun updateTask(task: GoalTaskEntity) {
        dao.updateTask(task.copy(updatedAt = System.currentTimeMillis()))
        recalcProgress(task.goalId)
    }

    suspend fun deleteTask(id: Long) {
        val task = dao.getTask(id) ?: return
        dao.deleteTask(id)
        recalcProgress(task.goalId)
    }

    /** 目标下任务的完成度 → 目标 progress（0-100）。 */
    suspend fun recalcProgress(goalId: Long) {
        if (goalId <= 0) return
        val total = dao.countTasks(goalId)
        val done = dao.countDoneTasks(goalId)
        val progress = if (total == 0) 0 else (done * 100 / total)
        dao.setProgress(goalId, progress, System.currentTimeMillis())
        // 全部完成时自动把目标标成已完成
        val goal = dao.getById(goalId) ?: return
        if (total > 0 && done == total && goal.status == "active") {
            dao.update(goal.copy(status = "done", completedAt = System.currentTimeMillis()))
        }
    }

    /** 当前进行中的计划（按对话隔离，避免并发对话之间计划串台）。 */
    suspend fun activePlanSnapshot(conversationId: Long = 0L): GoalEntity? =
        dao.observeAll().first().firstOrNull { g ->
            g.status == "active" && (conversationId <= 0L || g.conversationId == conversationId)
        }

    /** 一次性取出某计划的全部任务（按执行顺序）。 */
    suspend fun activePlanTasks(goalId: Long): List<GoalTaskEntity> =
        dao.observeTasksOf(goalId).first()

    /** 今日概览：用一句话总结今天的任务进度。 */
    suspend fun todaySummary(date: String): String {
        val tasks = dao.observeTasksOfDate(date).first()
        if (tasks.isEmpty()) return "今天还没有安排任务"
        val done = tasks.count { it.done }
        return "今日任务 $done/${tasks.size} 已完成"
    }
}

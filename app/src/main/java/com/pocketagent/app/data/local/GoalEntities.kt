package com.pocketagent.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 目标：用户想要达成的结果（可拆成多个计划/任务）。
 *
 * 与 todo 的区别：目标是「想成为什么 / 想完成什么」，
 * 一个目标下可以挂多个计划步骤，并跟踪总进度。
 */
@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val note: String = "",
    /** health 健康 / study 学习 / work 工作 / finance 财务 / life 生活 / other 其他 */
    val category: String = "other",
    /** yyyy-MM-dd，可空 */
    val deadline: String = "",
    /** 0-100，由任务完成度自动回算，也可手动覆盖 */
    val progress: Int = 0,
    /** active 进行中 / done 已完成 / paused 暂停 / archived 归档 */
    val status: String = "active",
    val emoji: String = "🎯",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val completedAt: Long = 0
)

/**
 * 计划步骤 / 任务：挂在某个目标下（goalId=0 表示独立任务）。
 *
 * 「计划」在这个 App 里有两层含义，这里统一成任务：
 *  - 每日待办（goalId=0，有 planDate）
 *  - 目标拆解出的步骤（goalId>0）
 */
@Entity(
    tableName = "goal_tasks",
    foreignKeys = [
        ForeignKey(
            entity = GoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goalId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("goalId"), Index("planDate")]
)
data class GoalTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** 0 表示不属于任何目标的独立任务 */
    val goalId: Long = 0,
    val title: String,
    val note: String = "",
    /** yyyy-MM-dd，为空表示未安排日期 */
    val planDate: String = "",
    /** 优先级：low / normal / high */
    val priority: String = "normal",
    val done: Boolean = false,
    /** 排序权重，越小越靠前 */
    val sortOrder: Int = 0,
    /** 预计分钟数，0 表示未估 */
    val estimateMinutes: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val completedAt: Long = 0
)

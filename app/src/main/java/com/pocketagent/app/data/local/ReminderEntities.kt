package com.pocketagent.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 用户提醒（闹钟 / 日程）。由 AI 通过工具创建，也可在界面手动添加。
 */
@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val note: String = "",
    /** 触发时间戳 */
    val triggerAt: Long,
    /** alarm 闹钟 / calendar 日程 / todo 待办 */
    val kind: String = "alarm",
    /** 是否重复：none / daily / weekly / monthly */
    val repeatRule: String = "none",
    val enabled: Boolean = true,
    /** 是否已加入系统日历 */
    val addedToCalendar: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

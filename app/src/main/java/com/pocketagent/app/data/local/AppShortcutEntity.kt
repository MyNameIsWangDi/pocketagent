package com.pocketagent.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * App 操作捷径：某句意图对应的成功操作序列。
 * 参考 AppAgent / AppAgentX 的「探索 → 记忆 → 复用」。
 */
@Entity(
    tableName = "app_shortcuts",
    indices = [Index(value = ["intent"], unique = true)]
)
data class AppShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** 归一化后的意图关键词，用于匹配 */
    val intent: String,
    /** 原始用户说法，便于展示 */
    val sampleQuery: String = "",
    /** 目标应用包名或名称 */
    val appName: String = "",
    /** 操作序列 JSON：[{"tool":"device_tap","args":{...}}, ...] */
    val stepsJson: String = "[]",
    /** 成功次数，越多优先级越高 */
    val successCount: Int = 1,
    val lastUsedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

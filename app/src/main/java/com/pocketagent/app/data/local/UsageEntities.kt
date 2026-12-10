package com.pocketagent.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 一次模型调用的 token 用量记录，用于统计与柱状图。
 */
@Entity(
    tableName = "usage_records",
    indices = [Index("createdAt")]
)
data class UsageRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long = 0,
    val providerName: String = "",
    val modelName: String = "",
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
    val totalTokens: Int = 0,
    val cachedTokens: Int = 0,
    val reasoningTokens: Int = 0,
    val conversationId: Long = 0,
    /** 功能位：chat / title / summary / translate / mini_app / moderation … */
    val feature: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * 用户手动填写的额度信息（剩余额度 / 总额度 / 有效期），便于在仪表盘展示。
 */
@Entity(tableName = "quota_settings")
data class QuotaSettingEntity(
    @PrimaryKey val profileId: Long,
    val providerName: String = "",
    /** 总额度（token 数）；0 表示未设置 */
    val totalQuota: Long = 0,
    /** 已用额度（外部来源填写）；0 表示按本地统计 */
    val usedQuota: Long = 0,
    /** 计费有效期（毫秒），0 表示不限 */
    val expireAt: Long = 0,
    /** 货币计费余额，可留空 */
    val balanceText: String = "",
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

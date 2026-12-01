package com.pocketagent.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * AI 自定义的功能模块（类似内置的「记账」）。
 * 用户说「帮我做一个喝水记录功能，记录时间、毫升数、水温」，AI 就会建出这个模块。
 */
@Entity(tableName = "custom_modules")
data class CustomModuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** 模块说明，用于告诉 AI 何时使用 */
    val description: String = "",
    /** 单条记录的主展示字段名 */
    val titleField: String = "",
    /** 字段定义 JSON：[{"key":"amount","label":"金额","type":"number","options":[],"required":true}] */
    val fieldsJson: String = "[]",
    /** 分类维度字段（可选），用于统计聚合 */
    val categoryField: String = "",
    /** 数值字段（可选），用于求和统计 */
    val amountField: String = "",
    val enabled: Boolean = true,
    val builtIn: Boolean = false,
    /** AI 生成的 JS 脚本：可计算派生字段、校验、格式化展示 */
    val script: String = "",
    /**
     * 小程序模式：AI 编写的 JS，返回界面 JSON（view tree）。
     * 非空时，模块详情页会渲染这套自定义界面，而不是默认的字段列表。
     */
    val viewScript: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * 自定义模块的一条记录。
 */
@Entity(
    tableName = "custom_module_records",
    foreignKeys = [
        ForeignKey(
            entity = CustomModuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["moduleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("moduleId")]
)
data class CustomModuleRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val moduleId: Long,
    /** 实际数据 JSON 对象：{"amount":35,"category":"餐饮","note":"午饭"} */
    val dataJson: String = "{}",
    val occurredAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

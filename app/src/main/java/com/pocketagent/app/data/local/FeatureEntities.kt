package com.pocketagent.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 记账条目：支出 / 收入。 */
@Entity(tableName = "ledger_entries")
data class LedgerEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    /** expense 支出 / income 收入 */
    val type: String = "expense",
    val category: String = "其他",
    val note: String = "",
    val occurredAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * 用户自定义工具：把一段 HTTP 请求包装成 Agent 可调用的能力。
 * urlTemplate / bodyTemplate 中用 {{参数名}} 占位，执行时从模型传参替换。
 */
@Entity(tableName = "custom_tools")
data class CustomToolEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    /** 参数定义 JSON，形如 [{"name":"city","type":"string","description":"城市","required":true}] */
    val parametersJson: String = "[]",
    val httpMethod: String = "GET",
    val urlTemplate: String,
    /** 额外请求头 JSON 对象，可留空 */
    val headersJson: String = "{}",
    val bodyTemplate: String = "",
    val enabled: Boolean = true,
    /** 结果如何展示：text 纯文本 / card 卡片 */
    val resultMode: String = "text",
    val createdAt: Long = System.currentTimeMillis()
)

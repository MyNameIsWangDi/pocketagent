package com.pocketagent.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 旧记账条目表（已下线 ledger 工具，记账改由内置「记账本」小程序承载）。
 *
 * 实体不再注册进 AppDatabase，仅保留定义以说明历史表结构；
 * 老数据表会在数据库里继续存在，但不再读写。
 */
@Deprecated("ledger 工具已下线，改用内置记账本小程序（mini_app_data）")
data class LedgerEntryEntity(
    val id: Long = 0,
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
    /**
     * 工具类型：
     *  - `http`：调用 HTTP 接口（urlTemplate / headersJson / bodyTemplate）
     *  - `script`：本地 JS 脚本（script 字段），可做计算/格式化/组合数据
     */
    val kind: String = "http",
    /** kind=script 时的 JS 源码。约定：参数在 ctx.args，用 return 返回结果 */
    val script: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

package com.pocketagent.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * AI 生成的小程序。
 *
 * code 是一段 JS：每次「渲染」都会执行一次，可读 ctx.state（上次状态）、
 * ctx.action / ctx.payload（用户刚触发的操作），并返回
 * `JSON.stringify({ view: <界面树>, state: <新状态> })`。
 * 这样按钮点击是本机即时响应，不需要每次请求大模型。
 */
@Entity(tableName = "mini_apps")
data class MiniAppEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String = "🧩",
    val description: String = "",
    /** 完整 JS 源码 */
    val code: String = "",
    /**
     * 运行模式：
     *  - `native`：原生渲染（code 是 JS，返回 view 树，本机 Compose 渲染，交互最快）
     *  - `web`：网页渲染（code 是完整 HTML/CSS/JS，塞进 WebView 运行，能力最自由）
     */
    val mode: String = "native",
    /** 权限声明：notify / clipboard / alarm / http */
    val permissions: String = "",
    val enabled: Boolean = true,
    /**
     * 内置小程序：随 App 预置，代码由系统维护。
     * AI 可以调用其功能（通过 mini_app_data 工具读写数据），但**不允许修改代码**。
     */
    val builtIn: Boolean = false,
    /** 内置小程序的稳定标识（budget / trip），仅 builtIn=true 时使用 */
    val builtInKey: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    /** 最近一次打开的毫秒时间戳；0 表示从未使用。用于网格卡片排序。 */
    val lastUsedAt: Long = 0L
)

/** 小程序持久化状态（KV）。 */
@Entity(tableName = "mini_app_state")
data class MiniAppStateEntity(
    @PrimaryKey val appId: Long,
    val stateJson: String = "{}",
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 小程序本地键值存储：脚本里 `kv.set('k','v')` 写这里，跨次运行保留。
 * 与 stateJson 的区别：state 是渲染状态，kv 是用户/脚本自管理的持久数据。
 */
@Entity(
    tableName = "mini_app_kv",
    primaryKeys = ["appId", "key"]
)
data class MiniAppKvEntity(
    val appId: Long,
    val key: String,
    val value: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

package com.pocketagent.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 已连接的应用（App Connector，走开放平台 OAuth）。
 *
 * 与 MCP 的区别：MCP 是通用远端服务；这里对接的是**具体 App 的开放平台**，
 * 用 OAuth 拿 access_token 后调官方 REST API（不是无障碍点屏幕）。
 *
 * 首个接入：抖音开放平台（open.douyin.com）。
 */
@Entity(tableName = "app_connectors")
data class AppConnectorEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** 稳定标识，如 douyin */
    val key: String,
    val name: String,
    val emoji: String = "📱",
    val description: String = "",

    // ---------------- OAuth 配置
    /** oauth = 开放平台授权码模式；token = 直接填 access_token；none = 免鉴权 */
    val authType: String = "oauth",
    /** 授权页地址，如 https://open.douyin.com/platform/oauth/connect/ */
    val authorizeUrl: String = "",
    /** 换取 token 地址，如 https://open.douyin.com/oauth/access_token/ */
    val tokenUrl: String = "",
    /** 刷新 token 地址，如 https://open.douyin.com/oauth/refresh_token/ */
    val refreshUrl: String = "",
    /** 应用标识（抖音叫 client_key，不是 client_id） */
    val clientKey: String = "",
    /** 应用密钥（加密存储） */
    val clientSecretEnc: String = "",
    /** 申请的权限范围，逗号分隔，如 user_info,video.list */
    val scopes: String = "",
    /** 回调地址，必须与开放平台后台登记的一致 */
    val redirectUri: String = "",

    /** API 基础地址，如 https://open.douyin.com */
    val apiBase: String = "",
    /** 支持的动作定义（JSON 数组）：{action,label,desc,params,method,path} */
    val actionsJson: String = "[]",

    val builtIn: Boolean = false,
    val enabled: Boolean = true,
    /** 最近一次授权成功时间，0 表示从未 */
    val lastConnectedAt: Long = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 连接器令牌（加密存储）。
 *
 * access_token / refresh_token 都用 KeystoreSecretCipher 加密后落库，
 * 与 MCP OAuth 令牌同等对待。
 */
@Entity(tableName = "app_connector_tokens")
data class AppConnectorTokenEntity(
    @PrimaryKey val connectorId: Long,
    val accessTokenEnc: String = "",
    val refreshTokenEnc: String = "",
    /** 抖音返回的 open_id，调用户相关 API 必填 */
    val openId: String = "",
    val scope: String = "",
    /** 过期时间戳，0 表示永久/未知 */
    val expiresAt: Long = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

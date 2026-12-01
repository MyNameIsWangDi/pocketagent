package com.pocketagent.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 用户安装的 MCP 服务器（Streamable HTTP 传输）。
 */
@Entity(tableName = "mcp_servers")
data class McpServerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val endpoint: String,
    /** 静态请求头 JSON（authType=token 时使用） */
    val headersJson: String = "{}",
    /** 传输方式：http(Streamable HTTP) */
    val transport: String = "http",
    val enabled: Boolean = true,
    /** 目录来源 id，人工添加为空 */
    val catalogId: String? = null,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    /** 认证方式：token 静态令牌 / oauth 授权码 / none */
    val authType: String = "token",
    val oauthClientId: String = "",
    val oauthClientSecret: String = "",
    val oauthAuthorizeUrl: String = "",
    val oauthTokenUrl: String = "",
    val oauthScopes: String = "",
    val oauthRedirectUri: String = "pocketagent://mcp/oauth",
    /** 目录里声明的服务商标识，用于展示 */
    val providerLogo: String = "",
    /** Authorization 头格式：bearer=Bearer xxx / raw=直接放令牌 / none=不自动加 */
    val authHeaderMode: String = "bearer",
    /** 传输方式：auto 自动识别 / streamable=Streamable HTTP / sse=旧版 HTTP+SSE */
    val transportMode: String = "auto"
)

/**
 * OAuth 令牌（加密存储）。
 */
@Entity(tableName = "mcp_oauth_tokens")
data class McpOAuthTokenEntity(
    @PrimaryKey val serverId: Long,
    val accessTokenEnc: String = "",
    val refreshTokenEnc: String = "",
    val tokenType: String = "Bearer",
    val scope: String = "",
    val expiresAt: Long = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

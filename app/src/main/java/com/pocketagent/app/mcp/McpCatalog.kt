package com.pocketagent.app.mcp

/** MCP 目录条目：可一键安装的预置服务器。 */
data class McpCatalogEntry(
    val id: String,
    val name: String,
    val provider: String,
    val description: String,
    val endpoint: String,
    val authHint: String,
    /** 需要的请求头模板，{token} 会由用户填写的密钥替换 */
    val headerTemplate: String = "{\"Authorization\":\"Bearer {token}\"}",
    val requiresToken: Boolean = true,
    val docsUrl: String = "",
    val tags: List<String> = emptyList(),
    /** token = 手动填密钥；oauth = 浏览器授权；none = 无需鉴权 */
    val authType: String = "token",
    val oauthAuthorizeUrl: String = "",
    val oauthTokenUrl: String = "",
    val oauthScopes: String = "",
    val oauthClientId: String = "",
    /** 目录未内置 client 时需用户填写 */
    val oauthRequiresClientId: Boolean = false,
    /** Authorization 头格式：bearer / raw / none */
    val authHeaderMode: String = "bearer",
    /** 传输：auto / streamable / sse */
    val transportMode: String = "auto"
)

/**
 * 内置 MCP 目录。全部使用 Streamable HTTP 远程端点，安卓端无需 Node 运行时。
 */
object McpCatalog {

    val entries: List<McpCatalogEntry> = listOf(
        McpCatalogEntry(
            id = "cloudbase",
            name = "腾讯云开发 CloudBase",
            provider = "腾讯云",
            description = "操作云函数、文档数据库、静态托管、云存储等云开发资源，可查询环境、读写数据、部署静态站点。",
            endpoint = "https://tcb-api.cloud.tencent.com/mcp/v1",
            authHint = "在云开发控制台「身份认证 → API Key 管理」创建 API Key 后填入。",
            requiresToken = true,
            docsUrl = "https://docs.cloudbase.net/ai/mcp/introduce",
            tags = listOf("云开发", "数据库", "云函数", "静态托管"),
            authType = "token",
            authHeaderMode = "raw",
            transportMode = "streamable"
        ),
        McpCatalogEntry(
            id = "github",
            name = "GitHub 官方 MCP",
            provider = "GitHub",
            description = "读写仓库、管理 Issue 与 Pull Request、搜索代码、查看 Actions 运行记录等。",
            endpoint = "https://api.githubcopilot.com/mcp/",
            authHint = "在 GitHub「Settings → Developer settings → Personal access tokens」创建 PAT（需 repo 等 scope）后填入。",
            requiresToken = true,
            docsUrl = "https://github.com/github/github-mcp-server",
            tags = listOf("代码", "仓库", "Issue", "PR"),
            authType = "token",
            authHeaderMode = "bearer",
            transportMode = "streamable"
        ),
        McpCatalogEntry(
            id = "notion",
            name = "Notion",
            provider = "Notion",
            description = "检索与编辑 Notion 页面、数据库条目，创建会议记录与知识库内容。",
            endpoint = "https://mcp.notion.com/mcp",
            authHint = "只需点「一键连接」，应用会自动注册并打开 Notion 登录页，你确认授权即可。",
            headerTemplate = "{}",
            requiresToken = false,
            docsUrl = "https://developers.notion.com/docs/mcp",
            tags = listOf("笔记", "知识库", "一键授权"),
            authType = "oauth"
        ),
        McpCatalogEntry(
            id = "linear",
            name = "Linear",
            provider = "Linear",
            description = "查询与创建 Issue、管理项目与迭代，跟进团队任务进度。",
            endpoint = "https://mcp.linear.app/mcp",
            authHint = "只需点「一键连接」，应用会自动打开 Linear 登录页，你确认授权即可。",
            headerTemplate = "{}",
            requiresToken = false,
            docsUrl = "https://linear.app/docs/mcp",
            tags = listOf("项目管理", "Issue", "一键授权"),
            authType = "oauth",
            transportMode = "sse"
        ),
        McpCatalogEntry(
            id = "cloudflare",
            name = "Cloudflare",
            provider = "Cloudflare",
            description = "管理 Workers、KV、R2 存储与 DNS 记录，查询分析数据。",
            endpoint = "https://observability.mcp.cloudflare.com/sse",
            authHint = "使用 Cloudflare API Token（需对应账户权限）填入。",
            requiresToken = true,
            docsUrl = "https://developers.cloudflare.com/agents/model-context-protocol/",
            tags = listOf("Workers", "DNS", "R2"),
            authType = "token",
            authHeaderMode = "bearer",
            transportMode = "sse"
        ),
        McpCatalogEntry(
            id = "custom",
            name = "自定义 MCP 服务器",
            provider = "自定义",
            description = "填写任意兼容 Streamable HTTP 的 MCP 端点，自动尝试标准 OAuth 授权，也可改用静态令牌。",
            endpoint = "",
            authHint = "填入端点后点「一键连接」：会自动发现授权服务器并打开登录页；若服务不支持 OAuth 再改用令牌。",
            headerTemplate = "{}",
            requiresToken = false,
            docsUrl = "",
            tags = listOf("自定义"),
            authType = "oauth"
        )
    )

    fun byId(id: String): McpCatalogEntry? = entries.firstOrNull { it.id == id }

    /** 用用户输入的密钥生成请求头 JSON。 */
    fun buildHeaders(entry: McpCatalogEntry, token: String): String {
        if (token.isBlank()) {
            return if (entry.authHeaderMode == "none") "{}"
            else "{\"Authorization\":\"\"}"
        }
        val value = when (entry.authHeaderMode) {
            "none" -> return "{}"
            "raw" -> token
            else -> "Bearer $token"
        }
        return "{\"Authorization\":\"$value\"}"
    }
}

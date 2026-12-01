package com.pocketagent.app.mcp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class McpCatalogTest {

    @Test
    fun `cloudbase entry uses official streamable http endpoint`() {
        val entry = McpCatalog.byId("cloudbase")!!
        assertEquals("https://tcb-api.cloud.tencent.com/mcp/v1", entry.endpoint)
        assertTrue(entry.requiresToken)
    }

    @Test
    fun `github entry is present and requires token`() {
        val entry = McpCatalog.byId("github")!!
        assertEquals("GitHub 官方 MCP", entry.name)
        assertTrue(entry.endpoint.startsWith("https://"))
        assertTrue(entry.requiresToken)
    }

    @Test
    fun `buildHeaders respects raw auth mode for cloudbase`() {
        // 腾讯云 CloudBase 使用裸令牌，不加 Bearer 前缀
        val entry = McpCatalog.byId("cloudbase")!!
        assertEquals("raw", entry.authHeaderMode)
        val headers = McpCatalog.buildHeaders(entry, "sk-test-token")
        assertTrue(headers.contains("\"Authorization\":\"sk-test-token\""))
        assertTrue(!headers.contains("Bearer"))
    }

    @Test
    fun `buildHeaders adds bearer prefix for github`() {
        val entry = McpCatalog.byId("github")!!
        assertEquals("bearer", entry.authHeaderMode)
        val headers = McpCatalog.buildHeaders(entry, "ghp_token")
        assertTrue(headers.contains("Bearer ghp_token"))
    }

    @Test
    fun `cloudbase transport is streamable`() {
        val entry = McpCatalog.byId("cloudbase")!!
        assertEquals("streamable", entry.transportMode)
    }

    @Test
    fun `linear uses sse transport`() {
        val entry = McpCatalog.byId("linear")!!
        assertEquals("sse", entry.transportMode)
    }

    @Test
    fun `custom entry has no token requirement`() {
        val entry = McpCatalog.byId("custom")!!
        assertTrue(!entry.requiresToken)
        assertEquals("{}", entry.headerTemplate)
    }

    @Test
    fun `qualified name prefixes server and sanitizes`() {
        val info = McpToolInfo(
            name = "queryEnv",
            description = "查询环境",
            inputSchema = kotlinx.serialization.json.buildJsonObject { }
        )
        assertEquals("mcp_cloudbase_queryenv", info.qualifiedName("CloudBase"))

        val spaced = McpToolInfo(
            name = "list files",
            description = "列出文件",
            inputSchema = kotlinx.serialization.json.buildJsonObject { }
        )
        assertEquals("mcp_my_server_list_files", spaced.qualifiedName("My Server"))
    }
}

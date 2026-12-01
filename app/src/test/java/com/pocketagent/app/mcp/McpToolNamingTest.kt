package com.pocketagent.app.mcp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class McpToolNamingTest {

    @Test
    fun `direct tool name is prefixed and sanitized`() {
        val info = McpToolInfo(
            name = "search_pages",
            description = "搜索页面",
            inputSchema = kotlinx.serialization.json.buildJsonObject { }
        )
        assertEquals("mcp_notion_search_pages", info.qualifiedName("Notion"))
    }

    @Test
    fun `names with spaces and symbols are normalized`() {
        val info = McpToolInfo(
            name = "list files!",
            description = "",
            inputSchema = kotlinx.serialization.json.buildJsonObject { }
        )
        val name = info.qualifiedName("My MCP-Server")
        assertTrue(name.startsWith("mcp_"))
        assertTrue(name.none { it.isWhitespace() })
        assertEquals(name, name.lowercase())
    }

    @Test
    fun `invoke tool name stays within openai limits`() {
        val info = McpToolInfo(
            name = "very_long_tool_name_that_exceeds_limits_abcdefghijklmnop",
            description = "",
            inputSchema = kotlinx.serialization.json.buildJsonObject { }
        )
        assertTrue(info.qualifiedName("s").length <= 64)
    }

    @Test
    fun `pkce challenge is deterministic and url safe`() {
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        val challenge = McpOAuth.pkceChallenge(verifier)
        assertEquals(challenge, McpOAuth.pkceChallenge(verifier))
        assertTrue(!challenge.contains("="))
        assertTrue(!challenge.contains("+"))
        assertTrue(!challenge.contains("/"))
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", challenge)
    }

    @Test
    fun `random token differs each call and is url safe`() {
        val a = McpOAuth.randomToken(32)
        val b = McpOAuth.randomToken(32)
        assertTrue(a != b)
        assertTrue(a.none { it.isWhitespace() })
    }
}

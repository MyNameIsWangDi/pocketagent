package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.model.CardPayload
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShowCardToolTest {

    private val tool = ShowCardTool()

    @Test
    fun `builds web card with url`() = runTest {
        val args = Json.parseToJsonElement(
            """{"type":"web","title":"搜索结果","url":"https://cn.bing.com/search?q=android"}"""
        ).jsonObject

        val result = tool.executeRich(args)
        val rich = result as ToolResult.Rich
        assertEquals("web", rich.card.type)
        assertEquals("搜索结果", rich.card.title)
        assertEquals("https://cn.bing.com/search?q=android", rich.card.url)
        assertTrue(rich.text.contains("搜索结果"))
    }

    @Test
    fun `builds list card with items and stats`() = runTest {
        val args = Json.parseToJsonElement(
            """
            {
              "type":"list",
              "title":"今日待办",
              "subtitle":"3 项",
              "items":[{"label":"写代码","value":"重要"},{"label":"健身"}],
              "stats":[{"label":"完成","value":"1"},{"label":"总数","value":"2"}]
            }
            """.trimIndent()
        ).jsonObject

        val card = (tool.executeRich(args) as ToolResult.Rich).card
        assertEquals(CardPayload(type = "list", title = "今日待办", subtitle = "3 项").type, card.type)
        assertEquals(2, card.items.size)
        assertEquals("写代码", card.items[0].label)
        assertEquals("重要", card.items[0].value)
        assertEquals(2, card.stats.size)
        assertEquals("1", card.stats[0].value)
    }

    @Test
    fun `rejects non http url for web card`() = runTest {
        val args = Json.parseToJsonElement(
            """{"type":"web","title":"坏链接","url":"javascript:alert(1)"}"""
        ).jsonObject

        val card = (tool.executeRich(args) as ToolResult.Rich).card
        assertEquals(null, card.url)
    }
}

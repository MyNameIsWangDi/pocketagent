package com.pocketagent.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UiNodeParserTest {

    @Test
    fun `parses nested node tree`() {
        val json = """
            {
              "type": "column",
              "children": [
                { "type": "text", "text": "今日饮水", "size": 18, "weight": "bold" },
                { "type": "stat", "label": "已完成", "value": "1200 毫升" },
                {
                  "type": "card",
                  "title": "快捷操作",
                  "children": [
                    { "type": "button", "text": "加水 200ml", "action": "加200毫升水" }
                  ]
                }
              ]
            }
        """.trimIndent()

        val node = UiNodeParser.parse(json)
        assertNotNull(node)
        assertEquals("column", node!!.type)
        assertEquals(3, node.children.size)
        assertEquals("今日饮水", node.children[0].text)
        assertEquals(18f, node.children[0].size)
        assertEquals("1200 毫升", node.children[1].value)
        assertEquals("快捷操作", node.children[2].title)
        assertEquals("加200毫升水", node.children[2].children[0].action)
    }

    @Test
    fun `parses list and chart items`() {
        val json = """
            {
              "type": "column",
              "children": [
                { "type": "list", "title": "最近记录", "items": [
                    { "label": "08:00", "value": "300ml", "hint": "温水" }
                ]},
                { "type": "chart", "title": "本周", "items": [
                    { "label": "周一", "value": "1200" },
                    { "label": "周二", "value": "1800" }
                ]}
              ]
            }
        """.trimIndent()

        val node = UiNodeParser.parse(json)!!
        val list = node.children[0]
        assertEquals(1, list.items.size)
        assertEquals("08:00", list.items[0].label)
        assertEquals("温水", list.items[0].hint)

        val chart = node.children[1]
        assertEquals(2, chart.items.size)
        assertEquals("1800", chart.items[1].value)
    }

    @Test
    fun `parses input node`() {
        val json = """{"type":"input","key":"ml","label":"毫升","placeholder":"输入水量"}"""
        val node = UiNodeParser.parse(json)!!
        assertEquals("input", node.type)
        assertEquals("ml", node.key)
        assertEquals("输入水量", node.placeholder)
    }

    @Test
    fun `invalid json returns null`() {
        assertNull(UiNodeParser.parse("not json"))
        assertNull(UiNodeParser.parse(""))
    }

    @Test
    fun `missing children defaults to empty`() {
        val node = UiNodeParser.parse("""{"type":"column"}""")!!
        assertTrue(node.children.isEmpty())
        assertEquals("column", node.type)
    }
}

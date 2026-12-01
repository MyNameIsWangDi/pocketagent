package com.pocketagent.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 计划卡进度副标题的解析（AI 用它驱动进度条与勾选状态）。 */
class PlanCardProgressTest {

    @Test
    fun `parses valid plan subtitle`() {
        val r = parsePlanProgress("PLAN:7:2:5")
        assertEquals(Triple(7L, 2, 5), r)
    }

    @Test
    fun `parses zero progress`() {
        val r = parsePlanProgress("PLAN:1:0:3")
        assertEquals(0, r!!.second)
        assertEquals(3, r.third)
    }

    @Test
    fun `returns null for normal subtitles`() {
        assertNull(parsePlanProgress("共 3 步"))
        assertNull(parsePlanProgress(null))
        assertNull(parsePlanProgress(""))
    }

    @Test
    fun `returns null for malformed plan subtitle`() {
        assertNull(parsePlanProgress("PLAN:abc:1:2"))
        assertNull(parsePlanProgress("PLAN:1:2"))
        assertNull(parsePlanProgress("PLAN:"))
    }
}

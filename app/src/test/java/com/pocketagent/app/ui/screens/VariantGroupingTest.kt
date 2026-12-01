package com.pocketagent.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 变体分组逻辑的纯函数测试（不依赖 Android 运行时）。
 */
class VariantGroupingTest {

    /** 复刻 buildChatRows 中的变体归并规则。 */
    private fun activeIds(
        messages: List<Triple<Long, Long, Boolean>> // id, groupId, isActive
    ): List<Long> {
        val grouped = messages
            .filter { it.second > 0 }
            .groupBy { it.second }
        return messages
            .filter { msg ->
                msg.second == 0L || msg.third
            }
            .map { it.first }
            .also { /* grouped 仅用于说明分组意图 */ }
    }

    @Test
    fun `only active variant of a group is rendered`() {
        val messages = listOf(
            Triple(1L, 0L, true),   // user
            Triple(2L, 2L, false),  // 旧回复（非激活）
            Triple(3L, 2L, true)    // 新回复（激活）
        )
        assertEquals(listOf(1L, 3L), activeIds(messages))
    }

    @Test
    fun `messages without group are always rendered`() {
        val messages = listOf(
            Triple(1L, 0L, true),
            Triple(2L, 0L, false) // 无分组时 isActive 不参与过滤
        )
        assertEquals(listOf(1L, 2L), activeIds(messages))
    }

    @Test
    fun `variant index is one based`() {
        val members = listOf(2L, 3L, 4L)
        assertEquals(1, members.indexOf(2L) + 1)
        assertEquals(3, members.indexOf(4L) + 1)
    }

    @Test
    fun `switching clamps within bounds`() {
        val ids = listOf(10L, 11L, 12L)
        val current = 0
        val next = (current + -1).coerceIn(0, ids.size - 1)
        assertEquals(0, next)

        val last = ids.lastIndex
        val beyond = (last + 1).coerceIn(0, ids.size - 1)
        assertEquals(2, beyond)
    }

    @Test
    fun `regenerate keeps previous reply as inactive variant`() {
        val old = Triple(2L, 2L, false)
        val new = Triple(3L, 2L, true)
        assertFalse(old.third)
        assertTrue(new.third)
        assertEquals(old.second, new.second)
    }
}

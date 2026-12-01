package com.pocketagent.app.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerSummaryTest {

    @Test
    fun `computes balance and category text`() {
        val summary = LedgerSummary(
            year = 2026,
            month = 11,
            income = 8000.0,
            expense = 1234.5,
            balance = 6765.5,
            count = 6,
            byCategory = listOf("餐饮" to 934.5, "交通" to 300.0)
        )

        assertEquals(6765.5, summary.balance, 1e-9)
        assertEquals("餐饮 ¥934.50、交通 ¥300.00", summary.categoryText())
    }

    @Test
    fun `empty categories fall back to no expense`() {
        val summary = LedgerSummary(
            year = 2026,
            month = 11,
            income = 0.0,
            expense = 0.0,
            balance = 0.0,
            count = 0,
            byCategory = emptyList()
        )

        assertEquals("无支出", summary.categoryText())
    }

    @Test
    fun `category text respects limit`() {
        val summary = LedgerSummary(
            year = 2026,
            month = 11,
            income = 0.0,
            expense = 600.0,
            balance = -600.0,
            count = 6,
            byCategory = listOf(
                "餐饮" to 100.0,
                "交通" to 100.0,
                "购物" to 100.0,
                "娱乐" to 100.0,
                "居家" to 100.0,
                "其他" to 100.0
            )
        )

        val text = summary.categoryText(limit = 2)
        assertTrue(text.contains("餐饮"))
        assertTrue(text.contains("交通"))
        assertTrue(!text.contains("购物"))
    }
}

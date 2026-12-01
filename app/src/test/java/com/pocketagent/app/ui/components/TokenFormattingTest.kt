package com.pocketagent.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class TokenFormattingTest {

    @Test
    fun `formats thousands and millions`() {
        assertEquals("999", formatTokens(999))
        assertEquals("1.0k", formatTokens(1_000))
        assertEquals("34.5k", formatTokens(34_500))
        assertEquals("1.20M", formatTokens(1_200_000))
    }

    @Test
    fun `formats zero and boundaries`() {
        assertEquals("0", formatTokens(0))
        assertEquals("1.0k", formatTokens(1_000))
        assertEquals("1.00M", formatTokens(1_000_000))
    }
}

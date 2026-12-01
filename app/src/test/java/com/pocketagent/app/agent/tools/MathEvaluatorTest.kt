package com.pocketagent.app.agent.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MathEvaluatorTest {

    @Test
    fun `evaluates arithmetic and operator precedence`() {
        assertEquals(14.0, MathEvaluator.evaluate("2 + 3 * 4"), 1e-9)
        assertEquals(20.0, MathEvaluator.evaluate("(2 + 3) * 4"), 1e-9)
        assertEquals(8.0, MathEvaluator.evaluate("2 ^ 3"), 1e-9)
        assertEquals(-5.0, MathEvaluator.evaluate("-3 + -2"), 1e-9)
    }

    @Test
    fun `evaluates built in math functions`() {
        assertEquals(9.0, MathEvaluator.evaluate("sqrt(16) + abs(-5)"), 1e-9)
        assertEquals("42", MathEvaluator.formatResult(42.0))
        assertEquals("3.5", MathEvaluator.formatResult(3.5))
    }

    @Test
    fun `throws on division by zero and malformed syntax`() {
        assertThrows(IllegalArgumentException::class.java) {
            MathEvaluator.evaluate("10 / 0")
        }
        assertThrows(IllegalArgumentException::class.java) {
            MathEvaluator.evaluate("(2 + 3")
        }
    }
}

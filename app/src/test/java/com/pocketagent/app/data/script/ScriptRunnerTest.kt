package com.pocketagent.app.data.script

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScriptRunnerTest {

    @Test
    fun `derives extra fields from values`() {
        val script = """
            var w = ctx.values.weight;
            var h = ctx.values.height / 100;
            var bmi = w / (h * h);
            return {
              fields: { bmi: bmi.toFixed(1) },
              listTitle: "体重记录",
              summary: "BMI " + bmi.toFixed(1)
            };
        """.trimIndent()

        val result = ScriptRunner.run(script, mapOf("weight" to "70", "height" to "175"))

        assertTrue(result.ok)
        assertEquals("22.9", result.fields["bmi"])
        assertEquals("体重记录", result.listTitle)
        assertNotNull(result.summary)
    }

    @Test
    fun `returns error when validation fails`() {
        val script = """
            if (Number(ctx.values.ml) > 2000) {
              return { error: "单次饮水量过大" };
            }
            return { fields: {} };
        """.trimIndent()

        val result = ScriptRunner.run(script, mapOf("ml" to "3000"))
        assertFalse(result.ok)
        assertEquals("单次饮水量过大", result.error)
    }

    @Test
    fun `can aggregate history records`() {
        val script = """
            var total = 0;
            for (var i = 0; i < ctx.records.length; i++) {
              total += Number(ctx.records[i].values.ml || 0);
            }
            return { summary: "历史累计 " + total + " 毫升" };
        """.trimIndent()

        val history = listOf(
            mapOf("ml" to "200"),
            mapOf("ml" to "300")
        )
        val result = ScriptRunner.run(script, mapOf("ml" to "500"), history)

        assertTrue(result.ok)
        assertTrue(result.summary.orEmpty().contains("500"))
    }

    @Test
    fun `blank script is a no-op`() {
        val result = ScriptRunner.run("", mapOf("a" to "1"))
        assertTrue(result.ok)
        assertTrue(result.fields.isEmpty())
    }

    @Test
    fun `invalid script reports failure instead of crashing`() {
        val result = ScriptRunner.run("return { fields: }", mapOf("a" to "1"))
        assertFalse(result.ok)
        assertNotNull(result.error)
    }
}

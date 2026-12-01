package com.pocketagent.app.data.script

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 模板必须「生成即可用」：这里直接交给 MiniAppRuntime 执行，
 * 并模拟一次添加 / 删除操作，确保 state 能正确往返。
 */
class MiniAppTemplatesTest {

    @Test
    fun `list template runs and adds an item`() {
        val code = MiniAppTemplates.build(
            name = "读书清单",
            emoji = "📋",
            fields = listOf("书名", "备注"),
            kind = MiniAppTemplates.Kind.LIST
        )

        val first = MiniAppRuntime.run(code)
        assertTrue("首屏应渲染成功：${first.error}", first.ok)
        assertNotNull(first.viewJson)
        assertEquals("{\"items\":[]}", first.stateJson)

        val second = MiniAppRuntime.run(code, stateJson = first.stateJson, action = "add 三体|很好看")
        assertTrue("添加后应渲染成功：${second.error}", second.ok)
        assertTrue(second.stateJson!!.contains("三体"))
        assertTrue(second.viewJson!!.contains("三体"))

        val third = MiniAppRuntime.run(code, stateJson = second.stateJson, action = "add 活着|")
        assertTrue(third.stateJson!!.contains("活着"))
        assertTrue(third.stateJson!!.contains("三体"))

        val fourth = MiniAppRuntime.run(code, stateJson = third.stateJson, action = "del:0")
        assertTrue(fourth.ok)
        assertTrue("删除第一条后不应再有 三体", !fourth.stateJson!!.contains("三体"))
        assertTrue(fourth.stateJson!!.contains("活着"))
    }

    @Test
    fun `list template ignores blank first field`() {
        val code = MiniAppTemplates.build("清单", "📋", listOf("事项"), MiniAppTemplates.Kind.LIST)
        val r = MiniAppRuntime.run(code, action = "add |空的")
        assertTrue(r.ok)
        assertEquals("{\"items\":[]}", r.stateJson)
    }

    @Test
    fun `counter template increments and resets`() {
        val code = MiniAppTemplates.build("计数器", "🔢", emptyList(), MiniAppTemplates.Kind.COUNTER)

        val a = MiniAppRuntime.run(code)
        assertTrue(a.ok)
        assertTrue(a.stateJson!!.contains("\"n\":0"))

        val b = MiniAppRuntime.run(code, stateJson = a.stateJson, action = "inc")
        assertTrue(b.stateJson!!.contains("\"n\":1"))
        assertTrue(b.viewJson!!.contains("1"))

        val c = MiniAppRuntime.run(code, stateJson = b.stateJson, action = "step:5")
        val d = MiniAppRuntime.run(code, stateJson = c.stateJson, action = "inc")
        assertTrue("步长为 5 时 +1 应得 6", d.stateJson!!.contains("\"n\":6"))

        val e = MiniAppRuntime.run(code, stateJson = d.stateJson, action = "reset")
        assertTrue(e.stateJson!!.contains("\"n\":0"))
    }

    @Test
    fun `ledger template tracks income and expense`() {
        val code = MiniAppTemplates.build(
            name = "记账",
            emoji = "💰",
            fields = listOf("项目", "金额"),
            kind = MiniAppTemplates.Kind.LEDGER
        )

        val a = MiniAppRuntime.run(code)
        assertTrue(a.ok)

        val b = MiniAppRuntime.run(code, stateJson = a.stateJson, action = "add 工资|1000")
        assertTrue(b.ok)
        assertTrue(b.viewJson!!.contains("1000"))

        val c = MiniAppRuntime.run(code, stateJson = b.stateJson, action = "add 午餐|-30")
        assertTrue(c.ok)
        // 结余 = 1000 - 30 = 970
        assertTrue("结余应为 970：${c.viewJson}", c.viewJson!!.contains("970"))
    }

    @Test
    fun `template escapes quotes in names`() {
        val code = MiniAppTemplates.build(
            name = "他说\"你好\"",
            emoji = "🧩",
            fields = listOf("内容"),
            kind = MiniAppTemplates.Kind.LIST
        )
        val r = MiniAppRuntime.run(code)
        assertTrue("名字里有引号也应正常运行：${r.error}", r.ok)
    }

    @Test
    fun `sample code is runnable`() {
        assertTrue(MiniAppRuntime.run(MiniAppTemplates.sampleCode()).ok)
    }
}

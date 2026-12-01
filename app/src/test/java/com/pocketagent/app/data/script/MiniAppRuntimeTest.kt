package com.pocketagent.app.data.script

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MiniAppRuntimeTest {

    private val counter = """
        const s = ctx.state || {};
        let n = Number(s.count || 0);
        if (ctx.action === 'inc') { n = n + 1; }
        return JSON.stringify({
          state: { count: n },
          view: {
            type: 'column',
            children: [
              { type: 'text', text: '计数：' + n, size: 28 },
              { type: 'button', text: '+1', action: 'inc' }
            ]
          }
        });
    """.trimIndent()

    @Test
    fun `renders view and keeps numeric state`() {
        val first = MiniAppRuntime.run(counter)
        assertTrue(first.ok)
        assertNotNull(first.viewJson)
        // state 以 JSON 原样保存，数字仍是数字
        assertEquals("{\"count\":0}", first.stateJson)

        val second = MiniAppRuntime.run(counter, stateJson = first.stateJson, action = "inc")
        assertTrue(second.ok)
        assertEquals("{\"count\":1}", second.stateJson)
        assertTrue(second.viewJson!!.contains("计数：1"))
    }

    @Test
    fun `state round trip supports nested lists`() {
        val code = """
            const s = ctx.state || { items: [] };
            const items = s.items || [];
            if (ctx.action === 'add' && ctx.payload) { items.push(ctx.payload); }
            return JSON.stringify({
              state: { items: items },
              view: { type: 'list', title: '清单', items: items }
            });
        """.trimIndent()

        val first = MiniAppRuntime.run(code)
        assertTrue(first.ok)
        assertEquals("{\"items\":[]}", first.stateJson)

        val second = MiniAppRuntime.run(code, stateJson = first.stateJson, action = "add", payload = "牛奶")
        assertTrue(second.ok)
        assertEquals("{\"items\":[\"牛奶\"]}", second.stateJson)
        assertTrue(second.viewJson!!.contains("牛奶"))
    }

    @Test
    fun `host api collects notify and clipboard calls`() {
        val code = """
            notify('保存成功');
            copyText('hello');
            return JSON.stringify({ view: { type: 'text', text: 'done' }, state: {} });
        """.trimIndent()

        val result = MiniAppRuntime.run(code)
        assertTrue(result.ok)
        assertEquals(2, result.hostCalls.size)
        assertEquals("notify", result.hostCalls[0].name)
        assertEquals("保存成功", result.hostCalls[0].arg)
        assertEquals("clipboard", result.hostCalls[1].name)
    }

    @Test
    fun `log captures messages`() {
        val code = """
            log('start', 42);
            return JSON.stringify({ view: { type: 'text', text: 'ok' } });
        """.trimIndent()

        val result = MiniAppRuntime.run(code)
        assertTrue(result.ok)
        assertTrue(result.logs.isNotEmpty())
        assertTrue(result.logs[0].contains("start"))
    }

    @Test
    fun `code without return reports error`() {
        val result = MiniAppRuntime.run("const a = 1;")
        assertTrue(!result.ok)
        assertNotNull(result.error)
    }

    @Test
    fun `infinite loop is killed by instruction budget`() {
        val result = MiniAppRuntime.run("while(true){}", timeoutMs = 3000)
        assertTrue("死循环必须被终止", !result.ok)
        assertNotNull(result.error)
    }

    @Test
    fun `runtime still works after an infinite loop`() {
        // 上次死循环不能把线程池/运行时搞坏
        MiniAppRuntime.run("while(true){}", timeoutMs = 3000)
        val ok = MiniAppRuntime.run(counter)
        assertTrue("死循环之后仍应能正常渲染", ok.ok)
        assertEquals("{\"count\":0}", ok.stateJson)
    }

    @Test
    fun `blank code reports error`() {
        val result = MiniAppRuntime.run("")
        assertTrue(!result.ok)
    }
}

package com.pocketagent.app.agent

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransientErrorTest {

    @Test
    fun `treats network failures as transient`() {
        assertTrue(AgentOrchestrator.isTransientError("网络请求失败: timeout"))
        assertTrue(AgentOrchestrator.isTransientError("连接中断"))
        assertTrue(AgentOrchestrator.isTransientError("Connection reset by peer"))
        assertTrue(AgentOrchestrator.isTransientError("socket closed"))
        assertTrue(AgentOrchestrator.isTransientError("Read timed out"))
        assertTrue(AgentOrchestrator.isTransientError("Unable to resolve host dns"))
    }

    @Test
    fun `treats auth and quota failures as permanent`() {
        assertFalse(AgentOrchestrator.isTransientError("HTTP 401: Incorrect API key"))
        assertFalse(AgentOrchestrator.isTransientError("HTTP 403: forbidden"))
        assertFalse(AgentOrchestrator.isTransientError(null))
        assertFalse(AgentOrchestrator.isTransientError(""))
    }

    @Test
    fun `does not retry on explicit model errors`() {
        assertFalse(AgentOrchestrator.isTransientError("模型不存在: model_not_found"))
    }
}

package com.pocketagent.app.data.remote

import com.pocketagent.app.data.model.ApiProfile
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OpenAiClientTest {

    private lateinit var server: MockWebServer
    private lateinit var client: OpenAiClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = OpenAiClient()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `normalizes chat completions and models urls`() {
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            OpenAiClient.resolveChatCompletionsUrl("https://api.deepseek.com/v1/")
        )
        assertEquals(
            "https://api.openai.com/v1/chat/completions",
            OpenAiClient.resolveChatCompletionsUrl("https://api.openai.com/v1/chat/completions")
        )
        assertEquals(
            "https://api.openai.com/v1/models",
            OpenAiClient.resolveModelsUrl("https://api.openai.com/v1")
        )
    }

    @Test
    fun `streams reasoning content text and chunked tool calls`() = runTest {
        val sseBody = listOf(
            """data: {"choices":[{"delta":{"reasoning_content":"先算一下"}}]}""",
            """data: {"choices":[{"delta":{"content":"正在调用"}}]}""",
            """data: {"choices":[{"delta":{"tool_calls":[{"index":0,"id":"call_1","type":"function","function":{"name":"calc","arguments":"{\"expr\":"}}]}}]}""",
            """data: {"choices":[{"delta":{"tool_calls":[{"index":0,"function":{"arguments":"\"1+1\"}"}}]},"finish_reason":"tool_calls"}]}""",
            "data: [DONE]"
        ).joinToString("\n\n") + "\n\n"

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "text/event-stream")
                .setBody(sseBody)
        )

        val profile = ApiProfile(
            name = "Test",
            baseUrl = server.url("/v1").toString(),
            apiKey = "sk-test-123",
            model = "test-model"
        )

        val events = client.streamChatCompletion(
            profile = profile,
            messages = listOf(ChatMessageDto(role = "user", content = "hi"))
        ).toList()

        val completed = events.filterIsInstance<StreamEvent.Completed>().single()
        assertEquals("先算一下", completed.fullReasoning)
        assertEquals("正在调用", completed.fullContent)
        assertEquals("tool_calls", completed.finishReason)
        assertEquals(1, completed.toolCalls.size)
        assertEquals("call_1", completed.toolCalls[0].id)
        assertEquals("calc", completed.toolCalls[0].name)
        assertEquals("""{"expr":"1+1"}""", completed.toolCalls[0].argumentsJson)

        val recorded = server.takeRequest()
        assertEquals("Bearer sk-test-123", recorded.getHeader("Authorization"))
        assertEquals("/v1/chat/completions", recorded.path)
    }

    @Test
    fun `parses api error message on http failure`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"error":{"message":"Incorrect API key provided"}}""")
        )

        val profile = ApiProfile(
            name = "Test",
            baseUrl = server.url("/v1").toString(),
            apiKey = "bad-key",
            model = "gpt-4o-mini"
        )

        val events = client.streamChatCompletion(
            profile = profile,
            messages = listOf(ChatMessageDto(role = "user", content = "hi"))
        ).toList()

        val error = events.filterIsInstance<StreamEvent.Error>().single()
        assertTrue(error.message.contains("401"))
        assertTrue(error.message.contains("Incorrect API key provided"))
    }

    @Test
    fun `fetches models list`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"data":[{"id":"deepseek-reasoner"},{"id":"deepseek-chat"}]}""")
        )

        val result = client.fetchModels(server.url("/v1").toString(), "sk-123")
        assertTrue(result.isSuccess)
        assertEquals(listOf("deepseek-chat", "deepseek-reasoner"), result.getOrThrow())
    }
}

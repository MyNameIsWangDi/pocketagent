package com.pocketagent.app.data.remote

import com.pocketagent.app.data.model.ToolCallRecord
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable
data class ChatCompletionRequest(
    val model: String,
    val messages: List<ChatMessageDto>,
    val temperature: Float? = null,
    @SerialName("max_tokens") val maxTokens: Int? = null,
    val stream: Boolean = true,
    val tools: List<ToolDefinitionDto>? = null,
    @SerialName("tool_choice") val toolChoice: String? = null,
    @SerialName("stream_options") val streamOptions: StreamOptionsDto? = null
)

@Serializable
data class StreamOptionsDto(
    @SerialName("include_usage") val includeUsage: Boolean = true
)

@Serializable
data class ChatMessageDto(
    val role: String,
    val content: String? = null,
    @SerialName("tool_calls") val toolCalls: List<ToolCallDto>? = null,
    @SerialName("tool_call_id") val toolCallId: String? = null,
    val name: String? = null
)

@Serializable
data class ToolDefinitionDto(
    val type: String = "function",
    val function: FunctionDefinitionDto
)

@Serializable
data class FunctionDefinitionDto(
    val name: String,
    val description: String,
    val parameters: JsonObject
)

@Serializable
data class ToolCallDto(
    val id: String,
    val type: String = "function",
    val function: FunctionCallDto
)

@Serializable
data class FunctionCallDto(
    val name: String,
    val arguments: String
)

@Serializable
data class ChatStreamChunk(
    val id: String? = null,
    val choices: List<StreamChoice> = emptyList(),
    val usage: UsageDto? = null,
    val error: ApiErrorBody? = null
)

@Serializable
data class UsageDto(
    @SerialName("prompt_tokens") val promptTokens: Int = 0,
    @SerialName("completion_tokens") val completionTokens: Int = 0,
    @SerialName("total_tokens") val totalTokens: Int = 0,
    @SerialName("prompt_tokens_details") val promptDetails: PromptDetailsDto? = null,
    @SerialName("completion_tokens_details") val completionDetails: CompletionDetailsDto? = null
)

@Serializable
data class PromptDetailsDto(
    @SerialName("cached_tokens") val cachedTokens: Int = 0
)

@Serializable
data class CompletionDetailsDto(
    @SerialName("reasoning_tokens") val reasoningTokens: Int = 0
)

@Serializable
data class StreamChoice(
    val index: Int = 0,
    val delta: StreamDelta? = null,
    val message: StreamMessage? = null,
    @SerialName("finish_reason") val finishReason: String? = null
)

@Serializable
data class StreamDelta(
    val role: String? = null,
    val content: String? = null,
    @SerialName("reasoning_content") val reasoningContent: String? = null,
    val reasoning: String? = null,
    @SerialName("tool_calls") val toolCalls: List<StreamToolCallDelta>? = null
)

@Serializable
data class StreamMessage(
    val role: String? = null,
    val content: String? = null,
    @SerialName("reasoning_content") val reasoningContent: String? = null,
    @SerialName("tool_calls") val toolCalls: List<ToolCallDto>? = null
)

@Serializable
data class StreamToolCallDelta(
    val index: Int = 0,
    val id: String? = null,
    val type: String? = null,
    val function: StreamFunctionDelta? = null
)

@Serializable
data class StreamFunctionDelta(
    val name: String? = null,
    val arguments: String? = null
)

@Serializable
data class ApiErrorResponse(
    val error: ApiErrorBody? = null,
    val message: String? = null
)

@Serializable
data class ApiErrorBody(
    val message: String? = null,
    val type: String? = null,
    val code: JsonElement? = null
)

@Serializable
data class ModelsListResponse(
    val data: List<ModelItem> = emptyList()
)

@Serializable
data class ModelItem(
    val id: String
)

sealed class StreamEvent {
    data class ContentDelta(val text: String) : StreamEvent()
    data class ReasoningDelta(val text: String) : StreamEvent()
    /** 服务端返回的 token 用量。 */
    data class Usage(
        val promptTokens: Int,
        val completionTokens: Int,
        val totalTokens: Int,
        val cachedTokens: Int = 0,
        val reasoningTokens: Int = 0
    ) : StreamEvent()
    data class Completed(
        val fullContent: String,
        val fullReasoning: String,
        val toolCalls: List<ToolCallRecord>,
        val finishReason: String?
    ) : StreamEvent()
    data class Error(val message: String) : StreamEvent()
}

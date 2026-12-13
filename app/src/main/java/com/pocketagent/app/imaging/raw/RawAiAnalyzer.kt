package com.pocketagent.app.imaging.raw

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import com.pocketagent.app.PocketAgentApp
import com.pocketagent.app.data.model.AiFeature
import com.pocketagent.app.data.model.ApiProfile
import com.pocketagent.app.data.remote.ChatMessageDto
import com.pocketagent.app.data.remote.OpenAiClient
import com.pocketagent.app.data.remote.StreamEvent
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 把 RAW 的技术参数 + 直方图统计交给当前配置的模型，产出可直接落到滑块上的建议。
 *
 * 首轮带预览图（模型支持视觉就看画面）；模型不支持图片时自动退回纯文本。
 * 解析出结构化参数时返回 [AiResult.Suggested]；模型只给了自然语言时退化为 [AiResult.TextOnly]，不提供应用按钮。
 * [followUp] 保留上一轮建议作为上下文，按用户补充意见让模型改建议。
 */
internal object RawAiAnalyzer {

    data class Adjustments(
        val exposureEv: Float,
        val contrast: Float,
        val saturation: Float,
        val temperature: Float,
    )

    @Serializable
    data class Suggestion(
        val exposureEv: Float,
        val contrast: Float,
        val saturation: Float,
        val temperature: Float,
        val notes: String,
    )

    sealed interface AiResult {
        /** 解析出了可套用的参数。 */
        data class Suggested(val suggestion: Suggestion) : AiResult
        /** 模型只给了文字，给不出结构化参数。 */
        data class TextOnly(val notes: String) : AiResult
    }

    class AnalysisException(message: String) : IllegalStateException(message)

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun analyze(
        context: Context,
        meta: RawMeta,
        stats: RawStats,
        adjustments: Adjustments,
        preview: Bitmap?,
    ): AiResult {
        val (client, profile) = resolveClient(context)
        val system = systemMessage()
        val user = dataMessage(buildPrompt(meta, stats, adjustments), preview)
        return runMessages(client, profile, listOf(system, user))
    }

    /** 多轮追问：把上一轮建议和用户补充意见一起带回去，让模型据此修改。 */
    suspend fun followUp(
        context: Context,
        meta: RawMeta,
        stats: RawStats,
        previous: Suggestion,
        followUp: String,
    ): AiResult {
        val (client, profile) = resolveClient(context)
        val history = ChatMessageDto(
            role = "assistant",
            content = JsonPrimitive(Json.encodeToString(Suggestion.serializer(), previous))
        )
        val reply = ChatMessageDto(
            role = "user",
            content = "用户补充意见：$followUp。\n请据此调整上一轮建议的参数和说明，仍然只输出规定的 JSON。"
        )
        return runMessages(
            client, profile,
            listOf(
                systemMessage(),
                dataMessage(buildPrompt(meta, stats, currentOf(previous)), null),
                history,
                reply
            )
        )
    }

    private fun currentOf(suggestion: Suggestion) = Adjustments(
        exposureEv = suggestion.exposureEv,
        contrast = suggestion.contrast,
        saturation = suggestion.saturation,
        temperature = suggestion.temperature,
    )

    // ── 调用 ────────────────────────────────────────────────

    private suspend fun resolveClient(context: Context): Pair<OpenAiClient, ApiProfile> {
        val app = context.applicationContext as? PocketAgentApp
            ?: throw AnalysisException("应用上下文不可用")
        val profile = runCatching { app.repository.getDefaultProfile() }.getOrNull()
            ?: throw AnalysisException("还没有配置模型，先到「API 与系统设置」填一个")
        if (!app.openAiClient.canInvoke(profile, AiFeature.CHAT)) {
            throw AnalysisException("当前模型不可用：检查 Key，或登录后使用云端默认模型")
        }
        return app.openAiClient to profile
    }

    private suspend fun runMessages(
        client: OpenAiClient,
        profile: ApiProfile,
        messages: List<ChatMessageDto>,
    ): AiResult {
        val builder = StringBuilder()
        var failure: String? = null
        client.streamChatCompletion(
            profile = profile,
            messages = messages,
            feature = AiFeature.CHAT
        ).collect { event ->
            when (event) {
                is StreamEvent.ContentDelta -> builder.append(event.text)
                is StreamEvent.Error -> failure = event.message
                else -> Unit
            }
        }
        failure?.let { throw AnalysisException(it) }
        val raw = builder.toString().trim()
        if (raw.isEmpty()) throw AnalysisException("模型没有返回内容")
        return parse(raw)
    }

    private fun parse(raw: String): AiResult {
        val match = Regex("\\{[\\s\\S]*\\}").find(raw) ?: return AiResult.TextOnly(raw)
        return runCatching {
            val dto = json.decodeFromString<SuggestionDto>(match.value)
            val suggestion = Suggestion(
                exposureEv = (dto.exposureEv ?: 0f).coerceIn(-2f, 2f),
                contrast = (dto.contrast ?: 0f).coerceIn(-0.5f, 0.5f),
                saturation = (dto.saturation ?: 1f).coerceIn(0f, 2f),
                temperature = (dto.temperature ?: 0f).coerceIn(-1f, 1f),
                notes = dto.notes?.takeIf { it.isNotBlank() } ?: raw
            )
            AiResult.Suggested(suggestion)
        }.getOrElse { AiResult.TextOnly(raw) }
    }

    // ── 消息构造 ────────────────────────────────────────────

    private fun systemMessage(): ChatMessageDto = ChatMessageDto(
        role = "system",
        content = "你是摄影后期工程师。根据 RAW 的技术数据和直方图给出调整建议。\n" +
            "必须只输出一个 JSON 对象，不要解释、不要 markdown 代码块、不要 JSON 以外的文字。\n" +
            "字段：\n" +
            "- exposureEv：数字，-2 到 2，正=提亮，0=不动\n" +
            "- contrast：数字，-0.5 到 0.5\n" +
            "- saturation：数字，0 到 2，1=不变\n" +
            "- temperature：数字，-1 到 1，正=偏暖\n" +
            "- notes：不超过 200 字的中文判断，说明问题和理由"
    )

    private fun dataMessage(prompt: String, preview: Bitmap?): ChatMessageDto {
        if (preview == null) return ChatMessageDto(role = "user", content = prompt)
        val encoded = runCatching { encodePreview(preview) }.getOrNull()
            ?: return ChatMessageDto(role = "user", content = prompt)
        val content: JsonArray = buildJsonArray {
            add(buildJsonObject {
                put("type", "text")
                put("text", prompt)
            })
            add(buildJsonObject {
                put("type", "image_url")
                put("image_url", buildJsonObject {
                    put("url", "data:image/jpeg;base64,$encoded")
                })
            })
        }
        return ChatMessageDto(role = "user", content = content)
    }

    /** 768 长边、质量 85：够模型看清画面，base64 后约 100–200 KB。 */
    private fun encodePreview(bitmap: Bitmap): String {
        val longest = max(bitmap.width, bitmap.height)
        val scaled = if (longest > 768) {
            val ratio = 768.0 / longest
            val width = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
            val height = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(bitmap, width, height, true)
        } else {
            bitmap
        }
        val output = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, output)
        return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    }

    // ── 提示词 ──────────────────────────────────────────────

    private fun buildPrompt(
        meta: RawMeta,
        stats: RawStats,
        adjustments: Adjustments,
    ): String = buildString {
        appendLine("下面是这张 RAW 的技术体检数据，请据此给调整建议。")
        appendLine()
        appendLine("【文件】")
        appendLine("格式 ${meta.format}，${meta.width}×${meta.height}（${"%.1f".format(meta.megapixels)} MP），位深 ${meta.bitsLabel}")
        appendLine("相机 ${meta.cameraLabel}，镜头 ${meta.lens.ifBlank { "未知" }}")
        appendLine()
        appendLine("【曝光】")
        appendLine(
            "ISO ${meta.iso.coerceAtLeast(0)}，快门 ${formatExposure(meta.exposureSeconds)}，" +
                "光圈 ${if (meta.fNumber > 0) "f/${"%.1f".format(meta.fNumber)}" else "未知"}，" +
                "焦距 ${if (meta.focalLengthMm > 0) "${trimNumber(meta.focalLengthMm)} mm" else "未知"}"
        )
        appendLine("白平衡记录 ${meta.whiteBalance}")
        appendLine()
        appendLine("【直方图统计】（0–100% 亮度）")
        appendLine("平均亮度 ${(stats.meanLuma * 100).roundToInt()}%，峰值 ${(stats.peakLuma * 100).roundToInt()}%")
        appendLine("高光溢出（>250）${"%.2f".format(stats.clippedRatio * 100)}%，暗部死黑（<6）${"%.2f".format(stats.shadowRatio * 100)}%")
        appendLine("平均饱和度 ${(stats.saturationMean * 100).roundToInt()}%，对比度（标准差）${"%.3f".format(stats.contrastApprox())}")
        appendLine("色相分布（36 格，每 10°）" + stats.hue.joinToString(" "))
        appendLine()
        appendLine("【用户当前的调整】")
        appendLine(
            "曝光 ${"%+.2f".format(adjustments.exposureEv)} EV，" +
                "对比度 ${"%+d".format((adjustments.contrast * 100).roundToInt())}，" +
                "饱和度 ${(adjustments.saturation * 100).roundToInt()}%，" +
                "色温 ${"%+d".format((adjustments.temperature * 100).roundToInt())}（正=偏暖）"
        )
        if (stats.clippedRatio > 0.02f) {
            appendLine()
            appendLine("注意：高光溢出已经超过 2%，判断时要考虑这部分细节是否还能拉回来。")
        }
    }

    @Serializable
    private data class SuggestionDto(
        val exposureEv: Float? = null,
        val contrast: Float? = null,
        val saturation: Float? = null,
        val temperature: Float? = null,
        val notes: String? = null,
    )
}

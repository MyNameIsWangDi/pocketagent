package com.pocketagent.app.imaging.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import com.pocketagent.app.PocketAgentApp
import com.pocketagent.app.data.model.AiFeature
import com.pocketagent.app.data.model.ApiProfile
import com.pocketagent.app.data.remote.ChatMessageDto
import com.pocketagent.app.data.remote.OpenAiClient
import com.pocketagent.app.data.remote.StreamEvent
import com.pocketagent.app.imaging.editor.EditParams
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * 修图页的 AI 参谋：位图和 RAW 共用同一套提示词与返回格式。
 *
 * 和 [com.pocketagent.app.imaging.raw.RawAiAnalyzer] 的区别是它不依赖 RAW 元数据结构，
 * 所以普通 JPG/PNG 也能用；RAW 只是多几行拍摄参数。
 *
 * 返回值直接映射到 [EditParams] 的 -100..100 语义，页面拿到就能写进滑块。
 */
object PhotoAiAdvisor {

    /** AI 建议：字段与 [EditParams] 同名同区间，0 表示不调整。 */
    @Serializable
    data class Suggestion(
        val exposure: Float = 0f,
        val contrast: Float = 0f,
        val highlights: Float = 0f,
        val shadows: Float = 0f,
        val temperature: Float = 0f,
        val tint: Float = 0f,
        val saturation: Float = 0f,
        val vibrance: Float = 0f,
        val notes: String = "",
    ) {
        fun mergeInto(base: EditParams): EditParams = base.copy(
            exposure = exposure.coerceIn(-100f, 100f),
            contrast = contrast.coerceIn(-100f, 100f),
            highlights = highlights.coerceIn(-100f, 100f),
            shadows = shadows.coerceIn(-100f, 100f),
            temperature = temperature.coerceIn(-100f, 100f),
            tint = tint.coerceIn(-100f, 100f),
            saturation = saturation.coerceIn(-100f, 100f),
            vibrance = vibrance.coerceIn(-100f, 100f),
        )
    }

    sealed interface AiResult {
        data class Suggested(val suggestion: Suggestion) : AiResult
        data class TextOnly(val notes: String) : AiResult
    }

    class AdvisorException(message: String) : IllegalStateException(message)

    /** 图像的硬指标，用于提示词；普通图和 RAW 都从位图直接算。 */
    data class ImageStats(
        val meanLuma: Float,
        val peakLuma: Int,
        val clippedRatio: Float,
        val shadowRatio: Float,
        val saturationMean: Float,
        val contrastStd: Float,
        val hueBins: List<Int>,
    )

    private val json = Json { ignoreUnknownKeys = true }

    fun stats(bitmap: Bitmap): ImageStats {
        val step = max(1, max(bitmap.width, bitmap.height) / 512)
        val hueBins = IntArray(36)
        var sum = 0.0
        var sumSq = 0.0
        var satSum = 0.0
        var clipped = 0
        var shadow = 0
        var peak = 0
        var count = 0
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val c = bitmap.getPixel(x, y)
                val r = (c shr 16 and 0xFF) / 255f
                val g = (c shr 8 and 0xFF) / 255f
                val b = (c and 0xFF) / 255f
                val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
                val luma255 = (luma * 255f).roundToInt()
                sum += luma
                sumSq += (luma * luma).toDouble()
                satSum += (max(r, max(g, b)) - minOf(r, g, b))
                if (luma255 > 250) clipped++
                if (luma255 < 6) shadow++
                if (luma255 > peak) peak = luma255
                hueBins[hueIndex(r, g, b)]++
                count++
                x += step
            }
            y += step
        }
        if (count == 0) {
            return ImageStats(0f, 0, 0f, 0f, 0f, 0f, hueBins.toList())
        }
        val mean = (sum / count).toFloat()
        val variance = (sumSq / count) - (sum / count) * (sum / count)
        return ImageStats(
            meanLuma = mean,
            peakLuma = peak,
            clippedRatio = clipped.toFloat() / count,
            shadowRatio = shadow.toFloat() / count,
            saturationMean = (satSum / count).toFloat(),
            contrastStd = sqrt(abs(variance)).toFloat(),
            hueBins = hueBins.toList(),
        )
    }

    private fun hueIndex(r: Float, g: Float, b: Float): Int {
        val mx = max(r, max(g, b))
        val mn = minOf(r, g, b)
        val d = mx - mn
        if (d < 0.02f) return 0
        val hue = when (mx) {
            r -> 60f * (((g - b) / d).mod(6f))
            g -> 60f * (((b - r) / d) + 2f)
            else -> 60f * (((r - g) / d) + 4f)
        }
        return ((hue.coerceIn(0f, 359.9f)) / 10f).toInt()
    }

    suspend fun analyze(
        context: Context,
        preview: Bitmap,
        params: EditParams,
        metaLines: List<String> = emptyList(),
    ): AiResult {
        val (client, profile) = resolveClient(context)
        val stats = stats(preview)
        val prompt = buildPrompt(stats, params, metaLines)
        val message = imageMessage(prompt, preview)
        return runMessages(client, profile, listOf(systemMessage(), message))
    }

    suspend fun followUp(
        context: Context,
        preview: Bitmap,
        params: EditParams,
        previous: Suggestion,
        followUp: String,
        metaLines: List<String> = emptyList(),
    ): AiResult {
        val (client, profile) = resolveClient(context)
        val stats = stats(preview)
        val history = ChatMessageDto(
            role = "assistant",
            content = JsonPrimitive(json.encodeToString(Suggestion.serializer(), previous))
        )
        val reply = ChatMessageDto(
            role = "user",
            content = "用户补充意见：$followUp\n请据此修改上一轮建议，仍然只输出规定的 JSON。"
        )
        return runMessages(
            client, profile,
            listOf(
                systemMessage(),
                ChatMessageDto(role = "user", content = buildPrompt(stats, params, metaLines)),
                history, reply
            )
        )
    }

    // ── 调用 ────────────────────────────────────────────────

    private suspend fun resolveClient(context: Context): Pair<OpenAiClient, ApiProfile> {
        val app = context.applicationContext as? PocketAgentApp
            ?: throw AdvisorException("应用上下文不可用")
        val profile = runCatching { app.repository.getDefaultProfile() }.getOrNull()
            ?: throw AdvisorException("还没有配置模型，先到「API 与系统设置」填一个")
        if (!app.openAiClient.canInvoke(profile, AiFeature.CHAT)) {
            throw AdvisorException("当前模型不可用：检查 Key，或登录后使用云端默认模型")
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
        failure?.let { throw AdvisorException(it) }
        val raw = builder.toString().trim()
        if (raw.isEmpty()) throw AdvisorException("模型没有返回内容")
        return parse(raw)
    }

    private fun parse(raw: String): AiResult {
        val match = Regex("\\{[\\s\\S]*\\}").find(raw) ?: return AiResult.TextOnly(raw)
        return runCatching {
            val dto = json.decodeFromString(SuggestionDto.serializer(), match.value)
            AiResult.Suggested(
                Suggestion(
                    exposure = (dto.exposure ?: 0f).coerceIn(-100f, 100f),
                    contrast = (dto.contrast ?: 0f).coerceIn(-100f, 100f),
                    highlights = (dto.highlights ?: 0f).coerceIn(-100f, 100f),
                    shadows = (dto.shadows ?: 0f).coerceIn(-100f, 100f),
                    temperature = (dto.temperature ?: 0f).coerceIn(-100f, 100f),
                    tint = (dto.tint ?: 0f).coerceIn(-100f, 100f),
                    saturation = (dto.saturation ?: 0f).coerceIn(-100f, 100f),
                    vibrance = (dto.vibrance ?: 0f).coerceIn(-100f, 100f),
                    notes = dto.notes?.takeIf { it.isNotBlank() } ?: raw,
                )
            )
        }.getOrElse { AiResult.TextOnly(raw) }
    }

    // ── 消息构造 ────────────────────────────────────────────

    private fun systemMessage() = ChatMessageDto(
        role = "system",
        content = "你是摄影后期工程师。根据图像数据和直方图给出可直接落到滑块上的调整建议。\n" +
            "只输出一个 JSON 对象，不要 markdown、不要 JSON 以外的任何文字。\n" +
            "字段（全部为 -100 到 100 的整数，0 表示该参数不动）：\n" +
            "exposure 曝光、contrast 对比度、highlights 高光（正=压暗高光）、shadows 阴影（正=提亮阴影）、" +
            "temperature 色温（正=偏暖）、tint 色调（正=偏洋红）、saturation 饱和度、vibrance 自然饱和度、\n" +
            "notes 不超过 200 字的中文判断。"
    )

    private fun imageMessage(prompt: String, preview: Bitmap): ChatMessageDto {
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

    private fun encodePreview(bitmap: Bitmap): String {
        val longest = max(bitmap.width, bitmap.height)
        val scaled = if (longest > 768) {
            val ratio = 768.0 / longest
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * ratio).roundToInt().coerceAtLeast(1),
                (bitmap.height * ratio).roundToInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun buildPrompt(
        stats: ImageStats,
        params: EditParams,
        metaLines: List<String>,
    ): String = buildString {
        appendLine("下面是这张图的技术数据和当前调整值，请给调整建议。")
        if (metaLines.isNotEmpty()) {
            appendLine()
            appendLine("【拍摄参数】")
            metaLines.forEach { appendLine(it) }
        }
        appendLine()
        appendLine("【直方图统计】（按 0–100% 亮度）")
        appendLine("平均亮度 ${(stats.meanLuma * 100).roundToInt()}%，峰值 ${stats.peakLuma}%")
        appendLine(
            "高光溢出 ${"%.2f".format(stats.clippedRatio * 100)}%，" +
                "暗部死黑 ${"%.2f".format(stats.shadowRatio * 100)}%"
        )
        appendLine(
            "平均饱和度 ${(stats.saturationMean * 100).roundToInt()}%，" +
                "对比度（标准差）${"%.3f".format(stats.contrastStd)}"
        )
        appendLine("色相分布（36 格 × 10°）" + stats.hueBins.joinToString(" "))
        appendLine()
        appendLine("【当前调整】")
        appendLine(
            "曝光 ${params.exposure.roundToInt()}，对比 ${params.contrast.roundToInt()}，" +
                "高光 ${params.highlights.roundToInt()}，阴影 ${params.shadows.roundToInt()}，" +
                "色温 ${params.temperature.roundToInt()}，色调 ${params.tint.roundToInt()}，" +
                "饱和 ${params.saturation.roundToInt()}，自然饱和 ${params.vibrance.roundToInt()}"
        )
        if (stats.clippedRatio > 0.02f) {
            appendLine()
            appendLine("注意：高光溢出超过 2%，判断时要考虑这部分细节是否还能拉回来。")
        }
    }

    @Serializable
    private data class SuggestionDto(
        val exposure: Float? = null,
        val contrast: Float? = null,
        val highlights: Float? = null,
        val shadows: Float? = null,
        val temperature: Float? = null,
        val tint: Float? = null,
        val saturation: Float? = null,
        val vibrance: Float? = null,
        val notes: String? = null,
    )
}
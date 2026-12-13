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
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 把 RAW 的技术参数 + 直方图统计整理成一段可读的"体检报告"，交给当前配置的模型分析。
 *
 * 优先连预览图一起发（能看构图和主体），模型不支持图片时自动退回纯文本。
 * 数据本身是硬指标，所以提示词要求模型只基于数字下结论，不要泛泛而谈。
 */
internal object RawAiAnalyzer {

    data class Adjustments(
        val exposureEv: Float,
        val contrast: Float,
        val saturation: Float,
        val temperature: Float,
    )

    class AnalysisException(message: String) : IllegalStateException(message)

    suspend fun analyze(
        context: Context,
        meta: RawMeta,
        stats: RawStats,
        adjustments: Adjustments,
        preview: Bitmap?,
    ): String {
        val app = context.applicationContext as? PocketAgentApp
            ?: throw AnalysisException("应用上下文不可用")
        val profile = runCatching { app.repository.getDefaultProfile() }.getOrNull()
            ?: throw AnalysisException("还没有配置模型，先到「API 与系统设置」填一个")
        if (!app.openAiClient.canInvoke(profile, AiFeature.CHAT)) {
            throw AnalysisException("当前模型不可用：检查 Key，或登录后使用云端默认模型")
        }

        val prompt = buildPrompt(meta, stats, adjustments)
        val client = app.openAiClient

        val imageMessage = preview?.let { bitmap ->
            runCatching { buildVisionMessage(prompt, bitmap) }.getOrNull()
        }
        if (imageMessage != null) {
            val withImage = runCatching { complete(client, profile, imageMessage) }
            withImage.getOrNull()?.let { return it }
        }
        return complete(client, profile, textMessage(prompt))
    }

    // ── 调用 ────────────────────────────────────────────────

    private suspend fun complete(
        client: OpenAiClient,
        profile: ApiProfile,
        message: ChatMessageDto,
    ): String {
        val builder = StringBuilder()
        var failure: String? = null
        client.streamChatCompletion(
            profile = profile,
            messages = listOf(message),
            feature = AiFeature.CHAT
        ).collect { event ->
            when (event) {
                is StreamEvent.ContentDelta -> builder.append(event.text)
                is StreamEvent.Error -> failure = event.message
                else -> Unit
            }
        }
        failure?.let { throw AnalysisException(it) }
        val text = builder.toString().trim()
        if (text.isEmpty()) throw AnalysisException("模型没有返回内容")
        return text
    }

    private fun textMessage(prompt: String) =
        ChatMessageDto(role = "user", content = prompt)

    private fun buildVisionMessage(prompt: String, bitmap: Bitmap): ChatMessageDto {
        val encoded = encodePreview(bitmap)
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
        val bytes = output.toByteArray()
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    // ── 提示词 ──────────────────────────────────────────────

    private fun buildPrompt(
        meta: RawMeta,
        stats: RawStats,
        adjustments: Adjustments,
    ): String = buildString {
        appendLine("你是摄影后期工程师，正在看一张 RAW 的技术体检数据。请判断这张片的曝光、白平衡、色彩倾向和动态范围问题，给出能直接落到滑块上的建议。")
        appendLine("输出格式：第一句总体判断（好 / 能救 / 有硬伤）；然后分「曝光」「白平衡」「对比度」「色彩」四行，每行给方向和具体数值；最后一句指出最大的一个问题。不要复述参数，不要客套，控制在 300 字内。")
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
}
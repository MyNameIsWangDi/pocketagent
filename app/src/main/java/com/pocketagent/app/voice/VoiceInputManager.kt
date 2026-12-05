package com.pocketagent.app.voice

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.pocketagent.app.data.model.VoiceConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.log10
import kotlin.math.sqrt

/** 语音识别状态。 */
data class VoiceState(
    val available: Boolean = false,
    val listening: Boolean = false,
    /** 松手/停止录音后正在等待云端最终识别结果 */
    val recognizing: Boolean = false,
    /** 识别过程中的提示文本（短语音模式通常为空） */
    val partialText: String = "",
    val finalText: String = "",
    val rmsDb: Float = 0f,
    val usingTeleAi: Boolean = true,
    val error: String? = null
)

/**
 * 语音输入管理器：
 *  - 默认走天翼 AI（TeleAI）短语音识别：AudioRecord 采集 16kHz PCM，录完后单次上传；
 *  - 没有检测到人声时不上传，失败也不自动重试，避免重复消耗额度；
 *  - 可在设置中切换回 Android 系统自带 SpeechRecognizer。
 */
class VoiceInputManager(
    private val context: Context,
    private val teleAiClient: TeleAiAsrClient = TeleAiAsrClient()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var voiceConfig: VoiceConfig = VoiceConfig()

    private var recognizer: SpeechRecognizer? = null
    private var cloudJob: Job? = null
    private var silenceWatchJob: Job? = null

    @Volatile
    private var cloudRecording = false

    private companion object {
        const val AUTO_FINISH_SILENCE_MS = 2000L
        const val MAX_RECORD_SECONDS = 60
        const val MIN_SPEECH_BYTES = 16000 * 2 * 3 / 10 // 约 300ms
        const val PRE_ROLL_BYTES = 16000 * 2 / 4        // 约 250ms
        const val TAIL_BYTES = 16000 * 2 / 2            // 约 500ms
    }

    private val _state = MutableStateFlow(VoiceState(available = true, usingTeleAi = true))
    val state: StateFlow<VoiceState> = _state.asStateFlow()

    fun updateConfig(config: VoiceConfig) {
        voiceConfig = config
        _state.value = _state.value.copy(
            available = isAvailable(),
            usingTeleAi = useCloudTeleAi()
        )
    }

    private fun useCloudTeleAi(): Boolean =
        voiceConfig.useTeleAi && voiceConfig.apiKey.isNotBlank()

    fun isAvailable(): Boolean =
        useCloudTeleAi() || runCatching {
            SpeechRecognizer.isRecognitionAvailable(context)
        }.getOrDefault(false)

    fun start() {
        if (useCloudTeleAi()) {
            startTeleAiRecording()
        } else {
            startSystemSpeechRecognizer()
        }
    }

    @SuppressLint("MissingPermission")
    private fun startTeleAiRecording() {
        cancel()
        val cfg = voiceConfig
        cloudRecording = true
        _state.value = VoiceState(
            available = true,
            listening = true,
            recognizing = false,
            usingTeleAi = true
        )

        cloudJob = scope.launch {
            val pcmBuffer = ByteArrayOutputStream()
            var recorder: AudioRecord? = null
            val lastActivityAt = AtomicLong(System.currentTimeMillis())
            var speechBytes = 0L
            var firstSpeechByte = -1
            var lastSpeechByte = -1
            try {
                withContext(Dispatchers.IO) {
                    val sampleRate = 16000
                    val minBuf = AudioRecord.getMinBufferSize(
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT
                    ).coerceAtLeast(3200)
                    val rec = AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        minBuf * 2
                    )
                    if (rec.state != AudioRecord.STATE_INITIALIZED) {
                        rec.release()
                        throw IllegalStateException("麦克风初始化失败，请检查录音权限")
                    }
                    recorder = rec

                    rec.startRecording()
                    val readBuf = ByteArray(3200) // ~100ms @ 16kHz 16-bit mono
                    val maxBytes = sampleRate * 2 * MAX_RECORD_SECONDS
                    val startedAt = System.currentTimeMillis()
                    var ambientFloorDb = -50f
                    lastActivityAt.set(startedAt)

                    while (isActive && cloudRecording && pcmBuffer.size() < maxBytes) {
                        val n = rec.read(readBuf, 0, readBuf.size)
                        if (n <= 0) {
                            if (n < 0) break
                            continue
                        }

                        val frameStart = pcmBuffer.size()
                        pcmBuffer.write(readBuf, 0, n)
                        val rms = computeRmsDb(readBuf, n)
                        _state.value = _state.value.copy(rmsDb = rms)

                        val now = System.currentTimeMillis()
                        if (now - startedAt <= 350L) {
                            ambientFloorDb = (ambientFloorDb * 0.6f + rms * 0.4f).coerceIn(-56f, -38f)
                        } else {
                            val speechThreshold = (ambientFloorDb + 7.5f).coerceIn(-40f, -22f)
                            if (rms >= speechThreshold) {
                                speechBytes += n.toLong()
                                lastActivityAt.set(now)
                                if (firstSpeechByte < 0) {
                                    firstSpeechByte = (frameStart - PRE_ROLL_BYTES).coerceAtLeast(0)
                                }
                                lastSpeechByte = pcmBuffer.size() + TAIL_BYTES
                            }
                        }

                        // 连续 2 秒没有人声就自动结束录音；此时不会发起识别请求。
                        if (now - lastActivityAt.get() >= AUTO_FINISH_SILENCE_MS) {
                            cloudRecording = false
                            break
                        }
                    }

                    runCatching { rec.stop() }
                    runCatching { rec.release() }
                    recorder = null
                }

                // 若是被 cancel() 中断，不再提交识别
                if (!isActive) return@launch

                if (speechBytes < MIN_SPEECH_BYTES || pcmBuffer.size() <= 0) {
                    _state.value = _state.value.copy(
                        listening = false,
                        recognizing = false,
                        partialText = "",
                        error = "未检测到有效人声，本次未上传（不消耗识别额度）"
                    )
                    return@launch
                }

                val pcm = trimToSpeech(pcmBuffer.toByteArray(), firstSpeechByte, lastSpeechByte)
                _state.value = _state.value.copy(
                    listening = false,
                    recognizing = true
                )

                val finalResult = withContext(Dispatchers.IO) {
                    teleAiClient.transcribeShortAudio(cfg, pcm)
                }

                finalResult.fold(
                    onSuccess = { text ->
                        _state.value = _state.value.copy(
                            listening = false,
                            recognizing = false,
                            finalText = text,
                            partialText = "",
                            error = null
                        )
                    },
                    onFailure = { err ->
                        _state.value = _state.value.copy(
                            listening = false,
                            recognizing = false,
                            partialText = "",
                            error = "语音识别失败：${err.message ?: "请检查网络或密钥"}"
                        )
                    }
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    listening = false,
                    recognizing = false,
                    partialText = "",
                    error = "语音识别异常：${e.message ?: e.javaClass.simpleName}"
                )
            } finally {
                cloudRecording = false
                runCatching { recorder?.stop() }
                runCatching { recorder?.release() }
            }
        }
    }

    /** 只上传检测到人声的区间，避免把整段静音/环境噪声送去计费。 */
    private fun trimToSpeech(pcm: ByteArray, first: Int, last: Int): ByteArray {
        if (first < 0 || last <= first) return pcm
        val start = ((first.coerceAtLeast(0)) / 2) * 2
        var end = (((last.coerceAtMost(pcm.size)) + 1) / 2) * 2
        if (start >= pcm.size) return pcm
        if (end > pcm.size) end = pcm.size
        return if (end - start >= MIN_SPEECH_BYTES) pcm.copyOfRange(start, end) else pcm
    }

    private fun startSystemSpeechRecognizer() {
        if (!runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)) {
            _state.value = VoiceState(available = false, usingTeleAi = false, error = "当前设备不支持系统语音识别")
            return
        }
        cancel()

        val lastActivityAt = AtomicLong(System.currentTimeMillis())
        val rec = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = rec
        rec.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                lastActivityAt.set(System.currentTimeMillis())
                _state.value = _state.value.copy(
                    listening = true,
                    recognizing = false,
                    usingTeleAi = false,
                    error = null,
                    partialText = ""
                )
                silenceWatchJob?.cancel()
                silenceWatchJob = scope.launch {
                    while (isActive && _state.value.listening) {
                        delay(200L)
                        if (_state.value.listening &&
                            System.currentTimeMillis() - lastActivityAt.get() >= AUTO_FINISH_SILENCE_MS
                        ) {
                            stop(keepText = true)
                            break
                        }
                    }
                }
            }

            override fun onBeginningOfSpeech() {
                lastActivityAt.set(System.currentTimeMillis())
            }

            override fun onRmsChanged(rmsdB: Float) {
                if (rmsdB >= 3.5f) {
                    lastActivityAt.set(System.currentTimeMillis())
                }
                _state.value = _state.value.copy(rmsDb = rmsdB)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                silenceWatchJob?.cancel()
                _state.value = _state.value.copy(listening = false, recognizing = true)
            }

            override fun onError(error: Int) {
                silenceWatchJob?.cancel()
                val partialFallback = _state.value.partialText.trim()
                if ((error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) &&
                    partialFallback.isNotBlank()
                ) {
                    _state.value = _state.value.copy(
                        listening = false,
                        recognizing = false,
                        finalText = partialFallback,
                        partialText = "",
                        error = null
                    )
                    return
                }
                _state.value = _state.value.copy(
                    listening = false,
                    recognizing = false,
                    partialText = "",
                    error = errorMessage(error)
                )
            }

            override fun onResults(results: Bundle?) {
                silenceWatchJob?.cancel()
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: _state.value.partialText.trim()
                _state.value = _state.value.copy(
                    listening = false,
                    recognizing = false,
                    finalText = text,
                    partialText = "",
                    error = null
                )
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (text.isNotBlank()) {
                    if (text != _state.value.partialText) {
                        lastActivityAt.set(System.currentTimeMillis())
                    }
                    _state.value = _state.value.copy(partialText = text)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, AUTO_FINISH_SILENCE_MS)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, AUTO_FINISH_SILENCE_MS)
        }

        runCatching { rec.startListening(intent) }
            .onFailure {
                silenceWatchJob?.cancel()
                runCatching { rec.destroy() }
                if (recognizer === rec) recognizer = null
                _state.value = VoiceState(
                    available = isAvailable(),
                    usingTeleAi = false,
                    error = "启动语音识别失败：${it.message}"
                )
            }
    }

    /** 结束收音并等待最终结果返回（不取消正在等待结果的识别任务）。 */
    fun stop(keepText: Boolean = true) {
        silenceWatchJob?.cancel()
        if (cloudRecording) {
            cloudRecording = false
            _state.value = _state.value.copy(
                listening = false,
                recognizing = true,
                finalText = if (keepText) _state.value.finalText else ""
            )
            return
        }
        runCatching { recognizer?.stopListening() }
        val curPartial = _state.value.partialText.trim()
        _state.value = _state.value.copy(
            listening = false,
            recognizing = recognizer != null,
            finalText = when {
                !keepText -> ""
                _state.value.finalText.isNotBlank() -> _state.value.finalText
                curPartial.isNotBlank() && recognizer == null -> curPartial
                else -> ""
            }
        )
    }

    fun cancel() {
        silenceWatchJob?.cancel()
        silenceWatchJob = null
        cloudRecording = false
        cloudJob?.cancel()
        cloudJob = null

        runCatching { recognizer?.cancel() }
        runCatching { recognizer?.destroy() }
        recognizer = null
        _state.value = VoiceState(available = isAvailable(), usingTeleAi = useCloudTeleAi())
    }

    fun release() {
        cancel()
        scope.cancel()
    }

    fun consumeText(): String {
        val text = _state.value.finalText
        _state.value = _state.value.copy(finalText = "")
        return text
    }

    private fun computeRmsDb(pcm: ByteArray, len: Int): Float {
        if (len < 2) return 0f
        var sumSq = 0.0
        var samples = 0
        var i = 0
        while (i + 1 < len) {
            val lo = pcm[i].toInt() and 0xFF
            val hi = pcm[i + 1].toInt()
            val sample = (hi shl 8) or lo
            sumSq += sample.toDouble() * sample.toDouble()
            samples++
            i += 2
        }
        if (samples == 0) return 0f
        val rms = sqrt(sumSq / samples).coerceAtLeast(1.0)
        return (20.0 * log10(rms / 32768.0)).toFloat().coerceIn(-60f, 0f)
    }

    private fun errorMessage(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "录音出错"
        SpeechRecognizer.ERROR_CLIENT -> "识别客户端异常"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "缺少麦克风权限"
        SpeechRecognizer.ERROR_NETWORK -> "网络异常"
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "网络超时"
        SpeechRecognizer.ERROR_NO_MATCH -> "没有听清，请再说一次"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "识别器忙，请稍后再试"
        SpeechRecognizer.ERROR_SERVER -> "识别服务异常"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "没有检测到语音"
        else -> "语音识别失败（$code）"
    }
}

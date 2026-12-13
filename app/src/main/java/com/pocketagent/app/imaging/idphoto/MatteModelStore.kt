package com.pocketagent.app.imaging.idphoto

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** 一枚抠图模型：体积、校验值、下载地址都由清单描述，换模型不用改 App。 */
data class MatteModel(
    val id: String,
    val name: String,
    val fileName: String,
    val size: Long,
    val sha256: String,
    val url: String,
    val inputSize: Int
)

sealed interface ModelStatus {
    data object Absent : ModelStatus
    data class Downloading(val received: Long, val total: Long) : ModelStatus {
        val fraction: Float
            get() = if (total > 0L) (received.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
    }
    data object Verifying : ModelStatus
    data class Ready(val model: MatteModel, val file: File) : ModelStatus
    data class Failed(val message: String) : ModelStatus
}

/**
 * 按需下载的抠图模型。
 *
 * 模型不打进 APK：第一次用证件照时才下载，不用的用户不占空间；已下载的是普通文件，
 * 断网也能用，设置里可以删掉。下载先写 `.part`，校验 SHA-256 通过才改名生效，
 * 所以中断不会留下坏模型。
 */
class MatteModelStore private constructor(private val appContext: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val _status = MutableStateFlow<ModelStatus>(ModelStatus.Absent)
    val status: StateFlow<ModelStatus> = _status.asStateFlow()

    private val cancelled = AtomicBoolean(false)
    private var cachedModel: MatteModel? = null

    init {
        // 上次下过就直接进 READY，不再走一次网络。
        val existing = freshCandidate()
        if (existing != null && existing.exists() && existing.length() == FALLBACK.size) {
            _status.value = ModelStatus.Ready(FALLBACK, existing)
        }
    }

    private fun modelsDir(): File = File(appContext.filesDir, "models").apply { mkdirs() }

    private fun freshCandidate(): File? = File(modelsDir(), FALLBACK.fileName)

    private fun partFile(model: MatteModel): File = File(modelsDir(), model.fileName + ".part")

    fun modelFile(model: MatteModel = cachedModel ?: FALLBACK): File = File(modelsDir(), model.fileName)

    /** 只读判断，不进网络。 */
    fun readyFile(): File? {
        val status = _status.value
        if (status is ModelStatus.Ready) return status.file.takeIf { it.exists() }
        val model = cachedModel ?: FALLBACK
        val file = modelFile(model)
        return file.takeIf { it.exists() && it.length() == model.size }
    }

    /** 拉清单，失败就用内置的默认条目。 */
    private suspend fun resolveModel(): MatteModel {
        cachedModel?.let { return it }
        val fromRemote = withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder().url(HOST + MANIFEST_PATH).build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) error("HTTP ${response.code}")
                    val body = response.body?.string().orEmpty()
                    val array = JSONObject(body).optJSONArray("models") ?: return@runCatching null
                    if (array.length() == 0) return@runCatching null
                    val item = array.optJSONObject(0) ?: return@runCatching null
                    val url = item.optString("url")
                    if (url.isBlank()) return@runCatching null
                    MatteModel(
                        id = item.optString("id", FALLBACK.id),
                        name = item.optString("name", FALLBACK.name),
                        fileName = item.optString("fileName", FALLBACK.fileName),
                        size = item.optLong("size", FALLBACK.size),
                        sha256 = item.optString("sha256", FALLBACK.sha256),
                        url = if (url.startsWith("http")) url else HOST + url,
                        inputSize = item.optInt("inputSize", FALLBACK.inputSize)
                    )
                }
            }.getOrNull()
        }
        val model = fromRemote ?: FALLBACK
        cachedModel = model
        return model
    }

    /**
     * 下载并校验。已有半截文件就续传；服务端不支持 Range 时自动从头下一遍。
     * 失败不抛给界面，直接落到 [ModelStatus.Failed]。
     */
    suspend fun download(): ModelStatus = withContext(Dispatchers.IO) {
        cancelled.set(false)
        val model = resolveModel()
        val target = modelFile(model)
        val part = partFile(model)
        if (target.exists() && target.length() == model.size) {
            return@withContext finish(model, target)
        }
        try {
            var existing = if (part.exists()) part.length() else 0L
            if (existing >= model.size) {
                part.delete()
                existing = 0L
            }
            _status.value = ModelStatus.Downloading(existing, model.size)

            val builder = Request.Builder().url(model.url).get()
            if (existing > 0L) builder.header("Range", "bytes=$existing-")
            var total = model.size

            client.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) error("服务器返回 HTTP ${response.code}")
                val body = response.body ?: error("下载内容为空")
                val resuming = response.code == 206 && existing > 0L
                if (!resuming) existing = 0L
                val contentLength = body.contentLength()
                if (contentLength > 0L) total = existing + contentLength

                RandomAccessFile(part, "rw").use { raf ->
                    if (!resuming) raf.setLength(0L)
                    raf.seek(existing)
                    var received = existing
                    body.byteStream().use { input ->
                        val buffer = ByteArray(128 * 1024)
                        var lastEmit = 0L
                        while (true) {
                            if (cancelled.get()) throw CancelledException()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            raf.write(buffer, 0, read)
                            received += read
                            if (received - lastEmit > 256 * 1024 || received == total) {
                                lastEmit = received
                                _status.value = ModelStatus.Downloading(received, total)
                            }
                        }
                    }
                }
            }

            if (cancelled.get()) throw CancelledException()
            _status.value = ModelStatus.Verifying
            if (part.length() != model.size) {
                error("文件大小不对（${part.length()} / ${model.size} 字节）")
            }
            if (!sha256(part).equals(model.sha256, ignoreCase = true)) {
                error("校验失败，请重试")
            }
            target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            finish(model, target)
        } catch (c: CancelledException) {
            runCatching { part.delete() }
            _status.value = ModelStatus.Absent
            ModelStatus.Absent
        } catch (t: Throwable) {
            val message = t.message?.takeIf { it.isNotBlank() } ?: "下载失败，请检查网络"
            // 半截文件留着，下次续传。
            _status.value = ModelStatus.Failed(message)
            ModelStatus.Failed(message)
        }
    }

    private fun finish(model: MatteModel, file: File): ModelStatus {
        cachedModel = model
        val ready = ModelStatus.Ready(model, file)
        _status.value = ready
        return ready
    }

    fun cancel() {
        cancelled.set(true)
    }

    /** 删除本地模型，省回二十多兆空间。 */
    fun delete() {
        cancel()
        runCatching { modelFile(cachedModel ?: FALLBACK).delete() }
        runCatching { partFile(cachedModel ?: FALLBACK).delete() }
        _status.value = ModelStatus.Absent
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(256 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private class CancelledException : RuntimeException("cancelled")

    companion object {
        private const val HOST = "http://101.201.51.220"
        private const val MANIFEST_PATH = "/models/models.json"

        /** 清单拿不到时的兜底条目，和服务端 `/models/models.json` 保持一致。 */
        private val FALLBACK = MatteModel(
            id = "modnet-portrait",
            name = "人像抠图（高清）",
            fileName = "hivision_modnet.onnx",
            size = 25_888_609L,
            sha256 = "7e0cb9a2a841b426dd0daf1a788ec398dab059bc039041d62b15636c0783bc56",
            url = HOST + "/models/hivision_modnet.onnx",
            inputSize = 512
        )

        @Volatile
        private var instance: MatteModelStore? = null

        fun get(context: Context): MatteModelStore =
            instance ?: synchronized(this) {
                instance ?: MatteModelStore(context.applicationContext).also { instance = it }
            }
    }
}
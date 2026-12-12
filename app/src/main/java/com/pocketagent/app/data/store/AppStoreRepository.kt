package com.pocketagent.app.data.store

import android.content.Context
import com.pocketagent.app.data.update.AppUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** 云端应用商店里的一个可安装包。 */
data class StoreApp(
    val id: String,
    val name: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Int,
    val apkUrl: String,
    val size: Long,
    val sha256: String,
    val icon: String,
    val category: String,
    val notes: List<String>
)

/**
 * 应用商店：从更新服务器拉清单、下载 APK、交给系统安装。
 *
 * 清单地址 `http://101.201.51.220/app/store.json`，由服务器上的
 * `/srv/pocketagent/bin/gen-store.py` 扫描 APK 目录生成，新增安装包不用改 App。
 */
object AppStoreRepository {
    private const val HOST = "http://101.201.51.220"
    private const val INDEX_URL = "$HOST/app/store.json"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.MINUTES)
        .build()

    suspend fun fetch(): Result<List<StoreApp>> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(INDEX_URL)
                .cacheControl(okhttp3.CacheControl.Builder().noCache().build())
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("服务器返回 HTTP ${response.code}")
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) error("商店清单为空")
                val root = JSONObject(body)
                val array = root.optJSONArray("apps") ?: JSONArray()
                (0 until array.length()).mapNotNull { index ->
                    val item = array.optJSONObject(index) ?: return@mapNotNull null
                    val id = item.optString("id").ifBlank { item.optString("name") }
                    val apkUrl = item.optString("apkUrl")
                    if (id.isBlank() || apkUrl.isBlank()) return@mapNotNull null
                    val notes = when (val raw = item.opt("notes")) {
                        is JSONArray -> (0 until raw.length()).mapNotNull { i ->
                            raw.optString(i).takeIf { it.isNotBlank() }
                        }
                        is String -> raw.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
                        else -> emptyList()
                    }
                    StoreApp(
                        id = id,
                        name = item.optString("name", id),
                        packageName = item.optString("packageName"),
                        versionName = item.optString("versionName", item.optInt("versionCode").toString()),
                        versionCode = item.optInt("versionCode", 0),
                        apkUrl = apkUrl,
                        size = item.optLong("size", 0L),
                        sha256 = item.optString("sha256"),
                        icon = item.optString("icon").ifBlank { "📦" },
                        category = item.optString("category"),
                        notes = notes
                    )
                }
            }
        }
    }

    /** 已安装版本号；没装过返回 null。 */
    fun installedVersionCode(context: Context, packageName: String): Int? {
        if (packageName.isBlank()) return null
        return runCatching {
            val info = if (android.os.Build.VERSION.SDK_INT >= 33) {
                context.packageManager.getPackageInfo(
                    packageName,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            @Suppress("DEPRECATION")
            if (android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode.toInt()
            else info.versionCode
        }.getOrNull()
    }

    fun cacheDir(context: Context): File =
        File(context.cacheDir, "store").apply { mkdirs() }

    /** 本机已下载好的安装包（校验过大小），没有则返回 null。 */
    fun cachedApk(context: Context, app: StoreApp): File? {
        val file = File(cacheDir(context), "${app.id}-${app.versionCode}.apk")
        if (!file.exists() || file.length() <= 0) return null
        if (app.size > 0 && file.length() != app.size) return null
        return file
    }

    suspend fun download(
        context: Context,
        app: StoreApp,
        onProgress: (Float?) -> Unit = {}
    ): File = withContext(Dispatchers.IO) {
        cachedApk(context, app)?.let {
            onProgress(1f)
            return@withContext it
        }
        val dir = cacheDir(context)
        dir.listFiles()?.forEach { old ->
            if (old.isFile && old.name.startsWith("${app.id}-") && old.extension == "apk") old.delete()
        }
        val target = File(dir, "${app.id}-${app.versionCode}.apk")
        val part = File(dir, "${target.name}.part")
        if (part.exists()) part.delete()

        val url = when {
            app.apkUrl.startsWith("http://") || app.apkUrl.startsWith("https://") -> app.apkUrl
            app.apkUrl.startsWith("/") -> "$HOST${app.apkUrl}"
            else -> "$HOST/app/${app.apkUrl}"
        }
        val request = Request.Builder().url(url).build()
        downloadClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("下载失败（HTTP ${response.code}）")
            val body = response.body ?: error("下载内容为空")
            val total = body.contentLength().takeIf { it > 0 } ?: app.size
            var downloaded = 0L
            var lastPercent = -1
            body.byteStream().use { input ->
                FileOutputStream(part).buffered().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0) {
                            val percent = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent / 100f)
                            }
                        }
                    }
                }
            }
            if (total > 0 && downloaded != total) error("下载不完整，请重试")
            if (app.sha256.isNotBlank() && !sha256(part).equals(app.sha256, ignoreCase = true)) {
                part.delete()
                error("安装包校验失败，请重试")
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            onProgress(1f)
            target
        }
    }

    fun canInstall(context: Context): Boolean = AppUpdater.canInstall(context)

    fun openInstallSettings(context: Context) {
        runCatching { context.startActivity(AppUpdater.installSettingsIntent(context)) }
    }

    fun install(context: Context, file: File) {
        AppUpdater.install(context, file)
    }

    /** 打开已安装的应用；失败返回 false。 */
    fun launch(context: Context, packageName: String): Boolean {
        if (packageName.isBlank()) return false
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return false
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

/** 把字节数格式化成 12.3 MB 这类人类可读文本。 */
fun formatApkSize(bytes: Long): String {
    if (bytes <= 0) return "未知大小"
    val mb = bytes / 1024.0 / 1024.0
    return if (mb >= 1) String.format("%.1f MB", mb)
    else String.format("%.0f KB", bytes / 1024.0)
}
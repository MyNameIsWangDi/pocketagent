package com.pocketagent.app.agent.tools

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale

/**
 * 本地文件工具：
 * 支持把文本或 Base64 文件保存到手机本地（Download/PocketAgent 目录，Android 10+ 无需额外权限），
 * 并支持列出、读取、删除和用系统应用打开已保存的文件。
 */
class SaveFileTool(private val context: Context) : AgentTool {

    override val name = "save_file"
    override val description =
        "保存文件到手机本地，并支持查看、读取、打开或删除已保存的本地文件。\n" +
            "- action=save（默认）：将 content 保存为 filename（如 report.md / notes.txt / data.json / export.csv / image.png）。\n" +
            "  Android 10+ 会自动保存到系统「Download/PocketAgent」目录（在手机文件管理可直接看到），" +
            "也可用 scope=\"private\" 仅存应用私有目录；encoding=\"base64\" 可保存二进制文件。\n" +
            "- action=list：列出本地已保存的文件清单\n" +
            "- action=read：读取指定文本文件内容\n" +
            "- action=open：调用系统文件查看器打开已保存的文件\n" +
            "- action=delete：删除指定文件"

    override val category = ToolCategory.UTILITY

    override val parametersSchema: JsonObject = schemaObject(required = emptyList()) {
        putJsonObject("action") {
            put("type", "string")
            put("enum", buildJsonArray {
                listOf("save", "list", "read", "open", "delete").forEach { add(JsonPrimitive(it)) }
            })
            put("description", "操作类型，默认 save")
        }
        putJsonObject("filename") {
            put("type", "string")
            put("description", "文件名（含扩展名，如 summary.md、清单.txt、data.json）")
        }
        putJsonObject("content") {
            put("type", "string")
            put("description", "要写入的文本内容或 Base64 数据（save 时使用）")
        }
        putJsonObject("folder") {
            put("type", "string")
            put("description", "可选子文件夹名（默认直接存在 PocketAgent 目录下）")
        }
        putJsonObject("encoding") {
            put("type", "string")
            put("enum", buildJsonArray {
                listOf("utf8", "base64").forEach { add(JsonPrimitive(it)) }
            })
            put("description", "内容编码：utf8（默认文本）或 base64（二进制文件）")
        }
        putJsonObject("append") {
            put("type", "boolean")
            put("description", "true=追加到现有同名文本文件末尾，默认 false（覆盖）")
        }
        putJsonObject("scope") {
            put("type", "string")
            put("enum", buildJsonArray {
                listOf("downloads", "private").forEach { add(JsonPrimitive(it)) }
            })
            put("description", "保存位置：downloads（系统下载/PocketAgent 目录，默认）或 private（应用私有目录）")
        }
        putJsonObject("mime_type") {
            put("type", "string")
            put("description", "可选 MIME 类型（默认根据扩展名自动推断）")
        }
    }

    override suspend fun execute(args: JsonObject): String = withContext(Dispatchers.IO) {
        val action = args.stringArg("action")?.trim()?.lowercase()
            ?.takeIf { it.isNotBlank() } ?: "save"
        when (action) {
            "save" -> saveFile(args)
            "list" -> listFiles(args)
            "read" -> readFile(args)
            "open" -> openFile(args)
            "delete" -> deleteFile(args)
            else -> "未知 action: $action，支持 save / list / read / open / delete"
        }
    }

    private fun saveFile(args: JsonObject): String {
        val rawName = args.stringArg("filename")?.trim().orEmpty()
        val content = args.stringArg("content")
            ?: return "错误：缺少 content 参数"
        val encoding = args.stringArg("encoding")?.trim()?.lowercase() ?: "utf8"
        val append = args.boolArg("append") == true
        val scope = args.stringArg("scope")?.trim()?.lowercase() ?: "downloads"
        val subFolder = sanitizeSubFolder(args.stringArg("folder"))

        val safeName = sanitizeFilename(rawName).ifBlank {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA).format(Date())
            "pocket_$stamp.txt"
        }
        val mime = args.stringArg("mime_type")?.trim()?.takeIf { it.isNotBlank() }
            ?: inferMimeType(safeName)

        val bytes = try {
            if (encoding == "base64") {
                val cleanB64 = content.substringAfter("base64,", content).trim()
                Base64.getDecoder().decode(cleanB64)
            } else {
                content.toByteArray(Charsets.UTF_8)
            }
        } catch (e: Exception) {
            return "错误：内容解码失败（${e.message}）"
        }

        // 同时保留应用目录副本并优先写入系统 Download/PocketAgent（Q+ 无需申请存储权限）
        val privateDir = resolvePrivateDir(subFolder)
        val privateFile = File(privateDir, safeName)
        runCatching {
            if (append && encoding != "base64" && privateFile.exists()) {
                privateFile.appendText(content, Charsets.UTF_8)
            } else {
                privateFile.writeBytes(bytes)
            }
        }

        if (scope == "private") {
            return "✅ 已保存到应用私有目录：\n文件名：$safeName\n大小：${formatSize(privateFile.length())}\n路径：${privateFile.absolutePath}"
        }

        val finalBytes = if (append && encoding != "base64" && privateFile.exists()) {
            privateFile.readBytes()
        } else {
            bytes
        }

        return saveToDownloads(safeName, subFolder, mime, finalBytes, privateFile)
    }

    private fun saveToDownloads(
        filename: String,
        subFolder: String?,
        mimeType: String,
        bytes: ByteArray,
        privateBackup: File
    ): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val relDir = buildString {
                append(Environment.DIRECTORY_DOWNLOADS).append("/PocketAgent")
                if (!subFolder.isNullOrBlank()) append("/").append(subFolder)
            }
            val resolver = context.contentResolver
            // 同名文件存在时先移除旧条目，避免生成 "foo (1).txt"
            runCatching {
                val selection = "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?"
                resolver.query(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.MediaColumns._ID),
                    selection,
                    arrayOf(filename, "$relDir/"),
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val id = cursor.getLong(0)
                        resolver.delete(
                            Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id.toString()),
                            null,
                            null
                        )
                    }
                }
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relDir)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val uriResult = runCatching {
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("MediaStore 返回空 URI")
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                    out.flush()
                } ?: throw IllegalStateException("无法打开文件输出流")
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            }

            return uriResult.fold(
                onSuccess = { uri ->
                    "✅ 已保存到手机下载目录：\n" +
                        "文件名：$filename\n" +
                        "目录：$relDir/$filename\n" +
                        "大小：${formatSize(bytes.size.toLong())}\n" +
                        "URI：$uri\n" +
                        "备份路径：${privateBackup.absolutePath}"
                },
                onFailure = { err ->
                    "✅ 已保存到应用文档目录（系统下载目录写入受限：${err.message}）：\n" +
                        "文件名：$filename\n大小：${formatSize(bytes.size.toLong())}\n路径：${privateBackup.absolutePath}"
                }
            )
        }

        // Android 9 及以下兼容路径
        @Suppress("DEPRECATION")
        val legacyDownloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val targetDir = File(legacyDownloads, buildString {
            append("PocketAgent")
            if (!subFolder.isNullOrBlank()) append(File.separator).append(subFolder)
        })
        return runCatching {
            if (!targetDir.exists()) targetDir.mkdirs()
            val outFile = File(targetDir, filename)
            outFile.writeBytes(bytes)
            "✅ 已保存到本地：\n文件名：$filename\n大小：${formatSize(bytes.size.toLong())}\n路径：${outFile.absolutePath}"
        }.getOrElse {
            "✅ 已保存到应用目录：\n文件名：$filename\n大小：${formatSize(privateBackup.length())}\n路径：${privateBackup.absolutePath}"
        }
    }

    private fun listFiles(args: JsonObject): String {
        val subFolder = sanitizeSubFolder(args.stringArg("folder"))
        val dir = resolvePrivateDir(subFolder)
        val files = dir.listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() }.orEmpty()
        if (files.isEmpty()) {
            return "本地尚未通过 save_file 保存任何文件。"
        }
        val fmt = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA)
        return buildString {
            append("已保存文件（共 ${files.size} 个，位置：Download/PocketAgent 与应用目录）：\n")
            files.take(30).forEach { f ->
                append("- ${f.name}（${formatSize(f.length())} · ${fmt.format(Date(f.lastModified()))}）\n")
            }
        }.trimEnd()
    }

    private fun readFile(args: JsonObject): String {
        val filename = sanitizeFilename(args.stringArg("filename").orEmpty())
        if (filename.isBlank()) return "错误：缺少 filename 参数"
        val subFolder = sanitizeSubFolder(args.stringArg("folder"))
        val file = File(resolvePrivateDir(subFolder), filename)
        if (!file.exists()) return "未找到文件：$filename（请先用 save_file(action=\"list\") 查看文件名）"
        return runCatching {
            val text = file.readText(Charsets.UTF_8)
            if (text.length > 10_000) {
                text.take(10_000) + "\n\n（文件共 ${text.length} 字符，已截断展示前 10000 字符）"
            } else {
                text
            }
        }.getOrElse { "读取失败：${it.message}" }
    }

    private fun openFile(args: JsonObject): String {
        val filename = sanitizeFilename(args.stringArg("filename").orEmpty())
        if (filename.isBlank()) return "错误：缺少 filename 参数"
        val subFolder = sanitizeSubFolder(args.stringArg("folder"))
        val mime = inferMimeType(filename)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val relDir = buildString {
                append(Environment.DIRECTORY_DOWNLOADS).append("/PocketAgent")
                if (!subFolder.isNullOrBlank()) append("/").append(subFolder)
                append("/")
            }
            val resolver = context.contentResolver
            val foundUri = runCatching {
                resolver.query(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.MediaColumns._ID),
                    "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?",
                    arrayOf(filename, relDir),
                    null
                )?.use { c ->
                    if (c.moveToFirst()) {
                        Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, c.getLong(0).toString())
                    } else null
                }
            }.getOrNull()

            if (foundUri != null) {
                return runCatching {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(foundUri, mime)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(
                        Intent.createChooser(intent, "打开 $filename").apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                    "已调起系统应用打开：$filename"
                }.getOrElse { "打开失败（可能没有对应应用）：${it.message}" }
            }
        }
        return "未找到可打开的系统下载文件：$filename（请先保存该文件到 downloads 目录）"
    }

    private fun deleteFile(args: JsonObject): String {
        val filename = sanitizeFilename(args.stringArg("filename").orEmpty())
        if (filename.isBlank()) return "错误：缺少 filename 参数"
        val subFolder = sanitizeSubFolder(args.stringArg("folder"))
        val privateFile = File(resolvePrivateDir(subFolder), filename)
        val deletedPrivate = privateFile.exists() && privateFile.delete()
        var deletedPublic = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val relDir = buildString {
                append(Environment.DIRECTORY_DOWNLOADS).append("/PocketAgent")
                if (!subFolder.isNullOrBlank()) append("/").append(subFolder)
                append("/")
            }
            runCatching {
                val count = context.contentResolver.delete(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?",
                    arrayOf(filename, relDir)
                )
                deletedPublic = count > 0
            }
        }
        return if (deletedPrivate || deletedPublic) {
            "已删除文件：$filename"
        } else {
            "未找到文件：$filename"
        }
    }

    private fun resolvePrivateDir(subFolder: String?): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
        val dir = File(base, buildString {
            append("PocketAgent")
            if (!subFolder.isNullOrBlank()) append(File.separator).append(subFolder)
        })
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    companion object {
        fun sanitizeFilename(raw: String): String =
            raw.trim()
                .replace("..", "")
                .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
                .trim('.', ' ', '_')
                .take(120)

        fun sanitizeSubFolder(raw: String?): String? =
            raw?.trim()
                ?.replace("..", "")
                ?.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
                ?.trim('.', ' ', '_', '/')
                ?.takeIf { it.isNotBlank() }
                ?.take(48)

        fun inferMimeType(filename: String): String {
            val ext = filename.substringAfterLast('.', "").lowercase()
            return when (ext) {
                "md", "markdown" -> "text/markdown"
                "txt", "log" -> "text/plain"
                "json" -> "application/json"
                "csv" -> "text/csv"
                "html", "htm" -> "text/html"
                "xml" -> "application/xml"
                "pdf" -> "application/pdf"
                "png" -> "image/png"
                "jpg", "jpeg" -> "image/jpeg"
                "webp" -> "image/webp"
                "wav" -> "audio/wav"
                "mp3" -> "audio/mpeg"
                "mp4" -> "video/mp4"
                else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
            }
        }

        private fun formatSize(bytes: Long): String = when {
            bytes < 1024 -> "${bytes}B"
            bytes < 1024 * 1024 -> "${"%.1f".format(bytes / 1024.0)}KB"
            else -> "${"%.2f".format(bytes / (1024.0 * 1024.0))}MB"
        }
    }
}

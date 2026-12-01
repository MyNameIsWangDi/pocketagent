package com.pocketagent.app.agent.tools

import com.pocketagent.app.data.repository.AgentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

class GetCurrentTimeTool : AgentTool {
    override val name = "get_current_time"
    override val description = "获取手机当前的日期、星期、精确时间和时区信息。"
    override val category = ToolCategory.UTILITY
    override val parametersSchema: JsonObject = schemaObject() {}

    override suspend fun execute(args: JsonObject): String {
        val now = Date()
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss EEEE", Locale.CHINA)
        val tz = TimeZone.getDefault()
        return "当前时间: ${fmt.format(now)} (时区: ${tz.id})"
    }
}

class CalculateTool : AgentTool {
    override val name = "calculate"
    override val description = "精确计算数学表达式，支持 + - * / % ^ 括号以及 sqrt, abs, sin, cos, ln, round, pi, e。"
    override val category = ToolCategory.UTILITY
    override val parametersSchema: JsonObject = schemaObject(required = listOf("expression")) {
        putJsonObject("expression") {
            put("type", "string")
            put("description", "要计算的数学表达式，例如 (125 * 8) / 4 + sqrt(16)")
        }
    }

    override suspend fun execute(args: JsonObject): String {
        val expr = args.stringArg("expression")?.trim().orEmpty()
        if (expr.isEmpty()) return "错误: 缺少 expression 参数"
        return runCatching {
            val res = MathEvaluator.evaluate(expr)
            "$expr = ${MathEvaluator.formatResult(res)}"
        }.getOrElse { "计算失败: ${it.message}" }
    }
}

class WebFetchTool(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) : AgentTool {
    override val name = "web_fetch"
    override val description = "抓取指定 HTTP/HTTPS 网页的正文文本内容。"
    override val category = ToolCategory.UTILITY
    override val parametersSchema: JsonObject = schemaObject(required = listOf("url")) {
        putJsonObject("url") {
            put("type", "string")
            put("description", "完整网页地址，例如 https://example.com")
        }
    }

    override suspend fun execute(args: JsonObject): String = withContext(Dispatchers.IO) {
        val url = args.stringArg("url")?.trim().orEmpty()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return@withContext "错误: url 必须以 http:// 或 https:// 开头"
        }
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) PocketAgent/1.0")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@use "抓取失败: HTTP ${resp.code} ${resp.message}"
                }
                val raw = resp.body?.string().orEmpty()
                val text = stripHtmlToText(raw)
                if (text.isBlank()) "网页内容为空或需要客户端 JS 渲染"
                else text.take(MAX_CHARS)
            }
        }.getOrElse { "抓取异常: ${it.message}" }
    }

    companion object {
        private const val MAX_CHARS = 6000

        fun stripHtmlToText(html: String): String {
            return html
                .replace(Regex("<script[^>]*>[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("<style[^>]*>[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("<[^>]+>"), " ")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace(Regex("\\s+"), " ")
                .trim()
        }
    }
}

class WebSearchTool(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) : AgentTool {
    override val name = "web_search"
    override val description = "使用搜索引擎检索互联网实时信息并返回标题、链接和摘要。"
    override val category = ToolCategory.UTILITY
    override val parametersSchema: JsonObject = schemaObject(required = listOf("query")) {
        putJsonObject("query") {
            put("type", "string")
            put("description", "搜索关键词")
        }
    }

    override suspend fun execute(args: JsonObject): String = withContext(Dispatchers.IO) {
        val query = args.stringArg("query")?.trim().orEmpty()
        if (query.isEmpty()) return@withContext "错误: 缺少 query 参数"
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://cn.bing.com/search?q=$encoded"
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@use "搜索请求失败: HTTP ${resp.code}"
                }
                val html = resp.body?.string().orEmpty()
                val results = parseBingResults(html)
                if (results.isEmpty()) {
                    val fallback = WebFetchTool.stripHtmlToText(html).take(2000)
                    "未解析到结构化搜索结果，页面摘要:\n$fallback"
                } else {
                    results.joinToString("\n\n")
                }
            }
        }.getOrElse { "搜索网络异常: ${it.message}" }
    }

    private fun parseBingResults(html: String): List<String> {
        val blockRegex = Regex("<li class=\"b_algo\"[\\s\\S]*?</li>", RegexOption.IGNORE_CASE)
        val linkRegex = Regex("<h2[^>]*>\\s*<a[^>]*href=\"([^\"]+)\"[^>]*>([\\s\\S]*?)</a>", RegexOption.IGNORE_CASE)
        val snippetRegex = Regex("<p[^>]*>([\\s\\S]*?)</p>", RegexOption.IGNORE_CASE)
        return blockRegex.findAll(html)
            .take(6)
            .mapIndexedNotNull { idx, match ->
                val block = match.value
                val linkMatch = linkRegex.find(block) ?: return@mapIndexedNotNull null
                val href = linkMatch.groupValues[1]
                val title = WebFetchTool.stripHtmlToText(linkMatch.groupValues[2])
                val snippet = snippetRegex.find(block)?.groupValues?.get(1)
                    ?.let { WebFetchTool.stripHtmlToText(it) }
                    .orEmpty()
                "${idx + 1}. $title\n链接: $href\n摘要: ${snippet.ifBlank { "无摘要" }}"
            }
            .toList()
    }
}

class NotesManageTool(
    private val repository: AgentRepository
) : AgentTool {
    override val name = "notes_manage"
    override val description = "读取、搜索、新增或删除用户的本地备忘录笔记。"
    override val category = ToolCategory.UTILITY
    override val parametersSchema: JsonObject = schemaObject(required = listOf("action")) {
        putJsonObject("action") {
            put("type", "string")
            put("enum", buildJsonArray {
                add(JsonPrimitive("list"))
                add(JsonPrimitive("search"))
                add(JsonPrimitive("add"))
                add(JsonPrimitive("delete"))
            })
            put("description", "操作类型: list(查看全部), search(关键词搜索), add(新增), delete(按id删除)")
        }
        putJsonObject("title") {
            put("type", "string")
            put("description", "笔记标题 (add 时使用)")
        }
        putJsonObject("content") {
            put("type", "string")
            put("description", "笔记内容 (add 时使用)")
        }
        putJsonObject("query") {
            put("type", "string")
            put("description", "搜索关键词 (search 时使用)")
        }
        putJsonObject("id") {
            put("type", "integer")
            put("description", "笔记 ID (delete 时使用)")
        }
    }

    override suspend fun execute(args: JsonObject): String {
        return when (args.stringArg("action")?.lowercase()) {
            "list" -> {
                val notes = repository.getNotes()
                if (notes.isEmpty()) "本地备忘录为空。"
                else notes.joinToString("\n") { "[#${it.id}] ${it.title}: ${it.content}" }
            }
            "search" -> {
                val q = args.stringArg("query").orEmpty()
                val notes = repository.searchNotes(q)
                if (notes.isEmpty()) "未找到包含 \"$q\" 的备忘录。"
                else notes.joinToString("\n") { "[#${it.id}] ${it.title}: ${it.content}" }
            }
            "add" -> {
                val title = args.stringArg("title")?.ifBlank { "未命名备忘" } ?: "未命名备忘"
                val content = args.stringArg("content").orEmpty()
                if (content.isBlank()) return "错误: add 操作需要提供 content"
                val id = repository.saveNote(title, content)
                "已保存备忘录 [#$id] $title"
            }
            "delete" -> {
                val id = args.intArg("id")?.toLong() ?: return "错误: delete 操作需要提供 id"
                repository.deleteNote(id)
                "已删除备忘录 #$id"
            }
            else -> "不支持的 action，可选: list, search, add, delete"
        }
    }
}

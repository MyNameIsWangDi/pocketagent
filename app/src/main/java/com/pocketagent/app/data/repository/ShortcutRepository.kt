package com.pocketagent.app.data.repository

import com.pocketagent.app.data.local.AppDatabase
import com.pocketagent.app.data.local.AppShortcutEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.Locale

/** 一步操作。 */
data class ShortcutStep(val tool: String, val args: Map<String, String>)

/**
 * App 操作捷径仓库（探索-记忆-复用）。
 */
class ShortcutRepository(private val db: AppDatabase) {

    private val dao = db.appShortcutDao()
    private val json = Json { ignoreUnknownKeys = true }

    fun observeAll(): Flow<List<AppShortcutEntity>> = dao.observeAll()

    suspend fun getAll(): List<AppShortcutEntity> = dao.getAll()

    /** 归一化意图，用于模糊匹配同一类需求。 */
    fun normalizeIntent(query: String): String {
        val cleaned = query
            .lowercase(Locale.getDefault())
            .replace(Regex("[\\s\\p{Punct}，。！？、；：\"'（）《》【】]+"), "")
        // 去掉常见客套词，保留动作与对象
        val stopWords = listOf(
            "帮我", "请", "麻烦", "一下", "我想", "我要", "能不能", "可以", "给我",
            "打开", "进入", "去看看", "看看"
        )
        var result = cleaned
        stopWords.forEach { result = result.replace(it, "") }
        return result.take(40)
    }

    /** 查找可能匹配的捷径。 */
    suspend fun findMatch(query: String, appName: String? = null): AppShortcutEntity? {
        val intent = normalizeIntent(query)
        if (intent.isBlank()) return null

        dao.findByIntent(intent)?.let { return it }

        // 前缀/包含匹配
        val candidates = if (!appName.isNullOrBlank()) dao.findByApp(appName) else dao.getAll()
        return candidates.firstOrNull { c ->
            c.intent.contains(intent) || intent.contains(c.intent)
        }
    }

    /** 记录一条成功捷径（同意图覆盖并累加次数）。 */
    suspend fun remember(
        query: String,
        appName: String,
        steps: List<ShortcutStep>
    ): Long {
        val intent = normalizeIntent(query)
        if (intent.isBlank() || steps.isEmpty()) return -1

        val existing = dao.findByIntent(intent)
        val payload = buildJsonArray {
            steps.forEach { s ->
                add(buildJsonObject {
                    put("tool", s.tool)
                    put("args", buildJsonObject {
                        s.args.forEach { (k, v) -> put(k, v) }
                    })
                })
            }
        }

        return dao.upsert(
            AppShortcutEntity(
                id = existing?.id ?: 0,
                intent = intent,
                sampleQuery = query.take(120),
                appName = appName,
                stepsJson = payload.toString(),
                successCount = (existing?.successCount ?: 0) + 1,
                lastUsedAt = System.currentTimeMillis(),
                createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )
        )
    }

    suspend fun bumpUsage(id: Long) = dao.bumpUsage(id)

    suspend fun delete(id: Long) = dao.deleteById(id)

    suspend fun clearAll() = dao.clearAll()

    /** 解析捷径的操作序列。 */
    fun stepsOf(shortcut: AppShortcutEntity): List<ShortcutStep> =
        runCatching {
            (json.parseToJsonElement(shortcut.stepsJson) as? JsonArray)?.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val tool = (obj["tool"] as? JsonPrimitive)?.content ?: return@mapNotNull null
                val args = (obj["args"] as? JsonObject)?.mapValues { (_, v) ->
                    (v as? JsonPrimitive)?.content.orEmpty()
                }.orEmpty()
                ShortcutStep(tool, args)
            }.orEmpty()
        }.getOrDefault(emptyList())

    /** 生成给模型看的捷径提示文本。 */
    fun describe(shortcut: AppShortcutEntity): String {
        val steps = stepsOf(shortcut)
        return buildString {
            append("「${shortcut.sampleQuery}」")
            if (shortcut.appName.isNotBlank()) append("（${shortcut.appName}）")
            append(" 已成功 ${shortcut.successCount} 次，操作序列：")
            append(steps.joinToString(" → ") { it.tool })
        }
    }
}

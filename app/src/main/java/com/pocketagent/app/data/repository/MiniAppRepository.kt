package com.pocketagent.app.data.repository

import com.pocketagent.app.data.local.AppDatabase
import com.pocketagent.app.data.local.MiniAppEntity
import com.pocketagent.app.data.local.MiniAppKvEntity
import com.pocketagent.app.data.local.MiniAppStateEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

class MiniAppRepository(private val db: AppDatabase) {

    private val dao = db.miniAppDao()
    private val json = Json { ignoreUnknownKeys = true }

    fun observeApps(): Flow<List<MiniAppEntity>> = dao.observeAll()

    suspend fun getApps(): List<MiniAppEntity> = dao.getAll()

    suspend fun getApp(id: Long): MiniAppEntity? = dao.getById(id)

    suspend fun findByName(name: String): MiniAppEntity? = dao.findByName(name)

    suspend fun findByBuiltInKey(key: String): MiniAppEntity? = dao.findByBuiltInKey(key)

    /**
     * 播种内置小程序：首次安装时插入；已存在的只在代码变化时更新代码，
     * **保留用户数据（state / kv）与最近使用记录**。
     * 内置小程序的代码由系统维护，AI 无法修改。
     */
    suspend fun ensureBuiltInApps(): Int {
        var inserted = 0
        com.pocketagent.app.data.script.BuiltInMiniApps.all.forEach { spec ->
            val existing = dao.findByBuiltInKey(spec.key)
            if (existing == null) {
                dao.insert(
                    MiniAppEntity(
                        name = spec.name,
                        emoji = spec.emoji,
                        description = spec.description,
                        code = spec.code,
                        mode = "native",
                        enabled = true,
                        builtIn = true,
                        builtInKey = spec.key
                    )
                )
                inserted += 1
            } else {
                // 代码升级：内容变了才写回（保留 state / kv / lastUsedAt）
                val changed = existing.code != spec.code ||
                    existing.name != spec.name ||
                    existing.description != spec.description ||
                    existing.emoji != spec.emoji ||
                    !existing.builtIn
                if (changed) {
                    dao.update(
                        existing.copy(
                            name = spec.name,
                            emoji = spec.emoji,
                            description = spec.description,
                            code = spec.code,
                            mode = "native",
                            builtIn = true,
                            builtInKey = spec.key,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            }
        }
        return inserted
    }

    suspend fun saveApp(
        id: Long = 0,
        name: String,
        emoji: String = "🧩",
        description: String = "",
        code: String,
        permissions: String = "",
        mode: String = "native"
    ): Long {
        val existing = if (id > 0) dao.getById(id) else dao.findByName(name)
        // 内置小程序不允许改代码，直接返回原有 id（调用方应提前拦截并提示）
        if (existing != null && existing.builtIn) return existing.id
        return dao.insert(
            MiniAppEntity(
                id = existing?.id ?: 0,
                name = name.trim(),
                emoji = emoji.ifBlank { "🧩" },
                description = description.trim(),
                code = code,
                mode = mode,
                permissions = permissions,
                enabled = existing?.enabled ?: true,
                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                lastUsedAt = existing?.lastUsedAt ?: 0L
            )
        )
    }

    suspend fun deleteApp(id: Long) {
        dao.deleteById(id)
        dao.clearState(id)
        dao.clearKv(id)
    }

    // ---------------------------------------------------------------- 状态

    /** 按「最近使用」排序：用过的按时间倒序在前，没用过的按更新时间倒序在后。 */
    fun observeAppsByRecentUse(): Flow<List<MiniAppEntity>> =
        dao.observeAll().map { list ->
            list.sortedWith(
                compareByDescending<MiniAppEntity> { it.lastUsedAt > 0 }
                    .thenByDescending { it.lastUsedAt }
                    .thenByDescending { it.updatedAt }
            )
        }

    suspend fun markUsed(id: Long) {
        dao.markUsed(id, System.currentTimeMillis())
    }

    /** 原始状态 JSON（对象或数组），运行时直接交回脚本。 */
    suspend fun loadStateJson(appId: Long): String? = dao.getState(appId)?.stateJson

    suspend fun loadState(appId: Long): Map<String, String> {
        val raw = dao.getState(appId)?.stateJson ?: return emptyMap()
        return runCatching {
            (json.parseToJsonElement(raw) as? kotlinx.serialization.json.JsonObject)
                ?.mapValues { (_, v) ->
                    (v as? kotlinx.serialization.json.JsonPrimitive)?.content.orEmpty()
                }.orEmpty()
        }.getOrDefault(emptyMap())
    }

    suspend fun saveState(appId: Long, stateJson: String) {
        dao.saveState(
            MiniAppStateEntity(
                appId = appId,
                stateJson = stateJson,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    // ---------------------------------------------------------------- 本地 KV

    suspend fun loadKv(appId: Long): Map<String, String> =
        dao.getKv(appId).associate { it.key to it.value }

    // ---------------------------------------------------- 网页小程序数据备份
    //
    // 网页小程序的数据本体在 WebView 的 localStorage（按 appId 独立 origin）。
    // 但 WebView 数据可能被系统清理，所以页面每次写数据都会把整份快照
    // POST 给宿主，这里加密写到 kv 的一个固定 key 里；下次打开时回灌。

    private fun snapshotKey(appId: Long) = "web:snapshot:$appId"

    suspend fun loadWebSnapshot(appId: Long): String? =
        dao.getKv(appId).firstOrNull { it.key == snapshotKey(appId) }?.value?.takeIf { it.isNotBlank() }

    suspend fun saveWebSnapshot(appId: Long, json: String) {
        if (json.isBlank()) return
        dao.saveKv(
            MiniAppKvEntity(appId = appId, key = snapshotKey(appId), value = json)
        )
    }

    suspend fun saveKv(appId: Long, key: String, value: String) {
        dao.saveKv(
            MiniAppKvEntity(appId = appId, key = key, value = value)
        )
    }
}

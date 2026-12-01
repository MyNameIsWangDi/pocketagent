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

    suspend fun saveKv(appId: Long, key: String, value: String) {
        dao.saveKv(
            MiniAppKvEntity(appId = appId, key = key, value = value)
        )
    }
}

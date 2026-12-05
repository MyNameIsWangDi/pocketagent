package com.pocketagent.app.data.repository

import com.pocketagent.app.data.local.AppDatabase
import com.pocketagent.app.data.local.CustomToolEntity
import com.pocketagent.app.data.local.McpServerEntity
import kotlinx.coroutines.flow.Flow

class FeatureRepository(private val db: AppDatabase) {

    private val customToolDao = db.customToolDao()

    // ------------------------------------------------------------------ 自定义工具

    fun observeCustomTools(): Flow<List<CustomToolEntity>> = customToolDao.observeAll()

    suspend fun getCustomTools(): List<CustomToolEntity> = customToolDao.getEnabled()

    suspend fun getEnabledCustomTools(): List<CustomToolEntity> = customToolDao.getEnabled()

    suspend fun saveCustomTool(tool: CustomToolEntity): Long = customToolDao.insert(tool)

    suspend fun deleteCustomTool(id: Long) = customToolDao.deleteById(id)

    // ------------------------------------------------------------------ MCP

    private val mcpDao = db.mcpServerDao()

    fun observeMcpServers(): Flow<List<McpServerEntity>> = mcpDao.observeAll()

    suspend fun getMcpServers(): List<McpServerEntity> = mcpDao.getAll()

    suspend fun getEnabledMcpServers(): List<McpServerEntity> = mcpDao.getEnabled()

    suspend fun getMcpServer(id: Long): McpServerEntity? = mcpDao.getById(id)

    suspend fun findMcpByCatalogId(catalogId: String): McpServerEntity? = mcpDao.findByCatalogId(catalogId)

    suspend fun saveMcpServer(server: McpServerEntity): Long = mcpDao.insert(server)

    suspend fun deleteMcpServer(id: Long) {
        mcpDao.deleteById(id)
        db.mcpTokenDao().delete(id)
    }

    suspend fun getMcpToken(serverId: Long): com.pocketagent.app.data.local.McpOAuthTokenEntity? =
        db.mcpTokenDao().get(serverId)

    suspend fun saveMcpToken(token: com.pocketagent.app.data.local.McpOAuthTokenEntity) =
        db.mcpTokenDao().upsert(token)

    suspend fun clearMcpToken(serverId: Long) = db.mcpTokenDao().delete(serverId)
}

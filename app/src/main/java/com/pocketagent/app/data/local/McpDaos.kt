package com.pocketagent.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface McpServerDao {
    @Query("SELECT * FROM mcp_servers ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<McpServerEntity>>

    @Query("SELECT * FROM mcp_servers ORDER BY createdAt DESC")
    suspend fun getAll(): List<McpServerEntity>

    @Query("SELECT * FROM mcp_servers WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): McpServerEntity?

    @Query("SELECT * FROM mcp_servers WHERE enabled = 1")
    suspend fun getEnabled(): List<McpServerEntity>

    @Query("SELECT * FROM mcp_servers WHERE catalogId = :catalogId LIMIT 1")
    suspend fun findByCatalogId(catalogId: String): McpServerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(server: McpServerEntity): Long

    @Update
    suspend fun update(server: McpServerEntity)

    @Query("DELETE FROM mcp_servers WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface McpTokenDao {
    @Query("SELECT * FROM mcp_oauth_tokens WHERE serverId = :serverId LIMIT 1")
    suspend fun get(serverId: Long): McpOAuthTokenEntity?

    @Query("SELECT * FROM mcp_oauth_tokens")
    fun observeAll(): Flow<List<McpOAuthTokenEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(token: McpOAuthTokenEntity)

    @Query("DELETE FROM mcp_oauth_tokens WHERE serverId = :serverId")
    suspend fun delete(serverId: Long)
}

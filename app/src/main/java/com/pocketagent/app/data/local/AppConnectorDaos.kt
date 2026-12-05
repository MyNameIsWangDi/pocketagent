package com.pocketagent.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AppConnectorDao {
    @Query("SELECT * FROM app_connectors ORDER BY builtIn DESC, updatedAt DESC")
    fun observeAll(): Flow<List<AppConnectorEntity>>

    @Query("SELECT * FROM app_connectors ORDER BY builtIn DESC, updatedAt DESC")
    suspend fun getAll(): List<AppConnectorEntity>

    @Query("SELECT * FROM app_connectors WHERE enabled = 1")
    suspend fun getEnabled(): List<AppConnectorEntity>

    @Query("SELECT * FROM app_connectors WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AppConnectorEntity?

    @Query("SELECT * FROM app_connectors WHERE key = :key LIMIT 1")
    suspend fun findByKey(key: String): AppConnectorEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(connector: AppConnectorEntity): Long

    @Query("UPDATE app_connectors SET lastConnectedAt = :at, updatedAt = :at WHERE id = :id")
    suspend fun markConnected(id: Long, at: Long)

    @Query("DELETE FROM app_connectors WHERE id = :id")
    suspend fun deleteById(id: Long)

    // ------------------------------------------------ 令牌
    @Query("SELECT * FROM app_connector_tokens WHERE connectorId = :id LIMIT 1")
    suspend fun getToken(id: Long): AppConnectorTokenEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveToken(token: AppConnectorTokenEntity)

    @Query("DELETE FROM app_connector_tokens WHERE connectorId = :id")
    suspend fun clearToken(id: Long)
}

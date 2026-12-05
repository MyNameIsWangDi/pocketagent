package com.pocketagent.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AgentHookDao {
    @Query("SELECT * FROM agent_hooks ORDER BY priority ASC, id ASC")
    fun observeAll(): Flow<List<AgentHookEntity>>

    @Query("SELECT * FROM agent_hooks WHERE enabled = 1 ORDER BY priority ASC, id ASC")
    suspend fun getEnabled(): List<AgentHookEntity>

    @Query(
        "SELECT * FROM agent_hooks WHERE enabled = 1 AND event = :event " +
            "AND (roleId = 0 OR roleId = :roleId) ORDER BY priority ASC, id ASC"
    )
    suspend fun getForEvent(event: String, roleId: Long): List<AgentHookEntity>

    @Query("SELECT * FROM agent_hooks WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AgentHookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(hook: AgentHookEntity): Long

    @Update
    suspend fun update(hook: AgentHookEntity)

    @Query("DELETE FROM agent_hooks WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE agent_hooks SET enabled = :enabled, updatedAt = :at WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean, at: Long)

    @Query("SELECT COUNT(*) FROM agent_hooks")
    suspend fun count(): Int
}

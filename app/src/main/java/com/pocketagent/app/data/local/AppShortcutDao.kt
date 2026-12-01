package com.pocketagent.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AppShortcutDao {
    @Query("SELECT * FROM app_shortcuts ORDER BY successCount DESC, lastUsedAt DESC")
    fun observeAll(): Flow<List<AppShortcutEntity>>

    @Query("SELECT * FROM app_shortcuts ORDER BY successCount DESC, lastUsedAt DESC")
    suspend fun getAll(): List<AppShortcutEntity>

    @Query("SELECT * FROM app_shortcuts WHERE intent = :intent LIMIT 1")
    suspend fun findByIntent(intent: String): AppShortcutEntity?

    @Query("SELECT * FROM app_shortcuts WHERE appName LIKE '%' || :appName || '%' ORDER BY successCount DESC")
    suspend fun findByApp(appName: String): List<AppShortcutEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(shortcut: AppShortcutEntity): Long

    @Query("UPDATE app_shortcuts SET successCount = successCount + 1, lastUsedAt = :now WHERE id = :id")
    suspend fun bumpUsage(id: Long, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM app_shortcuts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM app_shortcuts")
    suspend fun clearAll()
}

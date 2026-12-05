package com.pocketagent.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MiniAppDao {
    @Query("SELECT * FROM mini_apps ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<MiniAppEntity>>

    @Query("SELECT * FROM mini_apps ORDER BY updatedAt DESC")
    suspend fun getAll(): List<MiniAppEntity>

    @Query("SELECT * FROM mini_apps WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): MiniAppEntity?

    /** 打开小程序时记一次使用时间，用于网格卡片的「最近使用」排序。 */
    @Query("UPDATE mini_apps SET lastUsedAt = :at WHERE id = :id")
    suspend fun markUsed(id: Long, at: Long)

    @Query("SELECT * FROM mini_apps WHERE name = :name LIMIT 1")
    suspend fun findByName(name: String): MiniAppEntity?

    @Query("SELECT * FROM mini_apps WHERE builtInKey = :key LIMIT 1")
    suspend fun findByBuiltInKey(key: String): MiniAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(app: MiniAppEntity): Long

    @Update
    suspend fun update(app: MiniAppEntity)

    @Query("DELETE FROM mini_apps WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM mini_app_state WHERE appId = :appId LIMIT 1")
    suspend fun getState(appId: Long): MiniAppStateEntity?

    /** 小程序本地 KV（跨次运行保留，脚本通过 kv.set/get 访问）。 */
    @Query("SELECT * FROM mini_app_kv WHERE appId = :appId")
    suspend fun getKv(appId: Long): List<MiniAppKvEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveKv(entry: MiniAppKvEntity)

    @Query("DELETE FROM mini_app_kv WHERE appId = :appId")
    suspend fun clearKv(appId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveState(state: MiniAppStateEntity)

    @Query("DELETE FROM mini_app_state WHERE appId = :appId")
    suspend fun clearState(appId: Long)
}

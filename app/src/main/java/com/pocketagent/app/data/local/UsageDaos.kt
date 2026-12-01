package com.pocketagent.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UsageDao {
    @Query("SELECT * FROM usage_records ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 200): Flow<List<UsageRecordEntity>>

    @Query("SELECT * FROM usage_records WHERE createdAt >= :from ORDER BY createdAt ASC")
    suspend fun getSince(from: Long): List<UsageRecordEntity>

    @Query("SELECT * FROM usage_records ORDER BY createdAt DESC")
    suspend fun getAll(): List<UsageRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: UsageRecordEntity): Long

    @Query("DELETE FROM usage_records")
    suspend fun clearAll()

    @Query("SELECT COALESCE(SUM(totalTokens), 0) FROM usage_records")
    suspend fun totalTokensAll(): Long
}

@Dao
interface QuotaDao {
    @Query("SELECT * FROM quota_settings")
    fun observeAll(): Flow<List<QuotaSettingEntity>>

    @Query("SELECT * FROM quota_settings WHERE profileId = :profileId LIMIT 1")
    suspend fun get(profileId: Long): QuotaSettingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(setting: QuotaSettingEntity)

    @Query("DELETE FROM quota_settings WHERE profileId = :profileId")
    suspend fun delete(profileId: Long)
}

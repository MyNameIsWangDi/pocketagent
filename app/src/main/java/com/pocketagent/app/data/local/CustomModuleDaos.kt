package com.pocketagent.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomModuleDao {
    @Query("SELECT * FROM custom_modules ORDER BY builtIn DESC, createdAt ASC")
    fun observeModules(): Flow<List<CustomModuleEntity>>

    @Query("SELECT * FROM custom_modules ORDER BY builtIn DESC, createdAt ASC")
    suspend fun getModules(): List<CustomModuleEntity>

    @Query("SELECT * FROM custom_modules WHERE id = :id LIMIT 1")
    suspend fun getModule(id: Long): CustomModuleEntity?

    @Query("SELECT * FROM custom_modules WHERE name = :name LIMIT 1")
    suspend fun findByName(name: String): CustomModuleEntity?

    @Query("SELECT * FROM custom_modules WHERE enabled = 1 ORDER BY builtIn DESC, createdAt ASC")
    suspend fun getEnabledModules(): List<CustomModuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertModule(module: CustomModuleEntity): Long

    @Update
    suspend fun updateModule(module: CustomModuleEntity)

    @Query("DELETE FROM custom_modules WHERE id = :id")
    suspend fun deleteModule(id: Long)

    @Query("SELECT * FROM custom_module_records WHERE moduleId = :moduleId ORDER BY occurredAt DESC, id DESC")
    fun observeRecords(moduleId: Long): Flow<List<CustomModuleRecordEntity>>

    @Query("SELECT * FROM custom_module_records WHERE moduleId = :moduleId ORDER BY occurredAt DESC, id DESC")
    suspend fun getRecords(moduleId: Long): List<CustomModuleRecordEntity>

    @Query("SELECT * FROM custom_module_records WHERE moduleId = :moduleId AND occurredAt >= :from ORDER BY occurredAt DESC")
    suspend fun getRecordsSince(moduleId: Long, from: Long): List<CustomModuleRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: CustomModuleRecordEntity): Long

    @Query("DELETE FROM custom_module_records WHERE id = :id")
    suspend fun deleteRecord(id: Long)

    @Query("DELETE FROM custom_module_records WHERE moduleId = :moduleId")
    suspend fun clearRecords(moduleId: Long)
}

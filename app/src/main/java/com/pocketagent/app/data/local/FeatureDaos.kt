package com.pocketagent.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LedgerDao {
    @Query("SELECT * FROM ledger_entries ORDER BY occurredAt DESC, id DESC")
    fun observeAll(): Flow<List<LedgerEntryEntity>>

    @Query("SELECT * FROM ledger_entries ORDER BY occurredAt DESC, id DESC")
    suspend fun getAll(): List<LedgerEntryEntity>

    @Query("SELECT * FROM ledger_entries WHERE occurredAt >= :from AND occurredAt < :to ORDER BY occurredAt DESC")
    suspend fun getBetween(from: Long, to: Long): List<LedgerEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: LedgerEntryEntity): Long

    @Update
    suspend fun update(entry: LedgerEntryEntity)

    @Query("DELETE FROM ledger_entries WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface CustomToolDao {
    @Query("SELECT * FROM custom_tools ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CustomToolEntity>>

    @Query("SELECT * FROM custom_tools WHERE enabled = 1 ORDER BY createdAt DESC")
    suspend fun getEnabled(): List<CustomToolEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tool: CustomToolEntity): Long

    @Update
    suspend fun update(tool: CustomToolEntity)

    @Query("DELETE FROM custom_tools WHERE id = :id")
    suspend fun deleteById(id: Long)
}

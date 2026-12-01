package com.pocketagent.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ApiProfileDao {
    @Query("SELECT * FROM api_profiles ORDER BY isDefault DESC, createdAt DESC")
    fun observeAll(): Flow<List<ApiProfileEntity>>

    @Query("SELECT * FROM api_profiles ORDER BY isDefault DESC, createdAt DESC")
    suspend fun getAll(): List<ApiProfileEntity>

    @Query("SELECT * FROM api_profiles WHERE id = :id")
    suspend fun getById(id: Long): ApiProfileEntity?

    @Query("SELECT * FROM api_profiles WHERE isDefault = 1 LIMIT 1")
    suspend fun getDefault(): ApiProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: ApiProfileEntity): Long

    @Update
    suspend fun update(profile: ApiProfileEntity)

    @Query("UPDATE api_profiles SET isDefault = 0")
    suspend fun clearDefault()

    @Query("UPDATE api_profiles SET isDefault = 1 WHERE id = :id")
    suspend fun setDefault(id: Long)

    @Query("DELETE FROM api_profiles WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface AgentRoleDao {
    @Query("SELECT * FROM agent_roles ORDER BY isBuiltIn DESC, id ASC")
    fun observeAll(): Flow<List<AgentRoleEntity>>

    @Query("SELECT * FROM agent_roles ORDER BY isBuiltIn DESC, id ASC")
    suspend fun getAll(): List<AgentRoleEntity>

    @Query("SELECT * FROM agent_roles WHERE id = :id")
    suspend fun getById(id: Long): AgentRoleEntity?

    @Query("SELECT COUNT(*) FROM agent_roles")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(role: AgentRoleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(roles: List<AgentRoleEntity>)

    @Update
    suspend fun update(role: AgentRoleEntity)

    @Delete
    suspend fun delete(role: AgentRoleEntity)
}

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversations ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAll(): Flow<List<ConversationEntity>>

    @Query("UPDATE conversations SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("SELECT * FROM conversations WHERE id = :id")
    fun observeById(id: Long): Flow<ConversationEntity?>

    @Query("SELECT * FROM conversations WHERE id = :id")
    suspend fun getById(id: Long): ConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(conversation: ConversationEntity): Long

    @Update
    suspend fun update(conversation: ConversationEntity)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY createdAt ASC, id ASC")
    fun observeByConversation(conversationId: Long): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY createdAt ASC, id ASC")
    suspend fun getByConversation(conversationId: Long): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: MessageEntity): Long

    @Update
    suspend fun update(message: MessageEntity)

    @Query("UPDATE messages SET isActive = 0 WHERE variantGroupId = :groupId")
    suspend fun deactivateGroup(groupId: Long)

    @Query("UPDATE messages SET isActive = 1 WHERE id = :id")
    suspend fun activateMessage(id: Long)

    @Query("SELECT * FROM messages WHERE variantGroupId = :groupId ORDER BY createdAt ASC, id ASC")
    suspend fun getVariants(groupId: Long): List<MessageEntity>

    @Query("SELECT COALESCE(MAX(id), 0) FROM messages WHERE variantGroupId = :groupId")
    suspend fun lastVariantId(groupId: Long): Long

    @Query("DELETE FROM messages WHERE conversationId = :conversationId")
    suspend fun deleteByConversation(conversationId: Long)

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY updatedAt DESC")
    suspend fun getAll(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE title LIKE '%' || :query || '%' OR content LIKE '%' || :query || '%' ORDER BY updatedAt DESC")
    suspend fun search(query: String): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: NoteEntity): Long

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteById(id: Long)
}

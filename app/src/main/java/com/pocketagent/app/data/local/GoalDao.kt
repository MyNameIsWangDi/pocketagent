package com.pocketagent.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals ORDER BY CASE status WHEN 'active' THEN 0 WHEN 'paused' THEN 1 WHEN 'done' THEN 2 ELSE 3 END, updatedAt DESC")
    fun observeAll(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): GoalEntity?

    @Query("SELECT * FROM goals WHERE title = :title LIMIT 1")
    suspend fun findByTitle(title: String): GoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(goal: GoalEntity): Long

    @Update
    suspend fun update(goal: GoalEntity)

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM goal_tasks WHERE goalId = :goalId")
    suspend fun deleteTasksByGoal(goalId: Long)

    @Transaction
    suspend fun deleteGoalAndTasks(goalId: Long) {
        deleteTasksByGoal(goalId)
        deleteById(goalId)
    }

    @Query("UPDATE goal_tasks SET done = 1, updatedAt = :at, completedAt = :at WHERE goalId = :goalId AND done = 0")
    suspend fun markAllTasksDone(goalId: Long, at: Long)

    @Query("UPDATE goals SET progress = :progress, updatedAt = :at WHERE id = :id")
    suspend fun setProgress(id: Long, progress: Int, at: Long)

    // ---------------------------------------------------------------- 任务

    @Query("SELECT * FROM goal_tasks ORDER BY done ASC, sortOrder ASC, id ASC")
    fun observeAllTasks(): Flow<List<GoalTaskEntity>>

    @Query("SELECT * FROM goal_tasks WHERE goalId = :goalId ORDER BY done ASC, sortOrder ASC, id ASC")
    fun observeTasksOf(goalId: Long): Flow<List<GoalTaskEntity>>

    @Query("SELECT * FROM goal_tasks WHERE planDate = :date ORDER BY done ASC, sortOrder ASC, id ASC")
    fun observeTasksOfDate(date: String): Flow<List<GoalTaskEntity>>

    @Query("SELECT * FROM goal_tasks WHERE id = :id LIMIT 1")
    suspend fun getTask(id: Long): GoalTaskEntity?

    @Query("SELECT * FROM goal_tasks WHERE goalId = :goalId")
    suspend fun getTasksOf(goalId: Long): List<GoalTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: GoalTaskEntity): Long

    @Update
    suspend fun updateTask(task: GoalTaskEntity)

    @Query("DELETE FROM goal_tasks WHERE id = :id")
    suspend fun deleteTask(id: Long)

    @Query("SELECT COUNT(*) FROM goal_tasks WHERE goalId = :goalId")
    suspend fun countTasks(goalId: Long): Int

    @Query("SELECT COUNT(*) FROM goal_tasks WHERE goalId = :goalId AND done = 1")
    suspend fun countDoneTasks(goalId: Long): Int
}

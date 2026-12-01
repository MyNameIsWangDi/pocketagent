package com.pocketagent.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TripPlanDao {
    @Query("SELECT * FROM trip_plans ORDER BY updatedAt DESC")
    fun observePlans(): Flow<List<TripPlanEntity>>

    @Query("SELECT * FROM trip_plans ORDER BY updatedAt DESC")
    suspend fun getPlans(): List<TripPlanEntity>

    @Query("SELECT * FROM trip_plans WHERE id = :id LIMIT 1")
    suspend fun getPlan(id: Long): TripPlanEntity?

    @Query("SELECT * FROM trip_plans WHERE title LIKE '%' || :query || '%' OR destination LIKE '%' || :query || '%' ORDER BY updatedAt DESC")
    suspend fun searchPlans(query: String): List<TripPlanEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlan(plan: TripPlanEntity): Long

    @Update
    suspend fun updatePlan(plan: TripPlanEntity)

    @Query("DELETE FROM trip_plans WHERE id = :id")
    suspend fun deletePlan(id: Long)

    @Query("SELECT * FROM trip_stops WHERE planId = :planId ORDER BY day ASC, sortOrder ASC, id ASC")
    fun observeStops(planId: Long): Flow<List<TripStopEntity>>

    @Query("SELECT * FROM trip_stops WHERE planId = :planId ORDER BY day ASC, sortOrder ASC, id ASC")
    suspend fun getStops(planId: Long): List<TripStopEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStop(stop: TripStopEntity): Long

    @Update
    suspend fun updateStop(stop: TripStopEntity)

    @Query("DELETE FROM trip_stops WHERE id = :id")
    suspend fun deleteStop(id: Long)

    @Query("DELETE FROM trip_stops WHERE planId = :planId")
    suspend fun clearStops(planId: Long)

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM trip_stops WHERE planId = :planId AND day = :day")
    suspend fun maxSortOrder(planId: Long, day: Int): Int
}

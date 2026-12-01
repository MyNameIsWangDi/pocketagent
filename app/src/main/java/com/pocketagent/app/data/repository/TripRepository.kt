package com.pocketagent.app.data.repository

import com.pocketagent.app.data.local.AppDatabase
import com.pocketagent.app.data.local.TripPlanEntity
import com.pocketagent.app.data.local.TripStopEntity
import kotlinx.coroutines.flow.Flow

/** 行程概览：日数、站点数、总时长与总花费。 */
data class TripSummary(
    val plan: TripPlanEntity,
    val stops: List<TripStopEntity>,
    val totalCost: Double = 0.0,
    val totalMinutes: Int = 0,
    val doneCount: Int = 0
) {
    val stopCount: Int get() = stops.size
    val budgetLeft: Double get() = plan.budget - totalCost
}

class TripRepository(private val db: AppDatabase) {

    private val planDao = db.tripPlanDao()

    fun observePlans(): Flow<List<TripPlanEntity>> = planDao.observePlans()

    fun observeStops(planId: Long): Flow<List<TripStopEntity>> = planDao.observeStops(planId)

    suspend fun getPlans(): List<TripPlanEntity> = planDao.getPlans()

    suspend fun getPlan(id: Long): TripPlanEntity? = planDao.getPlan(id)

    suspend fun searchPlans(query: String): List<TripPlanEntity> = planDao.searchPlans(query)

    suspend fun createPlan(
        title: String,
        destination: String = "",
        startDate: String = "",
        days: Int = 1,
        budget: Double = 0.0,
        note: String = ""
    ): Long = planDao.insertPlan(
        TripPlanEntity(
            title = title.trim().ifBlank { "未命名行程" },
            destination = destination.trim(),
            startDate = startDate,
            days = days.coerceAtLeast(1),
            budget = budget.coerceAtLeast(0.0),
            note = note
        )
    )

    suspend fun updatePlan(plan: TripPlanEntity) =
        planDao.updatePlan(plan.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deletePlan(id: Long) = planDao.deletePlan(id)

    suspend fun addStop(
        planId: Long,
        title: String,
        type: String = "sight",
        address: String = "",
        day: Int = 1,
        startTime: String = "09:00",
        stayMinutes: Int = 90,
        cost: Double = 0.0,
        note: String = ""
    ): Long {
        val order = planDao.maxSortOrder(planId, day) + 1
        val id = planDao.insertStop(
            TripStopEntity(
                planId = planId,
                title = title.trim().ifBlank { "未命名地点" },
                type = normalizeType(type),
                address = address.trim(),
                day = day.coerceAtLeast(1),
                startTime = normalizeTime(startTime),
                stayMinutes = stayMinutes.coerceAtLeast(0),
                cost = cost.coerceAtLeast(0.0),
                note = note,
                sortOrder = order
            )
        )
        touch(planId)
        return id
    }

    /** 批量添加（AI 一次性生成整条行程时使用）。 */
    suspend fun addStops(planId: Long, stops: List<TripStopDraft>): Int {
        var count = 0
        stops.forEach { draft ->
            addStop(
                planId = planId,
                title = draft.title,
                type = draft.type,
                address = draft.address,
                day = draft.day,
                startTime = draft.startTime,
                stayMinutes = draft.stayMinutes,
                cost = draft.cost,
                note = draft.note
            )
            count++
        }
        return count
    }

    suspend fun updateStop(stop: TripStopEntity) {
        planDao.updateStop(stop)
        touch(stop.planId)
    }

    suspend fun toggleStopDone(stopId: Long) {
        val all = planDao.getPlans()
        // 简单实现：按 id 查找所属计划后更新
        all.forEach { plan ->
            val stop = planDao.getStops(plan.id).firstOrNull { it.id == stopId }
            if (stop != null) {
                planDao.updateStop(stop.copy(done = !stop.done))
                touch(plan.id)
                return
            }
        }
    }

    suspend fun deleteStop(stopId: Long, planId: Long) {
        planDao.deleteStop(stopId)
        touch(planId)
    }

    suspend fun clearStops(planId: Long) {
        planDao.clearStops(planId)
        touch(planId)
    }

    suspend fun summary(planId: Long): TripSummary? {
        val plan = planDao.getPlan(planId) ?: return null
        val stops = planDao.getStops(planId)
        return TripSummary(
            plan = plan,
            stops = stops,
            totalCost = stops.sumOf { it.cost },
            totalMinutes = stops.sumOf { it.stayMinutes },
            doneCount = stops.count { it.done }
        )
    }

    private suspend fun touch(planId: Long) {
        planDao.getPlan(planId)?.let {
            planDao.updatePlan(it.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    private fun normalizeType(type: String): String = when (type.lowercase()) {
        "sight", "food", "hotel", "transport", "shopping", "other" -> type.lowercase()
        else -> "sight"
    }

    private fun normalizeTime(time: String): String {
        val match = Regex("^(\\d{1,2}):(\\d{2})$").find(time.trim()) ?: return "09:00"
        val h = match.groupValues[1].toIntOrNull() ?: 9
        val m = match.groupValues[2].toIntOrNull() ?: 0
        return "%02d:%02d".format(h.coerceIn(0, 23), m.coerceIn(0, 59))
    }
}

data class TripStopDraft(
    val title: String,
    val type: String = "sight",
    val address: String = "",
    val day: Int = 1,
    val startTime: String = "09:00",
    val stayMinutes: Int = 90,
    val cost: Double = 0.0,
    val note: String = ""
)

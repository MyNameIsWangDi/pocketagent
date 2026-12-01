package com.pocketagent.app.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

class TripSummaryTest {

    @Test
    fun `budget left is positive when under budget`() {
        val plan = com.pocketagent.app.data.local.TripPlanEntity(
            id = 1,
            title = "京都",
            days = 3,
            budget = 8000.0
        )
        val summary = TripSummary(plan = plan, stops = emptyList(), totalCost = 5000.0)
        assertEquals(3000.0, summary.budgetLeft, 1e-9)
    }

    @Test
    fun `budget left goes negative when over budget`() {
        val plan = com.pocketagent.app.data.local.TripPlanEntity(
            id = 2,
            title = "东京",
            days = 2,
            budget = 3000.0
        )
        val summary = TripSummary(plan = plan, stops = emptyList(), totalCost = 4200.0)
        assertEquals(-1200.0, summary.budgetLeft, 1e-9)
    }

    @Test
    fun `stop count reflects list size`() {
        val plan = com.pocketagent.app.data.local.TripPlanEntity(id = 3, title = "大阪", days = 1)
        val stops = listOf(
            com.pocketagent.app.data.local.TripStopEntity(
                id = 1, planId = 3, title = "心斋桥", day = 1
            ),
            com.pocketagent.app.data.local.TripStopEntity(
                id = 2, planId = 3, title = "道顿堀", day = 1
            )
        )
        val summary = TripSummary(plan = plan, stops = stops)
        assertEquals(2, summary.stopCount)
    }
}

package com.pocketagent.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** 旅行计划（一次行程）。 */
@Entity(tableName = "trip_plans")
data class TripPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val destination: String = "",
    /** 出发日期 yyyy-MM-dd，可空 */
    val startDate: String = "",
    val days: Int = 1,
    /** 总预算（元），0 表示未设置 */
    val budget: Double = 0.0,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 行程中的一个站点（景点/酒店/餐饮/交通…）。
 * 参照 lvyou 的 PlanStop：type + day + time + stayMinutes + costCents。
 */
@Entity(
    tableName = "trip_stops",
    foreignKeys = [
        ForeignKey(
            entity = TripPlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("planId")]
)
data class TripStopEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long,
    val title: String,
    /** sight 景点 / food 餐饮 / hotel 住宿 / transport 交通 / shopping 购物 / other 其他 */
    val type: String = "sight",
    val address: String = "",
    val day: Int = 1,
    /** HH:mm */
    val startTime: String = "09:00",
    val stayMinutes: Int = 90,
    /** 花费（元） */
    val cost: Double = 0.0,
    val note: String = "",
    val sortOrder: Int = 0,
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

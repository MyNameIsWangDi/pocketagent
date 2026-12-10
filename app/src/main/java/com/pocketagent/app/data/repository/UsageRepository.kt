package com.pocketagent.app.data.repository

import com.pocketagent.app.data.local.AppDatabase
import com.pocketagent.app.data.local.QuotaSettingEntity
import com.pocketagent.app.data.local.UsageRecordEntity
import com.pocketagent.app.data.model.AiFeature
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** 单根柱：某个时间桶的统计。 */
data class UsageBucket(
    val label: String,
    val startAt: Long,
    val promptTokens: Long,
    val completionTokens: Long
) {
    val totalTokens: Long get() = promptTokens + completionTokens
}

data class UsageOverview(
    val totalTokens: Long = 0,
    val promptTokens: Long = 0,
    val completionTokens: Long = 0,
    val requestCount: Int = 0,
    val todayTokens: Long = 0,
    val monthTokens: Long = 0,
    val todayRequests: Int = 0,
    val monthRequests: Int = 0,
    val hourlyToday: List<UsageBucket> = emptyList(),
    val daily7: List<UsageBucket> = emptyList(),
    val daily30: List<UsageBucket> = emptyList(),
    val modelBreakdown: List<Pair<String, Long>> = emptyList(),
    /** 功能位 → (中文名, token 数, 调用次数) */
    val featureBreakdown: List<Triple<String, Long, Int>> = emptyList()
)

class UsageRepository(private val db: AppDatabase) {

    private val usageDao = db.usageDao()
    private val quotaDao = db.quotaDao()

    fun observeRecent(limit: Int = 200): Flow<List<UsageRecordEntity>> =
        usageDao.observeRecent(limit)

    fun observeQuotas(): Flow<List<QuotaSettingEntity>> = quotaDao.observeAll()

    suspend fun record(record: UsageRecordEntity): Long = usageDao.insert(record)

    suspend fun clearAll() = usageDao.clearAll()

    suspend fun getQuota(profileId: Long): QuotaSettingEntity? = quotaDao.get(profileId)

    suspend fun saveQuota(setting: QuotaSettingEntity) = quotaDao.upsert(setting)

    suspend fun totalTokensAll(): Long = usageDao.totalTokensAll()

    /** 汇总统计（今日小时柱、近 7 天柱、模型占比）。 */
    suspend fun overview(now: Long = System.currentTimeMillis()): UsageOverview {
        val all = usageDao.getAll()
        if (all.isEmpty()) return UsageOverview()

        val todayStart = startOfDay(now)
        val monthStart = startOfMonth(now)

        val todayRecords = all.filter { it.createdAt >= todayStart }
        val monthRecords = all.filter { it.createdAt >= monthStart }

        // 今日 24 小时分桶
        val hourly = (0 until 24).map { hour ->
            val start = todayStart + hour * 3_600_000L
            val end = start + 3_600_000L
            val bucket = todayRecords.filter { it.createdAt in start until end }
            UsageBucket(
                label = if (hour % 3 == 0) "$hour" else "",
                startAt = start,
                promptTokens = bucket.sumOf { it.promptTokens.toLong() },
                completionTokens = bucket.sumOf { it.completionTokens.toLong() }
            )
        }

        // 近 7 天分桶
        val dayFmt = SimpleDateFormat("MM-dd", Locale.CHINA)
        val daily = (6 downTo 0).map { offset ->
            val dayStart = startOfDay(now - offset * 86_400_000L)
            val dayEnd = dayStart + 86_400_000L
            val bucket = all.filter { it.createdAt in dayStart until dayEnd }
            UsageBucket(
                label = dayFmt.format(Date(dayStart)),
                startAt = dayStart,
                promptTokens = bucket.sumOf { it.promptTokens.toLong() },
                completionTokens = bucket.sumOf { it.completionTokens.toLong() }
            )
        }

        val byModel = all.groupBy { it.modelName.ifBlank { "未知模型" } }
            .mapValues { (_, list) -> list.sumOf { it.totalTokens.toLong() } }
            .toList()
            .sortedByDescending { it.second }
            .take(5)

        // 近 30 天分桶：柱子多，标签只留每 5 天一个，避免挤在一起
        val monthly = (29 downTo 0).map { offset ->
            val dayStart = startOfDay(now - offset * 86_400_000L)
            val dayEnd = dayStart + 86_400_000L
            val bucket = all.filter { it.createdAt in dayStart until dayEnd }
            UsageBucket(
                label = if (offset % 5 == 0) dayFmt.format(Date(dayStart)) else "",
                startAt = dayStart,
                promptTokens = bucket.sumOf { it.promptTokens.toLong() },
                completionTokens = bucket.sumOf { it.completionTokens.toLong() }
            )
        }

        // 按功能位统计：这才是「哪里用了多少」的答案
        val byFeature = all.groupBy { it.feature }
            .map { (feature, list) ->
                val code = feature.ifBlank { "chat" }
                Triple(
                    AiFeature.labelOf(code),
                    list.sumOf { it.totalTokens.toLong() },
                    list.size
                )
            }
            .sortedByDescending { it.second }

        return UsageOverview(
            totalTokens = all.sumOf { it.totalTokens.toLong() },
            promptTokens = all.sumOf { it.promptTokens.toLong() },
            completionTokens = all.sumOf { it.completionTokens.toLong() },
            requestCount = all.size,
            todayTokens = todayRecords.sumOf { it.totalTokens.toLong() },
            monthTokens = monthRecords.sumOf { it.totalTokens.toLong() },
            todayRequests = todayRecords.size,
            monthRequests = monthRecords.size,
            hourlyToday = hourly,
            daily7 = daily,
            daily30 = monthly,
            modelBreakdown = byModel,
            featureBreakdown = byFeature
        )
    }

    private fun startOfDay(time: Long): Long = Calendar.getInstance().apply {
        timeInMillis = time
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun startOfMonth(time: Long): Long = Calendar.getInstance().apply {
        timeInMillis = time
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

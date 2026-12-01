package com.pocketagent.app.data.repository

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.CalendarContract
import com.pocketagent.app.data.local.AppDatabase
import com.pocketagent.app.data.local.ReminderEntity
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

/**
 * 提醒 / 闹钟 / 系统日历。
 * - 闹钟用 AlarmManager 精确调度，触发时由 ReminderReceiver 发出通知
 * - 日程可一键写入系统日历（CalendarContract）
 */
class ReminderRepository(
    private val db: AppDatabase,
    private val context: Context
) {
    private val dao = db.reminderDao()

    fun observeAll(): Flow<List<ReminderEntity>> = dao.observeAll()

    suspend fun getAll(): List<ReminderEntity> = dao.getAll()

    suspend fun getEnabled(): List<ReminderEntity> = dao.getEnabled()

    suspend fun getById(id: Long): ReminderEntity? = dao.getById(id)

    suspend fun create(
        title: String,
        triggerAt: Long,
        note: String = "",
        kind: String = "alarm",
        repeatRule: String = "none"
    ): Long {
        val id = dao.insert(
            ReminderEntity(
                title = title.trim().ifBlank { "提醒" },
                note = note.trim(),
                triggerAt = triggerAt,
                kind = normalizeKind(kind),
                repeatRule = normalizeRepeat(repeatRule)
            )
        )
        dao.getById(id)?.let { scheduleAlarm(it) }
        return id
    }

    suspend fun update(reminder: ReminderEntity) {
        dao.update(reminder)
        if (reminder.enabled) scheduleAlarm(reminder) else cancelAlarm(reminder)
    }

    suspend fun delete(id: Long) {
        dao.getById(id)?.let { cancelAlarm(it) }
        dao.deleteById(id)
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) {
        dao.setEnabled(id, enabled)
        dao.getById(id)?.let { if (enabled) scheduleAlarm(it) else cancelAlarm(it) }
    }

    /** 把提醒写入系统日历（无日历权限时返回失败原因）。 */
    suspend fun addToSystemCalendar(reminder: ReminderEntity): Result<Long> = runCatching {
        val end = reminder.triggerAt + 30 * 60 * 1000L
        val uri: Uri = CalendarContract.Events.CONTENT_URI
        val values = android.content.ContentValues().apply {
            put(CalendarContract.Events.TITLE, reminder.title)
            put(CalendarContract.Events.DESCRIPTION, reminder.note)
            put(CalendarContract.Events.DTSTART, reminder.triggerAt)
            put(CalendarContract.Events.DTEND, end)
            put(CalendarContract.Events.CALENDAR_ID, 1)
            put(CalendarContract.Events.EVENT_TIMEZONE, java.util.TimeZone.getDefault().id)
        }
        val inserted = context.contentResolver.insert(uri, values)
            ?: throw IllegalStateException("写入日历失败，可能缺少日历权限")
        dao.update(reminder.copy(addedToCalendar = true))
        inserted.lastPathSegment?.toLongOrNull() ?: 0L
    }

    /** 用系统时钟界面创建闹钟（无需权限，交给系统自带闹钟应用）。 */
    fun launchSystemAlarm(reminder: ReminderEntity): Boolean = runCatching {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hourOf(reminder.triggerAt))
            putExtra(AlarmClock.EXTRA_MINUTES, minuteOf(reminder.triggerAt))
            putExtra(AlarmClock.EXTRA_MESSAGE, reminder.title)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    private fun scheduleAlarm(reminder: ReminderEntity) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = pendingIntent(reminder)
        val trigger = nextOccurrence(reminder)

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.set(AlarmManager.RTC_WAKEUP, trigger, pending)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
            }
        }
    }

    private fun cancelAlarm(reminder: ReminderEntity) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching { am.cancel(pendingIntent(reminder)) }
    }

    private fun pendingIntent(reminder: ReminderEntity): PendingIntent {
        val intent = Intent(context, com.pocketagent.app.reminder.ReminderReceiver::class.java).apply {
            putExtra(EXTRA_ID, reminder.id)
            putExtra(EXTRA_TITLE, reminder.title)
            putExtra(EXTRA_NOTE, reminder.note)
        }
        return PendingIntent.getBroadcast(
            context,
            reminder.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** 计算下一次触发时间（支持每日/每周/每月重复）。 */
    fun nextOccurrence(
        reminder: ReminderEntity,
        now: Long = System.currentTimeMillis()
    ): Long {
        if (reminder.triggerAt > now) return reminder.triggerAt
        val cal = Calendar.getInstance().apply { timeInMillis = reminder.triggerAt }
        var guard = 0
        while (cal.timeInMillis <= now && guard++ < 500) {
            when (reminder.repeatRule) {
                "daily" -> cal.add(Calendar.DAY_OF_YEAR, 1)
                "weekly" -> cal.add(Calendar.WEEK_OF_YEAR, 1)
                "monthly" -> cal.add(Calendar.MONTH, 1)
                else -> return reminder.triggerAt
            }
        }
        return cal.timeInMillis
    }

    private fun normalizeKind(kind: String): String = when (kind.lowercase()) {
        "alarm", "calendar", "todo" -> kind.lowercase()
        else -> "alarm"
    }

    private fun normalizeRepeat(rule: String): String = when (rule.lowercase()) {
        "daily", "weekly", "monthly" -> rule.lowercase()
        else -> "none"
    }

    private fun hourOf(ts: Long): Int =
        Calendar.getInstance().apply { timeInMillis = ts }.get(Calendar.HOUR_OF_DAY)

    private fun minuteOf(ts: Long): Int =
        Calendar.getInstance().apply { timeInMillis = ts }.get(Calendar.MINUTE)

    companion object {
        const val EXTRA_ID = "reminder_id"
        const val EXTRA_TITLE = "reminder_title"
        const val EXTRA_NOTE = "reminder_note"
    }
}

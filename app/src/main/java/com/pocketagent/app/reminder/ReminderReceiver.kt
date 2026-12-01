package com.pocketagent.app.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.pocketagent.app.MainActivity
import com.pocketagent.app.PocketAgentApp
import com.pocketagent.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** 闹钟到点触发：发通知并（若为重复提醒）安排下一次。 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra("reminder_id", 0L)
        val title = intent.getStringExtra("reminder_title") ?: "提醒"
        val note = intent.getStringExtra("reminder_note").orEmpty()

        ensureChannel(context)

        val open = PendingIntent.getActivity(
            context,
            id.toInt(),
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(note.ifBlank { "点击查看" })
            .setStyle(NotificationCompat.BigTextStyle().bigText(note.ifBlank { title }))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()

        runCatching {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(id.toInt().coerceAtLeast(1), notification)
        }

        // 重复提醒：安排下一次
        val app = context.applicationContext as? PocketAgentApp ?: return
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val reminder = app.reminderRepository.getById(id) ?: return@launch
                if (!reminder.enabled) return@launch
                if (reminder.repeatRule != "none") {
                    app.reminderRepository.update(reminder)
                }
            }
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "提醒与闹钟", NotificationManager.IMPORTANCE_HIGH)
                )
            }
        }
    }

    companion object {
        private const val CHANNEL_ID = "pocket_agent_reminder"
    }
}

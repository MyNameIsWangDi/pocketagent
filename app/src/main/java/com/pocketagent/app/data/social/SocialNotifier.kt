package com.pocketagent.app.data.social

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/** 新消息的本地通知 + 角标数据（未读数由会话列表汇总）。 */
class SocialNotifier(private val context: Context) {

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "社交消息", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "好友消息与群聊提醒"
            }
        )
    }

    fun notifyUnread(total: Int, preview: String) {
        if (total <= 0) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel()

        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val pending = launch?.let {
            PendingIntent.getActivity(
                context,
                0,
                it.apply { addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP) },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle("$total 条新消息")
            .setContentText(preview.ifBlank { "打开看看谁找你" })
            .setAutoCancel(true)
            .setNumber(total)
            .apply { pending?.let { setContentIntent(it) } }
            .build()

        runCatching {
            androidx.core.app.NotificationManagerCompat.from(context).notify(NOTIFY_ID, notification)
        }
    }

    fun clear() {
        runCatching {
            androidx.core.app.NotificationManagerCompat.from(context).cancel(NOTIFY_ID)
        }
    }

    private companion object {
        const val CHANNEL_ID = "pocket_social_messages"
        const val NOTIFY_ID = 4201
    }
}

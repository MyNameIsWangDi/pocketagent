package com.pocketagent.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pocketagent.app.PocketAgentApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** 开机后重新注册所有提醒闹钟（AlarmManager 在重启后会丢失）。 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as? PocketAgentApp ?: return
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                app.reminderRepository.getEnabled().forEach { reminder ->
                    runCatching { app.reminderRepository.update(reminder) }
                }
            }
        }
    }
}

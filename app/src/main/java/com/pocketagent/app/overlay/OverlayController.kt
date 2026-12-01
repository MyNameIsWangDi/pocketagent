package com.pocketagent.app.overlay

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

/**
 * 悬浮窗入口：权限检查 + 服务的启停。
 */
object OverlayController {

    fun canDrawOverlays(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context)
        } else {
            true
        }

    fun start(context: Context) {
        if (!canDrawOverlays(context)) return
        val intent = Intent(context, AgentOverlayService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    fun stop(context: Context) {
        context.stopService(Intent(context, AgentOverlayService::class.java))
    }
}

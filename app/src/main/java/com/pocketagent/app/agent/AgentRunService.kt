package com.pocketagent.app.agent

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.pocketagent.app.MainActivity
import com.pocketagent.app.PocketAgentApp
import com.pocketagent.app.R

/**
 * 前台服务：在 Agent 生成期间保活进程并持有唤醒锁。
 * 用户退到桌面或锁屏时，生成仍会继续，回来后直接看到已完成结果。
 */
class AgentRunService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null
    /** 定时续期唤醒锁，避免 15 分钟到期后 CPU 休眠导致请求被挂断。 */
    private var renewHandler: android.os.Handler? = null
    private var renewRunnable: Runnable? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        acquireWakeLock()
        startWakeLockRenewal()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            // 进程被杀重建时内存中的 AgentRunner 任务已清空：先履行前台约定再自停，避免僵尸唤醒锁
            startForeground(NOTIFICATION_ID, buildNotification())
            val runner = (application as? PocketAgentApp)?.agentRunner
            if (runner?.isAnyRunning() != true) {
                stopSelf()
                return START_NOT_STICKY
            }
            return START_NOT_STICKY
        }
        val action = intent.action
        if (action == ACTION_STOP) {
            val runner = (application as? PocketAgentApp)?.agentRunner
            val target = intent.getLongExtra(EXTRA_CONVERSATION_ID, 0L)
            if (target > 0L) runner?.cancel(target) else runner?.cancelAll()
            // 其他对话还在跑时不停服务
            if (runner?.isAnyRunning() != true) stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildNotification())
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopWakeLockRenewal()
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        super.onDestroy()
    }

    /**
     * 每 10 分钟重新获取一次唤醒锁。
     * 单次 acquire 上限 15 分钟，续期确保长任务不会被系统休眠打断。
     */
    private fun startWakeLockRenewal() {
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        renewHandler = handler
        val runnable = object : Runnable {
            override fun run() {
                runCatching {
                    wakeLock?.let {
                        if (it.isHeld) it.release()
                    }
                    acquireWakeLock()
                }
                handler.postDelayed(this, WAKE_LOCK_RENEW_MS)
            }
        }
        renewRunnable = runnable
        handler.postDelayed(runnable, WAKE_LOCK_RENEW_MS)
    }

    private fun stopWakeLockRenewal() {
        renewRunnable?.let { renewHandler?.removeCallbacks(it) }
        renewRunnable = null
        renewHandler = null
    }

    private fun acquireWakeLock() {
        runCatching {
            val lock = wakeLock ?: (getSystemService(Context.POWER_SERVICE) as PowerManager).newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "PocketAgent::AgentRun"
            ).apply {
                setReferenceCounted(false)
            }.also { wakeLock = it }
            lock.acquire(WAKE_LOCK_TIMEOUT_MS)
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "Agent 运行状态",
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        description = "在后台继续完成 Agent 任务"
                        setShowBadge(false)
                    }
                )
            }
        }
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, AgentRunService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("PocketAgent 正在为你处理")
            .setContentText("退到后台也会继续完成，完成后回来即可查看")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(open)
            .addAction(0, "停止", stop)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "pocket_agent_run"
        private const val NOTIFICATION_ID = 1002
        private const val WAKE_LOCK_TIMEOUT_MS = 15 * 60 * 1000L
        /** 续期间隔：略小于单次上限，确保不会出现空档。 */
        private const val WAKE_LOCK_RENEW_MS = 10 * 60 * 1000L
        private const val ACTION_STOP = "com.pocketagent.app.STOP_AGENT_RUN"
        private const val EXTRA_CONVERSATION_ID = "conversation_id"

        fun start(context: Context) {
            val intent = Intent(context, AgentRunService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            // 多对话并发时，仍有其他对话在运行则不关停前台服务
            val stillRunning = (context.applicationContext as? PocketAgentApp)
                ?.agentRunner?.isAnyRunning() == true
            if (!stillRunning) {
                context.stopService(Intent(context, AgentRunService::class.java))
            }
        }
    }
}

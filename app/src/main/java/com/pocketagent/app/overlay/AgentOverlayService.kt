package com.pocketagent.app.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Color as AColor
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.pocketagent.app.MainActivity
import com.pocketagent.app.R
import com.pocketagent.app.agent.ActionKind
import com.pocketagent.app.agent.AgentActionBus
import com.pocketagent.app.agent.AgentActionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Agent 悬浮窗：在任意应用之上实时显示 Agent 正在做什么，并允许一键中断。
 * 参考 droidrun-portal 的 floating overlay 交互（可拖拽、展开/收起、点击停止）。
 */
class AgentOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collectJob: Job? = null

    private var rootView: LinearLayout? = null
    private var ballView: LinearLayout? = null
    private var panelView: LinearLayout? = null
    private var stepsContainer: LinearLayout? = null
    private var titleView: TextView? = null
    private var statusDot: View? = null
    private var expanded = false
    private var lastState: AgentActionState = AgentActionState()
    /** 当前展示的对话 id，供「中断」按钮定位要停的任务。 */
    private var lastConversationId: Long = 0L

    private var layoutParams: WindowManager.LayoutParams? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        startForeground(NOTIFICATION_ID, buildNotification())
        createOverlay()
        collectJob = scope.launch {
            AgentActionBus.states.collectLatest { states ->
                // 悬浮窗只展示「最近在跑或最近完成」的那个对话
                val entry = states.entries
                    .filter { it.value.steps.isNotEmpty() }
                    .maxByOrNull { it.value.steps.lastOrNull()?.timestamp ?: 0L }
                val state = entry?.value ?: AgentActionState()
                lastConversationId = entry?.key ?: 0L
                lastState = state
                render(state)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY

    override fun onDestroy() {
        collectJob?.cancel()
        scope.cancel()
        rootView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        rootView = null
        super.onDestroy()
    }

    // ---------------------------------------------------------------- overlay

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun createOverlay() {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(12)
            y = dp(160)
        }
        layoutParams = params

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }

        ballView = buildBall()
        panelView = buildPanel()

        root.addView(ballView)
        root.addView(panelView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(6) })
        panelView?.visibility = View.GONE

        attachDragHandler(root)

        rootView = root
        val added = runCatching { windowManager.addView(root, params) }.isSuccess
        if (!added) {
            stopSelf()
            return
        }
        render(lastState)
    }

    private fun buildBall(): LinearLayout {
        val ball = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(9), dp(14), dp(9))
            background = roundedBackground(0xFF33408F.toInt(), radiusDp = 22, strokeColor = 0x33FFFFFF)
            elevation = dp(6).toFloat()
        }

        statusDot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF4FC08A.toInt())
            }
        }
        ball.addView(statusDot, LinearLayout.LayoutParams(dp(8), dp(8)))

        val label = TextView(this).apply {
            text = "Agent 待命"
            setTextColor(AColor.WHITE)
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            maxLines = 1
            setPadding(dp(8), 0, 0, 0)
        }
        titleView = label
        ball.addView(label)

        attachDragHandler(ball) {
            expanded = !expanded
            panelView?.visibility = if (expanded) View.VISIBLE else View.GONE
        }
        return ball
    }

    private fun buildPanel(): LinearLayout {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = roundedBackground(0xF7FFFFFF.toInt(), radiusDp = 18, strokeColor = 0x22465FE0)
            elevation = dp(8).toFloat()
            layoutParams = LinearLayout.LayoutParams(dp(250), LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val headerText = TextView(this).apply {
            text = "Agent 执行动作"
            setTextColor(0xFF1B1D2E.toInt())
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        header.addView(headerText, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val stop = TextView(this).apply {
            text = "中断"
            setTextColor(AColor.WHITE)
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = roundedBackground(0xFFFF6A4C.toInt(), radiusDp = 10)
            setOnClickListener { AgentActionBus.requestStop(lastConversationId) }
        }
        header.addView(stop)
        panel.addView(header)

        val divider = View(this).apply {
            setBackgroundColor(0xFFEEF0F8.toInt())
        }
        panel.addView(divider, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(1)
        ).apply { topMargin = dp(8); bottomMargin = dp(6) })

        stepsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        panel.addView(stepsContainer)
        return panel
    }

    private fun roundedBackground(color: Int, radiusDp: Int, strokeColor: Int = 0): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(color)
            if (strokeColor != 0) setStroke(dp(1), strokeColor)
        }

    private fun attachDragHandler(view: View, onClick: (() -> Unit)? = null) {
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        view.setOnTouchListener { _, event ->
            val params = layoutParams ?: return@setOnTouchListener false
            val targetRoot = rootView ?: view
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    onClick != null
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) moved = true
                    if (moved) {
                        params.x = startX + dx
                        params.y = startY + dy
                        runCatching { windowManager.updateViewLayout(targetRoot, params) }
                    }
                    moved
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        onClick?.invoke()
                        return@setOnTouchListener onClick != null
                    }
                    true
                }
                else -> false
            }
        }
    }

    // ---------------------------------------------------------------- render

    private fun render(state: AgentActionState) {
        val running = state.running
        titleView?.text = when {
            running -> state.current?.text?.take(18) ?: "Agent 执行中"
            state.steps.any { it.kind == ActionKind.ERROR } -> "Agent 出错"
            else -> "Agent 待命"
        }
        statusDot?.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(
                when {
                    running -> 0xFF4FC08A.toInt()
                    state.steps.any { it.kind == ActionKind.ERROR } -> 0xFFD64545.toInt()
                    else -> 0xFF9CA0BA.toInt()
                }
            )
        }

        val container = stepsContainer ?: return
        container.removeAllViews()
        val recent = state.steps.takeLast(6)
        if (recent.isEmpty()) {
            container.addView(TextView(this).apply {
                text = "暂无动作"
                setTextColor(0xFF9CA0BA.toInt())
                textSize = 11f
            })
            return
        }
        recent.forEach { step ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(4), 0, dp(4))
            }
            val dot = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(
                        when (step.kind) {
                            ActionKind.THINKING -> 0xFF4A5FE0.toInt()
                            ActionKind.GENERATING -> 0xFF5B6BE8.toInt()
                            ActionKind.TOOL -> 0xFF2E9C7E.toInt()
                            ActionKind.DONE -> 0xFF4FC08A.toInt()
                            ActionKind.ERROR -> 0xFFD64545.toInt()
                        }
                    )
                }
            }
            row.addView(dot, LinearLayout.LayoutParams(dp(6), dp(6)).apply {
                gravity = Gravity.CENTER_VERTICAL
                rightMargin = dp(8)
            })
            val text = TextView(this).apply {
                text = step.text
                setTextColor(0xFF1B1D2E.toInt())
                textSize = 11.5f
                maxLines = 2
            }
            row.addView(text, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            container.addView(row)
        }
    }

    // ---------------------------------------------------------- notification

    private fun buildNotification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "Agent 悬浮窗", NotificationManager.IMPORTANCE_LOW)
                )
            }
        }
        val pending = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("PocketAgent 正在值守")
            .setContentText("悬浮窗展示 Agent 实时动作，点按可展开")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(pending)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "pocket_agent_overlay"
        private const val NOTIFICATION_ID = 1001
    }
}

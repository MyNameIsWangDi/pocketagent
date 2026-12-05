package com.pocketagent.app.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color as AColor
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager

/**
 * 元素高亮层：在执行点击前把目标元素框出来给用户看（参考 UI-TARS 的 grounding 可视化）。
 * 独立于 Agent 悬浮窗，短暂显示后自动消失。
 */
object HighlightOverlay {

    private var view: HighlightView? = null
    private var params: WindowManager.LayoutParams? = null
    private var wm: WindowManager? = null
    private val handler = Handler(Looper.getMainLooper())

    private class HighlightView(context: Context) : View(context) {
        var rect: Rect? = null
        var label: String = ""
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = AColor.parseColor("#FF6A4D")
        }
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = AColor.parseColor("#33FF6A4D")
        }
        private val textBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AColor.parseColor("#E6FF6A4D")
        }
        private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AColor.WHITE
            textSize = 34f
            isFakeBoldText = true
        }

        override fun onDraw(canvas: Canvas) {
            val r = rect ?: return
            val f = RectF(r)
            canvas.drawRoundRect(f, 16f, 16f, fill)
            canvas.drawRoundRect(f, 16f, 16f, stroke)

            if (label.isNotBlank()) {
                val tw = text.measureText(label)
                val pad = 16f
                val bh = text.textSize + pad
                val top = (r.top - bh - 8f).coerceAtLeast(8f)
                val bgRect = RectF(
                    r.left.toFloat(),
                    top,
                    r.left.toFloat() + tw + pad * 2f,
                    top + bh
                )
                canvas.drawRoundRect(bgRect, bh / 2f, bh / 2f, textBg)
                canvas.drawText(label, bgRect.left + pad, bgRect.bottom - pad * 0.7f, text)
            }
        }
    }

    private val hideRunnable = Runnable { hideInternal() }

    /**
     * 高亮一个区域。
     * @param durationMs 显示时长，默认 600ms
     */
    fun show(
        context: Context,
        bounds: Rect,
        label: String = "",
        durationMs: Long = 600
    ) {
        handler.removeCallbacks(hideRunnable)
        handler.post {
            runCatching {
                hideInternal()

                val manager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                wm = manager

                val p = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    } else {
                        @Suppress("DEPRECATION")
                        WindowManager.LayoutParams.TYPE_PHONE
                    },
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = 0
                    y = 0
                }

                val v = HighlightView(context).apply {
                    rect = bounds
                    this.label = label
                }
                manager.addView(v, p)
                view = v
                params = p

                handler.postDelayed(hideRunnable, durationMs)
            }
        }
    }

    fun hide() {
        handler.removeCallbacks(hideRunnable)
        handler.post { hideInternal() }
    }

    private fun hideInternal() {
        val v = view ?: return
        runCatching { wm?.removeView(v) }
        view = null
        params = null
        wm = null
    }
}

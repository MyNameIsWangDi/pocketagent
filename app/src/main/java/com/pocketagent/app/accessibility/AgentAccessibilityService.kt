package com.pocketagent.app.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull
import java.lang.ref.WeakReference

data class ScreenNodeSnapshot(
    val index: Int,
    val text: String,
    val contentDesc: String,
    val viewId: String,
    val className: String,
    val clickable: Boolean,
    val editable: Boolean,
    val scrollable: Boolean,
    val bounds: Rect
) {
    val centerX: Int get() = bounds.centerX()
    val centerY: Int get() = bounds.centerY()
}

class AgentAccessibilityService : AccessibilityService() {

    private var lastSnapshot: List<ScreenNodeSnapshot> = emptyList()

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Screen inspection is performed on demand when tools invoke captureScreenHierarchy().
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instanceRef?.get() === this) {
            instanceRef = null
        }
        lastSnapshot = emptyList()
        _isConnected.value = false
    }

    @Suppress("DEPRECATION")
    private fun safeRecycle(node: AccessibilityNodeInfo?) {
        if (node != null) runCatching { node.recycle() }
    }

    fun captureScreenHierarchy(): String {
        val root = rootInActiveWindow ?: return "无法获取当前屏幕内容，请确认屏幕处于唤醒状态且无障碍权限正常。"
        val nodes = mutableListOf<ScreenNodeSnapshot>()
        val rect = Rect()

        fun traverse(node: AccessibilityNodeInfo, depth: Int) {
            if (nodes.size >= MAX_NODES || depth > 24) return
            node.getBoundsInScreen(rect)
            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val viewId = node.viewIdResourceName?.substringAfterLast("/")?.trim().orEmpty()
            val isMeaningful = (text.isNotEmpty() || desc.isNotEmpty() || node.isClickable || node.isEditable || node.isScrollable) &&
                rect.width() > 0 && rect.height() > 0

            if (isMeaningful) {
                nodes.add(
                    ScreenNodeSnapshot(
                        index = nodes.size,
                        text = text.take(80),
                        contentDesc = desc.take(80),
                        viewId = viewId.take(40),
                        className = node.className?.toString()?.substringAfterLast(".") ?: "View",
                        clickable = node.isClickable,
                        editable = node.isEditable,
                        scrollable = node.isScrollable,
                        bounds = Rect(rect)
                    )
                )
            }

            for (i in 0 until node.childCount) {
                if (nodes.size >= MAX_NODES) break
                val child = node.getChild(i) ?: continue
                try {
                    traverse(child, depth + 1)
                } finally {
                    safeRecycle(child)
                }
            }
        }

        val pkg = try {
            val p = root.packageName?.toString().orEmpty()
            traverse(root, 0)
            p
        } finally {
            safeRecycle(root)
        }
        lastSnapshot = nodes

        val metrics = resources.displayMetrics
        val sb = StringBuilder()
        sb.appendLine("当前前台应用包名: ${pkg.ifBlank { "未知" }} (屏幕: ${metrics.widthPixels}x${metrics.heightPixels})")
        if (nodes.isEmpty()) {
            sb.appendLine("未检测到可读取的文本或交互节点。")
        } else {
            sb.appendLine("界面元素列表 (共 ${nodes.size} 项):")
            nodes.forEach { n ->
                val flags = buildList {
                    if (n.clickable) add("可点击")
                    if (n.editable) add("可输入")
                    if (n.scrollable) add("可滚动")
                }.joinToString(",")
                val label = buildList {
                    if (n.text.isNotEmpty()) add("text=\"${n.text}\"")
                    if (n.contentDesc.isNotEmpty()) add("desc=\"${n.contentDesc}\"")
                    if (n.viewId.isNotEmpty()) add("id=${n.viewId}")
                }.joinToString(" ")
                sb.appendLine("[${n.index}] ${n.className} $label [$flags] center=(${n.centerX},${n.centerY})")
            }
        }
        return sb.toString().trim()
    }

    /** 取某编号元素的屏幕区域与描述，用于点击前高亮预览。 */
    fun previewBounds(index: Int): Pair<android.graphics.Rect, String>? {
        val node = lastSnapshot.getOrNull(index) ?: return null
        val label = node.text.ifBlank { node.contentDesc.ifBlank { node.className } }.take(14)
        return node.bounds to label
    }

    suspend fun tapByIndex(index: Int): String {        val target = lastSnapshot.getOrNull(index)
            ?: return "未找到编号为 [$index] 的元素，请先调用 device_get_screen 获取最新界面。"
        val ok = tapAt(target.centerX.toFloat(), target.centerY.toFloat())
        return if (ok) {
            "已点击 [$index] (${target.text.ifBlank { target.contentDesc.ifBlank { target.className } }}) 坐标=(${target.centerX},${target.centerY})"
        } else {
            "点击 [$index] 失败"
        }
    }

    suspend fun tapByText(query: String): String {
        val root = rootInActiveWindow
        if (root != null) {
            val matched = findNodeByText(root, query)
            try {
                if (matched != null) {
                    val clickableNode = findClickableAncestor(matched)
                    try {
                        if (clickableNode != null && clickableNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                            return "已点击包含 \"$query\" 的元素"
                        }
                    } finally {
                        if (clickableNode !== matched && clickableNode !== root) safeRecycle(clickableNode)
                    }
                    val rect = Rect()
                    matched.getBoundsInScreen(rect)
                    if (rect.width() > 0 && rect.height() > 0) {
                        val ok = tapAt(rect.centerX().toFloat(), rect.centerY().toFloat())
                        if (ok) return "已通过坐标点击 \"$query\" (${rect.centerX()},${rect.centerY()})"
                    }
                }
            } finally {
                if (matched !== root) safeRecycle(matched)
                safeRecycle(root)
            }
        }
        val snapshotMatch = lastSnapshot.firstOrNull {
            it.text.contains(query, ignoreCase = true) || it.contentDesc.contains(query, ignoreCase = true)
        }
        if (snapshotMatch != null) {
            val ok = tapAt(snapshotMatch.centerX.toFloat(), snapshotMatch.centerY.toFloat())
            if (ok) return "已点击 \"$query\" (${snapshotMatch.centerX},${snapshotMatch.centerY})"
        }
        return "当前屏幕上未找到包含 \"$query\" 的可点击元素"
    }

    suspend fun tapAt(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0, 60)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGestureAwait(gesture)
    }

    suspend fun inputText(text: String, index: Int? = null): String {
        var snapped: ScreenNodeSnapshot? = null
        if (index != null) {
            val snap = lastSnapshot.getOrNull(index)
            if (snap != null) {
                snapped = snap
                // 先点输入框聚焦，等界面焦点刷新后再重取 rootInActiveWindow
                tapAt(snap.centerX.toFloat(), snap.centerY.toFloat())
                kotlinx.coroutines.delay(160)
            }
        }

        val root = rootInActiveWindow ?: return "无法访问当前界面"
        var targetNode: AccessibilityNodeInfo? = null
        return try {
            if (snapped != null) {
                targetNode = findEditableAt(root, snapped.centerX, snapped.centerY)
            }
            if (targetNode == null) {
                val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                targetNode = if (focused != null && focused.isEditable) {
                    focused
                } else {
                    if (focused !== root) safeRecycle(focused)
                    findFirstEditable(root)
                }
            }
            val target = targetNode
                ?: return "未找到可输入的文本框，请先点击输入框或指定元素编号。"

            target.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            }
            val ok = target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            if (ok) "已在输入框填入内容: \"$text\"" else "文本输入失败，目标控件可能不支持直接设置文本"
        } finally {
            if (targetNode !== root) safeRecycle(targetNode)
            safeRecycle(root)
        }
    }

    suspend fun swipeDirection(direction: String): String {
        val metrics = resources.displayMetrics
        val w = metrics.widthPixels.toFloat()
        val h = metrics.heightPixels.toFloat()
        val (x1, y1, x2, y2) = when (direction.lowercase()) {
            "up" -> listOf(w * 0.5f, h * 0.72f, w * 0.5f, h * 0.28f)
            "down" -> listOf(w * 0.5f, h * 0.28f, w * 0.5f, h * 0.72f)
            "left" -> listOf(w * 0.82f, h * 0.5f, w * 0.18f, h * 0.5f)
            "right" -> listOf(w * 0.18f, h * 0.5f, w * 0.82f, h * 0.5f)
            else -> return "不支持的滑动方向: $direction (可选: up, down, left, right)"
        }
        val path = Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 320))
            .build()
        val ok = dispatchGestureAwait(gesture)
        return if (ok) "已向 $direction 方向滑动屏幕" else "滑动手势执行失败"
    }

    fun performGlobal(action: String): String {
        val code = when (action.lowercase()) {
            "back" -> GLOBAL_ACTION_BACK
            "home" -> GLOBAL_ACTION_HOME
            "recents" -> GLOBAL_ACTION_RECENTS
            "notifications" -> GLOBAL_ACTION_NOTIFICATIONS
            else -> return "不支持的系统操作: $action (可选: back, home, recents, notifications)"
        }
        val ok = performGlobalAction(code)
        return if (ok) "已执行系统操作: $action" else "系统操作执行失败: $action"
    }

    private suspend fun dispatchGestureAwait(gesture: GestureDescription): Boolean {
        val deferred = CompletableDeferred<Boolean>()
        val dispatched = dispatchGesture(
            gesture,
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    deferred.complete(true)
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    deferred.complete(false)
                }
            },
            null
        )
        if (!dispatched) return false
        return withTimeoutOrNull(2500L) { deferred.await() } ?: false
    }

    private fun findNodeByText(node: AccessibilityNodeInfo, query: String): AccessibilityNodeInfo? {
        val t = node.text?.toString().orEmpty()
        val d = node.contentDescription?.toString().orEmpty()
        if (t.contains(query, ignoreCase = true) || d.contains(query, ignoreCase = true)) {
            return node
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val hit = findNodeByText(child, query)
            if (hit != null) {
                if (hit !== child) safeRecycle(child)
                return hit
            }
            safeRecycle(child)
        }
        return null
    }

    private fun findClickableAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var cur: AccessibilityNodeInfo? = node
        var steps = 0
        while (cur != null && steps < 5) {
            if (cur.isClickable) return cur
            val next = cur.parent
            if (cur !== node) safeRecycle(cur)
            cur = next
            steps++
        }
        if (cur !== node) safeRecycle(cur)
        return null
    }

    private fun findFirstEditable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isEditable && node.isVisibleToUser) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val hit = findFirstEditable(child)
            if (hit != null) {
                if (hit !== child) safeRecycle(child)
                return hit
            }
            safeRecycle(child)
        }
        return null
    }

    private fun findEditableAt(node: AccessibilityNodeInfo, x: Int, y: Int): AccessibilityNodeInfo? {
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (node.isEditable && rect.contains(x, y)) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val hit = findEditableAt(child, x, y)
            if (hit != null) {
                if (hit !== child) safeRecycle(child)
                return hit
            }
            safeRecycle(child)
        }
        return null
    }

    companion object {
        private const val MAX_NODES = 80
        private var instanceRef: WeakReference<AgentAccessibilityService>? = null
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun current(): AgentAccessibilityService? = instanceRef?.get()
    }
}

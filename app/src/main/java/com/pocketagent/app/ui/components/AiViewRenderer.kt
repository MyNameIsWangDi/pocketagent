package com.pocketagent.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketagent.app.data.model.UiNode
import com.pocketagent.app.ui.theme.LocalPocketColors

/**
 * 小程序 UI 渲染器 v2。
 *
 * 把 AI 生成的 UiNode 树渲染成原生 Compose。支持 40+ 组件与通用样式属性，
 * 目标是让 AI 能像写 HTML 一样自由表达界面。
 *
 * 主题策略：**默认继承 App 的霜蓝风格**（读 LocalPocketColors），
 * 只有节点显式写了 `bg`/`color`/`gradient`/`radius` 时才覆盖。
 * 这样普通小程序天然和 App 一致，需要个性时又能局部定制。
 */
@Composable
fun AiViewRenderer(
    root: UiNode,
    modifier: Modifier = Modifier,
    inputs: MutableMap<String, String> = remember { mutableStateMapOf() },
    onAction: (String) -> Unit = {}
) {
    // 页面级主题覆盖：root 上的 bg / color / radius / size 会作为整页基调
    val extra = LocalPocketColors.current
    val pageBg = parseColor(root.bg)
    val pageGrad = parseGradient(root.gradient)
    val pageRadius = (root.radius ?: 0f).dp
    val pageColor = parseColor(root.color)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                when {
                    pageGrad != null -> Modifier.clip(RoundedCornerShape(pageRadius)).background(pageGrad)
                    pageBg != null -> Modifier.clip(RoundedCornerShape(pageRadius)).background(pageBg)
                    else -> Modifier
                }
            )
    ) {
        // 若根节点指定了整页文字色，用 CompositionLocal 传给子节点
        if (pageColor != null) {
            androidx.compose.runtime.CompositionLocalProvider(
                LocalMiniAppTextColor provides pageColor
            ) {
                RenderNode(root, inputs, onAction)
            }
        } else {
            RenderNode(root, inputs, onAction)
        }
    }
}

/**
 * 页面级默认文字色。子节点没写 `color` 时用它，
 * 让 AI 可以给整页定一个深色/浅色基调而不必每处重复写。
 */
internal val LocalMiniAppTextColor = androidx.compose.runtime.staticCompositionLocalOf<Color?> { null }

// ---------------------------------------------------------------- 样式工具

private fun parseColor(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    val h = hex.trim()
    return runCatching {
        when {
            h.startsWith("#") -> Color(android.graphics.Color.parseColor(h))
            h.length == 6 -> Color(android.graphics.Color.parseColor("#$h"))
            else -> Color(android.graphics.Color.parseColor(h))
        }
    }.getOrNull()
}

private fun parseGradient(spec: String?): Brush? {
    if (spec.isNullOrBlank()) return null
    val colors = spec.split(",").mapNotNull { parseColor(it.trim()) }
    return if (colors.size >= 2) Brush.linearGradient(colors) else null
}

private fun fontWeightOf(s: String?): FontWeight = when (s?.lowercase()) {
    "bold", "700", "800", "900" -> FontWeight.Bold
    "semibold", "600" -> FontWeight.SemiBold
    "medium", "500" -> FontWeight.Medium
    "light", "300" -> FontWeight.Light
    else -> FontWeight.Normal
}

private fun textAlignOf(s: String?): TextAlign? = when (s?.lowercase()) {
    "center" -> TextAlign.Center
    "end", "right" -> TextAlign.End
    "start", "left" -> TextAlign.Start
    else -> null
}

private fun alignOf(s: String?): Alignment.Horizontal = when (s?.lowercase()) {
    "center" -> Alignment.CenterHorizontally
    "end" -> Alignment.End
    else -> Alignment.Start
}

private fun crossOf(s: String?): Alignment.Vertical = when (s?.lowercase()) {
    "center" -> Alignment.CenterVertically
    "end", "bottom" -> Alignment.Bottom
    else -> Alignment.Top
}

private fun justifyOf(s: String?): Arrangement.Horizontal = when (s?.lowercase()) {
    "center" -> Arrangement.Center
    "end" -> Arrangement.End
    "between" -> Arrangement.SpaceBetween
    "around" -> Arrangement.SpaceAround
    "evenly" -> Arrangement.SpaceEvenly
    else -> Arrangement.Start
}

/** 把通用样式属性套到 Modifier 上。 */
@Composable
private fun styledModifier(node: UiNode, extra: com.pocketagent.app.ui.theme.PocketExtraColors): Modifier {
    val radius = (node.radius ?: 0f).dp
    val shape = RoundedCornerShape(radius)
    var m: Modifier = Modifier
    if (node.width != null) m = m.width(node.width.dp)
    if (node.height != null) m = m.height(node.height.dp)
    if (node.opacity != null) m = m.alpha(node.opacity.coerceIn(0f, 1f))
    val bgColor = parseColor(node.bg)
    val grad = parseGradient(node.gradient)
    if (grad != null) m = m.clip(shape).background(grad)
    else if (bgColor != null) m = m.clip(shape).background(bgColor)
    if (node.border != null) {
        val bw = (node.borderWidth ?: 1f).dp
        m = m.border(bw, parseColor(node.border) ?: extra.borderSubtle, shape)
    }
    val pad = node.padding
    val padX = node.paddingX
    val padY = node.paddingY
    if (pad != null) m = m.padding(pad.dp)
    if (padX != null || padY != null) {
        m = m.padding(horizontal = (padX ?: 0f).dp, vertical = (padY ?: 0f).dp)
    }
    return m
}

private fun Modifier.weightIf(flex: Float?): Modifier =
    if (flex != null && flex > 0f) this.then(Modifier.fillMaxWidth()) else this

// ---------------------------------------------------------------- 渲染

@Composable
private fun RenderNode(
    node: UiNode,
    inputs: MutableMap<String, String>,
    onAction: (String) -> Unit
) {
    val extra = LocalPocketColors.current
    val base = styledModifier(node, extra)

    when (node.type.lowercase()) {
        // ============================================ 布局
        "column" -> Column(
            modifier = base.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy((node.gap ?: 8f).dp),
            horizontalAlignment = alignOf(node.align)
        ) {
            node.children.forEach { RenderNode(it, inputs, onAction) }
        }

        "row" -> {
            Row(
                modifier = base.fillMaxWidth(),
                horizontalArrangement = if (node.justify != null) justifyOf(node.justify)
                else Arrangement.spacedBy((node.gap ?: 8f).dp),
                verticalAlignment = crossOf(node.align)
            ) {
                node.children.forEach { child ->
                    val m = if (child.flex != null && child.flex > 0f) Modifier.weight(child.flex)
                    else Modifier
                    Box(modifier = m) { RenderNode(child, inputs, onAction) }
                }
            }
        }

        "grid" -> {
            val cols = (node.columns ?: 2).coerceIn(1, 6)
            Column(
                modifier = base.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy((node.gap ?: 8f).dp)
            ) {
                node.children.chunked(cols).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy((node.gap ?: 8f).dp)
                    ) {
                        rowItems.forEach { child ->
                            Box(modifier = Modifier.weight(1f)) {
                                RenderNode(child, inputs, onAction)
                            }
                        }
                        repeat(cols - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }

        "stack" -> Box(modifier = base.fillMaxWidth()) {
            node.children.forEach { RenderNode(it, inputs, onAction) }
        }

        "center" -> Box(
            modifier = base.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                node.children.forEach { RenderNode(it, inputs, onAction) }
            }
        }

        "scroll" -> {
            val state = rememberScrollState()
            if (node.horizontal == true) {
                Row(
                    modifier = base
                        .fillMaxWidth()
                        .horizontalScroll(state),
                    horizontalArrangement = Arrangement.spacedBy((node.gap ?: 8f).dp)
                ) { node.children.forEach { RenderNode(it, inputs, onAction) } }
            } else {
                Column(
                    modifier = base
                        .fillMaxWidth()
                        .verticalScrollCompat(state),
                    verticalArrangement = Arrangement.spacedBy((node.gap ?: 8f).dp)
                ) { node.children.forEach { RenderNode(it, inputs, onAction) } }
            }
        }

        "card", "surface" -> {
            val r = (node.radius ?: 16f).dp
            Surface(
                shape = RoundedCornerShape(r),
                color = parseColor(node.bg) ?: extra.cardElevated,
                border = BorderStroke(
                    (node.borderWidth ?: 1f).dp,
                    parseColor(node.border) ?: extra.borderSubtle
                ),
                shadowElevation = (node.shadow ?: 0f).dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding((node.padding ?: 14f).dp),
                    verticalArrangement = Arrangement.spacedBy((node.gap ?: 8f).dp)
                ) {
                    if (!node.title.isNullOrBlank() || !node.emoji.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            node.emoji?.takeIf { it.isNotBlank() }?.let {
                                Text(it, fontSize = 16.sp)
                                Spacer(Modifier.width(6.dp))
                            }
                            Column {
                                Text(
                                    text = node.title.orEmpty(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = parseColor(node.color) ?: Color.Unspecified
                                )
                                node.subtitle?.takeIf { it.isNotBlank() }?.let {
                                    Text(
                                        text = it,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    node.children.forEach { RenderNode(it, inputs, onAction) }
                }
            }
        }

        // ============================================ 文本
        "text", "title", "label" -> {
            val defaultSize = when (node.type.lowercase()) {
                "title" -> 20f
                "label" -> 12f
                else -> 14f
            }
            Text(
                text = node.text ?: node.label ?: node.value.orEmpty(),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = (node.size ?: defaultSize).sp,
                    lineHeight = (node.lineHeight ?: ((node.size ?: defaultSize) * 1.45f)).sp
                ),
                fontWeight = fontWeightOf(node.fontWeight ?: node.weight)
                    .let { if (node.type == "title" && it == FontWeight.Normal) FontWeight.Bold else it },
                fontStyle = if (node.italic == true) FontStyle.Italic else FontStyle.Normal,
                textAlign = textAlignOf(node.textAlign),
                maxLines = node.maxLines ?: Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis,
                color = parseColor(node.color)
                    ?: LocalMiniAppTextColor.current
                    ?: MaterialTheme.colorScheme.onSurface,
                modifier = base.fillMaxWidth()
            )
        }

        "badge", "tag" -> {
            val bgc = parseColor(node.bg) ?: extra.thinkingBg
            val fg = parseColor(node.color) ?: extra.thinkingAccent
            Surface(
                shape = CircleShape,
                color = bgc,
                modifier = base
            ) {
                Text(
                    text = node.text ?: node.label.orEmpty(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = (node.size ?: 11f).sp
                    ),
                    color = fg,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        "icon", "emoji" -> {
            Text(
                text = node.emoji ?: node.icon ?: node.text.orEmpty(),
                fontSize = (node.size ?: 20f).sp,
                modifier = base
            )
        }

        "image", "avatar" -> {
            val r = (node.radius ?: if (node.type == "avatar") 999f else 12f).dp
            Box(
                modifier = base
                    .size((node.width ?: 56f).dp)
                    .clip(RoundedCornerShape(r))
                    .background(parseColor(node.bg) ?: extra.surfaceSoft),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = node.emoji ?: node.text ?: "🖼",
                    fontSize = (node.size ?: 22f).sp
                )
            }
        }

        // ============================================ 数据展示
        "stat" -> {
            Surface(
                shape = RoundedCornerShape((node.radius ?: 14f).dp),
                color = parseColor(node.bg) ?: extra.surfaceSoft,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding((node.padding ?: 12f).dp)) {
                    Text(
                        text = node.label.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = node.value.orEmpty(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = (node.size ?: 18f).sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = parseColor(node.color) ?: MaterialTheme.colorScheme.onSurface
                    )
                    node.hint?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.labelSmall,
                            color = extra.success
                        )
                    }
                }
            }
        }

        "stats" -> Row(
            modifier = base.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy((node.gap ?: 8f).dp)
        ) {
            node.items.forEach { item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = parseColor(item.color)?.copy(alpha = 0.12f) ?: extra.surfaceSoft,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = item.value.orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = parseColor(item.color) ?: MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        "list" -> {
            Surface(
                shape = RoundedCornerShape((node.radius ?: 14f).dp),
                color = parseColor(node.bg) ?: extra.cardElevated,
                border = BorderStroke(1.dp, parseColor(node.border) ?: extra.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding((node.padding ?: 12f).dp)) {
                    node.title?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    node.items.take(30).forEach { item ->
                        val clickable = item.action != null
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = clickable) {
                                    item.action?.let { onAction(fillPlaceholders(it, inputs)) }
                                }
                                .padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item.emoji?.let {
                                Text(it, fontSize = 15.sp)
                                Spacer(Modifier.width(7.dp))
                            } ?: Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(parseColor(item.color) ?: extra.coral)
                            )
                            if (item.emoji == null) Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    color = parseColor(item.color) ?: Color.Unspecified
                                )
                                item.hint?.let {
                                    Text(
                                        text = it,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            item.value?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        "table" -> {
            Surface(
                shape = RoundedCornerShape((node.radius ?: 14f).dp),
                color = parseColor(node.bg) ?: extra.cardElevated,
                border = BorderStroke(1.dp, parseColor(node.border) ?: extra.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding((node.padding ?: 10f).dp)) {
                    node.title?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                    }
                    // 表头
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf(node.label.orEmpty(), node.value.orEmpty()).forEachIndexed { i, h ->
                            Text(
                                text = h,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(if (i == 0) 1.6f else 1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    HorizontalDivider(color = extra.borderSoft)
                    node.items.take(30).forEach { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                        ) {
                            Text(
                                text = row.label,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1.6f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = row.value.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                                color = parseColor(row.color) ?: Color.Unspecified
                            )
                        }
                    }
                }
            }
        }

        "chart" -> {
            val maxValue = (node.items.maxOfOrNull { it.value?.toFloatOrNull() ?: 0f } ?: 1f)
                .coerceAtLeast(1f)
            Surface(
                shape = RoundedCornerShape((node.radius ?: 14f).dp),
                color = parseColor(node.bg) ?: extra.cardElevated,
                border = BorderStroke(1.dp, parseColor(node.border) ?: extra.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding((node.padding ?: 12f).dp)) {
                    node.title?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                    }
                    node.items.take(20).forEach { item ->
                        val v = item.value?.toFloatOrNull() ?: 0f
                        val ratio = (v / maxValue).coerceIn(0f, 1f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.width(64.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(extra.surfaceSoft)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(ratio)
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(50))
                                        .then(
                                            parseGradient(item.color)?.let { Modifier.background(it) }
                                                ?: parseColor(item.color)?.let { Modifier.background(it) }
                                                ?: Modifier.background(extra.accentGradient)
                                        )
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = item.value ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        "progress" -> Column(modifier = base.fillMaxWidth()) {
            node.label?.takeIf { it.isNotBlank() }?.let {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${(node.percent ?: 0f).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = extra.thinkingAccent
                    )
                }
                Spacer(Modifier.height(5.dp))
            }
            LinearProgressIndicator(
                progress = { ((node.percent ?: 0f) / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height((node.height ?: 8f).dp)
                    .clip(RoundedCornerShape(50)),
                color = parseColor(node.color) ?: extra.thinkingAccent,
                trackColor = extra.surfaceSoft
            )
        }

        "ring" -> Box(
            modifier = base.size((node.width ?: 84f).dp),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.foundation.Canvas(modifier = Modifier.size((node.width ?: 84f).dp)) {
                val stroke = 8.dp.toPx()
                val pct = ((node.percent ?: 0f) / 100f).coerceIn(0f, 1f)
                drawArc(
                    color = Color(0xFFE9EBF7),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                )
                drawArc(
                    color = parseColor(node.color) ?: Color(0xFF4A5FE0),
                    startAngle = -90f,
                    sweepAngle = 360f * pct,
                    useCenter = false,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = node.value ?: "${(node.percent ?: 0f).toInt()}%",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                node.label?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        "timeline" -> Column(modifier = base.fillMaxWidth()) {
            node.title?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
            }
            node.items.forEachIndexed { i, item ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(22.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(parseColor(item.color) ?: extra.thinkingAccent)
                        )
                        if (i != node.items.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .height(30.dp)
                                    .background(extra.borderSoft)
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f).padding(bottom = 10.dp)) {
                        Text(item.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        item.hint?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // ============================================ 交互
        "input", "textarea" -> {
            val key = node.key.orEmpty()
            OutlinedTextField(
                value = inputs[key].orEmpty(),
                onValueChange = { inputs[key] = it },
                label = { node.label?.let { Text(it) } },
                placeholder = node.placeholder?.let { { Text(it) } },
                singleLine = node.type.lowercase() == "input",
                minLines = if (node.type.lowercase() == "textarea") 3 else 1,
                shape = RoundedCornerShape((node.radius ?: 12f).dp),
                enabled = node.disabled != true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        "switch" -> Row(
            modifier = base.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(node.label ?: node.text.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                node.hint?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Switch(
                checked = node.checked == true,
                onCheckedChange = { node.action?.let { a -> onAction(a) } }
            )
        }

        "checkbox" -> Row(
            modifier = base.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = node.checked == true,
                onCheckedChange = { node.action?.let { a -> onAction(a) } }
            )
            Text(node.label ?: node.text.orEmpty(), style = MaterialTheme.typography.bodyMedium)
        }

        "radio" -> Column(modifier = base.fillMaxWidth()) {
            node.options.forEachIndexed { i, opt ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { node.action?.let { a -> onAction(fillPlaceholders(a, mapOf("value" to opt, "index" to "$i"))) } }
                        .padding(vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val on = node.selected == i
                    Box(
                        modifier = Modifier
                            .size(17.dp)
                            .clip(CircleShape)
                            .border(
                                2.dp,
                                if (on) extra.thinkingAccent else extra.borderSubtle,
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (on) Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(extra.thinkingAccent)
                        )
                    }
                    Spacer(Modifier.width(9.dp))
                    Text(opt, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        "slider" -> Column(modifier = base.fillMaxWidth()) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(node.label.orEmpty(), style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                Text(
                    "${(node.percent ?: node.value?.toFloatOrNull() ?: 0f).toInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = extra.thinkingAccent
                )
            }
            Slider(
                value = node.percent ?: 0f,
                onValueChange = { v ->
                    node.action?.let { a ->
                        onAction(fillPlaceholders(a, mapOf("value" to v.toInt().toString())))
                    }
                },
                valueRange = (node.min ?: 0f)..(node.max ?: 100f),
                steps = ((node.step ?: 1f).toInt() - 1).coerceAtLeast(0)
            )
        }

        "stepper" -> Row(
            modifier = base.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(node.label.orEmpty(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StepButton("−") {
                    node.action?.let { a -> onAction(fillPlaceholders(a, mapOf("delta" to "-1"))) }
                }
                Text(
                    text = node.value ?: "0",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
                StepButton("+") {
                    node.action?.let { a -> onAction(fillPlaceholders(a, mapOf("delta" to "1"))) }
                }
            }
        }

        "select" -> Column(modifier = base.fillMaxWidth()) {
            node.label?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(5.dp))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                node.options.forEachIndexed { i, opt ->
                    val on = node.selected == i
                    Surface(
                        shape = CircleShape,
                        color = if (on) extra.thinkingBg else extra.surfaceSoft,
                        border = BorderStroke(
                            1.dp,
                            if (on) extra.thinkingAccent.copy(alpha = 0.5f) else extra.borderSubtle
                        ),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                node.action?.let { a ->
                                    onAction(fillPlaceholders(a, mapOf("value" to opt, "index" to "$i")))
                                }
                            }
                    ) {
                        Text(
                            opt,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (on) extra.thinkingAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        "tabs" -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(extra.surfaceSoft)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            node.options.forEachIndexed { i, opt ->
                val on = node.selected == i
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (on) extra.cardElevated else Color.Transparent,
                    shadowElevation = if (on) 1.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable {
                            node.action?.let { a ->
                                onAction(fillPlaceholders(a, mapOf("index" to "$i", "value" to opt)))
                            }
                        }
                ) {
                    Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text(
                            opt,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (on) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        "button", "link" -> {
            val accent = parseColor(node.accent ?: node.bg)
            val grad = parseGradient(node.gradient)
            val isLink = node.type.lowercase() == "link"
            Surface(
                shape = CircleShape,
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .then(
                        when {
                            grad != null -> Modifier.background(grad)
                            accent != null -> Modifier.background(accent)
                            isLink -> Modifier
                            else -> Modifier.background(extra.coralGradient)
                        }
                    )
                    .clickable(enabled = node.disabled != true) {
                        val action = node.action?.takeIf { it.isNotBlank() }
                            ?: node.text
                            ?: return@clickable
                        onAction(fillPlaceholders(action, inputs))
                    }
            ) {
                Box(
                    modifier = Modifier.padding(vertical = if (isLink) 6.dp else 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = node.text ?: node.label ?: "执行",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = (node.size ?: 13f).sp
                        ),
                        color = when {
                            node.color != null -> parseColor(node.color) ?: Color.White
                            isLink -> extra.thinkingAccent
                            else -> Color.White
                        }
                    )
                }
            }
        }

        // ============================================ 反馈
        "alert" -> {
            val tone = node.color ?: node.bg
            val bg = parseColor(tone)?.copy(alpha = 0.14f) ?: extra.thinkingBg
            val fg = parseColor(tone) ?: extra.thinkingAccent
            Surface(
                shape = RoundedCornerShape((node.radius ?: 12f).dp),
                color = bg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(12.dp)) {
                    Text(node.emoji ?: "ℹ️", fontSize = 15.sp)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        node.title?.let {
                            Text(it, style = MaterialTheme.typography.labelLarge, color = fg)
                        }
                        Text(
                            node.text ?: node.label.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        "empty" -> Column(
            modifier = base
                .fillMaxWidth()
                .padding(vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(node.emoji ?: "📭", fontSize = 32.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                node.title ?: node.text ?: "暂无内容",
                style = MaterialTheme.typography.titleSmall
            )
            node.label?.let {
                Spacer(Modifier.height(4.dp))
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        "loading" -> Row(
            modifier = base.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.material3.CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp
            )
            Spacer(Modifier.width(8.dp))
            Text(
                node.text ?: "加载中…",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        "divider" -> HorizontalDivider(
            color = parseColor(node.color) ?: extra.borderSoft,
            modifier = base.fillMaxWidth()
        )

        "spacer" -> Spacer(Modifier.height((node.height ?: 8f).dp))

        else -> {
            val fallback = node.text ?: node.value ?: node.label
            if (!fallback.isNullOrBlank()) {
                Text(
                    text = fallback,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StepButton(symbol: String, onClick: () -> Unit) {
    val extra = LocalPocketColors.current
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(extra.surfaceSoft)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, style = MaterialTheme.typography.titleMedium, color = extra.thinkingAccent)
    }
}

/** 把 {{key}} 替换为对应值。 */
private fun fillPlaceholders(template: String, inputs: Map<String, String>): String {
    var result = template
    inputs.forEach { (key, value) -> result = result.replace("{{$key}}", value) }
    return result
}

private fun Modifier.verticalScrollCompat(state: androidx.compose.foundation.ScrollState): Modifier =
    this.verticalScroll(state)

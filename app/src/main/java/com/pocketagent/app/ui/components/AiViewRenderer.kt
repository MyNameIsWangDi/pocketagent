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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketagent.app.agent.tools.NativeCapabilities
import com.pocketagent.app.data.model.UiNode
import com.pocketagent.app.ui.theme.LocalPocketColors
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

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

private val LocalInRow = staticCompositionLocalOf { false }

private fun Modifier.nodeFill(node: UiNode, inRow: Boolean): Modifier =
    if (node.width != null || (inRow && (node.flex == null || node.flex <= 0f))) this
    else this.fillMaxWidth()

private fun nodeBoundsModifier(node: UiNode): Modifier {
    var m: Modifier = Modifier
    if (node.width != null) m = m.width(node.width.dp)
    if (node.height != null) m = m.height(node.height.dp)
    if (node.opacity != null) m = m.alpha(node.opacity.coerceIn(0f, 1f))
    return m
}

/** 把通用样式属性套到 Modifier 上。 */
@Composable
private fun styledModifier(node: UiNode, extra: com.pocketagent.app.ui.theme.PocketExtraColors): Modifier {
    val radius = (node.radius ?: 0f).dp
    val shape = RoundedCornerShape(radius)
    var m: Modifier = nodeBoundsModifier(node)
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

// ---------------------------------------------------------------- 渲染

@Composable
private fun RenderNode(
    node: UiNode,
    inputs: MutableMap<String, String>,
    onAction: (String) -> Unit
) {
    val extra = LocalPocketColors.current
    val inRow = LocalInRow.current
    val base = styledModifier(node, extra)

    when (node.type.lowercase()) {
        // ============================================ 布局
        "column" -> Column(
            modifier = base.nodeFill(node, inRow),
            verticalArrangement = Arrangement.spacedBy((node.gap ?: MiniDesign.GAP).dp),
            horizontalAlignment = alignOf(node.align)
        ) {
            CompositionLocalProvider(LocalInRow provides false) {
                node.children.forEach { RenderNode(it, inputs, onAction) }
            }
        }

        "row" -> {
            Row(
                modifier = base.nodeFill(node, inRow),
                horizontalArrangement = if (node.justify != null) justifyOf(node.justify)
                else Arrangement.spacedBy((node.gap ?: 8f).dp),
                verticalAlignment = crossOf(node.align)
            ) {
                node.children.forEach { child ->
                    val ct = child.type.lowercase()
                    val autoWeight = child.flex == null && child.width == null &&
                        (ct == "stat" || ct == "card" || ct == "surface")
                    val hasWeight = (child.flex != null && child.flex > 0f) || autoWeight
                    val m = when {
                        child.flex != null && child.flex > 0f -> Modifier.weight(child.flex)
                        autoWeight -> Modifier.weight(1f)
                        else -> Modifier
                    }
                    Box(modifier = m) {
                        CompositionLocalProvider(LocalInRow provides !hasWeight) {
                            RenderNode(child, inputs, onAction)
                        }
                    }
                }
            }
        }

        "grid" -> {
            val cols = (node.columns ?: 2).coerceIn(1, 6)
            Column(
                modifier = base.nodeFill(node, inRow),
                verticalArrangement = Arrangement.spacedBy((node.gap ?: 8f).dp)
            ) {
                CompositionLocalProvider(LocalInRow provides false) {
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
        }

        "stack" -> Box(modifier = base.nodeFill(node, inRow)) {
            CompositionLocalProvider(LocalInRow provides false) {
                node.children.forEach { RenderNode(it, inputs, onAction) }
            }
        }

        "wrap", "flow", "group", "container" -> {
            @OptIn(ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(
                modifier = base.nodeFill(node, inRow),
                horizontalArrangement = Arrangement.spacedBy((node.gap ?: 8f).dp),
                verticalArrangement = Arrangement.spacedBy((node.gap ?: 8f).dp)
            ) {
                node.children.forEach { RenderNode(it, inputs, onAction) }
            }
        }

        "center" -> Box(
            modifier = base.nodeFill(node, inRow),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CompositionLocalProvider(LocalInRow provides false) {
                    node.children.forEach { RenderNode(it, inputs, onAction) }
                }
            }
        }

        "scroll" -> {
            val state = rememberScrollState()
            if (node.horizontal == true) {
                Row(
                    modifier = base
                        .nodeFill(node, inRow)
                        .horizontalScroll(state),
                    horizontalArrangement = Arrangement.spacedBy((node.gap ?: 8f).dp)
                ) {
                    CompositionLocalProvider(LocalInRow provides true) {
                        node.children.forEach { RenderNode(it, inputs, onAction) }
                    }
                }
            } else {
                // LazyColumn 内嵌套垂直滚动必须有明确高度上限，避免无穷约束崩溃
                val bounded = if (node.height != null) base else base.heightIn(max = 320.dp)
                Column(
                    modifier = bounded
                        .nodeFill(node, inRow)
                        .verticalScrollCompat(state),
                    verticalArrangement = Arrangement.spacedBy((node.gap ?: 8f).dp)
                ) {
                    CompositionLocalProvider(LocalInRow provides false) {
                        node.children.forEach { RenderNode(it, inputs, onAction) }
                    }
                }
            }
        }

        "card", "surface" -> {
            val r = (node.radius ?: MiniDesign.RADIUS_CARD).dp
            val cardGrad = parseGradient(node.gradient)
            Surface(
                shape = RoundedCornerShape(r),
                color = if (cardGrad != null) Color.Transparent else (parseColor(node.bg) ?: extra.cardElevated),
                border = BorderStroke(
                    (node.borderWidth ?: 1f).dp,
                    parseColor(node.border) ?: extra.borderSubtle
                ),
                shadowElevation = (node.shadow ?: 0f).dp,
                modifier = nodeBoundsModifier(node)
                    .nodeFill(node, inRow)
                    .then(if (cardGrad != null) Modifier.clip(RoundedCornerShape(r)).background(cardGrad) else Modifier)
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = (node.paddingX ?: node.padding ?: MiniDesign.PAD_CARD).dp,
                        vertical = (node.paddingY ?: node.padding ?: MiniDesign.PAD_CARD).dp
                    ),
                    verticalArrangement = Arrangement.spacedBy((node.gap ?: MiniDesign.GAP).dp)
                ) {
                    if (!node.title.isNullOrBlank() || !node.subtitle.isNullOrBlank() || !node.emoji.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            node.emoji?.takeIf { it.isNotBlank() }?.let {
                                Text(it, fontSize = 16.sp)
                                Spacer(Modifier.width(6.dp))
                            }
                            Column {
                                node.title?.takeIf { it.isNotBlank() }?.let {
                                    Text(
                                        text = it,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = parseColor(node.color)
                                            ?: LocalMiniAppTextColor.current
                                            ?: MaterialTheme.colorScheme.onSurface
                                    )
                                }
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
                    CompositionLocalProvider(LocalInRow provides false) {
                        node.children.forEach { RenderNode(it, inputs, onAction) }
                    }
                }
            }
        }

        "collapsible", "accordion", "section" -> {
            var expanded by remember(node) { mutableStateOf(node.checked ?: true) }
            Surface(
                shape = RoundedCornerShape((node.radius ?: 14f).dp),
                color = parseColor(node.bg) ?: extra.surfaceSoft,
                border = BorderStroke(1.dp, parseColor(node.border) ?: extra.borderSubtle),
                modifier = nodeBoundsModifier(node).nodeFill(node, inRow)
            ) {
                Column(modifier = Modifier.padding((node.padding ?: 12f).dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { expanded = !expanded }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        node.emoji?.takeIf { it.isNotBlank() }?.let {
                            Text(it, fontSize = 15.sp)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = node.title ?: node.label ?: "详情",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (expanded) "收起 ▲" else "展开 ▼",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (expanded && node.children.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy((node.gap ?: 8f).dp)) {
                            CompositionLocalProvider(LocalInRow provides false) {
                                node.children.forEach { RenderNode(it, inputs, onAction) }
                            }
                        }
                    }
                }
            }
        }

        "web", "webview", "html" -> {
            val webUrl = (node.url ?: node.src)?.takeIf { it.startsWith("http", ignoreCase = true) }
            val webHtml = node.html ?: node.text?.takeIf { it.contains("<") }
            if (webUrl.isNullOrBlank() && webHtml.isNullOrBlank()) {
                NotImplementedNode(node, "网页节点缺少 url 或 html")
            } else {
                InlineWebCard(
                    title = node.title ?: node.label ?: "内嵌网页",
                    subtitle = node.subtitle,
                    url = webUrl,
                    html = webHtml,
                    embedHeightDp = (node.height ?: 280f).toInt().coerceIn(160, 640),
                    modifier = nodeBoundsModifier(node).nodeFill(node, inRow)
                )
            }
        }

        // ============================================ 文本
        "text", "title", "label" -> {
            // variant 优先：h1/h2/h3/caption 让 AI 不必逐处写 size+fontWeight
            val byVariant: Pair<Float, FontWeight>? = when (node.variant?.lowercase()) {
                "h1", "hero", "display" -> MiniDesign.FS_HERO to FontWeight.Bold
                "h2", "heading" -> 20f to FontWeight.Bold
                "h3", "subheading" -> MiniDesign.FS_TITLE to FontWeight.SemiBold
                "body" -> MiniDesign.FS_BODY to FontWeight.Normal
                "caption", "hint", "note" -> MiniDesign.FS_CAPTION to FontWeight.Normal
                else -> null
            }
            val defaultSize = when (node.type.lowercase()) {
                "title" -> 20f
                "label" -> MiniDesign.FS_CAPTION
                else -> MiniDesign.FS_BODY
            }
            val size = node.size ?: byVariant?.first ?: defaultSize
            val weight = fontWeightOf(node.fontWeight ?: node.weight)
                .let { explicit ->
                    when {
                        explicit != FontWeight.Normal -> explicit
                        byVariant != null -> byVariant.second
                        node.type == "title" -> FontWeight.Bold
                        node.type == "label" -> FontWeight.Medium
                        else -> FontWeight.Normal
                    }
                }
            val captionLike = node.variant?.lowercase() in setOf("caption", "hint", "note") ||
                node.type.lowercase() == "label"
            Text(
                text = node.text ?: node.label ?: node.value.orEmpty(),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = size.sp,
                    lineHeight = (node.lineHeight ?: (size * MiniDesign.LINE)).sp
                ),
                fontWeight = weight,
                fontStyle = if (node.italic == true) FontStyle.Italic else FontStyle.Normal,
                textAlign = textAlignOf(node.textAlign),
                maxLines = node.maxLines ?: Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis,
                color = parseColor(node.color)
                    ?: LocalMiniAppTextColor.current
                    ?: if (captionLike) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                modifier = base.nodeFill(node, inRow)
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
            val src = node.src ?: node.imageUrl ?: node.url
            if (!src.isNullOrBlank() && src.startsWith("http")) {
                // 有真实地址：加载网络图片；avatar 用固定小尺寸 + 圆形裁剪
                if (node.type == "avatar") {
                    Box(
                        modifier = base
                            .size((node.width ?: 40f).dp)
                            .clip(RoundedCornerShape(r)),
                        contentAlignment = Alignment.Center
                    ) {
                        RemoteImage(
                            url = src,
                            height = (node.width ?: 40f).dp,
                            contentDescription = node.text ?: node.hint,
                            modifier = Modifier.fillMaxWidth(),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                    }
                } else {
                    RemoteImage(
                        url = src,
                        height = ((node.height ?: 0f).takeIf { it > 0f }
                            ?: ((node.width ?: 0f).takeIf { it > 0f } ?: 180f)).dp,
                        contentDescription = node.text ?: node.hint,
                        modifier = base,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                }
            } else {
                // 没有地址：退化成 emoji / 文字占位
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
        }

        // ============================================ 媒体
        "video" -> {
            val src = node.src ?: node.url ?: node.imageUrl
            if (src.isNullOrBlank()) {
                NotImplementedNode(node, "视频缺少 src")
            } else {
                InlineVideoCard(
                    url = src,
                    poster = node.poster,
                    title = node.title ?: node.text,
                    muted = node.muted == true,
                    loop = node.loop == true,
                    autoplay = node.autoplay == true,
                    modifier = base
                )
            }
        }

        "audio" -> {
            val src = node.src ?: node.url
            if (src.isNullOrBlank()) {
                NotImplementedNode(node, "音频缺少 src")
            } else {
                InlineAudioRow(
                    url = src,
                    title = node.title ?: node.text ?: "音频",
                    subtitle = node.hint ?: node.duration,
                    modifier = base
                )
            }
        }

        "gallery", "carousel" -> {
            val list = node.images.ifEmpty {
                node.children.mapNotNull { it.src ?: it.imageUrl ?: it.url }
            }
            if (list.isEmpty()) {
                NotImplementedNode(node, "图集缺少 images")
            } else {
                androidx.compose.foundation.lazy.LazyRow(
                    modifier = base.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy((node.gap ?: 8f).dp)
                ) {
                    items(list.size) { i ->
                        RemoteImage(
                            url = list[i],
                            height = (node.height ?: 150f).dp,
                            modifier = Modifier.width((node.width ?: 220f).dp),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                    }
                }
            }
        }

        "code" -> {
            Surface(
                shape = RoundedCornerShape((node.radius ?: 12f).dp),
                color = parseColor(node.bg) ?: extra.surfaceSoft,
                border = BorderStroke(1.dp, extra.borderSubtle),
                modifier = base.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = node.language ?: "code",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        if (node.copyable != false) {
                            Text(
                                text = "复制",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable {
                                    copyToClipboard(node.text.orEmpty())
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = node.text ?: node.value.orEmpty(),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            fontSize = (node.size ?: 12f).sp
                        ),
                        color = parseColor(node.color) ?: MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        "rating" -> {
            val max = (node.maxRating ?: 5f).toInt().coerceIn(1, 10)
            val cur = (node.rating ?: 0f).coerceIn(0f, max.toFloat())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "★".repeat(cur.toInt()) + "☆".repeat(max - cur.toInt()),
                    fontSize = (node.size ?: 16f).sp,
                    color = parseColor(node.accent) ?: extra.warning
                )
                Text(
                    text = " ${"%.1f".format(cur)}/${max}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        "qr", "qrcode" -> {
            val content = node.value ?: node.text ?: node.url
            if (content.isNullOrBlank()) {
                NotImplementedNode(node, "二维码缺少内容")
            } else {
                QrCodeView(
                    content = content,
                    size = (node.width ?: 140f).dp,
                    modifier = base
                )
            }
        }

        "badge_row", "chips" -> {
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                modifier = base.nodeFill(node, inRow),
                horizontalArrangement = Arrangement.spacedBy((node.gap ?: 6f).dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                node.items.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = parseColor(item.color)?.copy(alpha = 0.14f)
                            ?: extra.thinkingBg,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(enabled = item.action != null || item.url != null) {
                                val act = item.action?.takeIf { it.isNotBlank() }
                                when {
                                    act != null -> onAction(fillPlaceholders(act, inputs))
                                    !item.url.isNullOrBlank() -> dispatchNativeCapability(
                                        AppContextHolder.context, "open_url",
                                        buildJsonObject { put("url", item.url) }.toString()
                                    )
                                }
                            }
                    ) {
                        Text(
                            text = item.emoji?.let { "$it ${item.label}" } ?: item.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = parseColor(item.color)
                                ?: MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // ============================================ 数据展示
        "stat" -> {
            Surface(
                shape = RoundedCornerShape((node.radius ?: 14f).dp),
                color = parseColor(node.bg) ?: extra.surfaceSoft,
                border = node.border?.let {
                    BorderStroke((node.borderWidth ?: 1f).dp, parseColor(it) ?: extra.borderSubtle)
                },
                modifier = nodeBoundsModifier(node).nodeFill(node, inRow)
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
            modifier = base.nodeFill(node, inRow),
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
                modifier = nodeBoundsModifier(node).nodeFill(node, inRow)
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
                        val clickable = !item.action.isNullOrBlank() || !item.url.isNullOrBlank()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = clickable) {
                                    val act = item.action?.takeIf { it.isNotBlank() }
                                    if (act != null) {
                                        onAction(fillPlaceholders(act, inputs))
                                    } else if (!item.url.isNullOrBlank()) {
                                        dispatchNativeCapability(
                                            AppContextHolder.context,
                                            "open_url",
                                            buildJsonObject { put("url", item.url) }.toString()
                                        )
                                    }
                                }
                                .padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val img = item.image?.takeIf { it.isNotBlank() }
                            when {
                                img != null && img.startsWith("http", true) -> {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    ) {
                                        RemoteImage(
                                            url = img,
                                            height = 44.dp,
                                            contentDescription = item.label,
                                            modifier = Modifier.fillMaxWidth(),
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                }
                                img != null || !item.emoji.isNullOrBlank() -> {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(extra.surfaceSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = img ?: item.emoji.orEmpty(),
                                            fontSize = 18.sp
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                }
                                else -> {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(parseColor(item.color) ?: extra.coral)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }
                            }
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
                modifier = nodeBoundsModifier(node).nodeFill(node, inRow)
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
                modifier = nodeBoundsModifier(node).nodeFill(node, inRow)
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

        "progress" -> Column(modifier = base.nodeFill(node, inRow)) {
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
                    color = extra.surfaceSoft,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                )
                drawArc(
                    color = parseColor(node.color) ?: extra.thinkingAccent,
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

        "timeline" -> Column(modifier = base.nodeFill(node, inRow)) {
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
            val key = node.key.orEmpty().ifBlank { node.label.orEmpty().ifBlank { "input" } }
            val initialVal = node.value
            if (initialVal != null && !inputs.containsKey(key)) {
                inputs[key] = initialVal
            }
            OutlinedTextField(
                value = inputs[key].orEmpty(),
                onValueChange = { inputs[key] = it },
                label = { node.label?.let { Text(it) } },
                placeholder = (node.placeholder ?: node.hint)?.let { { Text(it) } },
                singleLine = node.type.lowercase() == "input",
                minLines = if (node.type.lowercase() == "textarea") 3 else 1,
                shape = RoundedCornerShape((node.radius ?: 12f).dp),
                enabled = node.disabled != true,
                modifier = nodeBoundsModifier(node).nodeFill(node, inRow)
            )
        }

        "switch" -> {
            val context = LocalContext.current
            var checkedState by remember(node) { mutableStateOf(node.checked == true) }
            node.key?.takeIf { it.isNotBlank() }?.let { k ->
                if (!inputs.containsKey(k)) inputs[k] = checkedState.toString()
            }
            val onToggle = { next: Boolean ->
                checkedState = next
                node.key?.takeIf { it.isNotBlank() }?.let { inputs[it] = next.toString() }
                triggerNodeAction(
                    context = context,
                    node = node,
                    inputs = inputs + mapOf("checked" to next.toString(), "value" to next.toString()),
                    onAction = onAction,
                    fallbackToLabel = false
                )
            }
            Row(
                modifier = base
                    .nodeFill(node, inRow)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = node.disabled != true) { onToggle(!checkedState) },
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
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = checkedState,
                    enabled = node.disabled != true,
                    onCheckedChange = { onToggle(it) }
                )
            }
        }

        "checkbox" -> {
            val context = LocalContext.current
            var checkedState by remember(node) { mutableStateOf(node.checked == true) }
            node.key?.takeIf { it.isNotBlank() }?.let { k ->
                if (!inputs.containsKey(k)) inputs[k] = checkedState.toString()
            }
            val onToggle = { next: Boolean ->
                checkedState = next
                node.key?.takeIf { it.isNotBlank() }?.let { inputs[it] = next.toString() }
                triggerNodeAction(
                    context = context,
                    node = node,
                    inputs = inputs + mapOf("checked" to next.toString(), "value" to next.toString()),
                    onAction = onAction,
                    fallbackToLabel = false
                )
            }
            Row(
                modifier = base
                    .nodeFill(node, inRow)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = node.disabled != true) { onToggle(!checkedState) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = checkedState,
                    enabled = node.disabled != true,
                    onCheckedChange = { onToggle(it) }
                )
                Text(node.label ?: node.text.orEmpty(), style = MaterialTheme.typography.bodyMedium)
            }
        }

        "radio" -> Column(modifier = base.nodeFill(node, inRow)) {
            var selectedIdx by remember(node) { mutableStateOf(node.selected ?: -1) }
            node.options.forEachIndexed { i, opt ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = node.disabled != true) {
                            selectedIdx = i
                            node.key?.takeIf { it.isNotBlank() }?.let { inputs[it] = opt }
                            val tmpl = node.action?.takeIf { it.isNotBlank() }
                            val msg = if (tmpl != null) {
                                fillPlaceholders(tmpl, inputs + mapOf("value" to opt, "index" to "$i"))
                            } else opt
                            onAction(msg)
                        }
                        .padding(vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val on = selectedIdx == i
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

        "slider" -> {
            val minV = node.min ?: 0f
            val maxV = (node.max ?: 100f).coerceAtLeast(minV + 1f)
            var sliderVal by remember(node) {
                mutableFloatStateOf((node.percent ?: node.value?.toFloatOrNull() ?: minV).coerceIn(minV, maxV))
            }
            node.key?.takeIf { it.isNotBlank() }?.let { k ->
                if (!inputs.containsKey(k)) inputs[k] = sliderVal.toInt().toString()
            }
            Column(modifier = base.nodeFill(node, inRow)) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        node.label ?: node.text.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${sliderVal.toInt()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = extra.thinkingAccent
                    )
                }
                Slider(
                    value = sliderVal,
                    enabled = node.disabled != true,
                    onValueChange = { v ->
                        sliderVal = v
                        node.key?.takeIf { it.isNotBlank() }?.let { inputs[it] = v.toInt().toString() }
                    },
                    onValueChangeFinished = {
                        node.action?.takeIf { it.isNotBlank() }?.let { a ->
                            onAction(fillPlaceholders(a, inputs + mapOf("value" to sliderVal.toInt().toString())))
                        }
                    },
                    valueRange = minV..maxV,
                    steps = ((node.step ?: 1f).toInt() - 1).coerceAtLeast(0)
                )
            }
        }

        "stepper" -> {
            val stepSize = (node.step ?: 1f).toInt().coerceAtLeast(1)
            val minStep = node.min?.toInt() ?: Int.MIN_VALUE
            val maxStep = node.max?.toInt() ?: Int.MAX_VALUE
            var count by remember(node) {
                mutableIntStateOf((node.value?.toIntOrNull() ?: 0).coerceIn(minStep, maxStep))
            }
            node.key?.takeIf { it.isNotBlank() }?.let { k ->
                if (!inputs.containsKey(k)) inputs[k] = count.toString()
            }
            Row(
                modifier = base.nodeFill(node, inRow),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    node.label ?: node.text.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StepButton("−") {
                        val next = (count - stepSize).coerceIn(minStep, maxStep)
                        count = next
                        node.key?.takeIf { it.isNotBlank() }?.let { inputs[it] = next.toString() }
                        node.action?.takeIf { it.isNotBlank() }?.let { a ->
                            onAction(fillPlaceholders(a, inputs + mapOf("delta" to "-$stepSize", "value" to next.toString())))
                        }
                    }
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                    StepButton("+") {
                        val next = (count + stepSize).coerceIn(minStep, maxStep)
                        count = next
                        node.key?.takeIf { it.isNotBlank() }?.let { inputs[it] = next.toString() }
                        node.action?.takeIf { it.isNotBlank() }?.let { a ->
                            onAction(fillPlaceholders(a, inputs + mapOf("delta" to "$stepSize", "value" to next.toString())))
                        }
                    }
                }
            }
        }

        "select" -> Column(modifier = base.nodeFill(node, inRow)) {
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
                var selectedIdx by remember(node) { mutableStateOf(node.selected ?: -1) }
                node.options.forEachIndexed { i, opt ->
                    val on = selectedIdx == i
                    Surface(
                        shape = CircleShape,
                        color = if (on) extra.thinkingBg else extra.surfaceSoft,
                        border = BorderStroke(
                            1.dp,
                            if (on) extra.thinkingAccent.copy(alpha = 0.5f) else extra.borderSubtle
                        ),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = node.disabled != true) {
                                selectedIdx = i
                                node.key?.takeIf { it.isNotBlank() }?.let { inputs[it] = opt }
                                val tmpl = node.action?.takeIf { it.isNotBlank() }
                                val msg = if (tmpl != null) {
                                    fillPlaceholders(tmpl, inputs + mapOf("value" to opt, "index" to "$i"))
                                } else opt
                                onAction(msg)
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

        "tabs" -> {
            val tabLabels = node.options.ifEmpty {
                node.children.mapIndexed { idx, child -> child.title ?: child.label ?: "标签${idx + 1}" }
            }
            var selectedIdx by remember(node) {
                mutableIntStateOf((node.selected ?: 0).coerceIn(0, (tabLabels.size - 1).coerceAtLeast(0)))
            }
            Column(
                modifier = nodeBoundsModifier(node).nodeFill(node, inRow),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(extra.surfaceSoft)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    tabLabels.forEachIndexed { i, opt ->
                        val on = selectedIdx == i
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = if (on) extra.cardElevated else Color.Transparent,
                            shadowElevation = if (on) 1.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable(enabled = node.disabled != true) {
                                    selectedIdx = i
                                    node.key?.takeIf { it.isNotBlank() }?.let { inputs[it] = opt }
                                    val tmpl = node.action?.takeIf { it.isNotBlank() }
                                    if (tmpl != null) {
                                        onAction(fillPlaceholders(tmpl, inputs + mapOf("index" to "$i", "value" to opt)))
                                    } else if (node.children.isEmpty()) {
                                        onAction(opt)
                                    }
                                }
                        ) {
                            Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    opt,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (on) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                node.children.getOrNull(selectedIdx)?.let { activeTabContent ->
                    CompositionLocalProvider(LocalInRow provides false) {
                        RenderNode(activeTabContent, inputs, onAction)
                    }
                }
            }
        }

        "button", "link", "iconbutton" -> {
            val context = LocalContext.current
            val accent = parseColor(node.accent ?: node.bg)
            val grad = parseGradient(node.gradient)
            val isLink = node.type.lowercase() == "link"
            val variant = buttonVariantOf(node.variant)
            val isPill = node.radius != null || isLink
            val r = (node.radius ?: MiniDesign.RADIUS_CTRL).dp
            val shape = if (isPill) CircleShape else RoundedCornerShape(r)
            // 未显式指定颜色时，按 variant 给出对比度足够的默认底色
            val defaultBg: Modifier = when (variant) {
                ButtonVariant.PRIMARY -> Modifier.background(extra.coralGradient)
                ButtonVariant.SECONDARY -> Modifier.background(extra.thinkingBg)
                ButtonVariant.GHOST -> Modifier
                ButtonVariant.DANGER -> Modifier.background(MaterialTheme.colorScheme.errorContainer)
            }
            val defaultFg = when (variant) {
                ButtonVariant.PRIMARY -> Color.White
                ButtonVariant.SECONDARY -> extra.thinkingAccent
                ButtonVariant.GHOST -> extra.thinkingAccent
                ButtonVariant.DANGER -> MaterialTheme.colorScheme.error
            }
            Surface(
                shape = shape,
                color = Color.Transparent,
                modifier = nodeBoundsModifier(node)
                    .nodeFill(node, inRow)
                    .clip(shape)
                    .then(
                        when {
                            grad != null -> Modifier.background(grad)
                            accent != null -> Modifier.background(accent)
                            else -> defaultBg
                        }
                    )
                    .then(
                        if (variant == ButtonVariant.GHOST) {
                            Modifier.border(1.dp, extra.borderSubtle, shape)
                        } else Modifier
                    )
                    .clickable(enabled = node.disabled != true) {
                        triggerNodeAction(
                            context = context,
                            node = node,
                            inputs = inputs,
                            onAction = onAction,
                            fallbackToLabel = true
                        )
                    }
            ) {
                Box(
                    modifier = Modifier.padding(
                        horizontal = if (isLink) 10.dp else 18.dp,
                        vertical = if (isLink) 6.dp else 12.dp
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    val caption = buildString {
                        node.emoji?.takeIf { it.isNotBlank() }?.let { append(it).append(" ") }
                        append(node.text ?: node.label ?: "执行")
                    }
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = (node.size ?: 14f).sp
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            node.color != null -> parseColor(node.color) ?: defaultFg
                            accent != null || grad != null -> Color.White
                            isLink -> extra.thinkingAccent
                            else -> defaultFg
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                modifier = nodeBoundsModifier(node).nodeFill(node, inRow)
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
                .nodeFill(node, inRow)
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
            modifier = base.nodeFill(node, inRow),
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
            modifier = base.nodeFill(node, inRow)
        )

        "spacer" -> Spacer(Modifier.height((node.height ?: 8f).dp))

        else -> {
            val fallback = node.text ?: node.value ?: node.label
            if (!fallback.isNullOrBlank()) {
                Text(
                    text = fallback,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = base
                )
            }
        }
    }
}

private val nativeJson = Json { ignoreUnknownKeys = true }

private fun dispatchNativeCapability(
    context: android.content.Context?,
    capName: String,
    rawArgsJson: String
) {
    val ctx = context ?: return
    val argsObj = runCatching {
        if (rawArgsJson.isBlank()) JsonObject(emptyMap())
        else nativeJson.parseToJsonElement(rawArgsJson).jsonObject
    }.getOrDefault(JsonObject(emptyMap()))
    val result = NativeCapabilities(ctx).invoke(capName, argsObj)
    if (capName != "toast" && result.isNotBlank()) {
        android.os.Handler(ctx.mainLooper).post {
            android.widget.Toast.makeText(ctx, result, android.widget.Toast.LENGTH_SHORT).show()
        }
    }
}

private fun triggerNodeAction(
    context: android.content.Context,
    node: UiNode,
    inputs: Map<String, String>,
    onAction: (String) -> Unit,
    fallbackToLabel: Boolean
) {
    val nativeCap = node.nativeAction?.takeIf { it.isNotBlank() }
    if (nativeCap != null) {
        val rawArgs = node.nativeArgs?.let { fillPlaceholders(it, inputs) }.orEmpty()
        val finalArgs = if (rawArgs.isNotBlank()) {
            rawArgs
        } else {
            buildJsonObject {
                node.text?.let { put("text", fillPlaceholders(it, inputs)) }
                node.value?.let { put("text", fillPlaceholders(it, inputs)) }
                node.url?.let { put("url", fillPlaceholders(it, inputs)) }
                node.title?.let { put("title", fillPlaceholders(it, inputs)) }
            }.toString()
        }
        dispatchNativeCapability(context, nativeCap, finalArgs)
        val explicitPrompt = node.action?.takeIf { it.isNotBlank() }
        if (explicitPrompt != null) {
            onAction(fillPlaceholders(explicitPrompt, inputs))
        }
        return
    }

    val rawAction = node.action?.takeIf { it.isNotBlank() }
    if (rawAction != null && rawAction.startsWith("native:", ignoreCase = true)) {
        val rest = rawAction.substringAfter(":").trim()
        val capName = rest.substringBefore(":").trim()
        val payload = rest.substringAfter(":", "").let { fillPlaceholders(it, inputs) }
        val argsJson = when {
            payload.startsWith("{") -> payload
            capName == "open_url" -> buildJsonObject { put("url", payload) }.toString()
            capName == "open_app" -> buildJsonObject { put("package", payload) }.toString()
            capName == "vibrate" -> buildJsonObject { put("ms", payload.ifBlank { "200" }) }.toString()
            else -> buildJsonObject { put("text", payload) }.toString()
        }
        dispatchNativeCapability(context, capName, argsJson)
        return
    }

    if (rawAction == null && !node.url.isNullOrBlank()) {
        dispatchNativeCapability(
            context,
            "open_url",
            buildJsonObject { put("url", fillPlaceholders(node.url, inputs)) }.toString()
        )
        return
    }

    val prompt = rawAction
        ?: if (fallbackToLabel) {
            node.label?.takeIf { it.isNotBlank() } ?: node.text?.takeIf { it.isNotBlank() }
        } else null
    if (!prompt.isNullOrBlank()) {
        onAction(fillPlaceholders(prompt, inputs))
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

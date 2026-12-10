package com.pocketagent.app.ui.screens.im

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketagent.app.ui.components.ImageMemoryCache
import com.pocketagent.app.ui.components.loadScaledBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import androidx.compose.ui.graphics.Canvas as ComposeCanvas

/**
 * 「头像展开成封面」资料页。
 *
 * 静止态：圆形头像居中，下方是名称 + 副标题，四个白底蓝字按钮，下面是白色简介卡。
 * 下拉时：头像圆角矩形一路放大成铺满顶部的模糊封面，名称滑到左下并变白，
 * 按钮变成毛玻璃白字，返回键变成深色圆白箭头；松手回弹。
 *
 * 所有尺寸都按参考稿（594 宽）的像素记，再乘 u = 屏宽 / 594 换算，
 * 这样任何屏幕宽度下比例、间距、圆角都与参考稿一致。
 */
private const val REF_W = 594f

/** 参考稿里的关键纵向位置（参考像素）。封面的四条边走 [CoverKeyframes]，不在这里定义。 */
private const val AVATAR_SIZE = 160f
private const val BACK_SIZE = 70f
private const val BACK_CENTER_X = 60f
private const val BACK_CENTER_Y = 128f
private const val BUTTONS_TOP_REST = 427f
private const val BUTTONS_TOP_FULL = 767f
private const val BUTTON_H = 90f
private const val BUTTON_GAP = 17f
private const val BUTTON_MARGIN = 27f
private const val BUTTON_RADIUS = 25f
private const val CARD_TOP_OFFSET = 141f
private const val CARD_RADIUS = 42f
private const val CARD_MARGIN = 27f
private const val CARD_PADDING = 25f
private const val TITLE_ABOVE_BUTTONS_REST = 134f
private const val TITLE_ABOVE_BUTTONS_FULL = 100f
private const val TITLE_FONT_REST = 41f
private const val TITLE_FONT_FULL = 33f
private const val SUB_FONT_REST = 25f
private const val SUB_FONT_FULL = 23.5f
private const val TITLE_GAP = 13f
private const val INTRO_LABEL_FONT = 21f
private const val INTRO_BODY_FONT = 25f
private const val INTRO_GAP = 11f

private val PageBg = Color(0xFFEDECF2)
private val PageBgTop = Color(0xFFFAFAFA)
private val PageBgTopMid = Color(0xFFFAF9FC)
private val TitleRest = Color(0xFF000000)
private val SubtitleRest = Color(0xFF8A8990)
private val IntroLabel = Color(0xFF676767)
private val ActionBlue = Color(0xFF007AFF)

/** 资料页上的一个操作按钮。 */
data class ExpandCoverAction(
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit
)

private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun mixColor(a: Color, b: Color, t: Float): Color = lerp(a, b, t)

/** 参考稿像素 × u 得到 Dp。u 本身是 Dp，Compose 只提供 Dp * Float，所以补一个反向运算符。 */
private operator fun Float.times(dp: Dp): Dp = dp * this

/** 行高 1.2 且关闭 font padding 时，字形顶边大约在行盒顶边下方 0.14 倍字号处。 */
private fun glyphInset(fontPx: Float): Float = 0.14f * fontPx

/** 线性区间映射，夹在 0..1。 */
private fun ramp(p: Float, start: Float, end: Float): Float =
    if (end <= start) {
        if (p >= end) 1f else 0f
    } else {
        ((p - start) / (end - start)).coerceIn(0f, 1f)
    }

// ---- 配色曲线：全部由参考稿逐帧取色反推（p 为下拉进度） ----
// 标题/副标题：p≤0.35 还是黑/灰，p=0.66 已经基本全白。
private const val TITLE_COLOR_START = 0.35f
private const val TITLE_COLOR_END = 0.68f
// 按钮图标与文字：蓝 → 白，走得比标题慢，p≈0.96 才全白。
private const val LABEL_COLOR_START = 0.35f
private const val LABEL_COLOR_END = 1.0f
// 按钮底板：纯白 → 约 11% 的白，衰减曲线 0.11 + 0.89·(1-p)^0.7。
private const val BUTTON_ALPHA_MIN = 0.11f
private const val BUTTON_ALPHA_POW = 0.7f
// 返回键底：白圆 → 约 38% 黑圆。
private const val BACK_COLOR_START = 0.34f
private const val BACK_COLOR_END = 0.95f
// 返回箭头：黑 → 白，比底色早得多，p=0.34 时已经全白。
private const val ARROW_COLOR_START = 0.14f
private const val ARROW_COLOR_END = 0.34f
// 模糊：p=0.14 开始，p=0.55 到满。
private const val BLUR_START = 0.14f
private const val BLUR_END = 0.55f
private const val BLUR_MAX = 44f

// ---- 收回段的过冲（参考稿逐帧量出来的） ----
/** 松手回弹允许越过静止位的最大比例：参考稿里约 9%，留到 12% 兜底。 */
private const val OVERSHOOT_MAX = 0.12f
/** 过冲时头像圆缩小的斜率：参考稿里内容过冲 9% 时头像从 160 缩到 117。 */
private const val OVERSHOOT_SHRINK = 2.9f
/** 内容整体下移的行程（卡顶 568 → 908）。 */
private const val CONTENT_TRAVEL = 340f
/** 收回弹簧：阻尼 0.6 对应约 9% 过冲，刚度 220 对应约 0.45s 稳定。 */
private const val COLLAPSE_DAMPING = 0.6f
private const val COLLAPSE_STIFFNESS = 220f

/**
 * 封面矩形关键帧：p, left, top, right, bottom（参考稿 594 宽像素）。
 * p≤0.2 时封面就是跟着内容一起下移的头像圆；之后开始放大，p≈0.88 铺满宽度，
 * 底边要到 p=1 才落到按钮下方 25px 处。中间各帧是参考稿逐帧量出来的实测值。
 */
private val CoverKeyframes = arrayOf(
    floatArrayOf(0f, 217f, 112f, 377f, 272f),
    floatArrayOf(0.2f, 217f, 180f, 377f, 340f),
    floatArrayOf(0.344f, 174f, 132f, 419f, 395f),
    floatArrayOf(0.659f, 68f, 72f, 527f, 613f),
    floatArrayOf(0.885f, 0f, 6f, 594f, 777f),
    floatArrayOf(0.965f, 0f, 0f, 594f, 847f),
    floatArrayOf(0.979f, 0f, 0f, 594f, 863f),
    floatArrayOf(0.991f, 0f, 0f, 594f, 873f),
    floatArrayOf(0.997f, 0f, 0f, 594f, 881f),
    floatArrayOf(1f, 0f, 0f, 594f, 883f)
)

/** 按 p 在关键帧之间线性插值，返回 [left, top, right, bottom]；p<0 是收回过冲段。 */
private fun coverRectAt(p: Float): FloatArray {
    val keys = CoverKeyframes
    val first = keys[0]
    val last = keys[keys.size - 1]
    if (p < first[0]) {
        // 过冲：头像圆以自己中心为基准缩小，并跟着内容一起上移（参考稿里 160 → 117）。
        val cx = (first[1] + first[3]) / 2f
        val cy = (first[2] + first[4]) / 2f + CONTENT_TRAVEL * p
        val half = (first[3] - first[1]) / 2f * (1f + OVERSHOOT_SHRINK * p).coerceIn(0.6f, 1f)
        return floatArrayOf(cx - half, cy - half, cx + half, cy + half)
    }
    if (p >= last[0]) return floatArrayOf(last[1], last[2], last[3], last[4])
    for (i in 0 until keys.size - 1) {
        val a = keys[i]
        val b = keys[i + 1]
        if (p <= b[0]) {
            val t = (p - a[0]) / (b[0] - a[0])
            return floatArrayOf(
                a[1] + (b[1] - a[1]) * t,
                a[2] + (b[2] - a[2]) * t,
                a[3] + (b[3] - a[3]) * t,
                a[4] + (b[4] - a[4]) * t
            )
        }
    }
    return floatArrayOf(last[1], last[2], last[3], last[4])
}

/**
 * @param avatarUrl 头像地址；为空时用内置演示头像（青→蓝渐变 + 绿色蛙），方便离线预览。
 */
@Composable
fun ExpandCoverProfilePage(
    title: String,
    subtitle: String,
    actions: List<ExpandCoverAction>,
    introText: String,
    onBack: () -> Unit,
    introLabel: String = "简介",
    avatarUrl: String? = null,
    modifier: Modifier = Modifier,
    /** 简介卡下方的追加内容；u 是参考稿像素 → Dp 的换算系数，卡片尺寸与简介卡保持一致。 */
    extraContent: @Composable ColumnScope.(u: Dp) -> Unit = {}
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val avatar = rememberCoverAvatar(avatarUrl)
    val progress = remember { Animatable(0f) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val u: Dp = maxWidth / REF_W
        val uPx = with(density) { u.toPx() }
        val widthPx = with(density) { maxWidth.toPx() }
        val statusTopPx = WindowInsets.statusBars.getTop(density).toFloat()

        // 位置、封面、配色全部用同一条进度：手指拖动 1:1 跟手，不做任何滞后；
        // 松手回弹时允许越过静止位一点（参考稿约 9% 过冲）。
        val p = progress.value.coerceIn(-OVERSHOOT_MAX, 1f)

        // 配色各自走自己的区间：标题先白、按钮底板后透、箭头最早变白。
        val titleMix = ramp(p, TITLE_COLOR_START, TITLE_COLOR_END)
        val labelMix = ramp(p, LABEL_COLOR_START, LABEL_COLOR_END)
        val backMix = ramp(p, BACK_COLOR_START, BACK_COLOR_END)
        val arrowMix = ramp(p, ARROW_COLOR_START, ARROW_COLOR_END)
        val buttonAlpha = (BUTTON_ALPHA_MIN + (1f - BUTTON_ALPHA_MIN) *
            (1f - p.coerceAtLeast(0f)).pow(BUTTON_ALPHA_POW)).coerceIn(0f, 1f)

        val buttonsTopRef = mix(BUTTONS_TOP_REST, BUTTONS_TOP_FULL, p)
        val cardTopRef = buttonsTopRef + CARD_TOP_OFFSET

        // ---- 背景：顶部一条白到浅紫的渐变，参考稿里状态栏附近明显更亮 ----
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(PageBg)
                    drawRect(
                        Brush.verticalGradient(
                            colors = listOf(PageBgTop, PageBgTopMid, PageBg),
                            startY = 0f,
                            endY = 0.32f * size.width
                        )
                    )
                }
                .pointerInput(uPx) {
                    val maxDrag = CONTENT_TRAVEL * uPx
                    // 自己累加目标值：snapTo 是异步的，每次都从 progress.value 现读会丢掉同一帧里的位移。
                    var target = 0f
                    detectVerticalDragGestures(
                        onDragStart = {
                            target = progress.value
                            scope.launch { progress.stop() }
                        },
                        onDragEnd = {
                            // 参考稿里封面是"按住才展开"：松手时过半身就保持展开，否则弹回头像。
                            scope.launch {
                                if (progress.value >= 0.5f) {
                                    progress.animateTo(
                                        1f,
                                        spring(dampingRatio = 1f, stiffness = 320f)
                                    )
                                } else {
                                    // 阻尼 0.6：回到静止位后会再往上冲约 9%，和参考稿一致。
                                    progress.animateTo(
                                        0f,
                                        spring(
                                            dampingRatio = COLLAPSE_DAMPING,
                                            stiffness = COLLAPSE_STIFFNESS
                                        )
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                progress.animateTo(
                                    0f,
                                    spring(
                                        dampingRatio = COLLAPSE_DAMPING,
                                        stiffness = COLLAPSE_STIFFNESS
                                    )
                                )
                            }
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            target = (target + dragAmount / maxDrag).coerceIn(0f, 1f)
                            scope.launch { progress.snapTo(target) }
                        }
                    )
                }
        )

        // ---- 封面：p=0 就是头像圆，p=1 铺满到按钮下方；矩形走参考稿实测关键帧 ----
        val coverRect = coverRectAt(p)
        val coverLeft = coverRect[0] * uPx
        val coverTop = coverRect[1] * uPx
        val coverRight = coverRect[2] * uPx
        val coverBottom = coverRect[3] * uPx
        val coverRadius = ((AVATAR_SIZE / 2f) * uPx * (1f - p.coerceAtLeast(0f).pow(1.5f)).pow(1.5f))
            .coerceAtMost(min(coverRight - coverLeft, coverBottom - coverTop) / 2f)
        val blurSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        Canvas(
            modifier = Modifier
                .offset { IntOffset(coverLeft.toInt(), coverTop.toInt()) }
                .size(
                    with(density) { (coverRight - coverLeft).toDp() },
                    with(density) { (coverBottom - coverTop).toDp() }
                )
                .clip(RoundedCornerShape(with(density) { coverRadius.toDp() }))
                .then(
                    if (blurSupported) {
                        Modifier.blur(
                            with(density) {
                                (BLUR_MAX * ramp(p, BLUR_START, BLUR_END) * uPx).toDp()
                            },
                            BlurredEdgeTreatment.Unbounded
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            drawCover(avatar, density, blurSupported, p)
        }

        // ---- 标题：静止居中在头像下方，展开后落到封面左下并变白 ----
        val titleFontDp = u * mix(TITLE_FONT_REST, TITLE_FONT_FULL, p)
        val subFontDp = u * mix(SUB_FONT_REST, SUB_FONT_FULL, p)
        val titleFontPx = with(density) { titleFontDp.toPx() }
        val subFontPx = with(density) { subFontDp.toPx() }
        val titleFont = with(density) { titleFontDp.toSp() }
        val subFont = with(density) { subFontDp.toSp() }
        val titleStyle = TextStyle(
            fontSize = titleFont,
            fontWeight = FontWeight.Bold,
            lineHeight = titleFont * 1.2f,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        )
        val subStyle = TextStyle(
            fontSize = subFont,
            lineHeight = subFont * 1.2f,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        )
        val measurer = rememberTextMeasurer()
        val restTitleWidth = remember(title, u) {
            measurer.measure(
                AnnotatedString(title),
                style = titleStyle.copy(fontSize = with(density) { (u * TITLE_FONT_REST).toSp() })
            ).size.width.toFloat()
        }
        val restSubWidth = remember(subtitle, u) {
            measurer.measure(
                AnnotatedString(subtitle),
                style = subStyle.copy(fontSize = with(density) { (u * SUB_FONT_REST).toSp() })
            ).size.width.toFloat()
        }
        val titleX = mix((widthPx - restTitleWidth) / 2f, CARD_MARGIN * uPx, p)
        val subX = mix((widthPx - restSubWidth) / 2f, CARD_MARGIN * uPx, p)
        val titleGlyphTop = (buttonsTopRef - mix(TITLE_ABOVE_BUTTONS_REST, TITLE_ABOVE_BUTTONS_FULL, p)) * uPx
        val titleBoxTop = titleGlyphTop - glyphInset(titleFontPx)
        val subBoxTop = titleBoxTop + 1.2f * titleFontPx + TITLE_GAP * uPx -
            glyphInset(titleFontPx) - glyphInset(subFontPx)

        Text(
            text = title,
            style = titleStyle,
            color = mixColor(TitleRest, Color.White, titleMix),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .offset { IntOffset(titleX.toInt(), titleBoxTop.toInt()) }
                .width(with(density) { restTitleWidth.toDp() })
        )
        Text(
            text = subtitle,
            style = subStyle,
            color = mixColor(SubtitleRest, Color(0xD9FFFFFF), titleMix),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .offset { IntOffset(subX.toInt(), subBoxTop.toInt()) }
                .width(with(density) { restSubWidth.toDp() })
        )

        // ---- 四个操作按钮：白卡蓝字 → 毛玻璃白字 ----
        Row(
            modifier = Modifier
                .offset { IntOffset(0, (buttonsTopRef * uPx).toInt()) }
                .fillMaxWidth()
                .padding(horizontal = with(density) { (BUTTON_MARGIN * uPx).toDp() }),
            horizontalArrangement = Arrangement.spacedBy(with(density) { (BUTTON_GAP * uPx).toDp() })
        ) {
            actions.take(4).forEach { action ->
                ExpandCoverActionTile(
                    action = action,
                    u = u,
                    p = p,
                    fgMix = labelMix,
                    alpha = buttonAlpha,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // ---- 简介卡 + 后续内容 ----
        Column(
            modifier = Modifier
                .offset { IntOffset(0, (cardTopRef * uPx).toInt()) }
                .fillMaxWidth()
                .padding(horizontal = with(density) { (CARD_MARGIN * uPx).toDp() })
        ) {
            val labelFontPx = with(density) { (u * INTRO_LABEL_FONT).toPx() }
            val bodyFontPx = with(density) { (u * INTRO_BODY_FONT).toPx() }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(u * CARD_RADIUS))
                    .background(Color.White)
                    .padding(
                        horizontal = u * CARD_PADDING,
                        vertical = with(density) { (26f * uPx).toDp() }
                    )
            ) {
                Text(
                    text = introLabel,
                    style = TextStyle(
                        fontSize = with(density) { (u * INTRO_LABEL_FONT).toSp() },
                        lineHeight = with(density) { (u * INTRO_LABEL_FONT).toSp() } * 1.2f,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = IntroLabel
                )
                Spacer(
                    Modifier.height(
                        with(density) {
                            (INTRO_GAP * uPx - glyphInset(labelFontPx) - glyphInset(bodyFontPx))
                                .coerceAtLeast(0f).toDp()
                        }
                    )
                )
                Text(
                    text = introText,
                    style = TextStyle(
                        fontSize = with(density) { (u * INTRO_BODY_FONT).toSp() },
                        lineHeight = with(density) { (u * INTRO_BODY_FONT).toSp() } * 1.2f,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                        fontWeight = FontWeight.Medium
                    ),
                    color = Color.Black
                )
            }
            Spacer(Modifier.height(u * 17f))
            extraContent(u)
        }

        // ---- 返回键：位置固定，白圆黑箭头 → 深色圆白箭头 ----
        val backLeft = (BACK_CENTER_X - BACK_SIZE / 2f) * uPx
        val backTop = max((BACK_CENTER_Y - BACK_SIZE / 2f) * uPx, statusTopPx + 8f * uPx)
        val arrowColor = mixColor(Color.Black, Color.White, arrowMix)
        Box(
            modifier = Modifier
                .offset { IntOffset(backLeft.toInt(), backTop.toInt()) }
                .size(u * BACK_SIZE)
                .shadow(
                    elevation = mix(1.5f, 0f, backMix).dp,
                    shape = CircleShape,
                    ambientColor = Color(0x14000000),
                    spotColor = Color(0x14000000)
                )
                .clip(CircleShape)
                .background(mixColor(Color.White, Color(0x61000000), backMix))
                .clickable { onBack() },
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(width = u * 16f, height = u * 30f)) {
                val w = size.width
                val h = size.height
                val path = Path().apply {
                    moveTo(w * 0.72f, h * 0.1f)
                    lineTo(w * 0.28f, h * 0.5f)
                    lineTo(w * 0.72f, h * 0.9f)
                }
                drawPath(
                    path = path,
                    color = arrowColor,
                    style = Stroke(
                        width = 3f * uPx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}

@Composable
private fun ExpandCoverActionTile(
    action: ExpandCoverAction,
    u: Dp,
    p: Float,
    fgMix: Float,
    alpha: Float,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val shape = RoundedCornerShape(u * BUTTON_RADIUS)
    val fg = mixColor(ActionBlue, Color.White, fgMix)
    Column(
        modifier = modifier
            .height(u * BUTTON_H)
            .shadow(
                elevation = mix(1.5f, 0f, ramp(p, LABEL_COLOR_START, 0.9f)).dp,
                shape = shape,
                ambientColor = Color(0x14000000),
                spotColor = Color(0x14000000)
            )
            .clip(shape)
            .background(Color.White.copy(alpha = alpha))
            .clickable { action.onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = action.icon,
            contentDescription = action.label,
            tint = fg,
            modifier = Modifier.size(u * 32f)
        )
        Spacer(Modifier.height(u * 10f))
        Text(
            text = action.label,
            style = TextStyle(
                fontSize = with(density) { (u * 17f).toSp() },
                lineHeight = with(density) { (u * 17f).toSp() },
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 画封面内容：头像按封面宽度等比铺开、顶对齐，下面用头像最后一行拉伸补齐（等效边缘 clamp）。
 * API 31+ 交给外层 Modifier.blur；低版本在这里降采样再放大，得到同样的糊感。
 */
private fun DrawScope.drawCover(
    avatar: ImageBitmap?,
    density: Density,
    blurSupported: Boolean,
    p: Float
) {
    val bitmap = avatar ?: return
    if (blurSupported || p <= 0.01f) {
        drawCoverImage(bitmap, size)
    } else {
        val down = mix(1f, 26f, p.coerceAtLeast(0f))
        val sw = (size.width / down).toInt().coerceIn(6, 1024)
        val sh = (size.height / down).toInt().coerceIn(6, 1024)
        val small = ImageBitmap(sw, sh)
        CanvasDrawScope().draw(
            density = density,
            layoutDirection = LayoutDirection.Ltr,
            canvas = ComposeCanvas(small),
            size = Size(sw.toFloat(), sh.toFloat())
        ) {
            drawCoverImage(bitmap, size)
        }
        drawImage(
            image = small,
            dstSize = IntSize(size.width.toInt(), size.height.toInt()),
            filterQuality = FilterQuality.Low
        )
    }
    // 封面整体比原图暗、底部更暗，保证白字可读；静止态不压暗。
    if (p > 0f) {
        drawRect(
            Brush.verticalGradient(
                colors = listOf(Color(0x14000000), Color(0x42000000)),
                startY = 0f,
                endY = size.height
            )
        )
    }
}

private fun DrawScope.drawCoverImage(avatar: ImageBitmap, dst: Size) {
    val iw = avatar.width.toFloat()
    val ih = avatar.height.toFloat()
    if (iw <= 0f || ih <= 0f || dst.width <= 0f) return
    // 参考稿里头像按封面宽度等比放大、顶对齐：静止态刚好填满头像圆，
    // 展开后头像本体落在封面上半部，下面用头像最后一行拉伸补齐（等效边缘 clamp）。
    val drawH = ih * (dst.width / iw)
    val dstW = dst.width.toInt().coerceAtLeast(1)
    drawImage(
        image = avatar,
        dstOffset = IntOffset(0, 0),
        dstSize = IntSize(dstW, drawH.toInt().coerceAtLeast(1)),
        filterQuality = FilterQuality.Medium
    )
    val gap = dst.height - drawH
    if (gap > 0.5f) {
        drawImage(
            image = avatar,
            srcOffset = IntOffset(0, avatar.height - 1),
            srcSize = IntSize(avatar.width, 1),
            dstOffset = IntOffset(0, drawH.toInt()),
            dstSize = IntSize(dstW, gap.toInt().coerceAtLeast(1)),
            filterQuality = FilterQuality.Medium
        )
    }
}

@Composable
private fun rememberCoverAvatar(url: String?): ImageBitmap? {
    val context = LocalContext.current
    var bitmap by remember(url) { mutableStateOf(url?.let { ImageMemoryCache.get(it) }) }
    LaunchedEffect(url) {
        val target = url ?: return@LaunchedEffect
        if (bitmap == null) {
            bitmap = withContext(Dispatchers.IO) {
                loadScaledBitmap(context, target, 512)?.also { ImageMemoryCache.put(target, it) }
            }
        }
    }
    val loaded = bitmap
    return remember(loaded, url) {
        loaded?.asImageBitmap() ?: if (url == null) demoAvatar().asImageBitmap() else null
    }
}

/** 内置演示头像：青→蓝竖向渐变 + 绿色蛙，展开成封面后的色彩分布与参考稿一致。 */
private fun demoAvatar(size: Int = 512): Bitmap {
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    val s = size.toFloat()
    val bg = android.graphics.Paint().apply {
        isAntiAlias = true
        shader = android.graphics.LinearGradient(
            0f, 0f, 0f, s,
            intArrayOf(0xFF52C6C3.toInt(), 0xFF4CA5CC.toInt(), 0xFF4B87D5.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            android.graphics.Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, s, s, bg)

    val body = android.graphics.Paint().apply {
        isAntiAlias = true
        color = 0xFF6AB533.toInt()
    }
    val outline = android.graphics.Paint().apply {
        isAntiAlias = true
        color = 0xFF1B4201.toInt()
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = s * 0.02f
    }
    val bodyRect = android.graphics.RectF(s * 0.2f, s * 0.4f, s * 0.8f, s * 0.88f)
    canvas.drawOval(bodyRect, body)
    canvas.drawOval(bodyRect, outline)

    val white = android.graphics.Paint().apply { isAntiAlias = true; color = 0xFFFFFFFF.toInt() }
    val black = android.graphics.Paint().apply { isAntiAlias = true; color = 0xFF101010.toInt() }
    listOf(0.36f, 0.64f).forEach { cx ->
        canvas.drawCircle(s * cx, s * 0.3f, s * 0.1f, white)
        canvas.drawCircle(s * cx, s * 0.3f, s * 0.1f, outline)
        canvas.drawCircle(s * cx, s * 0.31f, s * 0.045f, black)
    }

    val mouth = android.graphics.Paint().apply {
        isAntiAlias = true
        color = 0xFFE22A02.toInt()
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = s * 0.035f
        strokeCap = android.graphics.Paint.Cap.ROUND
    }
    canvas.drawArc(
        android.graphics.RectF(s * 0.33f, s * 0.5f, s * 0.67f, s * 0.72f),
        20f, 140f, false, mouth
    )
    return bmp
}

/** 演示页：个人主页信息版，用来预览「头像展开成封面」的个人资料页效果。 */
@Composable
fun ExpandCoverProfileDemoPage(onBack: () -> Unit) {
    ExpandCoverProfilePage(
        title = "林知夏",
        subtitle = "微信号：wxid_lin_2023",
        introLabel = "个性签名",
        introText = "慢慢来，比较快。约拍私信。",
        onBack = onBack,
        actions = listOf(
            ExpandCoverAction(Icons.AutoMirrored.Outlined.Chat, "发消息") {},
            ExpandCoverAction(Icons.Outlined.PersonAdd, "关注") {},
            ExpandCoverAction(Icons.AutoMirrored.Outlined.HelpOutline, "提问") {},
            ExpandCoverAction(Icons.Outlined.MoreHoriz, "更多") {}
        ),
        extraContent = { u ->
            ExpandCoverInfoCard(u, "资料") {
                ExpandCoverInfoRow(u, "学校", "XX大学 · 计算机学院 · 2023 级")
                ExpandCoverInfoRow(u, "信用", "86 · 优秀")
                ExpandCoverInfoRow(u, "关注 / 粉丝", "128 / 2,306")
                ExpandCoverInfoRow(u, "兴趣", "摄影 · 滑板 · 辩论")
                ExpandCoverInfoRow(u, "徽章", "校园达人 · 守信标兵")
            }
            Spacer(Modifier.height(u * 17f))
            ExpandCoverInfoCard(u, "社交说明书") {
                Spacer(Modifier.height(u * 6f))
                ExpandCoverInfoChip(u, "INFP")
                Spacer(Modifier.height(u * 10f))
                ExpandCoverInfoText(u, "慢热但真诚，每条都会认真看。")
            }
        }
    )
}

/** 资料页里的白卡：圆角、边距、字号都跟简介卡走同一套参考稿像素。 */
@Composable
private fun ExpandCoverInfoCard(
    u: Dp,
    label: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    val labelFont = with(density) { (u * INTRO_LABEL_FONT).toSp() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(u * CARD_RADIUS))
            .background(Color.White)
            .padding(horizontal = u * CARD_PADDING, vertical = u * 26f)
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontSize = labelFont,
                lineHeight = labelFont * 1.2f,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = IntroLabel
        )
        content()
    }
}

/** 资料行：左侧灰色键、右侧黑色值，单行省略。 */
@Composable
private fun ExpandCoverInfoRow(u: Dp, key: String, value: String) {
    val density = LocalDensity.current
    val keyFont = with(density) { (u * INTRO_LABEL_FONT).toSp() }
    val valueFont = with(density) { (u * INTRO_BODY_FONT).toSp() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = u * 7f),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = key,
            style = TextStyle(
                fontSize = keyFont,
                lineHeight = keyFont * 1.2f,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = IntroLabel,
            maxLines = 1,
            modifier = Modifier.width(u * 150f)
        )
        Text(
            text = value,
            style = TextStyle(
                fontSize = valueFont,
                lineHeight = valueFont * 1.2f,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                fontWeight = FontWeight.Medium
            ),
            color = Color.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

/** MBTI 这类小标签：浅蓝底 + 品牌蓝字。 */
@Composable
private fun ExpandCoverInfoChip(u: Dp, text: String) {
    val density = LocalDensity.current
    val font = with(density) { (u * INTRO_LABEL_FONT).toSp() }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(u * 10f))
            .background(Color(0x14007AFF))
            .padding(horizontal = u * 12f, vertical = u * 5f)
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontSize = font,
                lineHeight = font * 1.2f,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                fontWeight = FontWeight.Bold
            ),
            color = ActionBlue
        )
    }
}

/** 卡片正文：与简介卡正文同字号、同字重。 */
@Composable
private fun ExpandCoverInfoText(u: Dp, text: String) {
    val density = LocalDensity.current
    val font = with(density) { (u * INTRO_BODY_FONT).toSp() }
    Text(
        text = text,
        style = TextStyle(
            fontSize = font,
            lineHeight = font * 1.2f,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            fontWeight = FontWeight.Medium
        ),
        color = Color.Black
    )
}

package com.pocketagent.app.ui.screens.im

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Muse AI 聊天页。
 *
 * 全部颜色与尺寸都来自参考图（1125×2436，1dp ≈ 3px）的像素实测：
 * 页面底 #FCFCFC；蓝气泡 #B8DBFD（左边距 71dp、右边距 16dp、圆角 21dp）；
 * 灰气泡 #EAE9EC（左边距 16.7dp、宽 320dp、圆角 20dp）；
 * 悬浮头部：菜单圆键 44dp、头像 67dp、电话+礼物胶囊 100×44dp；
 * 头像下的「Muse · 生成第二段」标签 118×42dp；
 * 输入栏 344×44dp、底部工具条 335×60dp。
 *
 * 动画（点头像展开成资料页）暂未实现。
 */
internal object MuseChatColors {
    val page = Color(0xFFFCFCFC)
    val bubbleBlue = Color(0xFFB8DBFD)
    val bubbleGray = Color(0xFFEAE9EC)
    val bubbleText = Color(0xFF08111C)
    val ink = Color(0xFF0A0A0A)
    val menuButton = Color(0xFFF3F4F7)
    val pillStart = Color(0xFFBEDAF3)
    val pillEnd = Color(0xFFD2E9FF)
    val pillBorder = Color(0xFFE0F1FF)
    val chip = Color(0xFFC2E4FE)
    val chipBorder = Color(0xFFD8EEFF)
    val chipSub = Color(0xFF8A8A8E)
    val inputBar = Color(0xFFFBFBFB)
    val inputBorder = Color(0xFFE7E7EA)
    val placeholder = Color(0xFFB0B0B5)
    val toolbar = Color(0xFFFBFBFB)
    val toolbarBorder = Color(0xFFE7E7EA)
    val toolbarSelected = Color(0xFFE8E8E8)
    val reaction = Color(0xFFEAE9EC)
}

private val MuseBubbleTextStyle = TextStyle(
    fontSize = 16.5.sp,
    lineHeight = 21.3.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)

/** 参考图里的长气泡文案，换行位置按参考图实测行宽固定。 */
private val MUSE_BLUE_PARAGRAPHS = listOf(
    "1. 开场用航拍全景交代家庭环境，镜头缓慢推进。",
    "2. 中段用中景记录一家人围坐吃饭、聊天的日常。",
    "3. 镜头包含特写镜头、推进镜头、\n自然光镜头，捕捉生活环境细节\n场景，镜头语言简洁不单调。",
    "4. 全程无裸露、无敏感画面、\n无不良导向，内容符合学校德育作\n业审核标准。",
    "5. 自动匹配4分钟完整时长，画面\n衔接丝滑、转场淡入淡出、节奏舒\n缓不急促。",
    "6. 整体主旨突出：家风正、家道\n兴、孝亲敬老、勤俭善良、邻里和\n睦、美德传承。",
    "结尾字幕文案（视频最后5秒定\n格）",
    "定格大字字幕：\n「涵养家庭美德，传承优良家风\n以小家温情，筑时代新风」",
    "整体氛围：温暖、治愈、正向、朴\n素、庄重，适合课程作业提交"
)

@Composable
fun MuseChatPage(onBack: () -> Unit) {
    val density = LocalDensity.current
    val statusTop = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
    val navBottom = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    val bottomInset = maxOf(navBottom, 12.dp)

    // 参考图：头部顶边距屏幕顶 50dp（状态栏 44dp + 6dp）
    val headerTop = statusTop + 6.dp
    // 参考图：标签顶边 116dp = 头部顶边 + 66dp；顶部磨砂带底边与标签顶边对齐
    val chipTop = headerTop + 66.dp
    // 底部：输入栏 44dp + 10dp 间距 + 工具条 60dp
    val bottomStack = 44.dp + 10.dp + 60.dp
    // 灰气泡底边到输入栏顶边 24dp
    val contentBottomPad = bottomInset + bottomStack + 24.dp

    val scroll = rememberScrollState()
    val anchored = remember { mutableStateOf(false) }
    LaunchedEffect(scroll.maxValue) {
        if (!anchored.value && scroll.maxValue > 0) {
            scroll.scrollTo(scroll.maxValue)
            anchored.value = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MuseChatColors.page)
    ) {
        val viewportHeight = maxHeight

        // ---- 1. 消息正文：可滚动、底部对齐，默认停在最底（与参考图一致） ----
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = contentBottomPad)
                .verticalScroll(scroll),
            verticalArrangement = Arrangement.Bottom
        ) {
            MuseChatMessages()
        }

        // ---- 2. 顶部磨砂带：同一份正文再画一遍并做高斯模糊，裁到头部区域 ----
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .height(chipTop)
                .clipToBounds()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(viewportHeight)
                    .offset { IntOffset(0, -scroll.value) }
                    .blur(3.dp, BlurredEdgeTreatment.Unbounded)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = contentBottomPad),
                    verticalArrangement = Arrangement.Bottom
                ) {
                    MuseChatMessages()
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MuseChatColors.page.copy(alpha = 0.30f))
            )
        }

        // ---- 3. 悬浮头部：菜单键 / 头像 / 电话+礼物胶囊 / Muse 标签 ----
        MuseMenuButton(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = 15.dp, y = headerTop),
            onClick = onBack
        )
        MuseAvatar(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = headerTop)
        )
        MuseActionPill(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-16).dp, y = headerTop)
        )
        MuseChip(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = chipTop)
        )

        // ---- 4. 底部输入栏 + 工具条 ----
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = bottomInset)
        ) {
            MuseInputBar(modifier = Modifier.padding(horizontal = 15.5.dp))
            Spacer(Modifier.height(10.dp))
            MuseToolbar(modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
private fun MuseChatMessages() {
    Column(modifier = Modifier.fillMaxWidth()) {
        // 蓝色长气泡
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 71.dp, end = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(21.dp))
                    .background(MuseChatColors.bubbleBlue)
                    .padding(horizontal = 17.dp, vertical = 12.dp)
            ) {
                MUSE_BLUE_PARAGRAPHS.forEachIndexed { index, paragraph ->
                    if (index > 0) Spacer(Modifier.height(15.7.dp))
                    Text(
                        text = paragraph,
                        style = MuseBubbleTextStyle,
                        color = MuseChatColors.bubbleText
                    )
                }
            }
            // 👍 回应按钮：压在气泡右下角，圆心在气泡底边下方 2.7dp
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-6.3).dp, y = 18.7.dp)
                    .size(32.dp)
                    .shadow(
                        elevation = 4.dp,
                        shape = CircleShape,
                        ambientColor = Color(0x1F000000),
                        spotColor = Color(0x29000000)
                    )
                    .clip(CircleShape)
                    .background(MuseChatColors.reaction),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "👍", fontSize = 14.sp)
            }
        }

        Spacer(Modifier.height(30.dp))

        // 灰色气泡
        Column(
            modifier = Modifier
                .padding(start = 16.7.dp)
                .fillMaxWidth()
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MuseChatColors.bubbleGray)
                .padding(horizontal = 16.3.dp, vertical = 12.dp)
        ) {
            Text(
                text = "我先按你的分镜生成第一分钟的 6 段，\n再拼起来。",
                style = MuseBubbleTextStyle,
                color = MuseChatColors.bubbleText
            )
        }
    }
}

/** 左侧菜单圆键：44dp，两道 20.7dp 的横线。 */
@Composable
private fun MuseMenuButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .size(44.dp)
            .shadow(
                elevation = 4.dp,
                shape = CircleShape,
                ambientColor = Color(0x14000000),
                spotColor = Color(0x1A000000)
            )
            .clip(CircleShape)
            .background(MuseChatColors.menuButton)
            .border(1.dp, Color.White, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val half = 9.35.dp.toPx()
            val stroke = 2.dp.toPx()
            val dy = 4.dp.toPx()
            drawLine(
                color = MuseChatColors.ink,
                start = Offset(center.x - half, center.y - dy),
                end = Offset(center.x + half, center.y - dy),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
            drawLine(
                color = MuseChatColors.ink,
                start = Offset(center.x - half, center.y + dy),
                end = Offset(center.x + half, center.y + dy),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}

/** 头像：白色圆环 + 手捧发光球的小玩偶。 */
@Composable
fun MuseAvatar(modifier: Modifier = Modifier, avatarSize: Dp = 67.dp) {
    Box(
        modifier = modifier
            .size(avatarSize)
            .shadow(
                elevation = 6.dp,
                shape = CircleShape,
                ambientColor = Color(0x1A000000),
                spotColor = Color(0x26000000)
            )
            .clip(CircleShape)
            .background(Color.White)
            .padding(3.3.dp)
            .clip(CircleShape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val s = size.minDimension
            fun at(x: Float, y: Float) = Offset(x * s, y * s)

            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFFFCF9F4), Color(0xFFF2E9DB))
                )
            )

            val body = Color(0xFFEAD8C0)
            val bodyDark = Color(0xFFE0CCB0)
            // 身体
            drawRoundRect(
                color = body,
                topLeft = at(0.27f, 0.50f),
                size = Size(0.46f * s, 0.46f * s),
                cornerRadius = CornerRadius(0.17f * s, 0.17f * s)
            )
            // 手
            drawOval(color = body, topLeft = at(0.15f, 0.60f), size = Size(0.15f * s, 0.22f * s))
            drawOval(color = body, topLeft = at(0.70f, 0.60f), size = Size(0.15f * s, 0.22f * s))
            // 脚
            drawOval(color = bodyDark, topLeft = at(0.31f, 0.88f), size = Size(0.15f * s, 0.10f * s))
            drawOval(color = bodyDark, topLeft = at(0.54f, 0.88f), size = Size(0.15f * s, 0.10f * s))
            // 头
            drawCircle(color = Color(0xFFF3E4CF), radius = 0.21f * s, center = at(0.5f, 0.38f))
            // 眼睛
            drawCircle(color = Color(0xFF3A2E28), radius = 0.022f * s, center = at(0.43f, 0.38f))
            drawCircle(color = Color(0xFF3A2E28), radius = 0.022f * s, center = at(0.57f, 0.38f))
            // 腮红
            drawCircle(
                color = Color(0xFFF5B9A8).copy(alpha = 0.7f),
                radius = 0.035f * s,
                center = at(0.37f, 0.43f)
            )
            drawCircle(
                color = Color(0xFFF5B9A8).copy(alpha = 0.7f),
                radius = 0.035f * s,
                center = at(0.63f, 0.43f)
            )
            // 嘴
            drawArc(
                color = Color(0xFF3A2E28),
                startAngle = 20f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = at(0.465f, 0.412f),
                size = Size(0.07f * s, 0.05f * s),
                style = Stroke(width = 0.012f * s, cap = StrokeCap.Round)
            )
            // 手心的发光球
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFFFFF),
                        Color(0xFFC9B8FF),
                        Color(0xFF9F8CFF).copy(alpha = 0f)
                    ),
                    center = at(0.5f, 0.70f),
                    radius = 0.17f * s
                ),
                radius = 0.17f * s,
                center = at(0.5f, 0.70f)
            )
        }
    }
}

/** 右上角电话 + 礼物胶囊：100×44dp，左上到右下的浅蓝渐变。 */
@Composable
private fun MuseActionPill(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .size(width = 100.dp, height = 44.dp)
            .shadow(
                elevation = 4.dp,
                shape = CircleShape,
                ambientColor = Color(0x14000000),
                spotColor = Color(0x1A000000)
            )
            .clip(CircleShape)
            .background(
                Brush.linearGradient(listOf(MuseChatColors.pillStart, MuseChatColors.pillEnd))
            )
            .border(1.dp, MuseChatColors.pillBorder, CircleShape)
            .padding(start = 16.dp, end = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Call,
            contentDescription = "语音通话",
            tint = MuseChatColors.ink,
            modifier = Modifier.size(21.dp)
        )
        Icon(
            imageVector = Icons.Outlined.CardGiftcard,
            contentDescription = "送礼物",
            tint = MuseChatColors.ink,
            modifier = Modifier.size(21.dp)
        )
    }
}

/** 头像下的小牌：118×42dp，半透明浅蓝，叠在气泡上。 */
@Composable
private fun MuseChip(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .size(width = 118.dp, height = 42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MuseChatColors.chip.copy(alpha = 0.86f))
            .border(1.dp, MuseChatColors.chipBorder, RoundedCornerShape(10.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Muse",
            color = Color.Black,
            fontSize = 15.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Bold
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = "🎬", fontSize = 12.sp)
            Spacer(Modifier.width(3.dp))
            Text(
                text = "生成第二段",
                color = MuseChatColors.chipSub,
                fontSize = 13.sp,
                lineHeight = 15.sp
            )
        }
    }
}

/** 输入栏：344×44dp 全圆角，+ / 发消息 / 麦克风 / 蓝色停止键。 */
@Composable
private fun MuseInputBar(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(CircleShape)
            .background(MuseChatColors.inputBar)
            .border(1.dp, MuseChatColors.inputBorder, CircleShape)
            .padding(start = 15.3.dp, end = 3.5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(modifier = Modifier.size(15.dp)) {
            val stroke = 2.dp.toPx()
            drawLine(
                color = MuseChatColors.ink,
                start = Offset(size.width / 2f, 0f),
                end = Offset(size.width / 2f, size.height),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
            drawLine(
                color = MuseChatColors.ink,
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
        Spacer(Modifier.width(14.7.dp))
        Text(
            text = "发消息",
            color = MuseChatColors.placeholder,
            fontSize = 15.sp
        )
        Spacer(Modifier.weight(1f))
        Icon(
            imageVector = Icons.Outlined.Mic,
            contentDescription = "语音输入",
            tint = MuseChatColors.ink,
            modifier = Modifier.size(17.dp)
        )
        Spacer(Modifier.width(20.2.dp))
        Box(
            modifier = Modifier
                .size(35.dp)
                .clip(CircleShape)
                .background(MuseChatColors.bubbleBlue),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(13.dp)
                    .clip(RoundedCornerShape(3.5.dp))
                    .background(MuseChatColors.ink)
            )
        }
    }
}

/** 底部工具条：335×60dp 全圆角，5 个图标，中心间距 61dp，第一个带选中胶囊。 */
@Composable
private fun MuseToolbar(modifier: Modifier = Modifier) {
    val icons: List<Pair<ImageVector, Int>> = listOf(
        Icons.Outlined.ChatBubbleOutline to 28,
        Icons.Outlined.Newspaper to 24,
        Icons.Outlined.Lightbulb to 19,
        Icons.Outlined.CheckBox to 24,
        Icons.Outlined.Category to 21
    )
    Row(
        modifier = modifier
            .width(335.dp)
            .height(60.dp)
            .clip(CircleShape)
            .background(MuseChatColors.toolbar)
            .border(1.dp, MuseChatColors.toolbarBorder, CircleShape),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        icons.forEachIndexed { index, (icon, iconSize) ->
            if (index > 0) Spacer(Modifier.width(37.dp))
            Box(
                modifier = Modifier.size(24.dp),
                contentAlignment = Alignment.Center
            ) {
                if (index == 0) {
                    Box(
                        modifier = Modifier
                            .size(width = 82.dp, height = 47.dp)
                            .clip(CircleShape)
                            .background(MuseChatColors.toolbarSelected)
                    )
                }
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MuseChatColors.ink,
                    modifier = Modifier.size(iconSize.dp)
                )
            }
        }
    }
}

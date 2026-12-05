package com.pocketagent.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

/**
 * 聊天模块的公共视觉件，配色与尺度按微信那套来：
 * 页面灰底、纯白列表、绿 #07C160 做强调、自己说的话是浅绿气泡 #95EC69。
 *
 * 头像不用图片资源，按 seed 取一组渐变 + 名字首字，列表里每个人颜色可区分，
 * 形状统一成微信那样的 4dp 圆角方块，而不是圆形。
 */
object ImColors {
    /** 页面底色（会话列表 / 聊天页的灰底） */
    val bg = Color(0xFFEDEDED)

    /** 列表、顶栏、输入区的白面 */
    val surface = Color(0xFFFFFFFF)

    /** 主绿：选中态、发送按钮、开关 */
    val green = Color(0xFF07C160)

    /** 绿色文字（选中 tab 用深一档，压在白底上才够对比） */
    val greenText = Color(0xFF06A452)

    /** 自己发出的气泡 */
    val selfBubble = Color(0xFF95EC69)

    /** 未读红点，全篇只出现在头像右上角与底栏 */
    val unread = Color(0xFFFA5151)

    /** 链接与可点文字的蓝 */
    val link = Color(0xFF576B95)

    val text = Color(0xFF191919)
    val textSub = Color(0xFF888888)
    val textMuted = Color(0xFF949494)
    val hairline = Color(0xFFE5E5E5)
    val press = Color(0xFFF2F2F2)
    val inputBar = Color(0xFFF7F7F7)
    val fieldFill = Color(0xFFEDEDED)

    /** 小助手（AI）的气泡底色与标识色：淡紫，一眼区分于真人 */
    val aiBubble = Color(0xFFF0EEFF)
    val aiAccent = Color(0xFF6E5BF0)

    /** 功能入口的彩色底（通讯录、发现两页的方块图标） */
    val iconOrange = Color(0xFFFA9D3B)
    val iconGreen = Color(0xFF07C160)
    val iconBlue = Color(0xFF3E7BFA)
    val iconRed = Color(0xFFFA5151)
    val iconPurple = Color(0xFF7D5AF5)
    val iconTeal = Color(0xFF12B7A6)
    val iconYellow = Color(0xFFF5B50A)
}

private val avatarPalettes = listOf(
    listOf(Color(0xFF6C7BFF), Color(0xFF4356DC)),
    listOf(Color(0xFFFF9A7A), Color(0xFFFF6A4C)),
    listOf(Color(0xFF5FC7A8), Color(0xFF2E9C7E)),
    listOf(Color(0xFF9A86FF), Color(0xFF6553E0)),
    listOf(Color(0xFFE8AC4A), Color(0xFFD3742C)),
    listOf(Color(0xFF55B7E3), Color(0xFF2E86C8)),
    listOf(Color(0xFFF083AC), Color(0xFFD64E85)),
    listOf(Color(0xFF8FB0C9), Color(0xFF5C7A94))
)

/** 头像配色的原始色值，供需要自己画渐变的界面（如配色选择器）复用。 */
fun imAvatarBrushColors(seed: Int): List<Color> =
    avatarPalettes[abs(seed) % avatarPalettes.size]

fun imAvatarBrush(seed: Int): Brush {
    val palette = avatarPalettes[abs(seed) % avatarPalettes.size]
    return Brush.linearGradient(palette)
}

/** 微信风格头像：4dp 圆角方块。 */
@Composable
fun ImAvatar(
    text: String,
    seed: Int,
    size: Dp,
    modifier: Modifier = Modifier,
    online: Boolean = false,
    group: Boolean = false
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(4.dp))
            .background(imAvatarBrush(seed)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text.take(1),
            color = Color.White,
            fontSize = (size.value * 0.4f).sp,
            fontWeight = FontWeight.Medium
        )
    }
}

/** 气泡形状：微信四角都收 4dp，不放尖角。 */
fun imBubbleShape(fromMe: Boolean): RoundedCornerShape = RoundedCornerShape(4.dp)

private val weekLabels = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

fun imClock(ts: Long): String {
    val t = Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault())
    return "%02d:%02d".format(t.hour, t.minute)
}

private fun imLocalDate(ts: Long): LocalDate =
    Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).toLocalDate()

/** 会话列表右侧的时间：今天只给时分，昨天给「昨天」，一周内给星期，再往前给日期。 */
fun imListTime(ts: Long): String {
    if (ts <= 0L) return ""
    val today = LocalDate.now()
    val day = imLocalDate(ts)
    return when {
        day == today -> imClock(ts)
        day == today.minusDays(1) -> "昨天"
        day.isAfter(today.minusDays(7)) -> weekLabels[day.dayOfWeek.value - 1]
        day.year == today.year -> "${day.monthValue}月${day.dayOfMonth}日"
        else -> "${day.year}/${day.monthValue}/${day.dayOfMonth}"
    }
}

/** 聊天页里的时间分隔：今天 / 昨天 / 周三 / 12月3日 12:05 */
fun imDayLabel(ts: Long): String {
    val today = LocalDate.now()
    val day = imLocalDate(ts)
    return when {
        day == today -> "今天 ${imClock(ts)}"
        day == today.minusDays(1) -> "昨天 ${imClock(ts)}"
        day.isAfter(today.minusDays(7)) -> "${weekLabels[day.dayOfWeek.value - 1]} ${imClock(ts)}"
        day.year == today.year -> "${day.monthValue}月${day.dayOfMonth}日 ${imClock(ts)}"
        else -> "${day.year}年${day.monthValue}月${day.dayOfMonth}日 ${imClock(ts)}"
    }
}

/** 两条消息间隔超过 5 分钟才打时间戳，避免每条都挂时间。 */
fun imShouldShowTime(prev: Long?, current: Long): Boolean {
    if (prev == null) return true
    val prevDate = imLocalDate(prev)
    val currentDate = imLocalDate(current)
    if (prevDate != currentDate) return true
    return current - prev > 5 * 60_000L
}

/** 聊天页表情面板的emoji，保持 4 行 * 8 列铺满。 */
val imEmojiCatalog: List<String> = listOf(
    "😀", "😄", "😁", "😆", "😅", "😂", "🙂", "😉",
    "😍", "🥰", "😘", "😜", "🤪", "🤔", "🤗", "😴",
    "😎", "🥳", "😭", "😤", "😡", "🥺", "😱", "🤯",
    "👍", "👌", "🙏", "👏", "💪", "🤝", "✌️", "🫶"
)

/** 直接取系统当前时间做「刚刚」类文案用。 */
fun imNow(): Long = System.currentTimeMillis()

/** 底栏未读数字的短写法：>99 折成 99+。 */
fun imBadgeText(count: Int): String = if (count > 99) "99+" else "$count"

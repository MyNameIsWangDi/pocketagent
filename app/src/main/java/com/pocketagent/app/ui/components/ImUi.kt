package com.pocketagent.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
 * 聊天模块的公共视觉件：渐变头像、气泡形状、时间文案。
 *
 * 头像不用图片资源，按 seed 取一组渐变 + 名字首字，
 * 既保证列表里每个人颜色可区分，也不依赖网络。
 */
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

@Composable
fun ImAvatar(
    text: String,
    seed: Int,
    size: Dp,
    modifier: Modifier = Modifier,
    online: Boolean = false,
    group: Boolean = false
) {
    val shape = if (group) RoundedCornerShape(size * 0.3f) else CircleShape
    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(imAvatarBrush(seed)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text.take(1),
                color = Color.White,
                fontSize = (size.value * 0.4f).sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        // 在线小绿点：外圈用页面底色描一圈，避免贴在头像上糊成一团
        if (online) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(size * 0.26f)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
                    .padding(size * 0.05f)
                    .background(Color(0xFF3AC569), CircleShape)
            )
        }
    }
}

/** 气泡形状：靠头像那一侧的下角收窄，做出「贴着头像」的社交软件手感。 */
fun imBubbleShape(fromMe: Boolean): RoundedCornerShape = RoundedCornerShape(
    topStart = 20.dp,
    topEnd = 20.dp,
    bottomStart = if (fromMe) 20.dp else 6.dp,
    bottomEnd = if (fromMe) 6.dp else 20.dp
)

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

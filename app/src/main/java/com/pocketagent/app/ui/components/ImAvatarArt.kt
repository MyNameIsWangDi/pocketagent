package com.pocketagent.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.unit.sp
import kotlin.math.abs

/**
 * 默认头像的两套画法：
 *
 * - 用户：沿用 seed 决定的双色渐变，叠一层玻璃高光和右下体积光让纯色有球感，
 *   中间放首字；昵称为空时画人形剪影，不再出现「?」。
 * - 群聊：不显示文字，用 2×2 四色圆角拼块表达「多人」，四色由 seed 决定，
 *   底色是极浅的冷灰，保证在浅色会话列表里不抢眼。
 *
 * 真实头像只要加载成功就会盖在上面，这里只负责兜底。
 */
@Composable
fun ImAvatarDefaultArt(text: String, seed: Int, size: Dp, group: Boolean) {
    if (group) {
        ImGroupAvatarArt(seed, size)
        return
    }

    // 上半柔光 + 右下体积光，纯渐变也会有一点立体的错觉。
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.20f),
                    0.55f to Color.White.copy(alpha = 0.04f),
                    1f to Color.Transparent
                )
            )
    )
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomEnd) {
        Box(
            Modifier
                .offset(x = size * 0.30f, y = size * 0.36f)
                .size(size * 0.90f)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.07f))
        )
    }

    val glyph = text.trim().take(1)
    if (glyph.isBlank()) {
        ImPersonGlyph(size)
    } else {
        Text(
            text = glyph,
            color = Color.White,
            fontSize = (size.value * 0.42f).sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/** 群聊默认底色：极浅冷灰，只做承载四色块的底板。 */
fun imGroupAvatarBrush(): Brush = Brush.linearGradient(
    listOf(Color(0xFFF5F8FC), Color(0xFFE3EAF4))
)

@Composable
private fun ImGroupAvatarArt(seed: Int, size: Dp) {
    val pad = size * 0.17f
    val gap = size * 0.07f
    val radius = size * 0.17f
    val base = abs(seed)
    val tiles = listOf(0, 3, 5, 7).map { step -> imAvatarBrushColors(base + step) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(pad),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
            GroupTile(tiles[0], radius, Modifier.weight(1f))
            GroupTile(tiles[1], radius, Modifier.weight(1f))
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
            GroupTile(tiles[2], radius, Modifier.weight(1f))
            GroupTile(tiles[3], radius, Modifier.weight(1f))
        }
    }
}

@Composable
private fun GroupTile(palette: List<Color>, radius: Dp, modifier: Modifier) {
    Box(
        modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(radius))
            .background(Brush.linearGradient(palette))
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.24f),
                        0.6f to Color.Transparent
                    )
                )
        )
    }
}

/** 没昵称时的剪影：一个圆头 + 一段肩线，比文字占位更干净。 */
@Composable
private fun ImPersonGlyph(size: Dp) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier
                .size(size * 0.26f)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.95f))
        )
        Spacer(Modifier.height(size * 0.05f))
        Box(
            Modifier
                .width(size * 0.46f)
                .height(size * 0.24f)
                .clip(RoundedCornerShape(topStart = size * 0.23f, topEnd = size * 0.23f))
                .background(Color.White.copy(alpha = 0.95f))
        )
    }
}
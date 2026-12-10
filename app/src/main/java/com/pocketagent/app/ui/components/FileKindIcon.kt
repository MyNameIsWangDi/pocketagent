package com.pocketagent.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketagent.app.data.file.FileKind

/** 每种文件类型的主色（实心文档底）。 */
fun fileKindColor(kind: FileKind): Color = when (kind) {
    FileKind.IMAGE -> Color(0xFF2F80ED)
    FileKind.VIDEO -> Color(0xFF7C3AED)
    FileKind.AUDIO -> Color(0xFF0891B2)
    FileKind.PDF -> Color(0xFFE0473E)
    FileKind.WORD -> Color(0xFF2B6CB0)
    FileKind.EXCEL -> Color(0xFF1E8E5A)
    FileKind.POWERPOINT -> Color(0xFFD97706)
    FileKind.TEXT -> Color(0xFF4B5563)
    FileKind.ARCHIVE -> Color(0xFF8B5E34)
    FileKind.APK -> Color(0xFF148A4E)
    FileKind.HTML -> Color(0xFF5B6BB0)
    FileKind.UNKNOWN -> Color(0xFF6B7280)
}

/**
 * 聊天文件类型图标：带右上角折角的实心文档牌，白色类型标签居中。
 * 尺寸由 [size] 控制，标签字号随标签长度自适应。
 */
@Composable
fun FileKindIcon(
    kind: FileKind,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    val bg = fileKindColor(kind)
    Box(
        modifier = modifier
            .size(size)
            .background(bg, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(size)) {
            val w = size.toPx()
            val fold = w * 0.26f
            val foldPath = Path().apply {
                moveTo(w - fold, 0f)
                lineTo(w, fold)
                lineTo(w, 0f)
                close()
            }
            drawPath(foldPath, Color(0xFF000000).copy(alpha = 0.10f))
            val edgePath = Path().apply {
                moveTo(w - fold, 0f)
                lineTo(w, fold)
            }
            drawPath(
                edgePath,
                Color(0xFF000000).copy(alpha = 0.18f),
                style = Stroke(width = 1.dp.toPx())
            )
        }
        Text(
            text = kind.badge,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = if (kind.badge.length <= 3) 10.sp else 8.5.sp
        )
    }
}

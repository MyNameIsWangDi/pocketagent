package com.pocketagent.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private sealed class MarkdownBlock {
    data class TextBlock(val text: String) : MarkdownBlock()
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock()
}

@Composable
fun MarkdownText(
    text: String,
    color: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    val blocks = remember(text) { parseMarkdownBlocks(text) }
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.TextBlock -> {
                    val lines = block.text.lines()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        lines.forEach { line ->
                            val trimmed = line.trimStart()
                            when {
                                trimmed.startsWith("### ") -> {
                                    Text(
                                        text = renderInlineFormatting(trimmed.removePrefix("### ")),
                                        color = color,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                                trimmed.startsWith("## ") -> {
                                    Text(
                                        text = renderInlineFormatting(trimmed.removePrefix("## ")),
                                        color = color,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 6.dp)
                                    )
                                }
                                trimmed.startsWith("# ") -> {
                                    Text(
                                        text = renderInlineFormatting(trimmed.removePrefix("# ")),
                                        color = color,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 6.dp)
                                    )
                                }
                                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = "•",
                                            color = MaterialTheme.colorScheme.primary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(end = 8.dp, start = 4.dp)
                                        )
                                        Text(
                                            text = renderInlineFormatting(trimmed.drop(2)),
                                            color = color,
                                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                line.isNotBlank() -> {
                                    Text(
                                        text = renderInlineFormatting(line),
                                        color = color,
                                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp)
                                    )
                                }
                            }
                        }
                    }
                }
                is MarkdownBlock.CodeBlock -> key(block.language, block.code) {
                    var copied by remember { mutableStateOf(false) }
                    LaunchedEffect(copied) {
                        if (copied) {
                            delay(1500)
                            copied = false
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF141824),
                        border = BorderStroke(1.dp, Color(0xFF283044)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF1D2333))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = block.language.ifBlank { "code" }.uppercase(),
                                    color = Color(0xFF94A3B8),
                                    style = MaterialTheme.typography.labelSmall,
                                    letterSpacing = 0.6.sp
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(block.code))
                                            copied = true
                                        },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                            contentDescription = "复制代码",
                                            tint = if (copied) Color(0xFF34D399) else Color(0xFF94A3B8),
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    if (copied) {
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "已复制",
                                            color = Color(0xFF34D399),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                            Text(
                                text = block.code,
                                color = Color(0xFFE2E8F0),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.5.sp,
                                lineHeight = 19.sp,
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private val CODE_BLOCK_REGEX = Regex("```([a-zA-Z0-9_+-]*)\\n([\\s\\S]*?)```")
private val INLINE_TOKEN_REGEX = Regex("(\\*\\*[^*]+\\*\\*|`[^`]+`)")

private fun parseMarkdownBlocks(raw: String): List<MarkdownBlock> {
    val result = mutableListOf<MarkdownBlock>()
    var lastEnd = 0
    for (match in CODE_BLOCK_REGEX.findAll(raw)) {
        if (match.range.first > lastEnd) {
            val plain = raw.substring(lastEnd, match.range.first).trim()
            if (plain.isNotEmpty()) result.add(MarkdownBlock.TextBlock(plain))
        }
        val lang = match.groupValues[1].trim()
        val code = match.groupValues[2].trimEnd()
        result.add(MarkdownBlock.CodeBlock(lang, code))
        lastEnd = match.range.last + 1
    }
    if (lastEnd < raw.length) {
        val tail = raw.substring(lastEnd).trim()
        if (tail.isNotEmpty()) result.add(MarkdownBlock.TextBlock(tail))
    }
    if (result.isEmpty() && raw.isNotEmpty()) {
        result.add(MarkdownBlock.TextBlock(raw))
    }
    return result
}

private fun renderInlineFormatting(text: String): AnnotatedString {
    return buildAnnotatedString {
        var idx = 0
        for (match in INLINE_TOKEN_REGEX.findAll(text)) {
            if (match.range.first > idx) {
                append(text.substring(idx, match.range.first))
            }
            val token = match.value
            if (token.startsWith("**") && token.endsWith("**") && token.length > 4) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(token.substring(2, token.length - 2))
                }
            } else if (token.startsWith("`") && token.endsWith("`") && token.length > 2) {
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = Color(0x1F6366F1),
                        fontSize = 13.sp
                    )
                ) {
                    append(" ${token.substring(1, token.length - 1)} ")
                }
            } else {
                append(token)
            }
            idx = match.range.last + 1
        }
        if (idx < text.length) {
            append(text.substring(idx))
        }
    }
}

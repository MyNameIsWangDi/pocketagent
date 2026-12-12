package com.pocketagent.app.ui.screens.im

import androidx.activity.compose.BackHandler
import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.location.LocationManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Report
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.model.dedupeCards
import com.pocketagent.app.data.social.SocialTtsHelper
import com.pocketagent.app.data.social.SocialAiStep
import com.pocketagent.app.data.social.SocialBotAffinity
import com.pocketagent.app.data.social.SocialChain
import com.pocketagent.app.data.social.SocialCheckinCard
import com.pocketagent.app.data.social.SocialPostDraft
import com.pocketagent.app.data.social.SocialScheduledMsg
import com.pocketagent.app.data.social.SocialSurveyCard
import com.pocketagent.app.data.social.SocialVoiceFx
import com.pocketagent.app.data.social.SocialChatBundle
import com.pocketagent.app.data.social.SocialConfig
import com.pocketagent.app.data.social.SocialConversation
import com.pocketagent.app.data.social.SocialMessage
import com.pocketagent.app.data.social.SocialPoll
import com.pocketagent.app.data.social.SocialPost
import com.pocketagent.app.data.social.SocialPostCard
import com.pocketagent.app.data.social.SocialProfile
import com.pocketagent.app.data.social.SocialReplyRef
import com.pocketagent.app.data.social.SocialSearchCard
import com.pocketagent.app.data.social.formatPriceCents
import com.pocketagent.app.ui.aura.AuraIcon
import com.pocketagent.app.ui.aura.AuraIconKey
import com.pocketagent.app.ui.aura.LocalAuraColors
import com.pocketagent.app.ui.aura.auraBubbleShape
import com.pocketagent.app.ui.aura.auraSquish
import com.pocketagent.app.ui.components.AgentProcessSection
import com.pocketagent.app.ui.theme.LocalUiStyle
import com.pocketagent.app.ui.components.AgentStep
import com.pocketagent.app.ui.components.AgentTimeline
import com.pocketagent.app.ui.components.AiThinkingPill
import com.pocketagent.app.ui.components.AuraTip
import com.pocketagent.app.ui.components.CompanionAvatar
import com.pocketagent.app.ui.components.DismissableFullscreenImageOverlay
import com.pocketagent.app.ui.components.ImAvatar
import com.pocketagent.app.ui.components.ImColors
import com.pocketagent.app.ui.components.ImMotion
import com.pocketagent.app.ui.components.ImageViewerDialog
import com.pocketagent.app.ui.components.MarkdownText
import com.pocketagent.app.ui.components.RichCard
import com.pocketagent.app.ui.components.StepKind
import com.pocketagent.app.ui.components.bouncyClickable
import com.pocketagent.app.ui.components.imBubbleShape
import com.pocketagent.app.ui.components.imDayLabel
import com.pocketagent.app.ui.components.imEmojiCatalog
import com.pocketagent.app.ui.components.imShouldShowTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.max
import kotlin.math.min

// Aura 聊天顶栏 / 输入栏 / 抽屉（从 ChatThreadScreen 拆出）

@Composable
internal fun AuraChatTopBarLeadAndTitle(
    isAura: Boolean,
    showBack: Boolean,
    conversation: SocialConversation?,
    onBack: () -> Unit,
    botWorldStatus: String = "",
    botAffinity: SocialBotAffinity? = null,
    onOpenBotWorld: (() -> Unit)? = null,
    onAiGuardClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aura = LocalAuraColors.current
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (showBack) {
            if (isAura) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(aura.soft)
                        .border(1.dp, aura.border, RoundedCornerShape(12.dp))
                        .auraSquish { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        tint = aura.text,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        tint = ImColors.text,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        } else {
            Spacer(Modifier.width(8.dp))
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
                .then(if (onOpenBotWorld != null) Modifier.clickable(onClick = onOpenBotWorld) else Modifier),
            contentAlignment = if (isAura) Alignment.CenterStart else Alignment.Center
        ) {
            Column(horizontalAlignment = if (isAura) Alignment.Start else Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = conversation?.name ?: "会话",
                        color = if (isAura) aura.text else ImColors.text,
                        fontSize = if (isAura) 16.sp else 17.sp,
                        fontWeight = if (isAura) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isAura && conversation?.peerOnline == true && conversation.isGroup != true) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(aura.brand)
                        )
                    }
                    if (botAffinity != null) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(ImColors.unread.copy(alpha = 0.12f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "❤ ${botAffinity.level.title} ${botAffinity.score}",
                                color = ImColors.unread,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
                val sub = when {
                    conversation == null -> ""
                    botWorldStatus.isNotBlank() -> "$botWorldStatus · 查看 TA 的世界"
                    conversation.isPublic -> "所有人可发言"
                    conversation.isGroup -> "${conversation.memberCount} 位成员"
                    conversation.streakDays >= 1 -> {
                        val onlineTag = if (conversation.peerOnline) "在线 · " else ""
                        "${onlineTag}🔥 连续 ${conversation.streakDays} 天 · ${conversation.intimacyLevel.ifBlank { "好友" }}"
                    }
                    conversation.peerOnline -> "在线"
                    else -> conversation.signature.ifBlank { "" }
                }
                if (sub.isNotBlank()) {
                    Text(
                        text = sub,
                        color = if (isAura) aura.sub else ImColors.textMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (isAura) {
            Text(
                text = "✨ AI 守护",
                color = aura.iris,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(aura.irisSoft)
                    .auraSquish { onAiGuardClick() }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
    }
}
@Composable
internal fun AuraChatComposerBar(
    input: String,
    onInputChange: (String) -> Unit,
    focusRequester: FocusRequester,
    panel: Int,
    voiceMode: Boolean,
    voiceGranted: Boolean,
    recording: Boolean,
    recordSeconds: Int = 0,
    onTogglePlus: () -> Unit,
    onToggleEmoji: () -> Unit,
    onToggleVoiceMode: () -> Unit,
    onStartVoiceRecord: () -> Boolean,
    onStopVoiceRecord: () -> Unit,
    onCancelVoiceRecord: () -> Unit = onStopVoiceRecord,
    onSubmit: () -> Unit,
    onTapAiWrite: (() -> Unit)? = null,
    quickPhrases: List<Pair<String, String>> = AuraQuickPhrases
) {
    val aura = LocalAuraColors.current
    val haptics = LocalHapticFeedback.current
    // 以下尺寸按参考截图逐项测量（3x 密度）：整体浅灰底 #F6F6F6，胶囊与短语块 #EEEEF0。
    val fieldBg = if (aura.isDark) aura.soft else Color(0xFFEEEEF0)
    val pillShape = RoundedCornerShape(10.dp)
    val ringColor = if (aura.isDark) aura.text.copy(alpha = 0.78f) else Color(0xFF272727)
    val placeholderColor = if (aura.isDark) Color(0xFF6C7482) else Color(0xFFBABABA)
    val plusOpen = panel == 2
    val hasText = input.isNotBlank() && !voiceMode
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // 浅色主题下整块输入栏铺参考截图的浅灰底；深色主题沿用页面背景。
            .then(if (aura.isDark) Modifier else Modifier.background(Color(0xFFF6F6F6)))
            .then(if (panel == 0) Modifier.navigationBarsPadding() else Modifier)
            .padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 8.dp)
    ) {
        // 快捷短语条：28dp 高、10dp 圆角，点一下把整句填进输入框
        if (panel == 0 && !voiceMode && input.isEmpty() && quickPhrases.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickPhrases.forEach { (emoji, label) ->
                    Row(
                        modifier = Modifier
                            .height(28.dp)
                            .clip(pillShape)
                            .background(fieldBg)
                            .auraSquish(pressedScale = 0.95f) { onInputChange(label) }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (emoji.isNotEmpty()) {
                            Text(text = emoji, fontSize = 15.sp)
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(
                            text = label,
                            color = if (aura.isDark) aura.text else Color(0xFF1A1A1A),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 语音 / 键盘：26dp 细描边圆圈，圈内是「圆点 + 两道声波弧」
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .border(1.dp, ringColor, CircleShape)
                    .auraSquish { onToggleVoiceMode() },
                contentAlignment = Alignment.Center
            ) {
                if (voiceMode) {
                    Icon(
                        imageVector = Icons.Outlined.Keyboard,
                        contentDescription = "键盘",
                        tint = ringColor,
                        modifier = Modifier.size(15.dp)
                    )
                } else {
                    VoiceWaveGlyph(color = ringColor, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.width(11.dp))

            if (voiceMode) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .clip(CircleShape)
                        .background(if (recording) aura.brandSoft else fieldBg)
                        .pointerInput(voiceGranted) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                if (!onStartVoiceRecord()) {
                                    waitForUpOrCancellation()
                                    return@awaitEachGesture
                                }
                                var cancelled = false
                                var pressed = true
                                while (pressed) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (change.position.y < down.position.y - 56.dp.toPx()) {
                                        cancelled = true
                                    }
                                    pressed = change.pressed
                                    if (!pressed) change.consume()
                                }
                                if (cancelled) onCancelVoiceRecord() else onStopVoiceRecord()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (recording) "松开发送 · ${recordSeconds}s" else "按住 说话",
                        color = if (recording) aura.brandInk else aura.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                // 输入框：42dp 高的全圆角浅灰胶囊，内部右侧是 AI 与表情
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .clip(CircleShape)
                        .background(fieldBg)
                        .padding(start = 15.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (input.isEmpty()) {
                            Text(
                                text = "文明聊天，友善交友~",
                                color = placeholderColor,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = input,
                            onValueChange = { next ->
                                if (next.length <= 2000) onInputChange(next)
                            },
                            textStyle = TextStyle(color = aura.text, fontSize = 15.sp),
                            cursorBrush = SolidColor(aura.brand),
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Default
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                        )
                    }
                    if (input.length > 1800) {
                        Text(
                            text = "${input.length}/2000",
                            color = if (input.length >= 2000) aura.coral else aura.sub,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }
                    // AI 帮写：27dp 蓝紫渐变圆钮（下蓝上紫），中间白色对话气泡
                    Box(
                        modifier = Modifier
                            .size(27.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colorStops = arrayOf(
                                        0f to Color(0xFF82A4FE),
                                        0.55f to Color(0xFFA9B4FF),
                                        1f to Color(0xFFD2C2FF)
                                    ),
                                    start = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                                    end = Offset.Zero
                                )
                            )
                            .auraSquish(pressedScale = 0.9f) { onTapAiWrite?.invoke() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.ChatBubbleOutline,
                            contentDescription = "AI 帮写",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .clickable { onToggleEmoji() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.EmojiEmotions,
                            contentDescription = "表情",
                            tint = if (panel == 1) aura.brand else ringColor.copy(alpha = 0.85f),
                            modifier = Modifier.size(31.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.width(18.dp))

            if (hasText) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(aura.brand)
                        .focusProperties { canFocus = false }
                        .auraSquish {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSubmit()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "发送",
                        tint = if (aura.isDark) aura.bubbleOutText else Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else {
                Box(modifier = Modifier.size(26.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .border(1.dp, ringColor, CircleShape)
                            .auraSquish { onTogglePlus() },
                        contentAlignment = Alignment.Center
                    ) {
                        val rot by animateFloatAsState(
                            targetValue = if (plusOpen) 45f else 0f,
                            label = "plusRot"
                        )
                        Icon(
                            Icons.Outlined.Add,
                            contentDescription = "更多",
                            tint = ringColor,
                            modifier = Modifier
                                .size(21.dp)
                                .graphicsLayer { rotationZ = rot }
                        )
                    }
                    if (!plusOpen) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 3.dp, y = (-3).dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFE3C3C))
                        )
                    }
                }
            }
        }
    }
}

/** 语音按钮内部图形：左侧实心圆点 + 向右展开的两道声波弧。 */
@Composable
private fun VoiceWaveGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
        val origin = Offset(2.5.dp.toPx(), size.height / 2f)
        drawCircle(color = color, radius = 1.7.dp.toPx(), center = origin)
        drawArc(
            color = color,
            startAngle = -48f,
            sweepAngle = 96f,
            useCenter = false,
            style = stroke,
            topLeft = Offset(origin.x - 5.2.dp.toPx(), origin.y - 5.2.dp.toPx()),
            size = androidx.compose.ui.geometry.Size(10.4.dp.toPx(), 10.4.dp.toPx())
        )
        drawArc(
            color = color,
            startAngle = -48f,
            sweepAngle = 96f,
            useCenter = false,
            style = stroke,
            topLeft = Offset(origin.x - 8.4.dp.toPx(), origin.y - 8.4.dp.toPx()),
            size = androidx.compose.ui.geometry.Size(16.8.dp.toPx(), 16.8.dp.toPx())
        )
    }
}

/** 输入框上方的快捷短语（emoji to 文本），点一下整句填入。 */
internal val AuraQuickPhrases: List<Pair<String, String>> = listOf(
    "🌤" to "中午好",
    "🔁" to "交换答案",
    "🎱" to "桌球",
    "🎁" to "礼物"
)
@Composable
internal fun AuraChatBentoDrawer(onAction: (String) -> Unit) {
    val aura = LocalAuraColors.current
    val gridItems = remember(aura) {
        listOf(
            Triple("相册", AuraIconKey.SQUARE, aura.brand),
            Triple("拍摄", AuraIconKey.CHECKIN, aura.cyan),
            Triple("文件", AuraIconKey.QUIZ, aura.iris),
            Triple("位置", AuraIconKey.CITYWALK, aura.coral),
            Triple("视频", AuraIconKey.SPARK, aura.amber),
            Triple("语音转字", AuraIconKey.VOICE_FX, aura.iris),
            Triple("阅后即焚", AuraIconKey.BOTTLE, aura.coral),
            Triple("趣味变声", AuraIconKey.VOICE_FX, aura.brand),
            Triple("投票", AuraIconKey.QUIZ, aura.iris),
            Triple("接龙", AuraIconKey.SPARK, aura.brand),
            Triple("AA 记账", AuraIconKey.LEDGER, aura.amber),
            Triple("对时间", AuraIconKey.STUDY, aura.cyan),
            Triple("抽签转盘", AuraIconKey.DISCOVER, aura.coral),
            Triple("共享清单", AuraIconKey.CHECKIN, aura.brand),
            Triple("发红包", AuraIconKey.FLEA, aura.coral),
            Triple("猜词游戏", AuraIconKey.ORB, aura.iris),
            Triple("AI 帮写", AuraIconKey.ORB, aura.iris),
            Triple("暗号签到", AuraIconKey.SHIELD, aura.brand),
            Triple("问卷表单", AuraIconKey.QUIZ, aura.cyan),
            Triple("小程序", AuraIconKey.SQUARE, aura.iris),
            Triple("@AI 助手", AuraIconKey.SPARK, aura.amber)
        )
    }
    val pages = remember(gridItems) { gridItems.chunked(8) }
    val pagerState = rememberPagerState(pageCount = { pages.size })
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(aura.bg)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth(),
            pageSpacing = 12.dp
        ) { page ->
            val pageItems = pages.getOrElse(page) { emptyList() }
            val rows = pageItems.chunked(4).toMutableList()
            while (rows.size < 2) rows.add(emptyList())
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { (label, iconKey, tint) ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(aura.soft)
                                    .border(1.dp, aura.border, RoundedCornerShape(16.dp))
                                    .auraSquish { onAction(label) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                AuraIcon(key = iconKey, tint = tint, duotone = true, size = 20.dp)
                                Text(
                                    text = label,
                                    color = aura.text,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        repeat((4 - rowItems.size).coerceAtLeast(0)) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        if (pages.size > 1) {
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(pages.size) { idx ->
                    val sel = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .height(5.dp)
                            .width(if (sel) 14.dp else 5.dp)
                            .clip(CircleShape)
                            .background(if (sel) aura.brand else aura.border)
                    )
                }
            }
        }
    }
}

@Composable
internal fun ClassicChatPlusDrawer(onAction: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ImColors.inputBar)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
        val rows = remember {
            listOf(
                listOf(
                    "相册" to Icons.Outlined.Image,
                    "拍摄" to Icons.Outlined.PhotoCamera,
                    "文件" to Icons.Outlined.InsertDriveFile,
                    "位置" to Icons.Outlined.Place
                ),
                listOf(
                    "视频" to Icons.Outlined.Videocam,
                    "投票" to Icons.Outlined.Poll,
                    "接龙" to Icons.Outlined.FormatListNumbered,
                    "语音转字" to Icons.Outlined.Mic
                ),
                listOf(
                    "AA 记账" to Icons.Outlined.ReceiptLong,
                    "对时间" to Icons.Outlined.Schedule,
                    "阅后即焚" to Icons.Outlined.LocalFireDepartment,
                    "抽签转盘" to Icons.Outlined.Casino
                ),
                listOf(
                    "共享清单" to Icons.Outlined.Checklist,
                    "发红包" to Icons.Outlined.CardGiftcard,
                    "猜词游戏" to Icons.Outlined.Lightbulb,
                    "趣味变声" to Icons.Outlined.RecordVoiceOver
                ),
                listOf(
                    "暗号签到" to Icons.Outlined.HowToReg,
                    "问卷表单" to Icons.Outlined.Assignment,
                    "AI 帮写" to Icons.Outlined.EditNote
                ),
                listOf(
                    "小程序" to Icons.Outlined.Apps
                )
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 248.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    rowItems.forEach { (label, icon) ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(72.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onAction(label) }
                                .padding(vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ImColors.surface),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = ImColors.text,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(label, color = ImColors.textSub, fontSize = 11.sp)
                        }
                    }
                    repeat((4 - rowItems.size).coerceAtLeast(0)) {
                        Spacer(Modifier.width(72.dp))
                    }
                }
            }
        }
    }
}

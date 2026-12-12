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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.Groups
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
import com.pocketagent.app.ui.components.VideoPosterCache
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

// 聊天图片气泡与本地缩略图解码（从 ChatThreadScreen 拆出）

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun ChatImageBubble(
    message: SocialMessage,
    onPreview: () -> Unit,
    onLongPress: () -> Unit,
    onRetry: () -> Unit
) {
    var aspect by remember(message.id, message.localPath, message.imageUrl) {
        mutableFloatStateOf(0.8f)
    }
    val maxWidth = 212.dp
    val safeAspect = aspect.coerceIn(0.4f, 2.6f)
    val bubbleHeight = (maxWidth / safeAspect).coerceIn(124.dp, 286.dp)
    val sending = message.sendState == "sending"
    val failed = message.sendState == "failed"
    val progress = message.uploadProgress.coerceIn(0f, 1f)

    val localOnly = message.imageUrl.isBlank() && message.localPath.isNotBlank()
    val localBmp = remember(message.localPath, localOnly) {
        if (localOnly) decodeLocalThumb(message.localPath) else null
    }
    LaunchedEffect(localBmp) {
        if (localBmp != null && localBmp.width > 0) {
            aspect = localBmp.width.toFloat() / localBmp.height.toFloat()
        }
    }

    Box(
        modifier = Modifier
            .width(maxWidth)
            .height(bubbleHeight)
            .clip(RoundedCornerShape(14.dp))
            .background(ImColors.press)
            .combinedClickable(onClick = onPreview, onLongClick = onLongPress)
    ) {
        when {
            message.imageUrl.isNotBlank() -> SocialMediaImage(
                fileId = message.imageUrl,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
                enablePreview = false,
                fillBounds = true,
                privateMedia = true,
                onIntrinsicSize = { w, h ->
                    if (w > 0 && h > 0) aspect = w.toFloat() / h.toFloat()
                }
            )
            message.localPath.isNotBlank() -> {
                if (localBmp != null) {
                    Image(
                        bitmap = localBmp.asImageBitmap(),
                        contentDescription = "图片",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                } else {
                    Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                        Text("图片", color = ImColors.textMuted, fontSize = 13.sp)
                    }
                }
            }
            else -> Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                Text("图片", color = ImColors.textMuted, fontSize = 13.sp)
            }
        }

        if (sending) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.34f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    progress = { if (progress > 0f) progress else 0.02f },
                    modifier = Modifier.size(38.dp),
                    strokeWidth = 2.6.dp,
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.22f)
                )
                Text(
                    text = if (progress > 0f) "${(progress * 100).toInt()}%" else "…",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        } else if (failed) {
            Column(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.46f))
                    .clickable(onClick = onRetry),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Outlined.Refresh,
                    contentDescription = "重试",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "发送失败 · 点击重试",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

/**
 * 聊天视频：不套气泡，像图片一样裸展示封面 + 播放图标，点击直接全屏播放。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChatVideoBubble(
    message: SocialMessage,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    onRetry: () -> Unit
) {
    val maxWidth = 212.dp
    val bubbleHeight = 140.dp
    val sending = message.sendState == "sending"
    val failed = message.sendState == "failed"
    val progress = message.uploadProgress.coerceIn(0f, 1f)
    val fileId = message.imageUrl
    var poster by remember(fileId) {
        mutableStateOf(fileId.takeIf { it.isNotBlank() }?.let { VideoPosterCache.get(it) })
    }
    LaunchedEffect(fileId) {
        if (poster == null && fileId.isNotBlank()) {
            poster = VideoPosterCache.load(fileId)
        }
    }

    Box(
        modifier = Modifier
            .width(maxWidth)
            .height(bubbleHeight)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black)
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress)
    ) {
        poster?.let { bitmap ->
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "视频",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }

        if (!sending && !failed) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(44.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                Text("▶", fontSize = 18.sp, color = Color.White)
            }
        }

        if (sending) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.34f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    progress = { if (progress > 0f) progress else 0.02f },
                    modifier = Modifier.size(38.dp),
                    strokeWidth = 2.6.dp,
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.22f)
                )
                Text(
                    text = if (progress > 0f) "${(progress * 100).toInt()}%" else "…",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        } else if (failed) {
            Column(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.46f))
                    .clickable(onClick = onRetry),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Outlined.Refresh,
                    contentDescription = "重试",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "发送失败 · 点击重试",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

internal fun decodeLocalThumb(path: String, maxDim: Int = 1080): android.graphics.Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
        sample *= 2
    }
    BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
}.getOrNull()

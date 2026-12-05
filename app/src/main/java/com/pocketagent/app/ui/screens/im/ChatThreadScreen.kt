package com.pocketagent.app.ui.screens.im

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Redeem
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pocketagent.app.data.social.SocialConfig
import com.pocketagent.app.data.social.SocialConversation
import com.pocketagent.app.data.social.SocialMessage
import com.pocketagent.app.data.social.SocialProfile
import com.pocketagent.app.ui.components.ImAvatar
import com.pocketagent.app.ui.components.ImColors
import com.pocketagent.app.ui.components.imBubbleShape
import com.pocketagent.app.ui.components.imDayLabel
import com.pocketagent.app.ui.components.imEmojiCatalog
import com.pocketagent.app.ui.components.imShouldShowTime
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * 单聊 / 群聊会话页，视觉按微信来：灰底、白与浅绿两种气泡、输入栏贴底。
 *
 * 打开时拉最近 40 条并清未读，页面停留期间每 4 秒同步一次新消息；
 * 群里别人的消息显示昵称，长按气泡复制文本，自己的消息可在菜单里撤回。
 */
@Composable
fun ChatThreadScreen(
    conversationId: String,
    onBack: () -> Unit,
    viewModel: SocialViewModel = viewModel()
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val friends by viewModel.friends.collectAsStateWithLifecycle()
    val cache by viewModel.messages.collectAsStateWithLifecycle()
    val me by viewModel.me.collectAsStateWithLifecycle()
    val toast by viewModel.toast.collectAsStateWithLifecycle()
    val aiThinking by viewModel.aiThinking.collectAsStateWithLifecycle()

    val conversation = remember(conversations, conversationId) {
        conversations.firstOrNull { it.id == conversationId }
    }
    val messages = cache[conversationId].orEmpty()

    var input by remember { mutableStateOf("") }
    var panel by remember { mutableStateOf(0) } // 0 无 · 1 表情 · 2 更多
    var voiceMode by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    var showMembers by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var playingId by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val recorder = remember { VoiceRecorder(context) }
    val player = remember { MediaPlayer() }
    var voiceGranted by remember { mutableStateOf(false) }

    fun tip(message: String) {
        android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
    }

    // 发消息：文本里带 @小助手 就顺手把它叫起来，回答会作为「小助手」的消息落到会话里
    fun submitInput() {
        val text = input.trim()
        if (text.isEmpty()) return
        val mention = SocialConfig.AI_MENTION
        val mentioned = text.contains(mention) || text.contains("@ai", ignoreCase = true)
        val prompt = if (mentioned) {
            text.replace(mention, "").replace("@ai", "", ignoreCase = true).trim()
                .ifBlank { "总结一下我们刚才在聊什么" }
        } else {
            null
        }
        viewModel.sendText(conversationId, text, prompt)
        input = ""
        panel = 0
    }

    val askVoice = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        voiceGranted = granted
        if (granted) {
            voiceMode = true
            tip("按住说话，松开发送")
        } else {
            tip("没有麦克风权限，语音发不出去")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            recorder.cancel()
            runCatching { player.release() }
        }
    }

    LaunchedEffect(conversationId) {
        viewModel.enterConversation(conversationId)
    }
    DisposableEffect(conversationId) {
        onDispose { viewModel.leaveConversation() }
    }
    LaunchedEffect(toast) {
        val message = toast ?: return@LaunchedEffect
        tip(message)
        viewModel.consumeToast()
    }
    LaunchedEffect(messages.size, messages.lastOrNull()?.id, aiThinking) {
        if (messages.isNotEmpty()) {
            val target = if (conversationId in aiThinking) messages.size else messages.lastIndex
            runCatching { listState.animateScrollToItem(target) }
        }
    }

    fun toggleVoice(target: SocialMessage) {        if (playingId == target.id) {
            runCatching { player.stop() }
            playingId = ""
            return
        }
        viewModel.voiceUrl(
            target.imageUrl,
            onUrl = { url ->
                runCatching {
                    player.reset()
                    player.setDataSource(url)
                    player.setOnCompletionListener { playingId = "" }
                    player.setOnErrorListener { _, _, _ ->
                        playingId = ""
                        tip("这条语音播不了")
                        true
                    }
                    player.prepare()
                    player.start()
                    playingId = target.id
                }.onFailure {
                    playingId = ""
                    tip("这条语音播不了")
                }
            },
            onFail = { playingId = "" }
        )
    }

    // 群聊信息是整页：盖在聊天页上，返回键回来，不是弹窗
    if (showMembers) {
        GroupChatInfoPage(
            conversation = conversation,
            selfUid = me?.uid.orEmpty(),
            friends = friends,
            onBack = { showMembers = false },
            onLoadMembers = { callback -> viewModel.groupMembers(conversationId, callback) },
            onAddMembers = { uids -> viewModel.addGroupMembers(conversationId, uids) },
            onToggleFlag = { flag -> viewModel.toggleFlag(conversationId, flag) },
            onLeave = { viewModel.leaveGroup(conversationId) { onBack() } }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ImColors.bg)
            .imePadding()
    ) {
        // ------------------------------------------------ 顶部
        Column(modifier = Modifier.background(ImColors.surface)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(48.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        tint = ImColors.text,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = conversation?.name ?: "会话",
                            color = ImColors.text,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sub = when {
                            conversation == null -> ""
                            conversation.isGroup -> "${conversation.memberCount} 位成员"
                            conversation.peerOnline -> "在线"
                            else -> conversation.signature.ifBlank { "" }
                        }
                        if (sub.isNotBlank()) {
                            Text(
                                text = sub,
                                color = ImColors.textMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(44.dp)) {
                        Icon(
                            Icons.Outlined.MoreHoriz,
                            contentDescription = "更多",
                            tint = ImColors.text,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        if (conversation?.isGroup == true) {
                            DropdownMenuItem(
                                text = { Text("聊天信息") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Outlined.Groups,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    menuOpen = false
                                    showMembers = true
                                }
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("复制微信号") },
                                onClick = {
                                    menuOpen = false
                                    conversation?.peerUid?.takeIf { it.isNotBlank() }?.let {
                                        clipboard.setText(AnnotatedString(it))
                                        tip("微信号已复制")
                                    }
                                }
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
        }

        // ------------------------------------------------ 消息列表
        if (messages.isEmpty()) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text("还没有消息，说点什么吧", color = ImColors.textMuted, fontSize = 13.sp)
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                itemsIndexed(messages, key = { _, m -> m.id }) { index, message ->
                    val previous = messages.getOrNull(index - 1)
                    Column {
                        if (imShouldShowTime(previous?.createdAt, message.createdAt)) {
                            Text(
                                text = imDayLabel(message.createdAt),
                                color = ImColors.textMuted,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp, bottom = 8.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                        MessageRow(
                            message = message,
                            conversation = conversation,
                            playing = playingId == message.id,
                            onRecall = { viewModel.recall(conversationId, message.id) },
                            onCopy = { text ->
                                clipboard.setText(AnnotatedString(text))
                                tip("已复制")
                            },
                            onPlayVoice = { target -> toggleVoice(target) }
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                }
                if (conversationId in aiThinking) {
                    item(key = "ai_thinking") {
                        Column {
                            AiTypingRow(aiThinking[conversationId] ?: "正在输入…")
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }
        }

        // ------------------------------------------------ 表情面板
        if (panel == 1) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ImColors.surface)
            ) {
                HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 232.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    itemsIndexed(imEmojiCatalog.chunked(8)) { _, row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            row.forEach { emoji ->
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .clickable { input += emoji },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = emoji, fontSize = 22.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // ------------------------------------------------ 更多面板（相册、拍摄、通话…）
        if (panel == 2) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ImColors.inputBar)
            ) {
                HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
                val actions = listOf(
                    "相册" to Icons.Outlined.Image,
                    "拍摄" to Icons.Outlined.PhotoCamera,
                    "视频通话" to Icons.Outlined.Videocam,
                    "位置" to Icons.Outlined.Place,
                    "红包" to Icons.Outlined.Redeem,
                    "转账" to Icons.Outlined.AttachMoney,
                    "文件" to Icons.Outlined.InsertDriveFile,
                    "收藏" to Icons.Outlined.StarBorder
                )
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                    actions.chunked(4).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            row.forEach { (label, icon) ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(72.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { tip("$label · 下一阶段再做") }
                                        .padding(vertical = 8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(ImColors.surface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = label,
                                            tint = ImColors.text,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(label, color = ImColors.textSub, fontSize = 11.sp)
                                }
                            }
                            repeat(4 - row.size) { Spacer(Modifier.width(72.dp)) }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
        }

        // ------------------------------------------------ 输入栏
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ImColors.inputBar)
        ) {
            HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                IconButton(
                    onClick = {
                        if (voiceMode) {
                            voiceMode = false
                            panel = 0
                        } else if (voiceGranted) {
                            voiceMode = true
                            panel = 0
                        } else {
                            askVoice.launch(android.Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (voiceMode) Icons.Outlined.Keyboard else Icons.Outlined.Mic,
                        contentDescription = if (voiceMode) "键盘" else "语音",
                        tint = ImColors.text,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))

                if (voiceMode) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (recording) ImColors.press else ImColors.surface)
                            .pointerInput(voiceGranted) {
                                detectTapGestures(
                                    onPress = {
                                        val started = recorder.start()
                                        recording = started
                                        if (!started) {
                                            tip("麦克风被占用，稍后再试")
                                        }
                                        tryAwaitRelease()
                                        recording = false
                                        val result = recorder.stop()
                                        if (result == null) {
                                            tip("说话时间太短")
                                        } else {
                                            val (bytes, seconds) = result
                                            if (seconds < 1) {
                                                tip("说话时间太短")
                                            } else {
                                                viewModel.sendVoice(conversationId, bytes, seconds)
                                            }
                                        }
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (recording) "松开发送" else "按住 说话",
                            color = if (recording) ImColors.greenText else ImColors.text,
                            fontSize = 14.sp
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(ImColors.surface)
                            .padding(horizontal = 10.dp, vertical = 9.dp)
                    ) {
                        if (input.isEmpty()) {
                            Text("发消息…", color = ImColors.textMuted, fontSize = 15.sp)
                        }
                        BasicTextField(
                            value = input,
                            onValueChange = { input = it },
                            textStyle = TextStyle(color = ImColors.text, fontSize = 15.sp),
                            cursorBrush = SolidColor(ImColors.green),
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))

                // 一键召唤小助手：往输入框塞一个 @小助手，接着写问题就行
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable {
                            val mention = SocialConfig.AI_MENTION + " "
                            if (!input.contains(SocialConfig.AI_MENTION)) {
                                input = mention + input
                            }
                            panel = 0
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "AI",
                        color = ImColors.aiAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                IconButton(
                    onClick = { panel = if (panel == 1) 0 else 1 },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        Icons.Outlined.EmojiEmotions,
                        contentDescription = "表情",
                        tint = ImColors.text,
                        modifier = Modifier.size(24.dp)
                    )
                }

                if (input.isNotBlank() && !voiceMode) {
                    IconButton(
                        onClick = { submitInput() },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "发送",
                            tint = ImColors.green,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = { panel = if (panel == 2) 0 else 2 },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Add,
                            contentDescription = "更多",
                            tint = ImColors.text,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageRow(
    message: SocialMessage,
    conversation: SocialConversation?,
    playing: Boolean,
    onRecall: () -> Unit,
    onCopy: (String) -> Unit,
    onPlayVoice: (SocialMessage) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var menuOpen by remember { mutableStateOf(false) }

    if (message.kind == "system" || message.recalled) {
        Text(
            text = if (message.recalled) "对方撤回了一条消息" else message.text,
            color = ImColors.textMuted,
            fontSize = 12.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            textAlign = TextAlign.Center
        )
        return
    }

    val fromMe = message.fromMe
    val isBot = message.fromUid == SocialConfig.AI_UID
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (fromMe) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!fromMe) {
            ImAvatar(
                text = message.senderName.ifBlank { "?" },
                seed = message.senderSeed,
                size = 40.dp
            )
            Spacer(Modifier.width(8.dp))
        }
        Column(
            horizontalAlignment = if (fromMe) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 268.dp)
        ) {
            if (!fromMe && conversation?.isGroup == true && !isBot) {
                Text(
                    text = message.senderName.ifBlank { "群友" },
                    color = ImColors.textSub,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 4.dp, start = 2.dp)
                )
            }
            if (!fromMe && isBot) {
                Text(
                    text = "小助手 · AI",
                    color = ImColors.aiAccent,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 4.dp, start = 2.dp)
                )
            }

            Box {
                if (message.kind == "voice") {
                    // 微信的语音条：宽度跟时长走，点一下播，正在播时图标换成实心
                    val seconds = message.voiceSeconds.coerceAtLeast(1)
                    Row(
                        modifier = Modifier
                            .clip(imBubbleShape(fromMe))
                            .background(if (fromMe) ImColors.selfBubble else if (isBot) ImColors.aiBubble else ImColors.surface)
                            .combinedClickable(
                                onClick = { onPlayVoice(message) },
                                onLongClick = { menuOpen = true }
                            )
                            .height(38.dp)
                            .width((90 + min(seconds, 30) * 3).dp)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = if (fromMe) Arrangement.End else Arrangement.Start
                    ) {
                        if (!fromMe) {
                            VoiceGlyph(playing)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = "$seconds″",
                            color = ImColors.text,
                            fontSize = 15.sp
                        )
                        if (fromMe) {
                            Spacer(Modifier.width(6.dp))
                            VoiceGlyph(playing)
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .clip(imBubbleShape(fromMe))
                            .background(if (fromMe) ImColors.selfBubble else if (isBot) ImColors.aiBubble else ImColors.surface)
                            .combinedClickable(
                                onClick = {},
                                onLongClick = {
                                    if (message.text.isNotBlank()) {
                                        clipboard.setText(AnnotatedString(message.text))
                                    }
                                    menuOpen = true
                                }
                            )
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        val textColor = ImColors.text
                        when (message.kind) {
                            "image" -> Text(
                                text = "🖼 " + message.imageLabel.ifBlank { "图片" },
                                color = textColor,
                                fontSize = 15.sp
                            )

                            "transfer" -> Text(
                                text = "💰 转账 ${message.amount}",
                                color = textColor,
                                fontSize = 15.sp
                            )

                            else -> Text(text = message.text, color = textColor, fontSize = 16.sp)
                        }
                    }
                }

                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (message.kind != "voice") {
                        DropdownMenuItem(
                            text = { Text("复制") },
                            onClick = {
                                menuOpen = false
                                if (message.text.isNotBlank()) onCopy(message.text)
                            }
                        )
                    }
                    if (fromMe) {
                        DropdownMenuItem(
                            text = { Text("撤回", color = ImColors.iconRed) },
                            onClick = {
                                menuOpen = false
                                onRecall()
                            }
                        )
                    }
                }
            }
        }

        if (fromMe) {
            Spacer(Modifier.width(8.dp))
            ImAvatar(text = "我", seed = 9, size = 40.dp)
        }
    }
}

/** 「小助手正在输入…」的气泡，样式跟它的真消息一致，只是内容是提示。 */
@Composable
private fun AiTypingRow(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        ImAvatar(text = SocialConfig.AI_NAME, seed = 5, size = 40.dp)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                text = "小助手 · AI",
                color = ImColors.aiAccent,
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 4.dp, start = 2.dp)
            )
            Row(
                modifier = Modifier
                    .clip(imBubbleShape(false))
                    .background(ImColors.aiBubble)
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Text(text = text, color = ImColors.textSub, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun VoiceGlyph(playing: Boolean) {    Icon(
        imageVector = Icons.Outlined.VolumeUp,
        contentDescription = null,
        tint = if (playing) ImColors.greenText else ImColors.text,
        modifier = Modifier.size(18.dp)
    )
}

/** 按住说话用的录音器：写进 cacheDir，松手读出字节删文件，不做长期留档。 */
private class VoiceRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var file: File? = null
    private var startedAt = 0L

    fun start(): Boolean {
        cancel()
        return runCatching {
            val target = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(44_100)
            r.setAudioEncodingBitRate(64_000)
            r.setOutputFile(target.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            file = target
            startedAt = System.currentTimeMillis()
            true
        }.getOrDefault(false)
    }

    /** 返回 (字节, 秒)；太短、录音失败或没有声音数据都返回 null。 */
    fun stop(): Pair<ByteArray, Int>? {
        val r = recorder ?: return null
        recorder = null
        val target = file
        file = null
        val seconds = ((System.currentTimeMillis() - startedAt) / 1000L).toInt()
        val stopped = runCatching { r.stop() }.isSuccess
        runCatching { r.release() }
        if (!stopped || target == null || !target.exists()) {
            target?.delete()
            return null
        }
        val bytes = runCatching { target.readBytes() }.getOrNull()
        target.delete()
        if (bytes == null || bytes.isEmpty()) return null
        return bytes to seconds
    }

    fun cancel() {
        val r = recorder ?: return
        recorder = null
        runCatching { r.stop() }
        runCatching { r.release() }
        file?.delete()
        file = null
    }
}

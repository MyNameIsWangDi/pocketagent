package com.pocketagent.app.ui.screens.im

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pocketagent.app.data.social.SocialConversation
import com.pocketagent.app.data.social.SocialMessage
import com.pocketagent.app.data.social.SocialProfile
import com.pocketagent.app.ui.components.ImAvatar
import com.pocketagent.app.ui.components.frostBackground
import com.pocketagent.app.ui.components.imBubbleShape
import com.pocketagent.app.ui.components.imDayLabel
import com.pocketagent.app.ui.components.imEmojiCatalog
import com.pocketagent.app.ui.components.imShouldShowTime
import com.pocketagent.app.ui.theme.LocalPocketColors

/**
 * 单聊 / 群聊会话页，数据来自云函数 social。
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
    val extra = LocalPocketColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val cache by viewModel.messages.collectAsStateWithLifecycle()
    val me by viewModel.me.collectAsStateWithLifecycle()
    val toast by viewModel.toast.collectAsStateWithLifecycle()

    val conversation = remember(conversations, conversationId) {
        conversations.firstOrNull { it.id == conversationId }
    }
    val messages = cache[conversationId].orEmpty()

    var input by remember { mutableStateOf("") }
    var showEmoji by remember { mutableStateOf(false) }
    var showMembers by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(conversationId) {
        viewModel.enterConversation(conversationId)
    }
    DisposableEffect(conversationId) {
        onDispose { viewModel.leaveConversation() }
    }
    LaunchedEffect(toast) {
        val message = toast ?: return@LaunchedEffect
        android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
        viewModel.consumeToast()
    }
    LaunchedEffect(messages.size, messages.lastOrNull()?.id) {
        if (messages.isNotEmpty()) {
            runCatching { listState.animateScrollToItem(messages.lastIndex) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .frostBackground(extra)
            .imePadding()
    ) {
        // ------------------------------------------------ 顶部
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Spacer(Modifier.width(4.dp))
            ImAvatar(
                text = conversation?.avatarText.orEmpty().ifBlank {
                    conversation?.name.orEmpty().ifBlank { "?" }
                },
                seed = conversation?.avatarSeed ?: 0,
                size = 38.dp,
                online = conversation?.peerOnline == true,
                group = conversation?.isGroup == true
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = conversation?.name ?: "会话",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        conversation == null -> "加载中…"
                        conversation.isGroup -> "${conversation.memberCount} 位成员"
                        conversation.peerOnline -> "在线"
                        else -> conversation.signature.ifBlank { "好友" }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Outlined.MoreHoriz, contentDescription = "更多")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (conversation?.isGroup == true) {
                        DropdownMenuItem(
                            text = { Text("群成员") },
                            leadingIcon = {
                                Icon(Icons.Outlined.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            onClick = {
                                menuOpen = false
                                showMembers = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("退出群聊", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.Logout,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                menuOpen = false
                                viewModel.leaveGroup(conversationId) { onBack() }
                            }
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text("对方 ID：${conversation?.peerUid.orEmpty()}") },
                            onClick = {
                                menuOpen = false
                                conversation?.peerUid?.takeIf { it.isNotBlank() }?.let {
                                    clipboard.setText(AnnotatedString(it))
                                    android.widget.Toast
                                        .makeText(context, "ID 已复制", android.widget.Toast.LENGTH_SHORT)
                                        .show()
                                }
                            }
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = extra.borderSoft)

        // ------------------------------------------------ 消息列表
        if (messages.isEmpty()) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    text = "还没有消息，说点什么吧",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            ) {
                itemsIndexed(messages, key = { _, m -> m.id }) { index, message ->
                    val previous = messages.getOrNull(index - 1)
                    Column {
                        if (imShouldShowTime(previous?.createdAt, message.createdAt)) {
                            Text(
                                text = imDayLabel(message.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                        MessageRow(
                            message = message,
                            conversation = conversation,
                            onRecall = { viewModel.recall(conversationId, message.id) },
                            onCopy = { text ->
                                clipboard.setText(AnnotatedString(text))
                                android.widget.Toast
                                    .makeText(context, "已复制", android.widget.Toast.LENGTH_SHORT)
                                    .show()
                            }
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }

        // ------------------------------------------------ 表情面板
        if (showEmoji) {
            Surface(color = extra.cardElevated, border = BorderStroke(1.dp, extra.borderSoft)) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .padding(8.dp)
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
                                    Text(text = emoji, fontSize = 21.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // ------------------------------------------------ 输入栏
        Surface(color = extra.navBarFill, border = BorderStroke(1.dp, extra.borderSoft)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { showEmoji = !showEmoji }) {
                    Icon(
                        Icons.Outlined.EmojiEmotions,
                        contentDescription = "表情",
                        tint = if (showEmoji) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = extra.glassFill,
                    border = BorderStroke(1.dp, extra.navBarBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        if (input.isEmpty()) {
                            Text(
                                text = "发消息…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        BasicTextField(
                            value = input,
                            onValueChange = { input = it },
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.sp
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = {
                        val text = input.trim()
                        if (text.isEmpty()) return@IconButton
                        viewModel.sendText(conversationId, text)
                        input = ""
                        showEmoji = false
                    },
                    enabled = input.isNotBlank()
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "发送",
                        tint = if (input.isNotBlank()) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showMembers) {
        GroupMembersDialog(
            convId = conversationId,
            selfUid = me?.uid.orEmpty(),
            onLoad = { callback -> viewModel.groupMembers(conversationId, callback) },
            onDismiss = { showMembers = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageRow(
    message: SocialMessage,
    conversation: SocialConversation?,
    onRecall: () -> Unit,
    onCopy: (String) -> Unit
) {
    val extra = LocalPocketColors.current
    val clipboard = LocalClipboardManager.current
    var menuOpen by remember { mutableStateOf(false) }

    if (message.kind == "system" || message.recalled) {
        Text(
            text = if (message.recalled) "对方撤回了一条消息" else message.text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        return
    }

    val fromMe = message.fromMe
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (fromMe) Arrangement.End else Arrangement.Start
    ) {
        if (!fromMe) {
            ImAvatar(
                text = message.senderName.ifBlank { "?" },
                seed = message.senderSeed,
                size = 36.dp
            )
            Spacer(Modifier.width(8.dp))
        }

        Column(
            horizontalAlignment = if (fromMe) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            if (!fromMe && conversation?.isGroup == true) {
                Text(
                    text = message.senderName.ifBlank { "群友" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp, start = 4.dp)
                )
            }

            Box {
                Surface(
                    shape = imBubbleShape(fromMe),
                    color = if (fromMe) Color.Transparent else extra.cardElevated,
                    border = if (fromMe) null else BorderStroke(1.dp, extra.borderSubtle),
                    modifier = Modifier
                        .combinedClickable(
                            onClick = {},
                            onLongClick = {
                                if (message.text.isNotBlank()) {
                                    clipboard.setText(AnnotatedString(message.text))
                                }
                                menuOpen = true
                            }
                        )
                ) {
                    Box(
                        modifier = if (fromMe) {
                            Modifier.background(extra.userBubbleGradient)
                        } else {
                            Modifier
                        }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            when (message.kind) {
                                "image" -> Text(
                                    text = "🖼 " + message.imageLabel.ifBlank { "图片" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (fromMe) Color.White else MaterialTheme.colorScheme.onSurface
                                )

                                "voice" -> Text(
                                    text = "🎤 ${message.voiceSeconds}″",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (fromMe) Color.White else MaterialTheme.colorScheme.onSurface
                                )

                                "transfer" -> Text(
                                    text = "💰 转账 ${message.amount}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (fromMe) Color.White else MaterialTheme.colorScheme.onSurface
                                )

                                else -> Text(
                                    text = message.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (fromMe) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("复制") },
                        onClick = {
                            menuOpen = false
                            if (message.text.isNotBlank()) onCopy(message.text)
                        }
                    )
                    if (fromMe && message.text.isNotBlank()) {
                        DropdownMenuItem(
                            text = { Text("撤回", color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuOpen = false
                                onRecall()
                            }
                        )
                    }
                }
            }

            if (fromMe && conversation?.isGroup != true) {
                Text(
                    text = if (message.read) "已读" else "已发送",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 3.dp, end = 4.dp)
                )
            }
        }

        if (fromMe) {
            Spacer(Modifier.width(8.dp))
            ImAvatar(
                text = "我",
                seed = 9,
                size = 36.dp
            )
        }
    }
}

@Composable
private fun GroupMembersDialog(
    convId: String,
    selfUid: String,
    onLoad: ((List<SocialProfile>) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val members = remember { mutableStateListOf<SocialProfile>() }

    LaunchedEffect(convId) {
        onLoad { list ->
            members.clear()
            members.addAll(list)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("群成员 · ${members.size}") },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                items(members, key = { it.uid }) { member ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ImAvatar(
                            text = member.nickName.ifBlank { "?" },
                            seed = member.avatarSeed,
                            size = 34.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = member.nickName + if (member.uid == selfUid) "（我）" else "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = member.uid,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

package com.pocketagent.app.ui.screens.im

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.pocketagent.app.data.social.SocialComment
import com.pocketagent.app.data.social.SocialConversation
import com.pocketagent.app.data.social.SocialFriendRequest
import com.pocketagent.app.data.social.SocialPost
import com.pocketagent.app.data.social.SocialProfile
import com.pocketagent.app.data.social.SocialSearchUser
import com.pocketagent.app.ui.components.ImAvatar
import com.pocketagent.app.ui.components.frostBackground
import com.pocketagent.app.ui.components.imListTime
import com.pocketagent.app.ui.theme.LocalPocketColors

/**
 * 社交模块首页：消息 / 通讯录 / 广场 / 我。
 *
 * 数据全部来自 CloudBase 云函数 social（好友、单聊、群聊、广场动态），
 * 未读数由服务端按会话汇总，客户端轮询后弹本地通知。
 */
@Composable
fun MessagesScreen(
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit,
    viewModel: SocialViewModel = viewModel()
) {
    val extra = LocalPocketColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val me by viewModel.me.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val friends by viewModel.friends.collectAsStateWithLifecycle()
    val requests by viewModel.requests.collectAsStateWithLifecycle()
    val posts by viewModel.posts.collectAsStateWithLifecycle()
    val unreadTotal by viewModel.unreadTotal.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val toast by viewModel.toast.collectAsStateWithLifecycle()

    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var showAddFriend by remember { mutableStateOf(false) }
    var showCreateGroup by remember { mutableStateOf(false) }
    var showComposer by remember { mutableStateOf(false) }
    var showEditProfile by remember { mutableStateOf(false) }
    var commentTarget by remember { mutableStateOf<SocialPost?>(null) }

    LaunchedEffect(toast) {
        val message = toast ?: return@LaunchedEffect
        android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
        viewModel.consumeToast()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .frostBackground(extra)
    ) {
        SocialHeader(
            title = when (tab) {
                1 -> "通讯录"
                2 -> "广场"
                3 -> "我"
                else -> "消息"
            },
            subtitle = when (tab) {
                1 -> "${friends.size} 位好友" + if (requests.isNotEmpty()) " · ${requests.size} 个申请" else ""
                2 -> "${posts.size} 条动态"
                3 -> me?.let { "ID：${it.uid}" } ?: "正在登录…"
                else -> if (unreadTotal > 0) "$unreadTotal 条未读" else "全部已读"
            },
            onBack = onBack,
            actions = {
                when (tab) {
                    0 -> SocialHeaderIcon(Icons.Outlined.GroupAdd, "发起群聊") { showCreateGroup = true }
                    1 -> SocialHeaderIcon(Icons.Outlined.PersonAdd, "添加好友") { showAddFriend = true }
                    2 -> {
                        SocialHeaderIcon(Icons.Outlined.EditNote, "发布动态") { showComposer = true }
                        SocialHeaderIcon(Icons.Outlined.Refresh, "刷新") { viewModel.refreshFeed() }
                    }
                    else -> SocialHeaderIcon(Icons.Outlined.Edit, "编辑资料") { showEditProfile = true }
                }
            }
        )

        Box(modifier = Modifier.weight(1f)) {
            when (tab) {
                1 -> ContactsPane(
                    friends = friends,
                    requests = requests,
                    onOpenChat = onOpenChat,
                    onAccept = { id ->
                        viewModel.acceptRequest(id) { msg ->
                            android.widget.Toast
                                .makeText(context, msg, android.widget.Toast.LENGTH_SHORT)
                                .show()
                        }
                    },
                    onReject = { id -> viewModel.rejectRequest(id) },
                    onAddFriend = { showAddFriend = true }
                )
                2 -> FeedPane(
                    posts = posts,
                    me = me,
                    onLike = { viewModel.toggleLike(it) },
                    onComment = { commentTarget = it },
                    onDelete = { viewModel.deletePost(it.id) }
                )
                3 -> MePane(
                    me = me,
                    onEdit = { showEditProfile = true },
                    onRefresh = { viewModel.refreshAll() },
                    onCopyId = {
                        val id = me?.uid.orEmpty()
                        if (id.isNotBlank()) {
                            clipboard.setText(AnnotatedString(id))
                            android.widget.Toast
                                .makeText(context, "ID 已复制", android.widget.Toast.LENGTH_SHORT)
                                .show()
                        }
                    }
                )
                else -> ConversationPane(
                    conversations = conversations,
                    query = query,
                    onQueryChange = { query = it },
                    loading = loading,
                    onOpenChat = onOpenChat,
                    onTogglePin = { viewModel.toggleFlag(it, "pinned") },
                    onToggleMute = { viewModel.toggleFlag(it, "muted") }
                )
            }
        }

        SocialBottomBar(current = tab, unread = unreadTotal, onSelect = { tab = it })
    }

    if (showAddFriend) {
        AddFriendDialog(
            onDismiss = { showAddFriend = false },
            onSearch = { keyword, callback -> viewModel.searchUsers(keyword, callback) },
            onRequest = { uid, done -> viewModel.requestFriend(uid, done) }
        )
    }

    if (showCreateGroup) {
        CreateGroupDialog(
            friends = friends,
            onDismiss = { showCreateGroup = false },
            onCreate = { name, uids ->
                viewModel.createGroup(name, uids) { convId ->
                    showCreateGroup = false
                    onOpenChat(convId)
                }
            }
        )
    }

    if (showComposer) {
        PostComposerDialog(
            onDismiss = { showComposer = false },
            onPublish = { text -> viewModel.publishPost(text) { showComposer = false } }
        )
    }

    if (showEditProfile) {
        EditProfileDialog(
            me = me,
            onDismiss = { showEditProfile = false },
            onSave = { nick, seed, signature ->
                viewModel.updateProfile(nick, seed, signature) { showEditProfile = false }
            }
        )
    }

    commentTarget?.let { post ->
        CommentsDialog(
            post = post,
            onLoad = { callback -> viewModel.loadComments(post.id, callback) },
            onSend = { text, done -> viewModel.comment(post.id, text, done) },
            onDismiss = { commentTarget = null }
        )
    }
}

// ------------------------------------------------------------------ 顶部栏

@Composable
private fun SocialHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    actions: @Composable () -> Unit
) {
    val extra = LocalPocketColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = extra.glassFill,
            border = BorderStroke(1.dp, extra.navBarBorder),
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            actions()
        }
    }
}

@Composable
private fun SocialHeaderIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    val extra = LocalPocketColors.current
    Surface(
        shape = CircleShape,
        color = extra.glassFill,
        border = BorderStroke(1.dp, extra.navBarBorder),
        modifier = Modifier.size(38.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            IconButton(onClick = onClick, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    modifier = Modifier.size(19.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

// ------------------------------------------------------------------ 消息

@Composable
private fun ConversationPane(
    conversations: List<SocialConversation>,
    query: String,
    onQueryChange: (String) -> Unit,
    loading: Boolean,
    onOpenChat: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleMute: (String) -> Unit
) {
    val filtered = remember(conversations, query) {
        if (query.isBlank()) conversations
        else conversations.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.lastText.contains(query, ignoreCase = true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SocialSearchField(
            value = query,
            placeholder = "搜索会话、聊天记录",
            onValueChange = onQueryChange
        )

        when {
            loading && conversations.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.dp)
            }

            filtered.isEmpty() -> SocialEmptyState(
                "还没有聊天",
                "去通讯录加个好友，或者在广场发第一条动态"
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp)
            ) {
                items(filtered, key = { it.id }) { conv ->
                    ConversationRow(
                        conversation = conv,
                        onClick = { onOpenChat(conv.id) },
                        onTogglePin = { onTogglePin(conv.id) },
                        onToggleMute = { onToggleMute(conv.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SocialSearchField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit
) {
    val extra = LocalPocketColors.current
    Surface(
        shape = CircleShape,
        color = extra.glassFill,
        border = BorderStroke(1.dp, extra.navBarBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.Search,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.5.sp
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(
    conversation: SocialConversation,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit
) {
    val extra = LocalPocketColors.current
    var menuOpen by remember { mutableStateOf(false) }

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 2.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (conversation.pinned) extra.surfaceSoft else Color.Transparent)
                .combinedClickable(onClick = onClick, onLongClick = { menuOpen = true })
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                ImAvatar(
                    text = conversation.avatarText.ifBlank { conversation.name },
                    seed = conversation.avatarSeed,
                    size = 50.dp,
                    online = conversation.peerOnline,
                    group = conversation.isGroup
                )
                if (conversation.unread > 0) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFFF4D4F),
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Text(
                            text = if (conversation.unread > 99) "99+" else "${conversation.unread}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = conversation.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (conversation.muted) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Outlined.NotificationsOff,
                            contentDescription = "消息免打扰",
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = conversation.lastText.ifBlank { "还没有消息，打个招呼吧" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = imListTime(conversation.lastAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (conversation.pinned) {
                    Spacer(Modifier.height(4.dp))
                    Icon(
                        Icons.Outlined.PushPin,
                        contentDescription = "已置顶",
                        modifier = Modifier.size(12.dp),
                        tint = extra.coral
                    )
                }
            }
        }

        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(if (conversation.pinned) "取消置顶" else "置顶聊天") },
                onClick = {
                    menuOpen = false
                    onTogglePin()
                }
            )
            DropdownMenuItem(
                text = { Text(if (conversation.muted) "开启新消息提醒" else "消息免打扰") },
                onClick = {
                    menuOpen = false
                    onToggleMute()
                }
            )
        }
    }
}

// ------------------------------------------------------------------ 通讯录

@Composable
private fun ContactsPane(
    friends: List<SocialProfile>,
    requests: List<SocialFriendRequest>,
    onOpenChat: (String) -> Unit,
    onAccept: (String) -> Unit,
    onReject: (String) -> Unit,
    onAddFriend: () -> Unit
) {
    if (friends.isEmpty() && requests.isEmpty()) {
        Column(modifier = Modifier.fillMaxSize()) {
            SocialEmptyState("通讯录还是空的", "搜索对方的 uid 或昵称，发个好友申请")
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Button(onClick = onAddFriend) { Text("添加好友") }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp)
    ) {
        if (requests.isNotEmpty()) {
            item(key = "req_header") { SectionLabel("好友申请 · ${requests.size}") }
            items(requests, key = { "req_${it.id}" }) { request ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ImAvatar(
                        text = request.profile.nickName.ifBlank { "?" },
                        seed = request.profile.avatarSeed,
                        size = 42.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = request.profile.nickName,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = request.note.ifBlank { "请求加你为好友" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { onAccept(request.id) }) {
                        Icon(
                            Icons.Outlined.Check,
                            contentDescription = "同意",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { onReject(request.id) }) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = "拒绝",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item(key = "friend_header") { SectionLabel("好友 · ${friends.size}") }
        items(friends, key = { "friend_${it.uid}" }) { friend ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenChat(friend.uid) }
                    .padding(horizontal = 18.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ImAvatar(
                    text = friend.nickName.ifBlank { "?" },
                    seed = friend.avatarSeed,
                    size = 42.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = friend.nickName,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = friend.signature.ifBlank { "ID：${friend.uid}" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "聊天",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 22.dp, top = 14.dp, bottom = 4.dp)
    )
}

// ------------------------------------------------------------------ 广场

@Composable
private fun FeedPane(
    posts: List<SocialPost>,
    me: SocialProfile?,
    onLike: (SocialPost) -> Unit,
    onComment: (SocialPost) -> Unit,
    onDelete: (SocialPost) -> Unit
) {
    if (posts.isEmpty()) {
        SocialEmptyState("广场还很安静", "右上角发布第一条动态，让好友看到你")
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
    ) {
        items(posts, key = { it.id }) { post ->
            PostCard(
                post = post,
                selfUid = me?.uid.orEmpty(),
                onLike = { onLike(post) },
                onComment = { onComment(post) },
                onDelete = { onDelete(post) }
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PostCard(
    post: SocialPost,
    selfUid: String,
    onLike: () -> Unit,
    onComment: () -> Unit,
    onDelete: () -> Unit
) {
    val extra = LocalPocketColors.current
    var menuOpen by remember { mutableStateOf(false) }
    val mine = post.mine || (selfUid.isNotBlank() && post.author.uid == selfUid)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = extra.cardElevated,
        border = BorderStroke(1.dp, extra.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = {}, onLongClick = { if (mine) menuOpen = true })
    ) {
        Box {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ImAvatar(
                        text = post.author.nickName.ifBlank { "?" },
                        seed = post.author.avatarSeed,
                        size = 40.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = post.author.nickName,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = imListTime(post.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (mine) {
                        Text(
                            text = "我的",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (post.text.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = post.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (post.images.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "🖼 ${post.images.size} 张图片",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onLike)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (post.liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "点赞",
                            modifier = Modifier.size(17.dp),
                            tint = if (post.liked) extra.coral else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (post.likeCount > 0) "${post.likeCount}" else "赞",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onComment)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.ChatBubbleOutline,
                            contentDescription = "评论",
                            modifier = Modifier.size(17.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (post.commentCount > 0) "${post.commentCount}" else "评论",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("删除动态", color = MaterialTheme.colorScheme.error) },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    }
                )
            }
        }
    }
}

// ------------------------------------------------------------------ 我

@Composable
private fun MePane(
    me: SocialProfile?,
    onEdit: () -> Unit,
    onRefresh: () -> Unit,
    onCopyId: () -> Unit
) {
    val extra = LocalPocketColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = extra.cardElevated,
            border = BorderStroke(1.dp, extra.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ImAvatar(
                    text = me?.nickName.orEmpty().ifBlank { "?" },
                    seed = me?.avatarSeed ?: 0,
                    size = 62.dp,
                    online = true
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = me?.nickName?.ifBlank { "未命名" } ?: "正在登录…",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "ID：${me?.uid.orEmpty().ifBlank { "-" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = me?.signature?.ifBlank { "还没有个性签名" } ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = extra.cardElevated,
            border = BorderStroke(1.dp, extra.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                ProfileActionRow(Icons.Outlined.Edit, "编辑资料", onEdit)
                HorizontalDivider(color = extra.borderSoft, modifier = Modifier.padding(start = 52.dp))
                ProfileActionRow(Icons.Outlined.People, "复制我的 ID", onCopyId)
                HorizontalDivider(color = extra.borderSoft, modifier = Modifier.padding(start = 52.dp))
                ProfileActionRow(Icons.Outlined.Refresh, "刷新云端数据", onRefresh)
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = "把 ID 发给朋友，对方就能在「添加好友」里搜到你。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
    }
}

@Composable
private fun ProfileActionRow(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "›",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ------------------------------------------------------------------ 底部 Tab

@Composable
private fun SocialBottomBar(current: Int, unread: Int, onSelect: (Int) -> Unit) {
    val extra = LocalPocketColors.current
    val items = listOf(
        Triple("消息", Icons.Outlined.ChatBubbleOutline, 0),
        Triple("通讯录", Icons.Outlined.People, 1),
        Triple("广场", Icons.Outlined.Explore, 2),
        Triple("我", Icons.Outlined.Person, 3)
    )

    Surface(color = extra.navBarFill, border = BorderStroke(1.dp, extra.borderSoft)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (label, icon, index) ->
                val selected = current == index
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelect(index) }
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Box {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            modifier = Modifier.size(22.dp),
                            tint = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (index == 0 && unread > 0) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFFF4D4F),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 10.dp, y = (-6).dp)
                            ) {
                                Text(
                                    text = if (unread > 99) "99+" else "$unread",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
private fun SocialEmptyState(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 90.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ------------------------------------------------------------------ 弹窗

@Composable
private fun AddFriendDialog(
    onDismiss: () -> Unit,
    onSearch: (String, (List<SocialSearchUser>) -> Unit) -> Unit,
    onRequest: (String, (String) -> Unit) -> Unit
) {
    var keyword by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    val results = remember { mutableStateListOf<SocialSearchUser>() }
    var sentTip by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加好友") },
        text = {
            Column {
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    label = { Text("对方 ID 或昵称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        if (keyword.isBlank()) return@Button
                        searching = true
                        onSearch(keyword) { list ->
                            results.clear()
                            results.addAll(list)
                            searching = false
                        }
                    },
                    enabled = !searching && keyword.isNotBlank()
                ) {
                    Text(if (searching) "搜索中…" else "搜索")
                }
                if (sentTip.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = sentTip,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                    items(results, key = { it.profile.uid }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ImAvatar(
                                text = item.profile.nickName.ifBlank { "?" },
                                seed = item.profile.avatarSeed,
                                size = 36.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.profile.nickName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = item.profile.uid,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (item.friend) {
                                Text(
                                    text = "已是好友",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                TextButton(
                                    onClick = { onRequest(item.profile.uid) { msg -> sentTip = msg } }
                                ) { Text("加好友") }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

@Composable
private fun CreateGroupDialog(
    friends: List<SocialProfile>,
    onDismiss: () -> Unit,
    onCreate: (String, List<String>) -> Unit
) {
    var name by remember { mutableStateOf("") }
    val selected = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("发起群聊") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("群名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "选择好友（${selected.size}）",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (friends.isEmpty()) {
                    Text(
                        text = "还没有好友，先去添加好友",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
                LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
                    items(friends, key = { it.uid }) { friend ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (selected.contains(friend.uid)) selected.remove(friend.uid)
                                    else selected.add(friend.uid)
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = selected.contains(friend.uid),
                                onCheckedChange = {
                                    if (it) selected.add(friend.uid) else selected.remove(friend.uid)
                                }
                            )
                            ImAvatar(
                                text = friend.nickName.ifBlank { "?" },
                                seed = friend.avatarSeed,
                                size = 32.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = friend.nickName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(name.ifBlank { "新的群聊" }, selected.toList()) },
                enabled = selected.isNotEmpty()
            ) { Text("创建") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun PostComposerDialog(
    onDismiss: () -> Unit,
    onPublish: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("发布动态") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("分享点什么…") },
                minLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onPublish(text) }, enabled = text.isNotBlank()) { Text("发布") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun EditProfileDialog(
    me: SocialProfile?,
    onDismiss: () -> Unit,
    onSave: (String, Int, String) -> Unit
) {
    var nick by remember { mutableStateOf(me?.nickName.orEmpty()) }
    var signature by remember { mutableStateOf(me?.signature.orEmpty()) }
    var seed by remember { mutableIntStateOf(me?.avatarSeed ?: 0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("编辑资料") },
        text = {
            Column {
                OutlinedTextField(
                    value = nick,
                    onValueChange = { nick = it },
                    label = { Text("昵称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = signature,
                    onValueChange = { signature = it },
                    label = { Text("个性签名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "头像配色",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (0..7).forEach { index ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(
                                    androidx.compose.ui.graphics.Brush.linearGradient(
                                        com.pocketagent.app.ui.components.imAvatarBrushColors(index)
                                    )
                                )
                                .clickable { seed = index },
                            contentAlignment = Alignment.Center
                        ) {
                            if (seed == index) {
                                Icon(
                                    Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(nick, seed, signature) }, enabled = nick.isNotBlank()) {
                Text("保存")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun CommentsDialog(
    post: SocialPost,
    onLoad: ((List<SocialComment>) -> Unit) -> Unit,
    onSend: (String, () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val comments = remember { mutableStateListOf<SocialComment>() }
    var input by remember { mutableStateOf("") }

    LaunchedEffect(post.id) {
        onLoad { list ->
            comments.clear()
            comments.addAll(list)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("评论 · ${post.author.nickName}") },
        text = {
            Column {
                if (comments.isEmpty()) {
                    Text(
                        text = "还没有评论，来说两句",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
                LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
                    items(comments, key = { it.id }) { comment ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                        ) {
                            ImAvatar(
                                text = comment.author.nickName.ifBlank { "?" },
                                seed = comment.author.avatarSeed,
                                size = 30.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = comment.author.nickName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = comment.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text("写评论…") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        onClick = {
                            val text = input.trim()
                            if (text.isEmpty()) return@TextButton
                            onSend(text) {
                                comments.add(
                                    SocialComment(
                                        id = "local_" + System.currentTimeMillis(),
                                        text = text,
                                        createdAt = System.currentTimeMillis(),
                                        author = SocialProfile(
                                            uid = "",
                                            nickName = "我",
                                            avatarSeed = 0
                                        )
                                    )
                                )
                                input = ""
                            }
                        },
                        enabled = input.isNotBlank()
                    ) { Text("发送") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}


package com.pocketagent.app.ui.screens.im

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.AccountBox
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Videocam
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pocketagent.app.data.social.SocialComment
import com.pocketagent.app.data.social.SocialConversation
import com.pocketagent.app.data.social.SocialFriendRequest
import com.pocketagent.app.data.social.SocialPost
import com.pocketagent.app.data.social.SocialProfile
import com.pocketagent.app.data.social.SocialSearchUser
import com.pocketagent.app.ui.components.ImAvatar
import com.pocketagent.app.ui.components.ImColors
import com.pocketagent.app.ui.components.imBadgeText
import com.pocketagent.app.ui.components.imListTime
import java.util.Locale

/**
 * 社交模块首页，视觉按微信那套来：微信 / 通讯录 / 发现 / 我 四栏，
 * 会话列表是唯一主界面，未读只出现在头像右上角。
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
    var showRequests by remember { mutableStateOf(false) }
    var showPlusMenu by remember { mutableStateOf(false) }
    var commentTarget by remember { mutableStateOf<SocialPost?>(null) }
    var feedOpen by remember { mutableStateOf(false) }
    // 发现页里点进去的三个二级页：看看 / 扫一扫 / 附近
    var explore by remember { mutableStateOf("") }
    var addFriendSeed by remember { mutableStateOf("") }

    fun tip(message: String) {
        android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(toast) {
        val message = toast ?: return@LaunchedEffect
        tip(message)
        viewModel.consumeToast()
    }

    // 切 Tab、回到这个页面时立刻同步一次，好友申请/未读不用等轮询
    LaunchedEffect(tab, feedOpen, explore) {
        viewModel.syncNow()
    }

    // App 前后台切换：后台停轮询，回前台立刻补一次
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.setForeground(true)
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> viewModel.setForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 朋友圈是从「发现」点进去的一层，保持顶栏能退回来
    if (feedOpen) {
        FeedPage(
            posts = posts,
            me = me,
            onBack = { feedOpen = false },
            onCompose = { showComposer = true },
            onLike = { viewModel.toggleLike(it) },
            onComment = { commentTarget = it },
            onDelete = { viewModel.deletePost(it.id) }
        )
        if (showComposer) {
            PostComposerDialog(
                onDismiss = { showComposer = false },
                onPublish = { text -> viewModel.publishPost(text) { showComposer = false } }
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
        return
    }

    if (explore.isNotBlank()) {
        when (explore) {
            "look" -> LookPage(
                posts = posts,
                me = me,
                onBack = { explore = "" },
                onLike = { viewModel.toggleLike(it) },
                onComment = { commentTarget = it }
            )

            "scan" -> ScanPage(
                onBack = { explore = "" },
                onScanned = { value ->
                    explore = ""
                    addFriendSeed = value
                    showAddFriend = true
                }
            )

            else -> NearbyPage(
                viewModel = viewModel,
                onBack = { explore = "" },
                onOpenChat = onOpenChat,
                onTip = { tip(it) }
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
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ImColors.bg)
    ) {
        ImTopBar(
            title = when (tab) {
                1 -> "通讯录"
                2 -> "发现"
                3 -> "我"
                else -> if (unreadTotal > 0) "微信($unreadTotal)" else "微信"
            },
            onBack = onBack,
            trailing = {
                when (tab) {
                    0 -> {
                        Box {
                            TopBarIcon(Icons.Outlined.Add, "更多") { showPlusMenu = true }
                            DropdownMenu(
                                expanded = showPlusMenu,
                                onDismissRequest = { showPlusMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("发起群聊") },
                                    onClick = {
                                        showPlusMenu = false
                                        showCreateGroup = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("添加朋友") },
                                    onClick = {
                                        showPlusMenu = false
                                        showAddFriend = true
                                    }
                                )
                            }
                        }
                    }

                    1 -> TopBarIcon(Icons.Outlined.PersonAdd, "添加好友") { showAddFriend = true }
                    2 -> TopBarIcon(Icons.Outlined.EditNote, "发表") { showComposer = true }
                    else -> TopBarIcon(Icons.Outlined.Edit, "编辑资料") { showEditProfile = true }
                }
            }
        )

        Box(modifier = Modifier.weight(1f)) {
            when (tab) {
                1 -> ContactsPane(
                    friends = friends,
                    requestCount = requests.size,
                    onOpenRequests = { showRequests = true },
                    onOpenChat = onOpenChat,
                    onAddFriend = { showAddFriend = true },
                    onTodo = { tip("$it · 下一阶段再做") }
                )

                2 -> DiscoverPane(
                    onOpenFeed = { feedOpen = true },
                    onOpen = { label ->
                        explore = when (label) {
                            "看一看" -> "look"
                            "扫一扫" -> "scan"
                            "附近" -> "nearby"
                            else -> ""
                        }
                        if (explore.isBlank()) tip("$label · 下一阶段再做")
                    }
                )

                3 -> MePane(
                    me = me,
                    onEdit = { showEditProfile = true },
                    onRefresh = { viewModel.refreshAll() },
                    onCopyId = {
                        val id = me?.uid.orEmpty()
                        if (id.isNotBlank()) {
                            clipboard.setText(AnnotatedString(id))
                            tip("ID 已复制")
                        }
                    }
                )

                else -> ChatsPane(
                    conversations = conversations,
                    query = query,
                    onQueryChange = { query = it },
                    loading = loading,
                    onOpenChat = onOpenChat,
                    onTogglePin = { viewModel.toggleFlag(it, "pinned") },
                    onToggleMute = { viewModel.toggleFlag(it, "muted") },
                    onAddFriend = { showAddFriend = true }
                )
            }
        }

        ImTabBar(current = tab, unread = unreadTotal, onSelect = { tab = it })
    }

    if (showAddFriend) {
        AddFriendDialog(
            initial = addFriendSeed,
            onDismiss = {
                showAddFriend = false
                addFriendSeed = ""
            },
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

    if (showRequests) {
        RequestsDialog(
            requests = requests,
            onAccept = { id -> viewModel.acceptRequest(id) { tip(it) } },
            onReject = { id -> viewModel.rejectRequest(id) },
            onDismiss = { showRequests = false }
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

// ------------------------------------------------------------------ 顶栏

@Composable
internal fun ImTopBar(
    title: String,
    onBack: () -> Unit,
    trailing: @Composable () -> Unit
) {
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
                Text(
                    text = title,
                    color = ImColors.text,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(end = 6.dp)
            ) {
                trailing()
            }
        }
        HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
    }
}

@Composable
private fun TopBarIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = ImColors.text,
            modifier = Modifier.size(22.dp)
        )
    }
}

// ------------------------------------------------------------------ 微信（会话列表）

@Composable
private fun ChatsPane(
    conversations: List<SocialConversation>,
    query: String,
    onQueryChange: (String) -> Unit,
    loading: Boolean,
    onOpenChat: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleMute: (String) -> Unit,
    onAddFriend: () -> Unit
) {
    val filtered = remember(conversations, query) {
        if (query.isBlank()) conversations
        else conversations.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.lastText.contains(query, ignoreCase = true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ImSearchField(
            value = query,
            placeholder = "搜索",
            onValueChange = onQueryChange
        )

        when {
            loading && conversations.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 2.dp,
                    color = ImColors.green
                )
            }

            filtered.isEmpty() -> ImEmptyState(
                title = "还没有聊天",
                subtitle = "去通讯录加个好友，说上第一句话",
                action = "添加朋友" to onAddFriend
            )

            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ImColors.surface),
                contentPadding = PaddingValues(bottom = 12.dp)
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
private fun ImSearchField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(ImColors.surface)
            .padding(horizontal = 8.dp, vertical = 7.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(ImColors.fieldFill)
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.Search,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = ImColors.textMuted
            )
            Spacer(Modifier.width(6.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = ImColors.textMuted,
                        fontSize = 14.sp
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(color = ImColors.text, fontSize = 14.sp),
                    cursorBrush = SolidColor(ImColors.green),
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
    var menuOpen by remember { mutableStateOf(false) }

    Column {
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (conversation.pinned) ImColors.press else ImColors.surface)
                    .combinedClickable(onClick = onClick, onLongClick = { menuOpen = true })
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    ImAvatar(
                        text = conversation.avatarText.ifBlank { conversation.name },
                        seed = conversation.avatarSeed,
                        size = 48.dp,
                        group = conversation.isGroup
                    )
                    if (conversation.unread > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 6.dp, y = (-6).dp)
                                .height(18.dp)
                                .widthIn(min = 18.dp)
                                .background(ImColors.unread, RoundedCornerShape(9.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = imBadgeText(conversation.unread),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 5.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = conversation.name,
                            color = ImColors.text,
                            fontSize = 17.sp,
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
                                tint = ImColors.textMuted
                            )
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = conversation.lastText.ifBlank { "还没有消息，打个招呼吧" },
                        color = ImColors.textMuted,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = imListTime(conversation.lastAt),
                        color = ImColors.textMuted,
                        fontSize = 12.sp
                    )
                    if (conversation.pinned) {
                        Spacer(Modifier.height(3.dp))
                        Icon(
                            Icons.Outlined.PushPin,
                            contentDescription = "已置顶",
                            modifier = Modifier.size(12.dp),
                            tint = ImColors.textMuted
                        )
                    }
                }
            }

            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(if (conversation.pinned) "取消置顶" else "置顶该聊天") },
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
        // 微信的分隔线从文字那一列开始，不切到头像
        HorizontalDivider(
            color = ImColors.hairline,
            thickness = 0.5.dp,
            modifier = Modifier.padding(start = 76.dp)
        )
    }
}

// ------------------------------------------------------------------ 通讯录

private data class EntrySpec(
    val label: String,
    val icon: ImageVector,
    val tint: Color
)

@Composable
private fun ContactsPane(
    friends: List<SocialProfile>,
    requestCount: Int,
    onOpenRequests: () -> Unit,
    onOpenChat: (String) -> Unit,
    onAddFriend: () -> Unit,
    onTodo: (String) -> Unit
) {
    val grouped = remember(friends) {
        friends
            .sortedWith { a, b -> zhCollator.compare(a.nickName, b.nickName) }
            .groupBy { pinyinInitial(it.nickName) }
            .toSortedMap()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ImColors.surface),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        item(key = "add") {
            EntryRow(
                label = "新的朋友",
                icon = Icons.Outlined.PersonAdd,
                tint = ImColors.iconOrange,
                badge = requestCount,
                onClick = if (requestCount > 0) onOpenRequests else onAddFriend
            )
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 56.dp)
            )
        }
        item(key = "groups") {
            EntryRow("群聊", Icons.Outlined.Group, ImColors.iconGreen) { onTodo("群聊列表") }
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 56.dp)
            )
        }
        item(key = "tags") {
            EntryRow("标签", Icons.Outlined.Label, ImColors.iconBlue) { onTodo("标签分组") }
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 56.dp)
            )
        }
        item(key = "official") {
            EntryRow("公众号", Icons.Outlined.AccountBox, ImColors.iconBlue) { onTodo("公众号") }
        }

        if (friends.isEmpty()) {
            item(key = "empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("通讯录还是空的", color = ImColors.textSub, fontSize = 15.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "搜索对方的 ID 或昵称，发个好友申请",
                        color = ImColors.textMuted,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = onAddFriend) { Text("添加朋友") }
                }
            }
        } else {
            grouped.forEach { (initial, people) ->
                item(key = "head_$initial") {
                    Text(
                        text = initial,
                        color = ImColors.textMuted,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ImColors.bg)
                            .padding(start = 16.dp, top = 4.dp, bottom = 4.dp)
                    )
                }
                items(people, key = { "f_${it.uid}" }) { friend ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenChat(friend.uid) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ImAvatar(
                            text = friend.nickName.ifBlank { "?" },
                            seed = friend.avatarSeed,
                            size = 40.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = friend.nickName.ifBlank { "未命名" },
                                color = ImColors.text,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = friend.signature.ifBlank { "ID：${friend.uid}" },
                                color = ImColors.textMuted,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            Icons.Outlined.ChatBubbleOutline,
                            contentDescription = "发消息",
                            modifier = Modifier.size(20.dp),
                            tint = ImColors.textMuted
                        )
                    }
                    HorizontalDivider(
                        color = ImColors.hairline,
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(start = 68.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EntryRow(
    label: String,
    icon: ImageVector,
    tint: Color,
    badge: Int = 0,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(tint),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            color = ImColors.text,
            fontSize = 16.sp,
            modifier = Modifier.weight(1f)
        )
        if (badge > 0) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .background(ImColors.unread, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(imBadgeText(badge), color = Color.White, fontSize = 11.sp)
            }
        }
    }
}

// ------------------------------------------------------------------ 发现

@Composable
private fun DiscoverPane(onOpenFeed: () -> Unit, onOpen: (String) -> Unit) {
    val groups = remember {
        listOf(
            listOf(EntrySpec("朋友圈", Icons.Outlined.Public, ImColors.iconGreen)),
            listOf(
                EntrySpec("视频号", Icons.Outlined.Videocam, ImColors.iconOrange),
                EntrySpec("直播", Icons.Outlined.Explore, ImColors.iconRed)
            ),
            listOf(
                EntrySpec("扫一扫", Icons.Outlined.QrCodeScanner, ImColors.iconBlue),
                EntrySpec("看一看", Icons.Outlined.ThumbUp, ImColors.iconYellow),
                EntrySpec("搜一搜", Icons.Outlined.Search, ImColors.iconRed),
                EntrySpec("附近", Icons.Outlined.Place, ImColors.iconTeal)
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ImColors.bg)
    ) {
        groups.forEach { items ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ImColors.surface)
            ) {
                items.forEachIndexed { index, spec ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (spec.label == "朋友圈") onOpenFeed() else onOpen(spec.label)
                            }
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(spec.tint),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = spec.icon,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = spec.label,
                            color = ImColors.text,
                            fontSize = 16.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text("›", color = ImColors.textMuted, fontSize = 18.sp)
                    }
                    if (index != items.lastIndex) {
                        HorizontalDivider(
                            color = ImColors.hairline,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(start = 56.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

// ------------------------------------------------------------------ 朋友圈

@Composable
private fun FeedPage(
    posts: List<SocialPost>,
    me: SocialProfile?,
    onBack: () -> Unit,
    onCompose: () -> Unit,
    onLike: (SocialPost) -> Unit,
    onComment: (SocialPost) -> Unit,
    onDelete: (SocialPost) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ImColors.bg)
    ) {
        ImTopBar(title = "朋友圈", onBack = onBack) {
            TopBarIcon(Icons.Outlined.EditNote, "发表") { onCompose() }
        }

        if (posts.isEmpty()) {
            ImEmptyState(
                title = "朋友圈还很安静",
                subtitle = "发第一条，让好友看到你",
                action = "发表" to onCompose
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(posts, key = { it.id }) { post ->
                    PostRow(
                        post = post,
                        selfUid = me?.uid.orEmpty(),
                        onLike = { onLike(post) },
                        onComment = { onComment(post) },
                        onDelete = { onDelete(post) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PostRow(
    post: SocialPost,
    selfUid: String,
    onLike: () -> Unit,
    onComment: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val mine = post.mine || (selfUid.isNotBlank() && post.author.uid == selfUid)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ImColors.surface)
            .combinedClickable(onClick = {}, onLongClick = { if (mine) menuOpen = true })
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            ImAvatar(
                text = post.author.nickName.ifBlank { "?" },
                seed = post.author.avatarSeed,
                size = 40.dp
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = post.author.nickName.ifBlank { "好友" },
                    color = ImColors.link,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                if (post.text.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(text = post.text, color = ImColors.text, fontSize = 15.sp)
                }
                if (post.images.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "🖼 ${post.images.size} 张图片",
                        color = ImColors.textMuted,
                        fontSize = 13.sp
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(onClick = onLike)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (post.liked) Icons.Filled.Favorite
                            else Icons.Outlined.FavoriteBorder,
                            contentDescription = "赞",
                            modifier = Modifier.size(15.dp),
                            tint = if (post.liked) ImColors.iconRed else ImColors.textSub
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (post.likeCount > 0) "${post.likeCount}" else "赞",
                            color = ImColors.textSub,
                            fontSize = 13.sp
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(onClick = onComment)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.ChatBubbleOutline,
                            contentDescription = "评论",
                            modifier = Modifier.size(15.dp),
                            tint = ImColors.textSub
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (post.commentCount > 0) "${post.commentCount}" else "评论",
                            color = ImColors.textSub,
                            fontSize = 13.sp
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(imListTime(post.createdAt), color = ImColors.textMuted, fontSize = 12.sp)
            }
        }

        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text("删除", color = ImColors.iconRed) },
                onClick = {
                    menuOpen = false
                    onDelete()
                }
            )
        }
    }
    HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
}

// ------------------------------------------------------------------ 我

@Composable
private fun MePane(
    me: SocialProfile?,
    onEdit: () -> Unit,
    onRefresh: () -> Unit,
    onCopyId: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ImColors.bg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ImColors.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onEdit)
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ImAvatar(
                    text = me?.nickName.orEmpty().ifBlank { "?" },
                    seed = me?.avatarSeed ?: 0,
                    size = 62.dp
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = me?.nickName?.ifBlank { "未命名" } ?: "正在登录…",
                        color = ImColors.text,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "微信号：${me?.uid.orEmpty().ifBlank { "-" }}",
                        color = ImColors.textSub,
                        fontSize = 14.sp
                    )
                    if (!me?.signature.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = me?.signature.orEmpty(),
                            color = ImColors.textMuted,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    Icons.Outlined.QrCodeScanner,
                    contentDescription = "我的二维码",
                    modifier = Modifier.size(18.dp),
                    tint = ImColors.textMuted
                )
                Spacer(Modifier.width(10.dp))
                Text("›", color = ImColors.textMuted, fontSize = 18.sp)
            }
        }

        Spacer(Modifier.height(8.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ImColors.surface)
        ) {
            ProfileRow(Icons.Outlined.Edit, "编辑资料", onEdit)
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 52.dp)
            )
            ProfileRow(Icons.Outlined.Person, "复制我的 ID", onCopyId)
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 52.dp)
            )
            ProfileRow(Icons.Outlined.Refresh, "刷新云端数据", onRefresh)
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = "把微信号发给朋友，对方就能在「添加朋友」里搜到你。",
            color = ImColors.textMuted,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

@Composable
private fun ProfileRow(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = ImColors.textSub
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = title,
            color = ImColors.text,
            fontSize = 16.sp,
            modifier = Modifier.weight(1f)
        )
        Text("›", color = ImColors.textMuted, fontSize = 18.sp)
    }
}

// ------------------------------------------------------------------ 底栏

@Composable
private fun ImTabBar(current: Int, unread: Int, onSelect: (Int) -> Unit) {
    val items = listOf(
        Triple("微信", Icons.Outlined.ChatBubbleOutline, ImColors.iconGreen),
        Triple("通讯录", Icons.Outlined.Group, ImColors.iconGreen),
        Triple("发现", Icons.Outlined.Explore, ImColors.iconGreen),
        Triple("我", Icons.Outlined.Person, ImColors.iconGreen)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ImColors.surface)
    ) {
        HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, (label, icon, _) ->
                val selected = current == index
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelect(index) }
                        .padding(vertical = 4.dp)
                ) {
                    Box {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            modifier = Modifier.size(24.dp),
                            tint = if (selected) ImColors.greenText else ImColors.text
                        )
                        if (index == 0 && unread > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 10.dp, y = (-4).dp)
                                    .size(16.dp)
                                    .background(ImColors.unread, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = imBadgeText(unread),
                                    color = Color.White,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = label,
                        color = if (selected) ImColors.greenText else ImColors.text,
                        fontSize = 10.5.sp
                    )
                }
            }
        }
    }
}

@Composable
internal fun ImEmptyState(title: String, subtitle: String, action: Pair<String, () -> Unit>) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 90.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, color = ImColors.textSub, fontSize = 15.sp)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, color = ImColors.textMuted, fontSize = 13.sp)
        Spacer(Modifier.height(14.dp))
        Button(onClick = action.second) { Text(action.first) }
    }
}

/** 通讯录的字母分组：中文按拼音首字母（用 ICU 排序规则取区间），英文取大写首字母，其余归到 #。 */
private val initialBoundaries = listOf(
    'A' to "阿", 'B' to "八", 'C' to "擦", 'D' to "搭", 'E' to "蛾", 'F' to "发",
    'G' to "噶", 'H' to "哈", 'J' to "击", 'K' to "喀", 'L' to "垃", 'M' to "妈",
    'N' to "拿", 'O' to "哦", 'P' to "啪", 'Q' to "期", 'R' to "然", 'S' to "撒",
    'T' to "塌", 'W' to "挖", 'X' to "昔", 'Y' to "压", 'Z' to "匝"
)

private val zhCollator: java.text.Collator = java.text.Collator.getInstance(Locale.CHINA)

private fun pinyinInitial(name: String): String {
    val first = name.trim().firstOrNull() ?: return "#"
    if (first in 'A'..'Z' || first in 'a'..'z') {
        return first.uppercase(Locale.getDefault())
    }
    if (first.code < 0x4E00 || first.code > 0x9FFF) return "#"
    var hit = "#"
    var low = 0
    var high = initialBoundaries.size - 1
    while (low <= high) {
        val mid = (low + high) / 2
        val (letter, boundary) = initialBoundaries[mid]
        val cmp = zhCollator.compare(boundary, first.toString())
        if (cmp <= 0) {
            hit = letter.toString()
            low = mid + 1
        } else {
            high = mid - 1
        }
    }
    return hit
}

// ------------------------------------------------------------------ 弹窗

@Composable
private fun AddFriendDialog(
    initial: String,
    onDismiss: () -> Unit,
    onSearch: (String, (List<SocialSearchUser>) -> Unit) -> Unit,
    onRequest: (String, (String) -> Unit) -> Unit
) {
    var keyword by remember { mutableStateOf(initial) }
    var searching by remember { mutableStateOf(false) }
    val results = remember { mutableStateListOf<SocialSearchUser>() }
    var sentTip by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加朋友") },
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
                        color = ImColors.greenText,
                        fontSize = 12.sp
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
                                    color = ImColors.text,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = item.profile.uid,
                                    color = ImColors.textMuted,
                                    fontSize = 12.sp
                                )
                            }
                            if (item.friend) {
                                Text("已是好友", color = ImColors.textMuted, fontSize = 12.sp)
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
private fun RequestsDialog(
    requests: List<SocialFriendRequest>,
    onAccept: (String) -> Unit,
    onReject: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新的朋友 · ${requests.size}") },
        text = {
            if (requests.isEmpty()) {
                Text("还没有人申请加你", color = ImColors.textMuted, fontSize = 13.sp)
            }
            LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                items(requests, key = { it.id }) { request ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ImAvatar(
                            text = request.profile.nickName.ifBlank { "?" },
                            seed = request.profile.avatarSeed,
                            size = 36.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = request.profile.nickName.ifBlank { "未命名" },
                                color = ImColors.text,
                                fontSize = 15.sp
                            )
                            Text(
                                text = request.note.ifBlank { "请求加你为好友" },
                                color = ImColors.textMuted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = { onAccept(request.id) }) { Text("接受") }
                        TextButton(onClick = { onReject(request.id) }) {
                            Text("忽略", color = ImColors.textMuted)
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
                    color = ImColors.textMuted,
                    fontSize = 12.sp
                )
                if (friends.isEmpty()) {
                    Text(
                        text = "还没有好友，先去添加好友",
                        color = ImColors.textMuted,
                        fontSize = 13.sp,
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
                                color = ImColors.text,
                                fontSize = 15.sp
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
        title = { Text("发表") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("这一刻的想法…") },
                minLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onPublish(text) }, enabled = text.isNotBlank()) { Text("发表") }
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
                Text("头像配色", color = ImColors.textMuted, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (0..7).forEach { index ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(4.dp))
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
                        color = ImColors.textMuted,
                        fontSize = 13.sp,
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
                                    color = ImColors.textSub,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = comment.text,
                                    color = ImColors.text,
                                    fontSize = 14.sp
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
                        placeholder = { Text("评论") },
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

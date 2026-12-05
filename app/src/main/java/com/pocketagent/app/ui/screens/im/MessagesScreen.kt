package com.pocketagent.app.ui.screens.im

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.outlined.AutoAwesome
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
import androidx.compose.material.icons.outlined.Settings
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
    onOpenChat: (String) -> Unit,
    onOpenAiChat: () -> Unit = {},
    onBack: (() -> Unit)? = null,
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
    val needLogin by viewModel.needLogin.collectAsStateWithLifecycle()

    // 没有登录态就先登录：不再自动生成临时账号
    if (needLogin) {
        SocialAuthScreen(viewModel = viewModel)
        return
    }

    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var showPlusMenu by remember { mutableStateOf(false) }

    // 二级页面栈：添加朋友、新的朋友、资料页、群信息都是整页，靠它来进出
    val stack = remember { mutableStateListOf<ImRoute>() }

    fun push(route: ImRoute) {
        stack.add(route)
    }

    fun pop() {
        if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex)
    }

    fun tip(message: String) {
        android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
    }

    fun openSingleChat(uid: String) {
        if (uid.isBlank()) return
        viewModel.openChatWith(uid) { convId -> onOpenChat(convId) }
    }

    LaunchedEffect(toast) {
        val message = toast ?: return@LaunchedEffect
        tip(message)
        viewModel.consumeToast()
    }

    // 切 Tab、进出二级页时立刻同步一次，好友申请/未读不用等轮询
    LaunchedEffect(tab, stack.size) {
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

    // 系统返回键先出栈，栈空了才交给系统（根页就退出 App）
    val current = stack.lastOrNull()
    BackHandler(enabled = current != null) { pop() }

    when (val route = current) {
        is ImRoute.AddFriend -> AddFriendPage(
            initial = route.initial,
            me = me,
            onBack = { pop() },
            onSearch = { keyword, callback -> viewModel.searchUsers(keyword, callback) },
            onRequest = { uid, done -> viewModel.requestFriend(uid, done) },
            onOpenMyQr = { push(ImRoute.MyQr) },
            onOpenPerson = { profile, friend -> push(ImRoute.Person(profile, friend)) }
        )

        ImRoute.Requests -> FriendRequestsPage(
            requests = requests,
            onBack = { pop() },
            onAccept = { id -> viewModel.acceptRequest(id) { tip(it) } },
            onReject = { id -> viewModel.rejectRequest(id) },
            onOpenPerson = { profile, friend -> push(ImRoute.Person(profile, friend)) }
        )

        ImRoute.CreateGroup -> ContactsPickerPage(
            title = "发起群聊",
            friends = friends,
            askName = true,
            confirmLabel = "创建",
            onBack = { pop() },
            onConfirm = { name, uids ->
                viewModel.createGroup(name, uids) { convId ->
                    pop()
                    onOpenChat(convId)
                }
            }
        )

        ImRoute.GroupList -> GroupListPage(
            conversations = conversations,
            onBack = { pop() },
            onOpenChat = { id -> onOpenChat(id) },
            onCreateGroup = { push(ImRoute.CreateGroup) }
        )

        is ImRoute.GroupInfo -> GroupChatInfoPage(
            conversation = conversations.firstOrNull { it.id == route.convId },
            selfUid = me?.uid.orEmpty(),
            friends = friends,
            onBack = { pop() },
            onLoadMembers = { callback -> viewModel.groupMembers(route.convId, callback) },
            onAddMembers = { uids -> viewModel.addGroupMembers(route.convId, uids) },
            onToggleFlag = { flag -> viewModel.toggleFlag(route.convId, flag) },
            onLeave = {
                viewModel.leaveGroup(route.convId) {
                    pop()
                    tip("已退出群聊")
                }
            }
        )

        ImRoute.Feed -> FeedPage(
            posts = posts,
            me = me,
            onBack = { pop() },
            onCompose = { push(ImRoute.Composer) },
            onLike = { viewModel.toggleLike(it) },
            onComment = { push(ImRoute.Comments(it)) },
            onDelete = { viewModel.deletePost(it.id) }
        )

        is ImRoute.Comments -> CommentsPage(
            post = route.post,
            me = me,
            onBack = { pop() },
            onLoad = { callback -> viewModel.loadComments(route.post.id, callback) },
            onSend = { text, done -> viewModel.comment(route.post.id, text, done) }
        )

        ImRoute.Composer -> PostComposerPage(
            onBack = { pop() },
            onPublish = { text ->
                viewModel.publishPost(text) {
                    pop()
                    tip("已发表")
                }
            }
        )

        ImRoute.EditProfile -> EditProfilePage(
            me = me,
            onBack = { pop() },
            onSave = { nick, seed, signature ->
                viewModel.updateProfile(nick, seed, signature) {
                    pop()
                    tip("资料已更新")
                }
            }
        )

        ImRoute.MyQr -> MyQrPage(me = me, onBack = { pop() })

        is ImRoute.Person -> PersonProfilePage(
            profile = route.profile,
            isFriend = route.friend,
            onBack = { pop() },
            onSendMessage = { openSingleChat(route.profile.uid) },
            onAddFriend = {
                viewModel.requestFriend(route.profile.uid) { message -> tip(message) }
            },
            onDeleteFriend = {
                viewModel.removeFriend(route.profile.uid)
                pop()
                tip("已删除好友")
            }
        )

        ImRoute.Settings -> SettingsPage(
            me = me,
            onBack = { pop() },
            onRefresh = {
                viewModel.refreshAll()
                tip("正在刷新…")
            },
            onLogout = {
                viewModel.logout()
                stack.clear()
            }
        )

        ImRoute.Look -> LookPage(
            posts = posts,
            me = me,
            onBack = { pop() },
            onLike = { viewModel.toggleLike(it) },
            onComment = { push(ImRoute.Comments(it)) }
        )

        ImRoute.Scan -> ScanPage(
            onBack = { pop() },
            onScanned = { value ->
                pop()
                push(ImRoute.AddFriend(value))
            }
        )

        ImRoute.Nearby -> NearbyPage(
            viewModel = viewModel,
            onBack = { pop() },
            onOpenChat = onOpenChat,
            onTip = { tip(it) }
        )

        null -> Unit
    }

    if (current != null) return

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
                                        push(ImRoute.CreateGroup)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("添加朋友") },
                                    onClick = {
                                        showPlusMenu = false
                                        push(ImRoute.AddFriend())
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("我的二维码") },
                                    onClick = {
                                        showPlusMenu = false
                                        push(ImRoute.MyQr)
                                    }
                                )
                            }
                        }
                    }

                    1 -> Row(verticalAlignment = Alignment.CenterVertically) {
                        TopBarIcon(Icons.Outlined.PersonAdd, "添加好友") { push(ImRoute.AddFriend()) }
                    }

                    2 -> TopBarIcon(Icons.Outlined.EditNote, "发表") { push(ImRoute.Composer) }

                    else -> TopBarIcon(Icons.Outlined.Edit, "编辑资料") { push(ImRoute.EditProfile) }
                }
            }
        )

        Box(modifier = Modifier.weight(1f)) {
            when (tab) {
                1 -> ContactsPane(
                    friends = friends,
                    requestCount = requests.size,
                    onOpenRequests = { push(ImRoute.Requests) },
                    onOpenGroupList = { push(ImRoute.GroupList) },
                    onOpenPerson = { profile -> push(ImRoute.Person(profile, true)) },
                    onOpenChat = { uid -> openSingleChat(uid) },
                    onAddFriend = { push(ImRoute.AddFriend()) }
                )

                2 -> DiscoverPane(
                    onOpenFeed = { push(ImRoute.Feed) },
                    onOpen = { label ->
                        when (label) {
                            "看一看" -> push(ImRoute.Look)
                            "扫一扫" -> push(ImRoute.Scan)
                            "附近" -> push(ImRoute.Nearby)
                            else -> tip("$label 还在做")
                        }
                    }
                )

                3 -> MePane(
                    me = me,
                    friendCount = friends.size,
                    onEdit = { push(ImRoute.EditProfile) },
                    onOpenMyQr = { push(ImRoute.MyQr) },
                    onOpenSettings = { push(ImRoute.Settings) },
                    onOpenAiChat = onOpenAiChat,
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
                    onOpenInfo = { id -> push(ImRoute.GroupInfo(id)) },
                    onAddFriend = { push(ImRoute.AddFriend()) }
                )
            }
        }

        ImTabBar(current = tab, unread = unreadTotal, onSelect = { tab = it })
    }
}

// ------------------------------------------------------------------ 顶栏

@Composable
internal fun ImTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {}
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
            if (onBack != null) {
                IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        tint = ImColors.text,
                        modifier = Modifier.size(22.dp)
                    )
                }
            } else {
                Spacer(Modifier.width(10.dp))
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
    onOpenInfo: (String) -> Unit,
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
                        onToggleMute = { onToggleMute(conv.id) },
                        onOpenInfo = { onOpenInfo(conv.id) }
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
    onToggleMute: () -> Unit,
    onOpenInfo: () -> Unit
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
                if (conversation.isGroup) {
                    DropdownMenuItem(
                        text = { Text("聊天信息") },
                        onClick = {
                            menuOpen = false
                            onOpenInfo()
                        }
                    )
                }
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
    onOpenGroupList: () -> Unit,
    onOpenPerson: (SocialProfile) -> Unit,
    onOpenChat: (String) -> Unit,
    onAddFriend: () -> Unit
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
        item(key = "requests") {
            EntryRow(
                label = "新的朋友",
                icon = Icons.Outlined.PersonAdd,
                tint = ImColors.iconOrange,
                badge = requestCount,
                onClick = onOpenRequests
            )
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 56.dp)
            )
        }
        item(key = "groups") {
            EntryRow("群聊", Icons.Outlined.Group, ImColors.iconGreen, onClick = onOpenGroupList)
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 56.dp)
            )
        }
        item(key = "add") {
            EntryRow("添加朋友", Icons.Outlined.PersonAdd, ImColors.iconBlue, onClick = onAddFriend)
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
                            .clickable { onOpenPerson(friend) }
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
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { onOpenChat(friend.uid) }
                                .padding(5.dp),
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
                EntrySpec("扫一扫", Icons.Outlined.QrCodeScanner, ImColors.iconBlue),
                EntrySpec("看一看", Icons.Outlined.ThumbUp, ImColors.iconYellow),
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
    friendCount: Int,
    onEdit: () -> Unit,
    onOpenMyQr: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAiChat: () -> Unit,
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
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = onOpenMyQr)
                        .padding(6.dp),
                    tint = ImColors.textMuted
                )
                Spacer(Modifier.width(6.dp))
                Text("›", color = ImColors.textMuted, fontSize = 18.sp)
            }
        }

        Spacer(Modifier.height(8.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ImColors.surface)
        ) {
            ProfileRow(
                Icons.Outlined.AutoAwesome,
                "AI 助手 · PocketAgent",
                onOpenAiChat,
                value = "对话"
            )
            HorizontalDivider(
                color = ImColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 52.dp)
            )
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
            ProfileRow(
                Icons.Outlined.Group,
                "刷新云端数据",
                onRefresh,
                value = "$friendCount 位好友"
            )
        }

        Spacer(Modifier.height(8.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ImColors.surface)
        ) {
            ProfileRow(Icons.Outlined.Settings, "设置", onOpenSettings)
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
private fun ProfileRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    value: String? = null
) {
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
        if (!value.isNullOrBlank()) {
            Text(text = value, color = ImColors.textMuted, fontSize = 14.sp)
            Spacer(Modifier.width(6.dp))
        }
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

internal val zhCollator: java.text.Collator = java.text.Collator.getInstance(Locale.CHINA)

internal fun pinyinInitial(name: String): String {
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

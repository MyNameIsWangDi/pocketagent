package com.pocketagent.app.ui.aura

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketagent.app.PocketAgentApp
import com.pocketagent.app.data.local.MiniAppEntity
import com.pocketagent.app.data.social.SocialConversation
import com.pocketagent.app.data.social.SocialFriendSuggestion
import com.pocketagent.app.data.social.SocialProfile
import com.pocketagent.app.ui.components.ImAvatar
import com.pocketagent.app.ui.components.imBadgeText
import com.pocketagent.app.ui.components.imListTime
import com.pocketagent.app.ui.screens.im.ImDropdownMenu
import com.pocketagent.app.ui.screens.im.MuseAvatar
import com.pocketagent.app.ui.theme.PocketMotion
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AuraMessagesPane(
    initialFilterTab: Int = 0,
    /** 底部「通讯录」tab 进入时为 true：只显示联系人，不再出现第二套“通讯录”分段。 */
    contactsMode: Boolean = false,
    listState: LazyListState,
    conversations: List<SocialConversation>,
    friends: List<SocialProfile>,
    suggestions: List<SocialFriendSuggestion>,
    requestsCount: Int,
    unreadTotal: Int,
    loading: Boolean,
    onRefresh: () -> Unit,
    chatDrafts: Map<String, String>,
    selectedChatId: String?,
    onBack: (() -> Unit)?,
    onOpenChat: (String) -> Unit,
    onOpenSingleChat: (String, String) -> Unit,
    onOpenPerson: (SocialProfile) -> Unit,
    onOpenOmniSearch: (String) -> Unit,
    onOpenCreateGroup: () -> Unit,
    onOpenAddFriend: () -> Unit,
    onOpenBots: () -> Unit,
    onOpenScan: () -> Unit,
    onOpenMiniApp: (Long) -> Unit,
    onOpenMiniApps: () -> Unit,
    onOpenRequests: () -> Unit,
    onOpenGroupList: () -> Unit,
    onOpenGroupInfo: (String) -> Unit,
    onOpenMyQr: () -> Unit,
    onOpenDiscoverLabel: (String) -> Unit,
    onOpenOrb: () -> Unit,
    onOpenMuseChat: () -> Unit = {},
    onToggleConvFlag: (String, String) -> Unit,
    onMiniProgramRevealedChange: (Boolean) -> Unit = {}
) {
    val aura = LocalAuraColors.current
    val context = LocalContext.current
    val miniAppRepository = remember(context.applicationContext) {
        (context.applicationContext as? PocketAgentApp)?.miniAppRepository
    }
    val miniApps by remember(context.applicationContext) {
        miniAppRepository?.observeAppsByRecentUse() ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList<MiniAppEntity>())
    val miniAppScope = rememberCoroutineScope()
    var filterTab by rememberSaveable { mutableIntStateOf(initialFilterTab) } // 0=全部, 1=好友, 2=群组, 3=通讯录
    var filterOpen by remember { mutableStateOf(false) }
    var plusOpen by remember { mutableStateOf(false) }
    var contactSearchOpen by rememberSaveable { mutableStateOf(false) }
    var contactQuery by rememberSaveable { mutableStateOf("") }
    var conversationSearchOpen by rememberSaveable { mutableStateOf(false) }
    var conversationQuery by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(initialFilterTab) {
        filterTab = initialFilterTab
    }

    val filteredConversations = remember(conversations, filterTab, conversationQuery) {
        val base = when (filterTab) {
            1 -> conversations.filter { !it.isGroup }
            2 -> conversations.filter { it.isGroup }
            else -> conversations
        }
        val q = conversationQuery.trim()
        if (q.isBlank()) {
            base
        } else {
            base.filter { conv ->
                conv.name.contains(q, ignoreCase = true) ||
                    conv.lastText.contains(q, ignoreCase = true) ||
                    conv.peerUid.contains(q, ignoreCase = true)
            }
        }
    }

    val visibleFriends = remember(friends, contactQuery) {
        val q = contactQuery.trim()
        if (q.isBlank()) {
            friends
        } else {
            friends.filter { friend ->
                friend.displayName.contains(q, ignoreCase = true) ||
                    friend.nickName.contains(q, ignoreCase = true) ||
                    friend.uid.contains(q, ignoreCase = true) ||
                    friend.account.contains(q, ignoreCase = true) ||
                    friend.department.contains(q, ignoreCase = true) ||
                    friend.campus.contains(q, ignoreCase = true)
            }
        }
    }

    val onHeaderSearch: () -> Unit = {
        if (contactsMode || filterTab == 3) {
            contactSearchOpen = !contactSearchOpen
            if (!contactSearchOpen) contactQuery = ""
        } else {
            conversationSearchOpen = !conversationSearchOpen
            if (!conversationSearchOpen) conversationQuery = ""
        }
    }

    val messageBottomPad = 88.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val headerScrollProgress by remember(listState, contactsMode, filterTab) {
        derivedStateOf {
            if (contactsMode || filterTab == 3) {
                0f
            } else {
                val first = listState.firstVisibleItemIndex
                val offset = listState.firstVisibleItemScrollOffset
                if (first > 0) 1f else (offset / 72f).coerceIn(0f, 1f)
            }
        }
    }

    AuraMiniProgramPullHost(
        apps = miniApps,
        enabled = !(contactsMode || filterTab == 3),
        // 消息页不再下拉刷新（下拉只用于打开小程序）；刷新只在广场页，通讯录 tab 保留好友刷新。
        refreshEnabled = contactsMode,
        refreshing = loading,
        onRefresh = onRefresh,
        onOpenApp = onOpenMiniApp,
        onOpenAll = onOpenMiniApps,
        onFavoriteApp = { app, favorite ->
            miniAppScope.launch { miniAppRepository?.setFavorite(app.id, favorite) }
        },
        onDeleteApp = { app ->
            miniAppScope.launch { miniAppRepository?.deleteApp(app.id) }
        },
        onSearch = { q -> onOpenOmniSearch(q) },
        onRevealedChange = onMiniProgramRevealedChange,
        modifier = Modifier.fillMaxSize()
    ) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Editorial Top Header · 液态玻璃
        AuraLiquidTopBar(scrollProgress = headerScrollProgress) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                if (onBack != null) {
                    AuraTopIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        background = aura.soft,
                        tint = aura.text,
                        borderColor = aura.border,
                        onClick = onBack
                    )
                    Spacer(Modifier.width(2.dp))
                }
                Column {
                    Text(
                        text = if (contactsMode || filterTab == 3) "通讯录" else "消息",
                        color = aura.text,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    val subtitle = buildString {
                        if (contactsMode || filterTab == 3) {
                            append(friends.size).append(" 位好友")
                            if (requestsCount > 0) append(" · $requestsCount 条新的朋友")
                        } else if (filterTab == 1 || filterTab == 2) {
                            append(if (filterTab == 1) "只看好友" else "只看群组")
                            append(" · ").append(filteredConversations.size).append(" 个会话")
                        } else {
                            when {
                                unreadTotal > 0 && requestsCount > 0 ->
                                    append("$unreadTotal 条未读 · $requestsCount 条好友申请")
                                unreadTotal > 0 -> append("$unreadTotal 条未读")
                                requestsCount > 0 -> append("$requestsCount 条好友申请")
                                else -> append("全部消息")
                            }
                        }
                    }
                    if (contactsMode || filterTab == 3) {
                        Text(text = subtitle, color = aura.sub, fontSize = 12.sp)
                    } else {
                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { filterOpen = true }
                                    .padding(vertical = 2.dp, horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = subtitle, color = aura.sub, fontSize = 12.sp)
                                Icon(
                                    imageVector = Icons.Outlined.ArrowDropDown,
                                    contentDescription = "筛选会话",
                                    tint = aura.sub,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            ImDropdownMenu(
                                expanded = filterOpen,
                                onDismissRequest = { filterOpen = false }
                            ) {
                                listOf("全部消息" to 0, "只看好友" to 1, "只看群组" to 2)
                                    .forEach { (label, idx) ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = label,
                                                    color = if (filterTab == idx) aura.brandInk else aura.text,
                                                    fontWeight = if (filterTab == idx) {
                                                        FontWeight.Bold
                                                    } else {
                                                        FontWeight.Normal
                                                    }
                                                )
                                            },
                                            onClick = {
                                                filterTab = idx
                                                filterOpen = false
                                            }
                                        )
                                    }
                            }
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                LivingAiOrb(
                    size = 34.dp,
                    onClick = onOpenOrb
                )
                Spacer(Modifier.width(6.dp))
                AuraTopIconButton(
                    icon = Icons.Outlined.QrCodeScanner,
                    contentDescription = "扫一扫",
                    background = aura.soft,
                    tint = aura.text,
                    borderColor = aura.border,
                    onClick = onOpenScan
                )
                Spacer(Modifier.width(6.dp))
                AuraTopIconButton(
                    icon = Icons.Outlined.Search,
                    contentDescription = "搜索",
                    background = aura.soft,
                    tint = if (contactSearchOpen || conversationSearchOpen) aura.brandInk else aura.text,
                    borderColor = aura.border,
                    onClick = onHeaderSearch
                )

                Box {
                    AuraTopIconButton(
                        icon = Icons.Outlined.Add,
                        contentDescription = "更多",
                        background = aura.brand,
                        tint = if (aura.isDark) aura.bubbleOutText else Color.White,
                        iconSize = 20.dp,
                        onClick = { plusOpen = true }
                    )
                    ImDropdownMenu(expanded = plusOpen, onDismissRequest = { plusOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("发起群聊") },
                            onClick = { plusOpen = false; onOpenCreateGroup() }
                        )
                        DropdownMenuItem(
                            text = { Text("添加朋友") },
                            onClick = { plusOpen = false; onOpenAddFriend() }
                        )
                        DropdownMenuItem(
                            text = { Text("我的二维码") },
                            onClick = { plusOpen = false; onOpenMyQr() }
                        )
                        DropdownMenuItem(
                            text = { Text("创建 AI 机器人") },
                            onClick = { plusOpen = false; onOpenBots() }
                        )
                        DropdownMenuItem(
                            text = { Text("扫一扫") },
                            onClick = { plusOpen = false; onOpenScan() }
                        )
                    }
                }
            }
        }
        }

        val inlineSearchOpen = if (contactsMode || filterTab == 3) contactSearchOpen else conversationSearchOpen
        val inlineQuery = if (contactsMode || filterTab == 3) contactQuery else conversationQuery
        if (inlineSearchOpen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(AuraRadius.control))
                    .background(aura.card)
                    .border(1.dp, aura.border, RoundedCornerShape(AuraRadius.control))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Outlined.Search,
                    contentDescription = null,
                    tint = aura.sub,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (inlineQuery.isBlank()) {
                        Text(
                            if (contactsMode || filterTab == 3) "搜索昵称、备注、学号或 ID"
                            else "搜索会话名称或最后一条消息",
                            color = aura.sub,
                            fontSize = 13.sp
                        )
                    }
                    androidx.compose.foundation.text.BasicTextField(
                        value = inlineQuery,
                        onValueChange = {
                            if (contactsMode || filterTab == 3) contactQuery = it else conversationQuery = it
                        },
                        singleLine = true,
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(aura.brand),
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = aura.text,
                            fontSize = 13.sp
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (inlineQuery.isNotBlank()) {
                    Text(
                        text = "清除",
                        color = aura.brandInk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable {
                                if (contactsMode || filterTab == 3) contactQuery = "" else conversationQuery = ""
                            }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(aura.brandSoft)
                    .border(1.dp, aura.brand.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                    .auraSquish(pressedScale = 0.98f) {
                        onOpenOmniSearch(inlineQuery.trim())
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AuraIcon(key = AuraIconKey.ORB, tint = aura.brandInk, duotone = true, size = 16.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (contactsMode || filterTab == 3) {
                        "用 AI 极搜找同学、群聊和公开内容"
                    } else {
                        "用 AI 极搜查聊天、群聊、动态和好物"
                    },
                    color = aura.brandInk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text("搜索 →", color = aura.brandInk, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(6.dp))

        Box(modifier = Modifier.weight(1f)) {
        if (contactsMode || filterTab == 3) {
            AuraContactsContent(
                friends = visibleFriends,
                suggestions = suggestions,
                requestsCount = requestsCount,
                query = contactQuery,
                onOpenRequests = onOpenRequests,
                onOpenGroupList = onOpenGroupList,
                onOpenAddFriend = onOpenAddFriend,
                onOpenPerson = onOpenPerson,
                onOpenChat = { uid -> onOpenSingleChat(uid, "") },
                onOpenDiscoverLabel = onOpenDiscoverLabel
            )
        } else {
            Crossfade(
                targetState = loading && filteredConversations.isEmpty(),
                animationSpec = androidx.compose.animation.core.tween(PocketMotion.imageFadeMs),
                label = "messagesFirstLoad",
                modifier = Modifier.fillMaxSize()
            ) { firstLoading ->
            if (firstLoading) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 16.dp, end = 16.dp, top = 4.dp)
                ) {
                    AuraConversationSkeleton(rows = 6)
                }
            } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = messageBottomPad),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                item(key = "muse_chat_pinned") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenMuseChat() }
                            .padding(horizontal = 8.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MuseAvatar(avatarSize = 46.dp)
                        Spacer(Modifier.width(11.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Muse",
                                    color = aura.text,
                                    fontSize = AuraType.titleSm,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "置顶 · AI 创作",
                                    color = aura.brandInk,
                                    fontSize = AuraType.caption,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(aura.brandSoft)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "视频分镜生成中 · 生成第二段",
                                color = aura.sub,
                                fontSize = AuraType.bodySm,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (filteredConversations.isEmpty()) {
                    item(key = "empty_convs") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(AuraRadius.card))
                                .background(aura.card)
                                .border(1.dp, aura.border, RoundedCornerShape(AuraRadius.card))
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AuraIcon(key = AuraIconKey.MESSAGES, tint = aura.brand, duotone = true, size = 34.dp)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "暂时没有会话",
                                color = aura.text,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "点右上角 + 添加好友或发起群聊，开启你的第一段对话",
                                color = aura.sub,
                                fontSize = 12.sp
                            )
                        }
                    }
                } else {
                    items(filteredConversations, key = { it.id }) { conv ->
                        var menuOpen by remember { mutableStateOf(false) }
                        val selected = conv.id == selectedChatId
                        val draft = chatDrafts[conv.id].orEmpty()
                        val tagLabel = when {
                            conv.isPublic -> "公共频道"
                            conv.isGroup -> "${conv.memberCount}人群"
                            conv.streakDays >= 1 -> "连续${conv.streakDays}天"
                            else -> ""
                        }

                        Box(modifier = Modifier.animateItem()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (selected) aura.brandSoft else Color.Transparent)
                                    .then(
                                        if (selected) {
                                            Modifier.border(1.dp, aura.brand.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .combinedClickable(
                                        onClick = { onOpenChat(conv.id) },
                                        onLongClick = { menuOpen = true }
                                    )
                                    .padding(horizontal = 8.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (conv.pinned) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(34.dp)
                                            .clip(CircleShape)
                                            .background(aura.iris)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }

                                ImAvatar(
                                    text = conv.name.ifBlank { "?" },
                                    seed = conv.avatarSeed,
                                    size = 46.dp,
                                    online = conv.peerOnline && !conv.isGroup,
                                    group = conv.isGroup,
                                    avatarUrl = conv.avatarUrl
                                )

                                Spacer(Modifier.width(11.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = conv.name.ifBlank { "会话" },
                                                color = aura.text,
                                                fontSize = AuraType.titleSm,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (tagLabel.isNotBlank()) {
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = tagLabel,
                                                    color = aura.brandInk,
                                                    fontSize = AuraType.caption,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(aura.brandSoft)
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = imListTime(conv.lastAt),
                                            color = aura.sub,
                                            fontSize = 11.sp
                                        )
                                    }

                                    Spacer(Modifier.height(4.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        val preview = when {
                                            draft.isNotBlank() -> "[草稿] $draft"
                                            conv.hasMention -> "[有人@你] ${conv.lastText}"
                                            else -> conv.lastText.ifBlank { "暂无消息" }
                                        }
                                        Text(
                                            text = preview,
                                            color = when {
                                                draft.isNotBlank() || conv.hasMention -> aura.coral
                                                else -> aura.sub
                                            },
                                        fontSize = AuraType.bodySm,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (conv.unread > 0) {
                                            Spacer(Modifier.width(8.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(if (conv.muted) aura.soft else aura.brand)
                                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = imBadgeText(conv.unread),
                                                    color = when {
                                                        conv.muted -> aura.sub
                                                        aura.isDark -> aura.bubbleOutText
                                                        else -> Color.White
                                                    },
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            ImDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text(if (conv.pinned) "取消置顶" else "置顶会话") },
                                    onClick = { menuOpen = false; onToggleConvFlag(conv.id, "pinned") }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (conv.muted) "开启提醒" else "消息免打扰") },
                                    onClick = { menuOpen = false; onToggleConvFlag(conv.id, "muted") }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (conv.unread > 0) "标为已读" else "标为未读") },
                                    onClick = { menuOpen = false; onToggleConvFlag(conv.id, "unread") }
                                )
                                if (conv.isGroup) {
                                    DropdownMenuItem(
                                        text = { Text("群聊信息") },
                                        onClick = { menuOpen = false; onOpenGroupInfo(conv.id) }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("隐藏会话", color = aura.coral) },
                                    onClick = { menuOpen = false; onToggleConvFlag(conv.id, "hide") }
                                )
                            }
                        }
                    }
                }
            }
            }
            }
        }
        }
    }
    }

}

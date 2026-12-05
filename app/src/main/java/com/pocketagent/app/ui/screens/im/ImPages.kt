package com.pocketagent.app.ui.screens.im

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.pocketagent.app.data.social.SocialComment
import com.pocketagent.app.data.social.SocialConversation
import com.pocketagent.app.data.social.SocialFriendRequest
import com.pocketagent.app.data.social.SocialPost
import com.pocketagent.app.data.social.SocialProfile
import com.pocketagent.app.data.social.SocialSearchUser
import com.pocketagent.app.ui.components.ImAvatar
import com.pocketagent.app.ui.components.ImColors
import com.pocketagent.app.ui.components.imAvatarBrushColors

/**
 * 社交模块的二级页面路由。
 *
 * 微信里这些都是「整页」而不是弹窗，所以这里用一个显式的页面栈来表达：
 * 会话列表 / 通讯录 / 发现 / 我 是根，push 进来的页面盖在上面，返回键逐层出栈。
 */
sealed interface ImRoute {
    data class AddFriend(val initial: String = "") : ImRoute
    data object Requests : ImRoute
    data object CreateGroup : ImRoute
    data object GroupList : ImRoute
    data class GroupInfo(val convId: String) : ImRoute
    data object Feed : ImRoute
    data class Comments(val post: SocialPost) : ImRoute
    data object Composer : ImRoute
    data object EditProfile : ImRoute
    data object MyQr : ImRoute
    data class Person(val profile: SocialProfile, val friend: Boolean) : ImRoute
    data object Settings : ImRoute
    data object Look : ImRoute
    data object Scan : ImRoute
    data object Nearby : ImRoute
}

// ------------------------------------------------------------------ 通用件

/** 二级页骨架：白顶栏 + 灰底内容区。 */
@Composable
internal fun ImPageScaffold(
    title: String,
    onBack: (() -> Unit)?,
    trailing: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ImColors.bg)
    ) {
        ImTopBar(title = title, onBack = onBack, trailing = trailing)
        content()
    }
}

@Composable
internal fun ImDivider(start: Int = 16) {
    HorizontalDivider(
        color = ImColors.hairline,
        thickness = 0.5.dp,
        modifier = Modifier.padding(start = start.dp)
    )
}

/** 微信式分组标题：灰底上一行小字。 */
@Composable
internal fun ImSectionLabel(text: String) {
    Text(
        text = text,
        color = ImColors.textMuted,
        fontSize = 13.sp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 14.dp, bottom = 6.dp)
    )
}

/** 白底列表里的普通一行：左标题、右值 + 箭头。 */
@Composable
internal fun ImCell(
    title: String,
    value: String? = null,
    subtitle: String? = null,
    chevron: Boolean = true,
    danger: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (danger) ImColors.iconRed else ImColors.text,
                fontSize = 16.sp
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(text = subtitle, color = ImColors.textMuted, fontSize = 12.sp)
            }
        }
        if (!value.isNullOrBlank()) {
            Text(
                text = value,
                color = ImColors.textMuted,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 200.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        if (chevron) Text("›", color = ImColors.textMuted, fontSize = 18.sp)
    }
}

/** 主按钮：绿底白字，禁用时灰底。微信的主要动作只有这一种颜色。 */
@Composable
internal fun ImPrimaryButton(
    text: String,
    enabled: Boolean = true,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val bg = when {
        !enabled -> ImColors.hairline
        danger -> ImColors.iconRed
        else -> ImColors.green
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) Color.White else ImColors.textMuted,
            fontSize = 16.sp
        )
    }
}

/** 描边按钮：删除好友、退出群这类次要动作。 */
@Composable
internal fun ImGhostButton(text: String, danger: Boolean = false, onClick: () -> Unit) {
    val tint = if (danger) ImColors.iconRed else ImColors.text
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(ImColors.surface)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, color = tint, fontSize = 16.sp)
    }
}

@Composable
private fun ImSearchBar(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ImColors.surface)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(4.dp))
                .background(ImColors.fieldFill)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.Search,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = ImColors.textMuted
            )
            Spacer(Modifier.width(6.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(placeholder, color = ImColors.textMuted, fontSize = 14.sp)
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

// ------------------------------------------------------------------ 添加朋友

@Composable
internal fun AddFriendPage(
    initial: String,
    me: SocialProfile?,
    onBack: () -> Unit,
    onSearch: (String, (List<SocialSearchUser>) -> Unit) -> Unit,
    onRequest: (String, (String) -> Unit) -> Unit,
    onOpenMyQr: () -> Unit,
    onOpenPerson: (SocialProfile, Boolean) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var keyword by remember { mutableStateOf(initial) }
    var searching by remember { mutableStateOf(false) }
    var sentTip by remember { mutableStateOf("") }
    val results = remember { mutableStateListOf<SocialSearchUser>() }

    fun doSearch() {
        val q = keyword.trim()
        if (q.isEmpty()) return
        searching = true
        onSearch(q) { list ->
            results.clear()
            results.addAll(list)
            searching = false
        }
    }

    LaunchedEffect(initial) {
        if (initial.isNotBlank()) doSearch()
    }

    ImPageScaffold(title = "添加朋友", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ImColors.surface)
        ) {
            ImSearchBar(
                value = keyword,
                placeholder = "对方微信号 / ID / 昵称",
                onValueChange = { keyword = it }
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(4.dp))
                        .background(ImColors.green)
                        .clickable(enabled = !searching && keyword.isNotBlank()) { doSearch() }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (searching) "搜索中…" else "搜索",
                        color = Color.White,
                        fontSize = 15.sp
                    )
                }
            }
        }

        if (sentTip.isNotBlank()) {
            Text(
                text = sentTip,
                color = ImColors.greenText,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        if (searching) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.dp,
                    color = ImColors.green
                )
            }
        } else if (results.isNotEmpty()) {
            ImSectionLabel("搜索结果")
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ImColors.surface)
                    .heightIn(max = 360.dp)
            ) {
                items(results, key = { it.profile.uid }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenPerson(item.profile, item.friend) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ImAvatar(
                            text = item.profile.nickName.ifBlank { "?" },
                            seed = item.profile.avatarSeed,
                            size = 42.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.profile.nickName.ifBlank { "未命名" },
                                color = ImColors.text,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "微信号：${item.profile.uid}",
                                color = ImColors.textMuted,
                                fontSize = 12.sp
                            )
                        }
                        if (item.friend) {
                            Text("已是好友", color = ImColors.textMuted, fontSize = 12.sp)
                        } else {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(ImColors.green)
                                    .clickable { onRequest(item.profile.uid) { msg -> sentTip = msg } }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("加好友", color = Color.White, fontSize = 13.sp)
                            }
                        }
                    }
                    ImDivider(start = 70)
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        ImSectionLabel("我")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ImColors.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenMyQr)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ImAvatar(
                    text = me?.nickName.orEmpty().ifBlank { "?" },
                    seed = me?.avatarSeed ?: 0,
                    size = 42.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = me?.nickName?.ifBlank { "未命名" } ?: "正在登录…",
                        color = ImColors.text,
                        fontSize = 16.sp
                    )
                    Text(
                        text = "微信号：${me?.uid.orEmpty().ifBlank { "-" }}",
                        color = ImColors.textMuted,
                        fontSize = 12.sp
                    )
                }
                Icon(
                    Icons.Outlined.QrCodeScanner,
                    contentDescription = "我的二维码",
                    modifier = Modifier.size(20.dp),
                    tint = ImColors.textSub
                )
            }
            ImDivider(start = 70)
            ImCell(
                title = "复制我的微信号",
                chevron = false,
                onClick = {
                    val id = me?.uid.orEmpty()
                    if (id.isNotBlank()) clipboard.setText(AnnotatedString(id))
                }
            )
        }
        Text(
            text = "把上面的微信号发给朋友，对方在「添加朋友」里搜这个号就能找到你。",
            color = ImColors.textMuted,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )
        Spacer(Modifier.height(20.dp))
    }
}

// ------------------------------------------------------------------ 新的朋友

@Composable
internal fun FriendRequestsPage(
    requests: List<SocialFriendRequest>,
    onBack: () -> Unit,
    onAccept: (String) -> Unit,
    onReject: (String) -> Unit,
    onOpenPerson: (SocialProfile, Boolean) -> Unit
) {
    ImPageScaffold(title = "新的朋友", onBack = onBack) {
        if (requests.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 90.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Outlined.PersonAdd,
                    contentDescription = null,
                    modifier = Modifier.size(38.dp),
                    tint = ImColors.hairline
                )
                Spacer(Modifier.height(12.dp))
                Text("还没有新的朋友", color = ImColors.textSub, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                Text("把微信号给朋友，对方加了会出现在这里", color = ImColors.textMuted, fontSize = 12.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ImColors.surface)
            ) {
                items(requests, key = { it.id }) { request ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenPerson(request.profile, false) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ImAvatar(
                            text = request.profile.nickName.ifBlank { "?" },
                            seed = request.profile.avatarSeed,
                            size = 44.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = request.profile.nickName.ifBlank { "未命名" },
                                color = ImColors.text,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = request.note.ifBlank { "请求加你为好友" },
                                color = ImColors.textMuted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onAccept(request.id) }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Outlined.Check,
                                contentDescription = "接受",
                                tint = ImColors.greenText,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(onClick = { onReject(request.id) }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = "忽略",
                                tint = ImColors.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    ImDivider(start = 72)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ 选联系人（发起群聊 / 拉人进群）

@Composable
internal fun ContactsPickerPage(
    title: String,
    friends: List<SocialProfile>,
    preselected: List<String> = emptyList(),
    askName: Boolean = false,
    confirmLabel: String = "完成",
    onBack: () -> Unit,
    onConfirm: (name: String, uids: List<String>) -> Unit
) {
    var name by remember { mutableStateOf("") }
    val selected = remember { mutableStateListOf<String>().also { it.addAll(preselected) } }
    val grouped = remember(friends) {
        friends
            .sortedWith { a, b -> zhCollator.compare(a.nickName, b.nickName) }
            .groupBy { pinyinInitial(it.nickName) }
            .toSortedMap()
    }

    ImPageScaffold(
        title = title,
        onBack = onBack,
        trailing = {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (selected.isEmpty()) ImColors.hairline else ImColors.green)
                    .clickable(enabled = selected.isNotEmpty()) {
                        onConfirm(name.ifBlank { "新的群聊" }, selected.toList())
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (selected.isEmpty()) confirmLabel else "$confirmLabel(${selected.size})",
                    color = if (selected.isEmpty()) ImColors.textMuted else Color.White,
                    fontSize = 14.sp
                )
            }
        }
    ) {
        if (askName) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ImColors.surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("群名称", color = ImColors.text, fontSize = 16.sp)
                Spacer(Modifier.width(16.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (name.isEmpty()) {
                        Text("不填就默认「新的群聊」", color = ImColors.textMuted, fontSize = 15.sp)
                    }
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        textStyle = TextStyle(color = ImColors.text, fontSize = 15.sp),
                        cursorBrush = SolidColor(ImColors.green),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            ImDivider(start = 0)
        }

        if (friends.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 80.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("还没有好友", color = ImColors.textSub, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                Text("先去添加朋友，再回来建群", color = ImColors.textMuted, fontSize = 12.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ImColors.surface),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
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
                    items(people, key = { "pick_${it.uid}" }) { friend ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (selected.contains(friend.uid)) selected.remove(friend.uid)
                                    else selected.add(friend.uid)
                                }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = selected.contains(friend.uid),
                                onCheckedChange = null
                            )
                            Spacer(Modifier.width(6.dp))
                            ImAvatar(
                                text = friend.nickName.ifBlank { "?" },
                                seed = friend.avatarSeed,
                                size = 40.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = friend.nickName.ifBlank { "未命名" },
                                color = ImColors.text,
                                fontSize = 16.sp
                            )
                        }
                        ImDivider(start = 82)
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ 个人资料

@Composable
internal fun PersonProfilePage(
    profile: SocialProfile,
    isFriend: Boolean,
    onBack: () -> Unit,
    onSendMessage: () -> Unit,
    onAddFriend: () -> Unit,
    onDeleteFriend: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var confirmDelete by remember { mutableStateOf(false) }

    ImPageScaffold(title = "", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ImColors.surface, RoundedCornerShape(4.dp))
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ImAvatar(
                        text = profile.nickName.ifBlank { "?" },
                        seed = profile.avatarSeed,
                        size = 64.dp
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.nickName.ifBlank { "未命名" },
                            color = ImColors.text,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "微信号：${profile.uid.ifBlank { "-" }}",
                            color = ImColors.textMuted,
                            fontSize = 13.sp
                        )
                    }
                }
                if (profile.signature.isNotBlank()) {
                    Spacer(Modifier.height(14.dp))
                    ImDivider(start = 0)
                    Spacer(Modifier.height(12.dp))
                    Text("个性签名", color = ImColors.textMuted, fontSize = 12.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(profile.signature, color = ImColors.text, fontSize = 14.sp)
                }
            }

            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ImColors.surface, RoundedCornerShape(4.dp))
            ) {
                ImCell(
                    title = "复制微信号",
                    chevron = false,
                    onClick = {
                        if (profile.uid.isNotBlank()) clipboard.setText(AnnotatedString(profile.uid))
                    }
                )
                if (isFriend) {
                    ImDivider()
                    ImCell(title = "删除好友", danger = true, chevron = false) {
                        confirmDelete = true
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            if (isFriend) {
                ImPrimaryButton(text = "发消息", onClick = onSendMessage)
            } else {
                ImPrimaryButton(text = "加为好友", onClick = onAddFriend)
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除好友") },
            text = { Text("删除后聊天记录保留在本机，对方会从你的通讯录消失。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDeleteFriend()
                }) { Text("删除", color = ImColors.iconRed) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("取消") }
            }
        )
    }
}

// ------------------------------------------------------------------ 我的二维码

private fun qrBitmap(text: String, sizePx: Int): ImageBitmap? = runCatching {
    val hints = mapOf(EncodeHintType.MARGIN to 1)
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
    val pixels = IntArray(sizePx * sizePx)
    for (y in 0 until sizePx) {
        val row = y * sizePx
        for (x in 0 until sizePx) {
            pixels[row + x] =
                if (matrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
        }
    }
    Bitmap.createBitmap(pixels, sizePx, sizePx, Bitmap.Config.ARGB_8888).asImageBitmap()
}.getOrNull()

@Composable
internal fun MyQrPage(me: SocialProfile?, onBack: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val density = LocalDensity.current
    val sizePx = with(density) { 220.dp.roundToPx() }
    val qr = remember(me?.uid, sizePx) {
        val uid = me?.uid.orEmpty()
        if (uid.isBlank()) null else qrBitmap("pocketagent://uid/$uid", sizePx)
    }

    ImPageScaffold(title = "我的二维码", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .background(ImColors.surface, RoundedCornerShape(4.dp))
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ImAvatar(
                    text = me?.nickName.orEmpty().ifBlank { "?" },
                    seed = me?.avatarSeed ?: 0,
                    size = 44.dp
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = me?.nickName?.ifBlank { "未命名" } ?: "正在登录…",
                        color = ImColors.text,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = me?.signature?.ifBlank { "微信号：${me?.uid.orEmpty()}" }
                            ?: "微信号：-",
                        color = ImColors.textMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
            Box(
                modifier = Modifier
                    .size(220.dp)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                if (qr != null) {
                    androidx.compose.foundation.Image(
                        bitmap = qr,
                        contentDescription = "我的二维码",
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text("二维码生成中…", color = ImColors.textMuted, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "扫一扫上面的二维码，加我为朋友",
                color = ImColors.textMuted,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "微信号：${me?.uid.orEmpty().ifBlank { "-" }}",
                    color = ImColors.textSub,
                    fontSize = 13.sp
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    Icons.Outlined.ContentCopy,
                    contentDescription = "复制微信号",
                    tint = ImColors.link,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable {
                            val id = me?.uid.orEmpty()
                            if (id.isNotBlank()) clipboard.setText(AnnotatedString(id))
                        }
                )
            }
        }
    }
}

// ------------------------------------------------------------------ 编辑资料

@Composable
internal fun EditProfilePage(
    me: SocialProfile?,
    onBack: () -> Unit,
    onSave: (nick: String, seed: Int, signature: String) -> Unit
) {
    var nick by remember(me?.uid) { mutableStateOf(me?.nickName.orEmpty()) }
    var signature by remember(me?.uid) { mutableStateOf(me?.signature.orEmpty()) }
    var seed by remember(me?.uid) { mutableStateOf(me?.avatarSeed ?: 0) }

    ImPageScaffold(
        title = "编辑资料",
        onBack = onBack,
        trailing = {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (nick.isBlank()) ImColors.hairline else ImColors.green)
                    .clickable(enabled = nick.isNotBlank()) { onSave(nick.trim(), seed, signature.trim()) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "保存",
                    color = if (nick.isBlank()) ImColors.textMuted else Color.White,
                    fontSize = 14.sp
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ImColors.surface, RoundedCornerShape(4.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("头像", color = ImColors.text, fontSize = 16.sp)
                    Spacer(Modifier.weight(1f))
                    ImAvatar(text = nick.ifBlank { "?" }, seed = seed, size = 52.dp)
                }
                ImDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("昵称", color = ImColors.text, fontSize = 16.sp)
                    Spacer(Modifier.width(20.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (nick.isEmpty()) {
                            Text("填一个名字", color = ImColors.textMuted, fontSize = 15.sp)
                        }
                        BasicTextField(
                            value = nick,
                            onValueChange = { nick = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = ImColors.text,
                                fontSize = 15.sp,
                                textAlign = TextAlign.End
                            ),
                            cursorBrush = SolidColor(ImColors.green),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                ImDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("个性签名", color = ImColors.text, fontSize = 16.sp)
                    Spacer(Modifier.width(20.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (signature.isEmpty()) {
                            Text("一句话介绍自己", color = ImColors.textMuted, fontSize = 15.sp)
                        }
                        BasicTextField(
                            value = signature,
                            onValueChange = { signature = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = ImColors.text,
                                fontSize = 15.sp,
                                textAlign = TextAlign.End
                            ),
                            cursorBrush = SolidColor(ImColors.green),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            ImSectionLabel("头像配色")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ImColors.surface)
                    .padding(16.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    (0..7).forEach { index ->
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    androidx.compose.ui.graphics.Brush.linearGradient(
                                        imAvatarBrushColors(index)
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
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            ImSectionLabel("账号")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ImColors.surface)
            ) {
                ImCell(
                    title = "微信号",
                    value = me?.uid.orEmpty().ifBlank { "-" },
                    chevron = false
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "微信号是系统分配的，好友靠它找到你，暂不支持修改。",
                color = ImColors.textMuted,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

// ------------------------------------------------------------------ 发表朋友圈

@Composable
internal fun PostComposerPage(
    onBack: () -> Unit,
    onPublish: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }

    ImPageScaffold(
        title = "发表",
        onBack = onBack,
        trailing = {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (text.isBlank()) ImColors.hairline else ImColors.green)
                    .clickable(enabled = text.isNotBlank()) { onPublish(text.trim()) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "发表",
                    color = if (text.isBlank()) ImColors.textMuted else Color.White,
                    fontSize = 14.sp
                )
            }
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(ImColors.surface)
                .padding(16.dp)
                .height(200.dp)
        ) {
            if (text.isEmpty()) {
                Text("这一刻的想法…", color = ImColors.textMuted, fontSize = 16.sp)
            }
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                textStyle = TextStyle(color = ImColors.text, fontSize = 16.sp),
                cursorBrush = SolidColor(ImColors.green),
                modifier = Modifier.fillMaxSize()
            )
        }
        Text(
            text = "${text.length} 字",
            color = ImColors.textMuted,
            fontSize = 12.sp,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp)
        )
    }
}

// ------------------------------------------------------------------ 评论

@Composable
internal fun CommentsPage(
    post: SocialPost,
    me: SocialProfile?,
    onBack: () -> Unit,
    onLoad: ((List<SocialComment>) -> Unit) -> Unit,
    onSend: (String, () -> Unit) -> Unit
) {
    val comments = remember { mutableStateListOf<SocialComment>() }
    var input by remember { mutableStateOf("") }

    LaunchedEffect(post.id) {
        onLoad { list ->
            comments.clear()
            comments.addAll(list)
        }
    }

    ImPageScaffold(title = "评论", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .background(ImColors.surface),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                item(key = "origin") {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = post.author.nickName.ifBlank { "好友" },
                            color = ImColors.link,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        if (post.text.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(post.text, color = ImColors.text, fontSize = 15.sp)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "共 ${comments.size} 条评论",
                            color = ImColors.textMuted,
                            fontSize = 12.sp
                        )
                    }
                    HorizontalDivider(color = ImColors.hairline, thickness = 0.5.dp)
                }

                if (comments.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            text = "还没有评论，来说两句",
                            color = ImColors.textMuted,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                items(comments, key = { it.id }) { comment ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        ImAvatar(
                            text = comment.author.nickName.ifBlank { "?" },
                            seed = comment.author.avatarSeed,
                            size = 34.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = comment.author.nickName.ifBlank { "好友" },
                                color = ImColors.textSub,
                                fontSize = 12.sp
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(comment.text, color = ImColors.text, fontSize = 14.sp)
                        }
                    }
                    HorizontalDivider(
                        color = ImColors.hairline,
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(start = 60.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ImColors.inputBar)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(4.dp))
                        .background(ImColors.surface)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    if (input.isEmpty()) {
                        Text("评论", color = ImColors.textMuted, fontSize = 15.sp)
                    }
                    BasicTextField(
                        value = input,
                        onValueChange = { input = it },
                        singleLine = true,
                        textStyle = TextStyle(color = ImColors.text, fontSize = 15.sp),
                        cursorBrush = SolidColor(ImColors.green),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (input.isBlank()) ImColors.hairline else ImColors.green)
                        .clickable(enabled = input.isNotBlank()) {
                            val text = input.trim()
                            onSend(text) {
                                comments.add(
                                    SocialComment(
                                        id = "local_" + System.currentTimeMillis(),
                                        text = text,
                                        createdAt = System.currentTimeMillis(),
                                        author = me ?: SocialProfile(nickName = "我")
                                    )
                                )
                                input = ""
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "发送",
                        color = if (input.isBlank()) ImColors.textMuted else Color.White,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

// ------------------------------------------------------------------ 群聊信息

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GroupChatInfoPage(
    conversation: SocialConversation?,
    selfUid: String,
    friends: List<SocialProfile>,
    onBack: () -> Unit,
    onLoadMembers: ((List<SocialProfile>) -> Unit) -> Unit,
    onAddMembers: (List<String>) -> Unit,
    onToggleFlag: (String) -> Unit,
    onLeave: () -> Unit
) {
    val members = remember { mutableStateListOf<SocialProfile>() }
    var picking by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    val muted = conversation?.muted == true
    val pinned = conversation?.pinned == true
    val memberUids = members.map { it.uid }.toSet()

    LaunchedEffect(conversation?.id) {
        onLoadMembers { list ->
            members.clear()
            members.addAll(list)
        }
    }

    if (picking) {
        ContactsPickerPage(
            title = "选择联系人",
            friends = friends.filter { it.uid !in memberUids },
            confirmLabel = "添加",
            onBack = { picking = false },
            onConfirm = { _, uids ->
                if (uids.isNotEmpty()) onAddMembers(uids)
                picking = false
            }
        )
        return
    }

    ImPageScaffold(title = "聊天信息", onBack = onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item(key = "grid") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ImColors.surface)
                        .padding(horizontal = 12.dp, vertical = 14.dp)
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        maxItemsInEachRow = 5
                    ) {
                        members.forEach { member ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(56.dp)
                            ) {
                                ImAvatar(
                                    text = member.nickName.ifBlank { "?" },
                                    seed = member.avatarSeed,
                                    size = 44.dp
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (member.uid == selfUid) "我"
                                    else member.nickName.ifBlank { "群友" },
                                    color = ImColors.textMuted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(56.dp)
                                .clickable { picking = true }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(ImColors.fieldFill),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.Add,
                                    contentDescription = "添加成员",
                                    tint = ImColors.textMuted,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("添加", color = ImColors.textMuted, fontSize = 11.sp)
                        }
                    }
                    if (members.isEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text("成员加载中…", color = ImColors.textMuted, fontSize = 12.sp)
                    }
                }
            }

            item(key = "name") {
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ImColors.surface)
                ) {
                    ImCell(
                        title = "群聊名称",
                        value = conversation?.name?.ifBlank { "未命名群聊" } ?: "-",
                        chevron = false
                    )
                    ImDivider()
                    ImCell(
                        title = "群成员",
                        value = "${conversation?.memberCount ?: members.size} 人",
                        chevron = false
                    )
                }
            }

            item(key = "switch") {
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ImColors.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.NotificationsOff,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = ImColors.textSub
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "消息免打扰",
                            color = ImColors.text,
                            fontSize = 16.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = muted,
                            onCheckedChange = { onToggleFlag("muted") },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = ImColors.green,
                                checkedThumbColor = Color.White
                            )
                        )
                    }
                    ImDivider(start = 46)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.PushPin,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = ImColors.textSub
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "置顶聊天",
                            color = ImColors.text,
                            fontSize = 16.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = pinned,
                            onCheckedChange = { onToggleFlag("pinned") },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = ImColors.green,
                                checkedThumbColor = Color.White
                            )
                        )
                    }
                }
            }

            item(key = "leave") {
                Spacer(Modifier.height(24.dp))
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    ImPrimaryButton(text = "删除并退出", danger = true) { confirmLeave = true }
                }
            }
        }
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("退出群聊") },
            text = { Text("退出后不再收到这个群的消息，聊天记录会留在本机。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLeave = false
                    onLeave()
                }) { Text("退出", color = ImColors.iconRed) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeave = false }) { Text("取消") }
            }
        )
    }
}

// ------------------------------------------------------------------ 群聊列表

@Composable
internal fun GroupListPage(
    conversations: List<SocialConversation>,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit,
    onCreateGroup: () -> Unit
) {
    val groups = conversations.filter { it.isGroup }

    ImPageScaffold(
        title = "群聊",
        onBack = onBack,
        trailing = {
            IconButton(onClick = onCreateGroup, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Outlined.Group,
                    contentDescription = "发起群聊",
                    tint = ImColors.text,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    ) {
        if (groups.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 90.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("还没有群聊", color = ImColors.textSub, fontSize = 15.sp)
                Spacer(Modifier.height(6.dp))
                Text("选几个好友，起个名字就开始聊", color = ImColors.textMuted, fontSize = 12.sp)
                Spacer(Modifier.height(16.dp))
                Box(modifier = Modifier.width(160.dp)) {
                    ImPrimaryButton(text = "发起群聊", onClick = onCreateGroup)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ImColors.surface)
            ) {
                items(groups, key = { it.id }) { conv ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenChat(conv.id) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ImAvatar(
                            text = conv.avatarText.ifBlank { conv.name },
                            seed = conv.avatarSeed,
                            size = 44.dp,
                            group = true
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = conv.name.ifBlank { "未命名群聊" },
                                color = ImColors.text,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${conv.memberCount} 位成员",
                                color = ImColors.textMuted,
                                fontSize = 12.sp
                            )
                        }
                        if (conv.unread > 0) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .background(ImColors.unread, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (conv.unread > 99) "99+" else "${conv.unread}",
                                    color = Color.White,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                    ImDivider(start = 72)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ 设置

@Composable
internal fun SettingsPage(
    me: SocialProfile?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onLogout: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var cacheSize by remember { mutableStateOf("计算中…") }
    var version by remember { mutableStateOf("-") }
    var confirmLogout by remember { mutableStateOf(false) }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("退出登录") },
            text = { Text("退出后要用账号密码重新登录，好友和聊天记录都还在云端。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    onLogout()
                }) {
                    Text("退出", color = ImColors.iconRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text("取消") }
            }
        )
    }

    LaunchedEffect(Unit) {
        cacheSize = runCatching {
            val bytes = context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            when {
                bytes > 1024 * 1024 -> "%.1f MB".format(bytes / 1024f / 1024f)
                bytes > 1024 -> "%d KB".format(bytes / 1024)
                else -> "$bytes B"
            }
        }.getOrDefault("0 B")
        version = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "-"
        }.getOrDefault("-")
    }

    ImPageScaffold(title = "设置", onBack = onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item(key = "account") {
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ImColors.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ImAvatar(
                            text = me?.nickName.orEmpty().ifBlank { "?" },
                            seed = me?.avatarSeed ?: 0,
                            size = 48.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = me?.nickName?.ifBlank { "未命名" } ?: "正在登录…",
                                color = ImColors.text,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "账号：${me?.account.orEmpty().ifBlank { "旧版自动账号" }}",
                                color = ImColors.textMuted,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "微信号：${me?.uid.orEmpty().ifBlank { "-" }}",
                                color = ImColors.textMuted,
                                fontSize = 12.sp
                            )
                        }
                        Icon(
                            Icons.Outlined.ContentCopy,
                            contentDescription = "复制微信号",
                            tint = ImColors.textMuted,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable {
                                    val id = me?.uid.orEmpty()
                                    if (id.isNotBlank()) clipboard.setText(AnnotatedString(id))
                                }
                        )
                    }
                }
            }

            item(key = "general") {
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ImColors.surface)
                ) {
                    ImCell(
                        title = "刷新云端数据",
                        subtitle = "会话、好友、动态重新拉一遍",
                        onClick = onRefresh
                    )
                    ImDivider()
                    ImCell(
                        title = "清理本机缓存",
                        value = cacheSize,
                        onClick = {
                            runCatching {
                                context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                            }
                            cacheSize = "0 B"
                        }
                    )
                }
            }

            item(key = "logout") {
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ImColors.surface)
                ) {
                    ImCell(
                        title = "退出登录",
                        danger = true,
                        chevron = false,
                        onClick = { confirmLogout = true }
                    )
                }
            }

            item(key = "about") {
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ImColors.surface)
                ) {
                    ImCell(title = "版本", value = version, chevron = false)
                    ImDivider()
                    ImCell(title = "社交服务", value = "CloudBase", chevron = false)
                }
                Text(
                    text = "社交后端跑在 CloudBase 云函数上，好友、消息、动态都在你自己的环境里。",
                    color = ImColors.textMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }
    }
}

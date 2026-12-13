@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.pocketagent.app.ui.screens.im

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.os.Build
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.pocketagent.app.data.model.CardItem
import com.pocketagent.app.data.model.CardPayload
import com.pocketagent.app.data.model.CardStat
import com.pocketagent.app.data.social.SocialClub
import com.pocketagent.app.data.social.SocialComment
import com.pocketagent.app.data.social.SocialCommentThread
import com.pocketagent.app.data.social.SocialConfig
import com.pocketagent.app.data.social.SocialConversation
import com.pocketagent.app.data.social.SocialFriendRequest
import com.pocketagent.app.data.social.SocialGroupButler
import com.pocketagent.app.data.social.SocialNotification
import com.pocketagent.app.data.social.SocialNotifier
import com.pocketagent.app.data.social.SocialPost
import com.pocketagent.app.data.social.SocialPostActivity
import com.pocketagent.app.data.social.SocialPostCarpool
import com.pocketagent.app.data.social.SocialPostCourseReview
import com.pocketagent.app.data.social.SocialPostDraft
import com.pocketagent.app.data.social.SocialDraft
import com.pocketagent.app.data.social.SocialVisitor
import com.pocketagent.app.data.social.SocialPostErrand
import com.pocketagent.app.data.social.SocialPostFoodReview
import com.pocketagent.app.data.social.SocialPostLostFound
import com.pocketagent.app.data.social.SocialPostProduct
import com.pocketagent.app.data.social.SocialPostWanted
import com.pocketagent.app.data.social.SocialProfile
import com.pocketagent.app.data.social.SocialSearchUser
import com.pocketagent.app.data.social.SocialTtsHelper
import com.pocketagent.app.data.social.buildCommentThreads
import com.pocketagent.app.ui.aura.AuraPostCard
import com.pocketagent.app.ui.aura.AuraFollowPullRefresh
import com.pocketagent.app.ui.aura.AuraMeetNewPeopleCard
import com.pocketagent.app.ui.aura.auraSquish
import com.pocketagent.app.ui.aura.UiStyleSwitcherCard
import com.pocketagent.app.ui.aura.AuraGlassSettingsCard
import com.pocketagent.app.ui.aura.AuraPullStylePicker
import com.pocketagent.app.ui.aura.rememberAuraPullStyle
import com.pocketagent.app.ui.aura.saveAuraPullStyle
import com.pocketagent.app.ui.aura.AuraGlassStore
import com.pocketagent.app.ui.aura.ProfileStyleStore
import com.pocketagent.app.ui.aura.ProfileUiStyle
import com.pocketagent.app.ui.aura.AuraExpandPersonProfilePane
import com.pocketagent.app.ui.components.AiThinkingPill
import com.pocketagent.app.ui.theme.LocalUiStyle
import com.pocketagent.app.ui.theme.UiStyleStore
import com.pocketagent.app.ui.components.ImAvatar
import com.pocketagent.app.ui.components.AuraTip
import com.pocketagent.app.ui.components.ImColors
import com.pocketagent.app.ui.components.MarkdownText
import com.pocketagent.app.ui.components.RichCard
import com.pocketagent.app.ui.components.imAvatarBrushColors
import com.pocketagent.app.ui.components.imListTime
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.Serializable
import kotlin.math.roundToLong

/**
 * 社交模块的二级页面路由。
 *
 * 微信里这些都是「整页」而不是弹窗，所以这里用一个显式的页面栈来表达：
 * 会话列表 / 通讯录 / 发现 / 我 是根，push 进来的页面盖在上面，返回键逐层出栈。
 */
@Serializable
sealed interface ImRoute {
    @Serializable
    data class AddFriend(val initial: String = "") : ImRoute
    @Serializable
    data object Requests : ImRoute
    @Serializable
    data object CreateGroup : ImRoute
    @Serializable
    data object GroupList : ImRoute
    @Serializable
    data class GroupInfo(val convId: String) : ImRoute
    @Serializable
    data class ChatMedia(
        val convId: String,
        val title: String = "",
        val initialTab: Int = 0
    ) : ImRoute
    @Serializable
    data object MessageSearch : ImRoute
    @Serializable
    data class OmniSearch(val initialQuery: String = "") : ImRoute
    @Serializable
    data class Topic(val tag: String, val scope: String = "") : ImRoute
    @Serializable
    data class PostDetail(val post: SocialPost) : ImRoute
    @Serializable
    data class Composer(
        val title: String = "发表",
        val hint: String = "这一刻的想法…",
        val post: SocialPost? = null,
        val initialTag: String = "",
        val initialText: String = "",
        val initialCard: CardPayload? = null,
        val draftId: String = "",
        val initialDraft: SocialPostDraft? = null,
        /** school = 本校广场；public = 公共广场。 */
        val initialVisibility: String = "school",
        /** 非空表示从社团详情进入，帖子会归属该社团。 */
        val initialClubId: String = ""
    ) : ImRoute
    @Serializable
    data object EditProfile : ImRoute
    @Serializable
    data object SchoolBind : ImRoute
    @Serializable
    data object IdentityVerify : ImRoute
    @Serializable
    data object SchoolForum : ImRoute
    @Serializable
    data object CircleSquare : ImRoute
    /** 校园社团列表（白底极简三段列表）。 */
    @Serializable
    data object GroupSquare : ImRoute
    /** 社团详情（头部统计 + 四 tab + 双列瀑布流）。 */
    @Serializable
    data class GroupDetail(val club: SocialClub) : ImRoute
    @Serializable
    data object Schedule : ImRoute
    @Serializable
    data object Reputation : ImRoute
    @Serializable
    data object Bottle : ImRoute
    @Serializable
    data object StudyRoom : ImRoute
    @Serializable
    data object Capsules : ImRoute
    @Serializable
    data object Debates : ImRoute
    @Serializable
    data object Habits : ImRoute
    @Serializable
    data object AskBox : ImRoute
    @Serializable
    data object Bookmarks : ImRoute
    @Serializable
    data object BuddyBoard : ImRoute
    @Serializable
    data object MoodJournal : ImRoute
    @Serializable
    data object Countdowns : ImRoute
    @Serializable
    data object Bounties : ImRoute
    @Serializable
    data object Clubs : ImRoute
    @Serializable
    data object Memories : ImRoute
    @Serializable
    data object WishWall : ImRoute
    @Serializable
    data object AiCoach : ImRoute
    @Serializable
    data object Pawprints : ImRoute
    @Serializable
    data object DailyBrief : ImRoute
    @Serializable
    data object TemplateMarket : ImRoute
    @Serializable
    data class AiQuiz(val seedText: String = "") : ImRoute
    @Serializable
    data object Ledger : ImRoute
    @Serializable
    data object Citywalk : ImRoute
    @Serializable
    data object CoCreation : ImRoute
    @Serializable
    data object Columns : ImRoute
    @Serializable
    data object MyQr : ImRoute
    @Serializable
    data class Person(val profile: SocialProfile, val friend: Boolean) : ImRoute
    @Serializable
    data object Settings : ImRoute
    @Serializable
    data object RemoteControl : ImRoute
    @Serializable
    data object Bots : ImRoute
    @Serializable
    data object Interests : ImRoute
    @Serializable
    data object Privacy : ImRoute
    @Serializable
    data object Moderation : ImRoute
    @Serializable
    data object MyReports : ImRoute
    @Serializable
    data object MyData : ImRoute
    @Serializable
    data object Appeals : ImRoute
    @Serializable
    data object ComplianceContact : ImRoute
    @Serializable
    data object MarketRules : ImRoute
    @Serializable
    data object Look : ImRoute
    @Serializable
    data object Scan : ImRoute
    @Serializable
    data object Nearby : ImRoute
    @Serializable
    data object SoulMatch : ImRoute
    @Serializable
    data object WeeklyReport : ImRoute
    @Serializable
    data object Invite : ImRoute
    @Serializable
    data object InterestRooms : ImRoute
    @Serializable
    data object CourseBooks : ImRoute
    @Serializable
    data class GroupEssence(val convId: String) : ImRoute
    @Serializable
    data object Blacklist : ImRoute
    @Serializable
    data object MyPosts : ImRoute
    @Serializable
    data object Favorites : ImRoute
    @Serializable
    data object MarketOrders : ImRoute
    @Serializable
    data object Drafts : ImRoute
    @Serializable
    data object Visitors : ImRoute
    @Serializable
    data object ProfileTools : ImRoute
    @Serializable
    data object ProfileCollections : ImRoute
    @Serializable
    data object Notifications : ImRoute
}

private data class ComposerPendingUpload(
    val id: String,
    val uri: Uri,
    val kind: String,
    val failed: Boolean = false
)

// ------------------------------------------------------------------ 通用件

/** 二级页骨架：白顶栏 + 灰底内容区。 */
@Composable
internal fun ImPageScaffold(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)?,
    trailing: @Composable () -> Unit = {},
    topBarTint: Color? = null,
    /** 顶栏紧凑高度 + 纯色底（帖子详情用，和正文同色）。 */
    compactTopBar: Boolean = false,
    solidTopBar: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val isEditorial = com.pocketagent.app.ui.theme.LocalUiStyle.current.isEditorial
    val scheme = androidx.compose.material3.MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isEditorial) scheme.surfaceContainer else ImColors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .navigationBarsPadding()
            .imePadding()
    ) {
        ImTopBar(
            title = title,
            subtitle = subtitle,
            onBack = onBack,
            trailing = trailing,
            tint = topBarTint ?: if (isEditorial) scheme.surface else null,
            compact = compactTopBar,
            solid = solidTopBar
        )
        // 平板/横屏下正文限宽居中，避免输入框和列表被拉成一整行。
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxHeight()
            ) {
                content()
            }
        }
    }
}

@Composable
internal fun ImDivider(start: Int = 16) {
    val isEditorial = com.pocketagent.app.ui.theme.LocalUiStyle.current.isEditorial
    HorizontalDivider(
        color = if (isEditorial) androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant else ImColors.hairline,
        thickness = 0.5.dp,
        modifier = Modifier.padding(start = start.dp)
    )
}

/** 微信式分组标题：灰底上一行小字。 */
@Composable
internal fun ImSectionLabel(text: String) {
    val isEditorial = com.pocketagent.app.ui.theme.LocalUiStyle.current.isEditorial
    Text(
        text = text,
        color = if (isEditorial) androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant else ImColors.textMuted,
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
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val isEditorial = com.pocketagent.app.ui.theme.LocalUiStyle.current.isEditorial
    val scheme = androidx.compose.material3.MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isEditorial) Modifier.background(scheme.surface) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = when {
                    danger -> if (isEditorial) scheme.error else ImColors.iconRed
                    isEditorial -> scheme.onSurface
                    else -> ImColors.text
                },
                fontSize = 15.sp
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    color = if (isEditorial) scheme.onSurfaceVariant else ImColors.textMuted,
                    fontSize = 12.sp
                )
            }
        }
        if (!value.isNullOrBlank()) {
            Text(
                text = value,
                color = if (isEditorial) scheme.onSurfaceVariant else ImColors.textMuted,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 200.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        trailing?.invoke()
        if (chevron) Text("›", color = if (isEditorial) scheme.onSurfaceVariant else ImColors.textMuted, fontSize = 18.sp)
    }
}

/** 主按钮：Material 3 暖纸极简模式使用圆角钴蓝主按钮，经典模式保留微信绿。 */
@Composable
internal fun ImPrimaryButton(
    text: String,
    enabled: Boolean = true,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val isEditorial = com.pocketagent.app.ui.theme.LocalUiStyle.current.isEditorial
    val scheme = androidx.compose.material3.MaterialTheme.colorScheme
    val bg = when {
        !enabled -> if (isEditorial) scheme.surfaceContainerHigh else ImColors.hairline
        danger -> if (isEditorial) scheme.error else ImColors.iconRed
        isEditorial -> scheme.primary
        else -> ImColors.green
    }
    val fg = when {
        !enabled -> if (isEditorial) scheme.onSurfaceVariant else ImColors.textMuted
        isEditorial && !danger -> scheme.onPrimary
        else -> Color.White
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (isEditorial) 10.dp else 4.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 15.sp,
            fontWeight = if (isEditorial) FontWeight.SemiBold else FontWeight.Normal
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
    onRequest: (String, String, (String) -> Unit) -> Unit,
    onOpenMyQr: () -> Unit,
    onOpenPerson: (SocialProfile, Boolean) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var keyword by remember { mutableStateOf(initial) }
    var searching by remember { mutableStateOf(false) }
    var sentTip by remember { mutableStateOf("") }
    var pendingTarget by remember { mutableStateOf<SocialProfile?>(null) }
    var requestNote by remember { mutableStateOf("") }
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
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ImColors.surface)
            ) {
                results.forEach { item ->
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
                                    .clickable {
                                        pendingTarget = item.profile
                                        requestNote = me?.nickName?.takeIf { it.isNotBlank() }?.let { "我是$it" }.orEmpty()
                                    }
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

    pendingTarget?.let { target ->
        FriendRequestNoteDialog(
            targetName = target.nickName.ifBlank { target.uid },
            note = requestNote,
            onNoteChange = { requestNote = it },
            onDismiss = { pendingTarget = null },
            onConfirm = {
                val note = requestNote.trim()
                pendingTarget = null
                onRequest(target.uid, note) { msg -> sentTip = msg }
            }
        )
    }
}

@Composable
internal fun FriendRequestNoteDialog(
    targetName: String,
    note: String,
    onNoteChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    ImFormDialog(
        title = "添加好友",
        subtitle = "对方会收到「$targetName」的好友申请",
        onDismiss = onDismiss,
        primaryText = "发送申请",
        onPrimary = onConfirm
    ) {
        ImTextField(
            value = note,
            onValueChange = { if (it.length <= 60) onNoteChange(it) },
            label = "验证信息",
            placeholder = "打个招呼，让对方知道你是谁"
        )
        Text(
            text = "${note.length}/60",
            color = ImColors.textMuted,
            fontSize = 12.sp,
            modifier = Modifier.align(Alignment.End)
        )
    }
}

// ------------------------------------------------------------------ 新的朋友

@Composable
internal fun FriendRequestsPage(
    requests: List<SocialFriendRequest>,
    outgoingRequests: List<SocialFriendRequest> = emptyList(),
    onBack: () -> Unit,
    onAccept: (String) -> Unit,
    onReject: (String) -> Unit,
    onOpenPerson: (SocialProfile, Boolean) -> Unit,
    onOpenDiscoverLabel: (String) -> Unit
) {
    var box by remember { mutableStateOf(0) } // 0 收到的 · 1 我发出的
    val currentList = if (box == 0) requests else outgoingRequests

    ImPageScaffold(title = "新的朋友", onBack = onBack) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ImColors.surface)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(
                0 to "收到的(${requests.size})",
                1 to "我发出的(${outgoingRequests.size})"
            ).forEach { (idx, label) ->
                val selected = box == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) ImColors.green else ImColors.fieldFill)
                        .clickable { box = idx }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (selected) Color.White else ImColors.textSub,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
                    )
                }
            }
        }
        ImDivider(start = 0)

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(ImColors.surface)
        ) {
            item(key = "meet_new_people") {
                AuraMeetNewPeopleCard(
                    onOpen = onOpenDiscoverLabel,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
            if (currentList.isEmpty()) {
                item(key = "empty_$box") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 60.dp, bottom = 80.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Outlined.PersonAdd,
                            contentDescription = null,
                            modifier = Modifier.size(38.dp),
                            tint = ImColors.hairline
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            if (box == 0) "还没有新的朋友" else "还没有发出的好友申请",
                            color = ImColors.textSub,
                            fontSize = 15.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (box == 0) "把微信号给朋友，对方加了会出现在这里" else "在添加朋友里搜索对方即可发起申请",
                            color = ImColors.textMuted,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                items(currentList, key = { "${box}_${it.id}" }) { request ->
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
                                text = run {
                                    val source = when (request.source) {
                                        "qr" -> "扫一扫"
                                        "group" -> "群聊"
                                        "campus" -> "同校推荐"
                                        "account" -> "账号搜索"
                                        "invite" -> "邀请"
                                        else -> "搜索"
                                    }
                                    val body = request.note.ifBlank {
                                        if (box == 0) "请求加你为好友" else "等待对方通过验证"
                                    }
                                    "来自$source · $body"
                                },
                                color = ImColors.textMuted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (box == 0) {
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
                        } else {
                            Text("等待验证", color = ImColors.textMuted, fontSize = 12.sp)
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
    specialContacts: List<SocialProfile> = emptyList(),
    specialLabel: String = "我的机器人",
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

        if (friends.isEmpty() && specialContacts.isEmpty()) {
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
                if (specialContacts.isNotEmpty()) {
                    item(key = "special_head") {
                        Text(
                            text = specialLabel,
                            color = ImColors.textMuted,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ImColors.bg)
                                .padding(start = 16.dp, top = 4.dp, bottom = 4.dp)
                        )
                    }
                    items(specialContacts, key = { "special_${it.uid}" }) { friend ->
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
                            Column {
                                Text(
                                    text = friend.nickName.ifBlank { "未命名" },
                                    color = ImColors.text,
                                    fontSize = 16.sp
                                )
                                Text(
                                    text = "机器人 · ${friend.signature.ifBlank { "可以拉进群一起聊" }}",
                                    color = ImColors.textMuted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        ImDivider(start = 82)
                    }
                }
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
    isBlocked: Boolean = false,
    isSelf: Boolean = false,
    onBack: () -> Unit,
    onSendMessage: () -> Unit,
    onAddFriend: (String) -> Unit,
    onDeleteFriend: () -> Unit,
    onSetRemark: (String) -> Unit = {},
    onLoadPosts: ((List<SocialPost>) -> Unit) -> Unit = { it(emptyList()) },
    onOpenPost: (SocialPost) -> Unit = {},
    onToggleBlock: () -> Unit = {},
    onReportUser: (String) -> Unit = {},
    isStarred: Boolean = false,
    onToggleStar: () -> Unit = {},
    onLoadMutual: ((Int, List<SocialProfile>) -> Unit) -> Unit = {},
    onLoadFollowStats: ((com.pocketagent.app.data.social.SocialFollowStats) -> Unit) -> Unit = {},
    onToggleFollow: (Boolean) -> Unit = {},
    onGenerateIcebreakers: (SocialProfile, (List<String>) -> Unit) -> Unit = { _, cb -> cb(emptyList()) },
    onOpenChatWithPrefill: (String) -> Unit = {},
    onSubmitAsk: (String, String) -> Unit = { _, _ -> },
    onSendPawprint: (SocialProfile) -> Unit = {},
    onSetPermission: (Boolean, Boolean) -> Unit = { _, _ -> },
    onEditProfile: () -> Unit = {},
    onOpenMyPosts: () -> Unit = {},
    onOpenMyFavorites: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    // 聊天头像 / 作者头像进入的个人主页：按设置切换「经典」与「展开封面」两种样式。
    val profileStyleContext = LocalContext.current
    val profileStyle by ProfileStyleStore.style.collectAsState()
    LaunchedEffect(Unit) { ProfileStyleStore.init(profileStyleContext) }
    if (profileStyle == ProfileUiStyle.EXPAND_COVER) {
        AuraExpandPersonProfilePane(
            profile = profile,
            isFriend = isFriend,
            isBlocked = isBlocked,
            isSelf = isSelf,
            onBack = onBack,
            onSendMessage = onSendMessage,
            onAddFriend = onAddFriend,
            onDeleteFriend = onDeleteFriend,
            onSetRemark = onSetRemark,
            onLoadPosts = onLoadPosts,
            onOpenPost = onOpenPost,
            onToggleBlock = onToggleBlock,
            onReportUser = onReportUser,
            isStarred = isStarred,
            onToggleStar = onToggleStar,
            onLoadMutual = onLoadMutual,
            onLoadFollowStats = onLoadFollowStats,
            onToggleFollow = onToggleFollow,
            onGenerateIcebreakers = onGenerateIcebreakers,
            onOpenChatWithPrefill = onOpenChatWithPrefill,
            onSubmitAsk = onSubmitAsk,
            onSendPawprint = onSendPawprint,
            onSetPermission = onSetPermission,
            onEditProfile = onEditProfile,
            onOpenMyPosts = onOpenMyPosts,
            onOpenMyFavorites = onOpenMyFavorites,
            onOpenSettings = onOpenSettings
        )
        return
    }
    val clipboard = LocalClipboardManager.current
    var showIcebreaker by remember { mutableStateOf(false) }
    var loadingIce by remember { mutableStateOf(false) }
    var iceLines by remember { mutableStateOf<List<String>>(emptyList()) }
    var showAskDialog by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showAddNote by remember { mutableStateOf(false) }
    var requestNote by remember { mutableStateOf("") }
    var editingRemark by remember { mutableStateOf(false) }
    var remarkInput by remember(profile.uid, profile.remark) { mutableStateOf(profile.remark) }
    var chatOnly by remember(profile.uid, profile.permission) { mutableStateOf(profile.permission.chatOnly) }
    var hideTimeline by remember(profile.uid, profile.permission) { mutableStateOf(profile.permission.hideTimeline) }
    var userPosts by remember(profile.uid) { mutableStateOf<List<SocialPost>>(emptyList()) }
    var postsLoaded by remember(profile.uid) { mutableStateOf(false) }
    var reportOpen by remember { mutableStateOf(false) }
    var mutualCount by remember(profile.uid) { mutableStateOf(0) }
    var mutualUsers by remember(profile.uid) { mutableStateOf<List<SocialProfile>>(emptyList()) }
    var followStats by remember(profile.uid) {
        mutableStateOf(com.pocketagent.app.data.social.SocialFollowStats())
    }

    LaunchedEffect(profile.uid) {
        if (profile.uid.isNotBlank()) {
            onLoadPosts { list ->
                userPosts = list
                postsLoaded = true
            }
        }
        if (profile.uid.isNotBlank()) {
            onLoadMutual { count, users ->
                mutualCount = count
                mutualUsers = users
            }
            onLoadFollowStats { stats -> followStats = stats }
        }
    }

    ImPageScaffold(title = "", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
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
                        text = profile.displayName.ifBlank { "?" },
                        seed = profile.avatarSeed,
                        size = 64.dp,
                        avatarUrl = profile.avatarUrl
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.displayName.ifBlank { "未命名" },
                            color = ImColors.text,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Medium
                        )
                        if (profile.remark.isNotBlank() && profile.nickName.isNotBlank()) {
                            Text(
                                text = "昵称：${profile.nickName}",
                                color = ImColors.textSub,
                                fontSize = 12.sp
                            )
                        }
                        if (profile.campusBadge.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SquareColors.brandSoft)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "🎓 ${profile.campusBadge}",
                                    color = SquareColors.brandDeep,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFEFF8FF))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "🛡️ 信用 ${profile.creditScore}" +
                                        (if (profile.creditLevel.isNotBlank()) " · ${profile.creditLevel}" else ""),
                                    color = SquareColors.tagBlue,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            profile.badges.take(2).forEach { badge ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(SquareColors.orangeSoft)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("🏅$badge", color = SquareColors.orangeDeep, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "微信号：${profile.uid.ifBlank { "-" }}",
                            color = ImColors.textMuted,
                            fontSize = 13.sp
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "关注 ${followStats.following} · 粉丝 ${followStats.followers}",
                            color = ImColors.textMuted,
                            fontSize = 12.sp
                        )
                        if (profile.interests.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "兴趣：" + profile.interests.take(4).joinToString(" · "),
                                color = ImColors.textSub,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (isFriend) {
                        Icon(
                            imageVector = Icons.Outlined.Star,
                            contentDescription = if (isStarred) "取消星标" else "星标好友",
                            tint = if (isStarred) Color(0xFFF5A623) else ImColors.textMuted,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onToggleStar)
                                .padding(6.dp)
                        )
                    }
                    if (!isSelf) {
                        val followed = followStats.isFollowing
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (followed) ImColors.bg else SquareColors.brandSoft
                                )
                                .clickable {
                                    val next = !followed
                                    followStats = followStats.copy(
                                        isFollowing = next,
                                        followers = (followStats.followers + if (next) 1 else -1)
                                            .coerceAtLeast(0)
                                    )
                                    onToggleFollow(next)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (followed) "已关注" else "关注",
                                color = if (followed) ImColors.textMuted else SquareColors.brandDeep,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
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
                if (profile.mbti.isNotBlank() || profile.socialManual.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    ImDivider(start = 0)
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("📖 社交说明书", color = ImColors.textMuted, fontSize = 12.sp)
                        if (profile.mbti.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ImColors.aiBubble)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(profile.mbti, color = ImColors.aiAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    if (profile.socialManual.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(profile.socialManual, color = ImColors.text, fontSize = 14.sp)
                    }
                }
                if (!isSelf && mutualCount > 0) {
                    Spacer(Modifier.height(14.dp))
                    ImDivider(start = 0)
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "共同好友 $mutualCount 位",
                            color = ImColors.textSub,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            mutualUsers.take(5).forEach { friend ->
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(ImColors.surface)
                                        .padding(1.dp)
                                ) {
                                    ImAvatar(
                                        text = friend.nickName.ifBlank { "?" },
                                        seed = friend.avatarSeed,
                                        size = 24.dp,
                                        avatarUrl = friend.avatarUrl
                                    )
                                }
                            }
                        }
                    }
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
                if (isFriend && !isSelf) {
                    ImDivider()
                    ImCell(
                        title = "设置备注",
                        value = profile.remark.ifBlank { "未设置" },
                        onClick = {
                            remarkInput = profile.remark
                            editingRemark = true
                        }
                    )
                    ImDivider()
                    ImCell(
                        title = "仅聊天",
                        value = if (chatOnly) "已开启" else "关闭",
                        chevron = false,
                        onClick = {
                            chatOnly = !chatOnly
                            onSetPermission(chatOnly, hideTimeline)
                        }
                    )
                    ImDivider()
                    ImCell(
                        title = "不让他看我的动态",
                        value = if (hideTimeline) "已开启" else "关闭",
                        chevron = false,
                        onClick = {
                            hideTimeline = !hideTimeline
                            onSetPermission(chatOnly, hideTimeline)
                        }
                    )
                }
                if (!isSelf) {
                    ImDivider()
                    ImCell(
                        title = if (isBlocked) "移出黑名单" else "加入黑名单",
                        value = if (isBlocked) "已拉黑" else null,
                        chevron = false,
                        danger = !isBlocked,
                        onClick = onToggleBlock
                    )
                    ImDivider()
                    ImCell(
                        title = "举报用户",
                        chevron = false,
                        danger = true,
                        onClick = { reportOpen = true }
                    )
                }
                if (isFriend && !isSelf) {
                    ImDivider()
                    ImCell(
                        title = "删除好友",
                        danger = true,
                        chevron = false,
                        onClick = { confirmDelete = true }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            if (!isSelf) {
                if (isFriend) {
                    ImPrimaryButton(text = "发消息", onClick = onSendMessage)
                } else {
                    ImPrimaryButton(text = "加为好友") {
                        requestNote = ""
                        showAddNote = true
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(ImColors.aiBubble)
                            .clickable {
                                showIcebreaker = true
                                loadingIce = true
                                iceLines = emptyList()
                                onGenerateIcebreakers(profile) { res ->
                                    loadingIce = false
                                    iceLines = res
                                }
                            }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("✨ AI 破冰开场白", color = ImColors.aiAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(SquareColors.brandSoft)
                            .clickable { showAskDialog = true }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("📮 匿名向 Ta 提问", color = SquareColors.brandDeep, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(ImColors.surface)
                        .border(0.8.dp, ImColors.hairline, RoundedCornerShape(6.dp))
                        .clickable { onSendPawprint(profile) }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("🐾 派 AI 伙伴串门留爪印", color = ImColors.text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }

            Spacer(Modifier.height(16.dp))
            ImSectionLabel(if (isSelf) "我的动态" else "TA 的动态")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ImColors.surface, RoundedCornerShape(4.dp))
            ) {
                when {
                    !postsLoaded -> Text(
                        "加载中…",
                        color = ImColors.textMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                    userPosts.isEmpty() -> Text(
                        "暂时没有公开动态",
                        color = ImColors.textMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                    else -> userPosts.forEachIndexed { index, post ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenPost(post) }
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PostMetaChip(post.category, highlight = true)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = squareTime(post.createdAt),
                                    color = ImColors.textMuted,
                                    fontSize = 11.sp
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = "❤ ${post.likeCount} · 💬 ${post.commentCount}",
                                    color = ImColors.textMuted,
                                    fontSize = 11.sp
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = post.text.ifBlank {
                                    post.product?.title
                                        ?: post.activity?.title
                                        ?: "[媒体动态]"
                                },
                                color = ImColors.text,
                                fontSize = 14.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (index != userPosts.lastIndex) ImDivider(start = 16)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(ImColors.surface)
                    .border(0.8.dp, ImColors.hairline, RoundedCornerShape(6.dp))
                    .clickable {
                        ProfileStyleStore.set(profileStyleContext, ProfileUiStyle.EXPAND_COVER)
                    }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "切换到展开封面主页",
                    color = ImColors.textSub,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (editingRemark) {
        ImFormDialog(
            title = "设置备注名",
            subtitle = "备注只对你自己可见",
            onDismiss = { editingRemark = false },
            onPrimary = {
                val value = remarkInput.trim()
                editingRemark = false
                onSetRemark(value)
            }
        ) {
            ImTextField(
                value = remarkInput,
                onValueChange = { if (it.length <= 20) remarkInput = it },
                label = "备注名",
                placeholder = "留空可恢复默认昵称"
            )
        }
    }

    if (showAddNote) {
        FriendRequestNoteDialog(
            targetName = profile.nickName.ifBlank { profile.uid },
            note = requestNote,
            onNoteChange = { requestNote = it },
            onDismiss = { showAddNote = false },
            onConfirm = {
                val note = requestNote.trim()
                showAddNote = false
                onAddFriend(note)
            }
        )
    }

    if (reportOpen) {
        val reasons = listOf("垃圾广告", "色情低俗", "人身攻击", "诈骗信息", "其他")
        ImChoiceDialog(
            title = "举报用户",
            subtitle = "请选择举报「${profile.nickName.ifBlank { profile.uid }}」的原因",
            options = reasons.map { ImDialogChoice(label = it, emoji = "🚩", danger = true) },
            onSelect = { index ->
                reportOpen = false
                onReportUser(reasons[index])
            },
            onDismiss = { reportOpen = false }
        )
    }

    if (confirmDelete) {
        ImActionDialog(
            title = "删除好友",
            message = "删除后聊天记录保留在本机，对方会从你的通讯录消失。",
            icon = Icons.Outlined.PersonRemove,
            confirmText = "删除好友",
            danger = true,
            onConfirm = {
                confirmDelete = false
                onDeleteFriend()
            },
            onDismiss = { confirmDelete = false }
        )
    }

    if (showIcebreaker) {
        AiIcebreakerDialog(
            target = profile,
            loading = loadingIce,
            lines = iceLines,
            onDismiss = { showIcebreaker = false },
            onPickLine = { line ->
                showIcebreaker = false
                onOpenChatWithPrefill(line)
            }
        )
    }

    if (showAskDialog) {
        SubmitAskDialog(
            targetName = profile.displayName,
            onDismiss = { showAskDialog = false },
            onSubmit = { q, alias ->
                onSubmitAsk(q, alias)
                showAskDialog = false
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
    uploading: Boolean = false,
    onBack: () -> Unit,
    onOpenSchool: () -> Unit = {},
    onUploadAvatar: (Uri, (String?) -> Unit) -> Unit = { _, done -> done(null) },
    onSave: (
        nick: String,
        seed: Int,
        signature: String,
        avatarUrl: String?,
        campus: String,
        department: String,
        grade: String,
        nudgeSuffix: String,
        mbti: String,
        socialManual: String
    ) -> Unit
) {
    var nick by remember(me?.uid) { mutableStateOf(me?.nickName.orEmpty()) }
    var signature by remember(me?.uid) { mutableStateOf(me?.signature.orEmpty()) }
    var seed by remember(me?.uid) { mutableStateOf(me?.avatarSeed ?: 0) }
    var avatarUrl by remember(me?.uid) { mutableStateOf(me?.avatarUrl.orEmpty()) }
    var campus by remember(me?.uid) { mutableStateOf(me?.campus.orEmpty()) }
    var department by remember(me?.uid) { mutableStateOf(me?.department.orEmpty()) }
    var grade by remember(me?.uid) { mutableStateOf(me?.grade.orEmpty()) }
    var nudgeSuffix by remember(me?.uid) { mutableStateOf(me?.nudgeSuffix.orEmpty()) }
    var mbti by remember(me?.uid) { mutableStateOf(me?.mbti.orEmpty()) }
    var socialManual by remember(me?.uid) { mutableStateOf(me?.socialManual.orEmpty()) }
    var showMbtiQuiz by remember { mutableStateOf(false) }
    var showAvatarPicker by remember { mutableStateOf(false) }

    ImPageScaffold(
        title = "编辑资料",
        onBack = onBack,
        trailing = {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (nick.isBlank() || uploading) ImColors.hairline else ImColors.green)
                    .clickable(enabled = nick.isNotBlank() && !uploading) {
                        onSave(
                            nick.trim(),
                            seed,
                            signature.trim(),
                            avatarUrl,
                            campus.trim(),
                            department.trim(),
                            grade.trim(),
                            nudgeSuffix.trim(),
                            mbti.trim().uppercase(),
                            socialManual.trim()
                        )
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (uploading) "上传中" else "保存",
                    color = if (nick.isBlank() || uploading) ImColors.textMuted else Color.White,
                    fontSize = 14.sp
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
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
                        .clickable(enabled = !uploading) { showAvatarPicker = true }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("头像", color = ImColors.text, fontSize = 16.sp)
                        Text(
                            text = if (uploading) "头像上传中…" else "点击上传图片头像",
                            color = ImColors.textMuted,
                            fontSize = 11.sp
                        )
                    }
                    if (avatarUrl.isNotBlank()) {
                        Text(
                            text = "清除",
                            color = ImColors.link,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clickable { avatarUrl = "" }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    ImAvatar(
                        text = nick.ifBlank { "?" },
                        seed = seed,
                        size = 52.dp,
                        avatarUrl = avatarUrl
                    )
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
            ImSectionLabel("校园名片（用于广场「只看本校区」与徽章展示）")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ImColors.surface, RoundedCornerShape(4.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenSchool)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.School,
                        contentDescription = null,
                        tint = ImColors.greenText,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("我的学校", color = ImColors.text, fontSize = 16.sp)
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = me?.schoolName.orEmpty().ifBlank { "未绑定" },
                        color = if (me?.schoolId.isNullOrBlank()) ImColors.textMuted else ImColors.textSub,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("›", color = ImColors.textMuted, fontSize = 18.sp)
                }
                ImDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("校区", color = ImColors.text, fontSize = 16.sp)
                    Spacer(Modifier.width(20.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (campus.isEmpty()) {
                            Text("如：主校区 / 东校区", color = ImColors.textMuted, fontSize = 15.sp, modifier = Modifier.align(Alignment.CenterEnd))
                        }
                        BasicTextField(
                            value = campus,
                            onValueChange = { campus = it.take(24) },
                            singleLine = true,
                            textStyle = TextStyle(color = ImColors.text, fontSize = 15.sp, textAlign = TextAlign.End),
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
                    Text("院系/专业", color = ImColors.text, fontSize = 16.sp)
                    Spacer(Modifier.width(20.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (department.isEmpty()) {
                            Text("如：计算机学院", color = ImColors.textMuted, fontSize = 15.sp, modifier = Modifier.align(Alignment.CenterEnd))
                        }
                        BasicTextField(
                            value = department,
                            onValueChange = { department = it.take(30) },
                            singleLine = true,
                            textStyle = TextStyle(color = ImColors.text, fontSize = 15.sp, textAlign = TextAlign.End),
                            cursorBrush = SolidColor(ImColors.green),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                ImDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("年级", color = ImColors.text, fontSize = 16.sp)
                        Spacer(Modifier.weight(1f))
                        Text(grade.ifBlank { "点选年级" }, color = if (grade.isBlank()) ImColors.textMuted else SquareColors.brandDeep, fontSize = 14.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SocialConfig.CAMPUS_GRADES.forEach { opt ->
                            val selected = grade == opt
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) SquareColors.brand else ImColors.fieldFill)
                                    .clickable { grade = if (selected) "" else opt }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(opt, color = if (selected) Color.White else ImColors.textSub, fontSize = 12.sp)
                            }
                        }
                    }
                }
                ImDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("拍一拍后缀", color = ImColors.text, fontSize = 16.sp)
                    Spacer(Modifier.width(20.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (nudgeSuffix.isEmpty()) {
                            Text("如：小脑袋 / 可爱狗头", color = ImColors.textMuted, fontSize = 15.sp, modifier = Modifier.align(Alignment.CenterEnd))
                        }
                        BasicTextField(
                            value = nudgeSuffix,
                            onValueChange = { nudgeSuffix = it.take(20) },
                            singleLine = true,
                            textStyle = TextStyle(color = ImColors.text, fontSize = 15.sp, textAlign = TextAlign.End),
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
                    Text("MBTI 人格", color = ImColors.text, fontSize = 16.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "⚡ 30秒快测",
                        color = ImColors.aiAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(ImColors.aiBubble)
                            .clickable { showMbtiQuiz = true }
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (mbti.isEmpty()) {
                            Text("如 INFP / ENTP", color = ImColors.textMuted, fontSize = 15.sp, modifier = Modifier.align(Alignment.CenterEnd))
                        }
                        BasicTextField(
                            value = mbti,
                            onValueChange = { mbti = it.take(8).uppercase() },
                            singleLine = true,
                            textStyle = TextStyle(color = ImColors.text, fontSize = 15.sp, textAlign = TextAlign.End),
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
                    Text("社交说明书", color = ImColors.text, fontSize = 16.sp)
                    Spacer(Modifier.width(16.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (socialManual.isEmpty()) {
                            Text("熟了话很多，欢迎约羽毛球", color = ImColors.textMuted, fontSize = 14.sp, modifier = Modifier.align(Alignment.CenterEnd))
                        }
                        BasicTextField(
                            value = socialManual,
                            onValueChange = { socialManual = it.take(120) },
                            singleLine = true,
                            textStyle = TextStyle(color = ImColors.text, fontSize = 14.sp, textAlign = TextAlign.End),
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
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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

    if (showMbtiQuiz) {
        MbtiQuizDialog(
            onDismiss = { showMbtiQuiz = false },
            onResult = { res ->
                mbti = res
                showMbtiQuiz = false
            }
        )
    }
    if (showAvatarPicker) {
        ImImagePickerDialog(
            title = "选择头像",
            maxSelection = 1,
            onDismiss = { showAvatarPicker = false },
            onPicked = { uris ->
                uris.firstOrNull()?.let { uri ->
                    onUploadAvatar(uri) { fileId ->
                        if (!fileId.isNullOrBlank()) avatarUrl = fileId
                    }
                }
            }
        )
    }
}

// ------------------------------------------------------------------ 发表动态

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PostComposerPage(
    title: String = "发表",
    hint: String = "这一刻的想法…",
    me: SocialProfile? = null,
    existing: SocialPost? = null,
    initialTag: String = "",
    initialText: String = "",
    initialCard: CardPayload? = null,
    draftId: String = "",
    initialDraft: SocialPostDraft? = null,
    initialVisibility: String = "school",
    initialClubId: String = "",
    uploading: Boolean = false,
    onBack: () -> Unit,
    onOpenSchool: () -> Unit = {},
    onUploadMedia: (Uri, String, (String?) -> Unit) -> Unit,
    onPolish: ((String, (String?) -> Unit) -> Unit)? = null,
    onRewriteStyles: ((String, (List<Pair<String, String>>) -> Unit) -> Unit)? = null,
    onAiGenerateCard: ((String, (CardPayload?, String?) -> Unit) -> Unit)? = null,
    onSaveDraft: ((SocialPostDraft, String) -> Unit)? = null,
    onPublish: (SocialPostDraft, () -> Unit) -> Unit
) {
    val state = remember(
        existing?.id,
        draftId,
        me?.uid,
        me?.schoolId,
        initialText,
        initialCard,
        initialTag,
        initialVisibility,
        initialClubId
    ) {
        PostComposerState(
            title = title,
            hint = hint,
            me = me,
            existing = existing,
            initialTag = initialTag,
            initialText = initialText,
            initialCard = initialCard,
            initialVisibility = initialVisibility,
            initialClubId = initialClubId
        )
    }
    state.Content(
        uploading = uploading,
        draftId = draftId,
        initialDraft = initialDraft,
        onBack = onBack,
        onOpenSchool = onOpenSchool,
        onUploadMedia = onUploadMedia,
        onPolish = onPolish,
        onRewriteStyles = onRewriteStyles,
        onAiGenerateCard = onAiGenerateCard,
        onSaveDraft = onSaveDraft,
        onPublish = onPublish
    )
}

/**
 * 发帖页状态集中放在类里：50 多个 remember 局部变量会让单个 composable 的寄存器数
 * 逼近 ART 校验器上限，线上出现过 VerifyError: copy-cat1。字段不占用方法寄存器。
 */
private class PostComposerState(
    val title: String,
    val hint: String,
    val me: SocialProfile?,
    val existing: SocialPost?,
    initialTag: String,
    initialText: String,
    initialCard: CardPayload?,
    initialVisibility: String,
    initialClubId: String
) {
    var text by mutableStateOf(existing?.text ?: initialText)
    val images = mutableStateListOf<String>().apply { addAll(existing?.images.orEmpty()) }
    val videos = mutableStateListOf<String>().apply { addAll(existing?.videos.orEmpty()) }
    val cards = mutableStateListOf<CardPayload>().apply {
        addAll(existing?.cards.orEmpty())
        if (existing == null && initialCard != null && none { it.title == initialCard.title && it.type == initialCard.type }) {
            add(initialCard)
        }
    }
    var category by mutableStateOf(existing?.category ?: SocialConfig.POST_CATEGORIES.first())
    val clubId: String = existing?.clubId ?: initialClubId
    // 发布归属：本校 / 公共广场。编辑时沿用原帖，避免编辑时误把本校帖搬到公共池。
    var visibility by mutableStateOf(
        run {
            val preferred = existing?.visibility?.takeIf { it == "public" || it == "school" }
                ?: initialVisibility.takeIf { it == "public" || it == "school" }
                ?: "school"
            if (existing == null && me?.schoolId.isNullOrBlank()) "public" else preferred
        }
    )
    val tags = mutableStateListOf<String>().apply {
        addAll(existing?.tags.orEmpty())
        val cleanInit = initialTag.trim()
        if (existing == null && cleanInit.isNotBlank() && cleanInit !in this) {
            add(cleanInit)
        }
    }
    var showCategoryPicker by mutableStateOf(false)
    var showVisibilityPicker by mutableStateOf(false)
    var showTagPicker by mutableStateOf(false)
    var showProductEditor by mutableStateOf(false)
    var showActivityEditor by mutableStateOf(false)
    var showCardCreator by mutableStateOf(false)
    var editingCardIndex by mutableStateOf<Int?>(null)
    var activeModuleDialog by mutableStateOf<String?>(null)
    var showDraftRestoredBanner by mutableStateOf(false)
    var confirmExitDraft by mutableStateOf(false)
    var anonymous by mutableStateOf(existing?.anonymous ?: false)
    var lostFound by mutableStateOf(existing?.lostFound)
    var errand by mutableStateOf(existing?.errand)
    var courseReview by mutableStateOf(existing?.courseReview)
    var carpool by mutableStateOf(existing?.carpool)
    var foodReview by mutableStateOf(existing?.foodReview)
    var wanted by mutableStateOf(existing?.wanted)
    var withProduct by mutableStateOf(existing?.product != null)
    var withActivity by mutableStateOf(existing?.activity != null)
    var activityTitle by mutableStateOf(existing?.activity?.title.orEmpty())
    var activityTime by mutableStateOf(existing?.activity?.timeText.orEmpty())
    var activityStartAt by mutableLongStateOf(existing?.activity?.startAt ?: 0L)
    var activityPlace by mutableStateOf(existing?.activity?.place.orEmpty())
    var activityMax by mutableStateOf((existing?.activity?.maxMembers ?: 4).toString())
    var productTitle by mutableStateOf(existing?.product?.title.orEmpty())
    var productPrice by mutableStateOf(existing?.product?.let { yuanText(it.priceCents) }.orEmpty())
    var productCampus by mutableStateOf(existing?.product?.campus.orEmpty())
    var productCategory by mutableStateOf(
        existing?.product?.category ?: SocialConfig.MARKET_CATEGORIES.first()
    )
    var productCondition by mutableStateOf(
        existing?.product?.condition ?: SocialConfig.MARKET_CONDITIONS[2]
    )
    var allowComments by mutableStateOf(existing?.allowComments ?: true)
    var publishAt by mutableLongStateOf(existing?.publishAt ?: 0L)
    var commentToChat by mutableStateOf(existing?.commentToChat ?: false)
    var syncToProfile by mutableStateOf(existing?.syncToProfile ?: true)
    var polishing by mutableStateOf(false)
    var showStyleDialog by mutableStateOf(false)
    var rewritingStyles by mutableStateOf(false)
    var styleOptions by mutableStateOf<List<Pair<String, String>>>(emptyList())
    var uploadHint by mutableStateOf("")
    val pendingUploads = mutableStateListOf<ComposerPendingUpload>()

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    fun Content(
        uploading: Boolean,
        draftId: String,
        initialDraft: SocialPostDraft?,
        onBack: () -> Unit,
        onOpenSchool: () -> Unit,
        onUploadMedia: (Uri, String, (String?) -> Unit) -> Unit,
        onPolish: ((String, (String?) -> Unit) -> Unit)?,
        onRewriteStyles: ((String, (List<Pair<String, String>>) -> Unit) -> Unit)?,
        onAiGenerateCard: ((String, (CardPayload?, String?) -> Unit) -> Unit)?,
        onSaveDraft: ((SocialPostDraft, String) -> Unit)?,
        onPublish: (SocialPostDraft, () -> Unit) -> Unit
    ) {
    val context = LocalContext.current
    val draftJson = remember { Json { ignoreUnknownKeys = true; encodeDefaults = true } }
    val draftKey = "draft_${me?.uid.orEmpty()}"
    val draftPrefs = remember(context) {
        context.getSharedPreferences("social_post_drafts", Context.MODE_PRIVATE)
    }

    fun beginUpload(uri: Uri, kind: String) {
        val id = "pending_${System.nanoTime()}"
        pendingUploads.add(ComposerPendingUpload(id = id, uri = uri, kind = kind))
        uploadHint = ""
        onUploadMedia(uri, kind) { fileId ->
            val stillTracked = pendingUploads.any { it.id == id }
            pendingUploads.removeAll { it.id == id }
            if (!fileId.isNullOrBlank() && stillTracked) {
                if (kind == "video") {
                    if (videos.size < 3) videos.add(fileId)
                } else if (images.size < 9) {
                    images.add(fileId)
                }
            } else if (stillTracked) {
                val index = pendingUploads.indexOfFirst { it.id == id }
                if (index >= 0) {
                    pendingUploads[index] = pendingUploads[index].copy(failed = true)
                }
                uploadHint = if (kind == "video") {
                    "视频上传失败，点缩略图重试"
                } else {
                    "图片上传失败，点缩略图重试"
                }
            }
        }
    }

    fun retryUpload(upload: ComposerPendingUpload) {
        pendingUploads.removeAll { it.id == upload.id }
        beginUpload(upload.uri, upload.kind)
    }

    val productPriceCents = parseYuanPrice(productPrice)
    val schoolBound = !me?.schoolId.isNullOrBlank()
    val productReady = !withProduct ||
        (visibility == "school" && schoolBound &&
            productTitle.isNotBlank() && productPriceCents != null)
    val activityReady = !withActivity || activityTitle.isNotBlank()
    val hasContent = text.isNotBlank() || images.isNotEmpty() || videos.isNotEmpty() ||
        cards.isNotEmpty() || (withProduct && productTitle.isNotBlank()) ||
        (withActivity && activityTitle.isNotBlank()) ||
        lostFound != null || errand != null || courseReview != null ||
        carpool != null || foodReview != null || wanted != null
    // 本校帖必须已绑定学校；公共帖不限制学校，但永远不能挂商品。
    val schoolReady = visibility == "public" || schoolBound
    val canPost = hasContent && productReady && activityReady && schoolReady
    val busy = uploading || polishing || pendingUploads.isNotEmpty()

    fun buildCurrentDraft(): SocialPostDraft = SocialPostDraft(
        text = text.trim(),
        images = images.toList(),
        videos = videos.toList(),
        cards = cards.toList(),
        category = category,
        tags = tags.toList(),
        product = if (visibility == "school" && withProduct && productPriceCents != null) {
            SocialPostProduct(
                title = productTitle.trim(),
                priceCents = productPriceCents,
                condition = productCondition,
                category = productCategory,
                campus = productCampus.trim()
            )
        } else null,
        activity = if (withActivity && activityTitle.isNotBlank()) {
            SocialPostActivity(
                title = activityTitle.trim(),
                timeText = activityTime.trim(),
                startAt = activityStartAt,
                place = activityPlace.trim(),
                maxMembers = activityMax.toIntOrNull()?.coerceIn(2, 50) ?: 4,
                members = existing?.activity?.members.orEmpty(),
                groupConvId = existing?.activity?.groupConvId.orEmpty()
            )
        } else null,
        lostFound = lostFound,
        errand = errand,
        courseReview = courseReview,
        carpool = carpool,
        foodReview = foodReview,
        wanted = wanted,
        anonymous = anonymous,
        campus = me?.campus.orEmpty(),
        visibility = visibility,
        clubId = clubId,
        publishAt = publishAt,
        allowComments = allowComments,
        commentToChat = if (anonymous || !allowComments) false else commentToChat,
        syncToProfile = if (anonymous) false else syncToProfile
    )

    fun clearSavedDraft() {
        draftPrefs.edit().remove(draftKey).apply()
        showDraftRestoredBanner = false
    }

    fun pickPublishAt() {
        val fmt = SimpleDateFormat("M月d日 HH:mm", Locale.getDefault())
        val seed = Calendar.getInstance().apply {
            timeInMillis = if (publishAt > 0L) publishAt else (System.currentTimeMillis() + 3600_000L)
        }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                val base = Calendar.getInstance().apply {
                    timeInMillis = seed.timeInMillis
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, day)
                }
                TimePickerDialog(
                    context,
                    { _, hour, minute ->
                        base.set(Calendar.HOUR_OF_DAY, hour)
                        base.set(Calendar.MINUTE, minute)
                        base.set(Calendar.SECOND, 0)
                        base.set(Calendar.MILLISECOND, 0)
                        val picked = base.timeInMillis
                        publishAt = if (picked <= System.currentTimeMillis() + 60_000L) {
                            0L
                        } else {
                            picked
                        }
                        if (publishAt > 0L) {
                            AuraTip.success("已设为 " + fmt.format(Date(publishAt)) + " 发布")
                        }
                    },
                    seed.get(Calendar.HOUR_OF_DAY),
                    seed.get(Calendar.MINUTE),
                    true
                ).show()
            },
            seed.get(Calendar.YEAR),
            seed.get(Calendar.MONTH),
            seed.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    fun applyDraft(draft: SocialPostDraft) {
        text = draft.text
        images.clear()
        images.addAll(draft.images)
        videos.clear()
        videos.addAll(draft.videos)
        cards.clear()
        cards.addAll(draft.cards)
        category = draft.category.ifBlank { SocialConfig.POST_CATEGORIES.first() }
        tags.clear()
        tags.addAll(draft.tags)
        withProduct = draft.product != null
        productTitle = draft.product?.title.orEmpty()
        productPrice = draft.product?.let { yuanText(it.priceCents) }.orEmpty()
        productCampus = draft.product?.campus.orEmpty()
        productCategory = draft.product?.category ?: SocialConfig.MARKET_CATEGORIES.first()
        productCondition = draft.product?.condition ?: SocialConfig.MARKET_CONDITIONS[2]
        withActivity = draft.activity != null
        activityTitle = draft.activity?.title.orEmpty()
        activityTime = draft.activity?.timeText.orEmpty()
        activityStartAt = draft.activity?.startAt ?: 0L
        activityPlace = draft.activity?.place.orEmpty()
        activityMax = (draft.activity?.maxMembers ?: 4).toString()
        lostFound = draft.lostFound
        errand = draft.errand
        courseReview = draft.courseReview
        carpool = draft.carpool
        foodReview = draft.foodReview
        wanted = draft.wanted
        anonymous = draft.anonymous
        visibility = when {
            me?.schoolId.isNullOrBlank() -> "public"
            draft.visibility == "public" -> "public"
            else -> "school"
        }
        publishAt = draft.publishAt
        allowComments = draft.allowComments
        commentToChat = draft.commentToChat
        syncToProfile = draft.syncToProfile
    }

    LaunchedEffect(existing?.id, draftKey, draftId) {
        if (existing == null && initialDraft != null && draftId.isNotBlank()) {
            applyDraft(initialDraft)
            return@LaunchedEffect
        }
        if (existing == null) {
            val raw = draftPrefs.getString(draftKey, null)
            if (!raw.isNullOrBlank()) {
                val parsed = runCatching { draftJson.decodeFromString<SocialPostDraft>(raw) }.getOrNull()
                if (parsed != null && !hasContent) {
                    applyDraft(parsed)
                    showDraftRestoredBanner = true
                }
            }
        }
    }

    val handleClose: () -> Unit = {
        if (hasContent) {
            confirmExitDraft = true
        } else {
            onBack()
        }
    }

    BackHandler(enabled = hasContent && activeModuleDialog != "foodReview") {
        confirmExitDraft = true
    }

    val publishDraft: () -> Unit = {
        if (canPost && !busy) {
            val draft = buildCurrentDraft()
            onPublish(draft) {
                if (existing == null) clearSavedDraft()
            }
        }
    }

    var showImagePicker by remember { mutableStateOf(false) }
    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (videos.size >= 3) {
            uploadHint = "最多 3 个视频"
            return@rememberLauncherForActivityResult
        }
        beginUpload(uri, "video")
    }

    if (showImagePicker) {
        ImImagePickerDialog(
            title = "选择帖子图片",
            maxSelection = (9 - images.size - pendingUploads.count { it.kind == "image" }).coerceAtLeast(1),
            onDismiss = { showImagePicker = false },
            onPicked = { uris ->
                val room = (9 - images.size - pendingUploads.count { it.kind == "image" }).coerceAtLeast(0)
                if (room == 0) {
                    uploadHint = "最多 9 张图片"
                } else {
                    uris.take(room).forEach { uri -> beginUpload(uri, "image") }
                }
            }
        )
    }

    if (activeModuleDialog == "foodReview") {
        CampusFoodReviewEditorPage(
            initialFood = foodReview,
            onBack = { activeModuleDialog = null },
            onClear = {
                foodReview = null
                activeModuleDialog = null
            },
            onSave = { food ->
                foodReview = food
                if (category == "校园动态") category = "美食点评"
                activeModuleDialog = null
            }
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SquareColors.bg),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .background(ImColors.surface)
        ) {
        PostComposerTopBar(
            title = if (existing != null) "编辑动态" else "发布动态",
            subtitle = "广场 · 所有人可见",
            secondaryLabel = if (canPost && !busy) "存草稿" else "",
            onSecondary = {
                val draft = buildCurrentDraft()
                onSaveDraft?.invoke(draft, draftId)
                val encoded = runCatching { draftJson.encodeToString(draft) }.getOrNull()
                if (encoded != null) draftPrefs.edit().putString(draftKey, encoded).apply()
            },
            actionLabel = when {
                polishing -> "润色中"
                uploading -> "上传中"
                existing != null -> "保存"
                else -> "发布"
            },
            enabled = canPost && !busy,
            onClose = handleClose,
            onPublish = publishDraft
        )
        if (showDraftRestoredBanner) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SquareColors.brand.copy(alpha = 0.08f))
                    .padding(horizontal = 16.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "已恢复上次未发布的草稿",
                    color = SquareColors.brandDeep,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "清空",
                    color = ImColors.iconRed,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable {
                            clearSavedDraft()
                            applyDraft(SocialPostDraft())
                        }
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SquareAvatar(
                        text = me?.nickName.orEmpty().ifBlank { "?" },
                        seed = me?.avatarSeed ?: 0,
                        size = 38.dp
                    )
                    Spacer(Modifier.width(9.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = me?.nickName?.ifBlank { "我" } ?: "我",
                            color = SquareColors.ink,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text("公开发布到广场", color = SquareColors.muted, fontSize = 11.sp)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(SquareColors.bg)
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text("所有人可见", color = SquareColors.sub, fontSize = 10.sp)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .heightIn(min = 140.dp)
                ) {
                    if (text.isEmpty()) {
                        Text(hint, color = Color(0xFFA8B0AC), fontSize = 16.sp)
                    }
                    BasicTextField(
                        value = text,
                        onValueChange = { text = it.take(2000) },
                        textStyle = TextStyle(color = SquareColors.ink, fontSize = 16.sp, lineHeight = 26.sp),
                        cursorBrush = SolidColor(SquareColors.brand),
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${text.length} / 2000",
                        color = SquareColors.muted,
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.weight(1f))
                    if (onPolish != null) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(SquareColors.brandSoft)
                                .clickable(enabled = text.isNotBlank() && !busy) {
                                    polishing = true
                                    onPolish(text) { result ->
                                        polishing = false
                                        if (!result.isNullOrBlank()) text = result
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = if (text.isNotBlank() && !busy) SquareColors.brandDeep else SquareColors.muted,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (polishing) "AI 润色中…" else "AI 润色",
                                color = if (text.isNotBlank() && !busy) SquareColors.brandDeep else SquareColors.muted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (onRewriteStyles != null) {
                        Spacer(Modifier.width(6.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(ImColors.aiBubble)
                                .clickable(enabled = text.isNotBlank() && !busy) {
                                    showStyleDialog = true
                                    rewritingStyles = true
                                    styleOptions = emptyList()
                                    onRewriteStyles(text) { list ->
                                        rewritingStyles = false
                                        styleOptions = list
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "🎨 多风格改写",
                                color = if (text.isNotBlank() && !busy) ImColors.aiAccent else SquareColors.muted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                ComposerSection {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    images.forEachIndexed { index, fileId ->
                        ComposerImageTile(
                            fileId = fileId,
                            index = index,
                            onRemove = { images.removeAt(index) }
                        )
                    }
                    pendingUploads.forEach { upload ->
                        ComposerPendingUploadTile(
                            upload = upload,
                            onRetry = { retryUpload(upload) },
                            onRemove = { pendingUploads.removeAll { it.id == upload.id } }
                        )
                    }
                    videos.forEachIndexed { index, _ ->
                        ComposerVideoTile(
                            index = index,
                            onRemove = { videos.removeAt(index) }
                        )
                    }
                    if (images.size + pendingUploads.count { it.kind == "image" } < 9 && !polishing) {
                        ComposerAddMediaTile(
                            icon = Icons.Outlined.AddPhotoAlternate,
                            label = "图片"
                        ) { showImagePicker = true }
                    }
                    if (videos.size + pendingUploads.count { it.kind == "video" } < 3 && !polishing) {
                        ComposerAddMediaTile(
                            icon = Icons.Outlined.Videocam,
                            label = "视频"
                        ) {
                            videoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        }
                    }
                }

                cards.forEachIndexed { index, card ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "富卡片 ${index + 1} (${card.type})",
                            color = ImColors.textSub,
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "编辑",
                            color = SquareColors.brandDeep,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable {
                                    editingCardIndex = index
                                    showCardCreator = true
                                }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "移除",
                            color = ImColors.iconRed,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { cards.removeAt(index) }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
                        RichCard(card = card)
                    }
                }

                if (uploading) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 1.5.dp,
                            color = ImColors.green
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("正在上传媒体…", color = ImColors.textMuted, fontSize = 12.sp)
                    }
                }
                if (uploadHint.isNotBlank()) {
                    Text(
                        uploadHint,
                        color = ImColors.iconRed,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
                }

                ComposerSection {
                Text(
                    text = "补充信息",
                    color = SquareColors.muted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 6.dp)
                )
                HorizontalDivider(
                    color = ImColors.hairline,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(top = 0.dp)
                )

                PostComposerAttributeRow(
                    label = "发布到",
                    onClick = { showVisibilityPicker = true }
                ) {
                    if (visibility == "public") {
                        ComposerValueTag(text = "公共广场 · 所有学校可见", highlight = true)
                    } else {
                        ComposerValueTag(
                            text = if (schoolBound) {
                                "本校 · ${me?.schoolName.orEmpty().ifBlank { "我的学校" }}"
                            } else {
                                "本校（需先绑定学校）"
                            },
                            highlight = true
                        )
                    }
                }
                HorizontalDivider(
                    color = ImColors.hairline,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = 16.dp)
                )
                PostComposerAttributeRow(
                    label = "分类",
                    onClick = { showCategoryPicker = true }
                ) {
                    ComposerValueTag(text = category, highlight = true)
                }
                HorizontalDivider(
                    color = ImColors.hairline,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = 16.dp)
                )
                PostComposerAttributeRow(
                    label = "标签",
                    onClick = { showTagPicker = true }
                ) {
                    if (tags.isEmpty()) {
                        Text("添加标签", color = ImColors.textMuted, fontSize = 13.sp)
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            tags.forEach { tag ->
                                ComposerValueTag(text = "#$tag")
                            }
                        }
                    }
                }
                HorizontalDivider(
                    color = ImColors.hairline,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = 16.dp)
                )
                PostComposerAttributeRow(
                    label = "商品",
                    onClick = {
                        when {
                            visibility == "public" ->
                                run {
                                    uploadHint = "公共广场不支持商品，请先切换到本校广场"
                                    android.widget.Toast.makeText(
                                        context,
                                        "公共广场不支持商品，请先切换到本校广场",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            schoolBound -> showProductEditor = true
                            else -> onOpenSchool()
                        }
                    }
                ) {
                    if (!withProduct) {
                        Text(
                            when {
                                visibility == "public" -> "公共广场不支持商品"
                                schoolBound -> "添加商品信息（可选）"
                                else -> "绑定学校后可添加商品"
                            },
                            color = if (visibility == "public" || !schoolBound) {
                                ImColors.iconRed
                            } else {
                                ImColors.textMuted
                            },
                            fontSize = 13.sp
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ImColors.greenSoft)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = productTitle.ifBlank { "待填写商品信息" },
                                    color = ImColors.text,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = listOf(productCondition, productCampus)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · "),
                                    color = ImColors.textMuted,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (productPrice.isBlank()) "未定价" else "¥$productPrice",
                                color = ImColors.iconOrange,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                HorizontalDivider(
                    color = ImColors.hairline,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(top = 4.dp)
                )
                PostComposerAttributeRow(
                    label = "组队",
                    onClick = { showActivityEditor = true }
                ) {
                    if (!withActivity) {
                        Text("发起组队 / 活动报名（可选）", color = ImColors.textMuted, fontSize = 13.sp)
                    } else {
                        Text(
                            text = "${activityTitle.ifBlank { "待填写" }} · 上限 ${activityMax.toIntOrNull() ?: 4} 人",
                            color = SquareColors.brandDeep,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                HorizontalDivider(
                    color = ImColors.hairline,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = 16.dp)
                )
                PostComposerAttributeRow(
                    label = "富卡片",
                    onClick = {
                        if (cards.size < 5) {
                            editingCardIndex = null
                            showCardCreator = true
                        }
                    }
                ) {
                    Text(
                        text = if (cards.isEmpty()) "支持清单/统计/步骤/网页/HTML/UI树/AI生成（最多5张）"
                        else "已添加 ${cards.size}/5 张富卡片 · 点击继续添加",
                        color = if (cards.isEmpty()) ImColors.textMuted else SquareColors.brandDeep,
                        fontSize = 13.sp
                    )
                }
                HorizontalDivider(
                    color = ImColors.hairline,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = 16.dp)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("校园专属卡片（点击挂载）", color = ImColors.textSub, fontSize = 12.sp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        val mods = listOf(
                            Triple("lostFound", "失物招领", lostFound != null),
                            Triple("errand", "跑腿悬赏", errand != null),
                            Triple("courseReview", "选课评价", courseReview != null),
                            Triple("carpool", "拼车拼单", carpool != null),
                            Triple("foodReview", "美食点评", foodReview != null),
                            Triple("wanted", "求购闲置", wanted != null)
                        )
                        mods.forEach { (key, label, active) ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (active) SquareColors.brandSoft else ImColors.fieldFill)
                                    .border(1.dp, if (active) SquareColors.brand else Color.Transparent, RoundedCornerShape(14.dp))
                                    .clickable { activeModuleDialog = key }
                                    .padding(horizontal = 11.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = if (active) "✓ $label" else "+ $label",
                                    color = if (active) SquareColors.brandDeep else SquareColors.sub,
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(
                    color = ImColors.hairline,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(top = 4.dp)
                )
                ComposerSwitchRow(
                    title = "匿名发布（树洞 / 表白墙模式）",
                    subtitle = "隐藏头像与主页入口，对外展示随机匿名花名",
                    checked = anonymous,
                    onCheckedChange = {
                        anonymous = it
                        if (it) {
                            syncToProfile = false
                            commentToChat = false
                            if (category == "校园动态") category = "表白树洞"
                        }
                    }
                )
                HorizontalDivider(
                    color = ImColors.hairline,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = 16.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "定时发布",
                            color = ImColors.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            if (publishAt > 0L) {
                                SimpleDateFormat("M月d日 HH:mm", Locale.getDefault())
                                    .format(Date(publishAt)) + " 自动发布"
                            } else {
                                "立即发布；也可以选一个时间，到点再出现在广场"
                            },
                            color = ImColors.textMuted,
                            fontSize = 12.sp
                        )
                    }
                    if (publishAt > 0L) {
                        TextButton(onClick = { publishAt = 0L }) {
                            Text("取消", color = ImColors.textMuted, fontSize = 12.sp)
                        }
                    }
                    TextButton(onClick = { pickPublishAt() }) {
                        Text(
                            if (publishAt > 0L) "修改" else "选择时间",
                            color = ImColors.greenText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                HorizontalDivider(
                    color = ImColors.hairline,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = 16.dp)
                )
                ComposerSwitchRow(
                    title = "允许评论",
                    subtitle = "同学可以直接在帖子下回复你",
                    checked = allowComments,
                    onCheckedChange = {
                        allowComments = it
                        if (!it) commentToChat = false
                    }
                )
                HorizontalDivider(
                    color = ImColors.hairline,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = 16.dp)
                )
                ComposerSwitchRow(
                    title = "仅评论后允许私聊",
                    subtitle = "开启后，他人需先在本帖下发表评论才能私聊你",
                    checked = commentToChat,
                    onCheckedChange = {
                        commentToChat = it
                        if (it) {
                            allowComments = true
                            anonymous = false
                        }
                    }
                )
                HorizontalDivider(
                    color = ImColors.hairline,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = 16.dp)
                )
                ComposerSwitchRow(
                    title = "同步到我的主页",
                    subtitle = "让朋友点进主页也能看到这条动态",
                    checked = syncToProfile,
                    onCheckedChange = { syncToProfile = it }
                )
                if (existing != null && existing.updatedAt > 0) {
                    Text(
                        "这条帖子编辑过，保存后会显示「已编辑」",
                        color = ImColors.textMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                }
                Spacer(Modifier.height(24.dp))
                }
            }
        PostComposerDock(
            imageEnabled = !busy && images.size < 9,
            videoEnabled = !busy && videos.size < 3,
            publishEnabled = canPost && !busy,
            schoolBound = schoolBound,
            productEnabled = visibility == "school",
            onImage = { showImagePicker = true },
            onVideo = {
                videoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                )
            },
            onTag = { showTagPicker = true },
            onProduct = { showProductEditor = true },
            onProductBlocked = {
                uploadHint = "公共广场不支持商品，请先切换到本校广场"
                android.widget.Toast.makeText(
                    context,
                    "公共广场不支持商品，请先切换到本校广场",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            },
            onOpenSchool = onOpenSchool,
            onPublish = publishDraft
        )
        }
    }

    ComposerSection {
    if (showCategoryPicker) {
        PostCategoryPickerDialog(
            current = category,
            categories = if (visibility == "public") {
                SocialConfig.POST_CATEGORIES.filter { it != "闲置交易" }
            } else {
                SocialConfig.POST_CATEGORIES
            },
            onSelect = { selected ->
                category = selected
                if (withProduct && selected == "校园动态") category = "闲置交易"
            },
            onDismiss = { showCategoryPicker = false }
        )
    }
    if (showVisibilityPicker) {
        PostVisibilityPickerDialog(
            current = visibility,
            schoolBound = schoolBound,
            schoolName = me?.schoolName.orEmpty(),
            onSelect = { target ->
                if (target == "school" && !schoolBound) {
                    showVisibilityPicker = false
                    onOpenSchool()
                } else {
                    visibility = target
                    if (target == "public") {
                        if (withProduct) {
                            withProduct = false
                            productTitle = ""
                            productPrice = ""
                            productCampus = ""
                            uploadHint = "已切换到公共广场，商品信息已移除（公共广场不支持交易）"
                        }
                        if (category == "闲置交易") category = "校园动态"
                    }
                    showVisibilityPicker = false
                }
            },
            onDismiss = { showVisibilityPicker = false }
        )
    }
    if (showTagPicker) {
        PostTagPickerDialog(tags = tags, onDismiss = { showTagPicker = false })
    }
    if (showStyleDialog) {
        AiStyleRewriteDialog(
            loading = rewritingStyles,
            options = styleOptions,
            onDismiss = { showStyleDialog = false },
            onSelect = { chosen ->
                text = chosen.take(2000)
                showStyleDialog = false
            }
        )
    }
    if (showProductEditor) {
        PostProductEditorDialog(
            enabled = withProduct,
            schoolBound = schoolBound,
            schoolName = me?.schoolName.orEmpty(),
            initialTitle = productTitle,
            initialPrice = productPrice,
            initialCampus = productCampus,
            initialCategory = productCategory,
            initialCondition = productCondition,
            onDismiss = { showProductEditor = false },
            onOpenSchool = {
                showProductEditor = false
                onOpenSchool()
            },
            onSave = { product ->
                withProduct = product != null
                if (product != null) {
                    productTitle = product.title
                    productPrice = yuanText(product.priceCents)
                    productCampus = product.campus
                    productCategory = product.category
                    productCondition = product.condition
                    if (category == "校园动态") category = "闲置交易"
                }
                showProductEditor = false
            }
        )
    }
    if (showActivityEditor) {
        PostActivityEditorDialog(
            enabled = withActivity,
            initialTitle = activityTitle,
            initialTime = activityTime,
            initialStartAt = activityStartAt,
            initialPlace = activityPlace,
            initialMax = activityMax,
            onDismiss = { showActivityEditor = false },
            onSave = { act ->
                withActivity = act != null
                if (act != null) {
                    activityTitle = act.title
                    activityTime = act.timeText
                    activityStartAt = act.startAt
                    activityPlace = act.place
                    activityMax = act.maxMembers.toString()
                    if (category == "校园动态") category = "组队"
                }
                showActivityEditor = false
            }
        )
    }
    if (showCardCreator) {
        PostCardBuilderDialog(
            initial = editingCardIndex?.let { cards.getOrNull(it) },
            onAiGenerate = onAiGenerateCard,
            onDismiss = {
                editingCardIndex = null
                showCardCreator = false
            },
            onSave = { card ->
                val idx = editingCardIndex
                if (idx != null && idx in cards.indices) {
                    cards[idx] = card
                } else if (cards.size < 5) {
                    cards.add(card)
                }
                editingCardIndex = null
                showCardCreator = false
            }
        )
    }
    activeModuleDialog?.takeIf { it != "foodReview" }?.let { modKey ->
        CampusModuleEditorDialog(
            moduleType = modKey,
            initialLostFound = lostFound,
            initialErrand = errand,
            initialCourse = courseReview,
            initialCarpool = carpool,
            initialFood = foodReview,
            initialWanted = wanted,
            defaultCampus = me?.campus.orEmpty(),
            onDismiss = { activeModuleDialog = null },
            onClear = {
                when (modKey) {
                    "lostFound" -> lostFound = null
                    "errand" -> errand = null
                    "courseReview" -> courseReview = null
                    "carpool" -> carpool = null
                    "foodReview" -> foodReview = null
                    "wanted" -> wanted = null
                }
                activeModuleDialog = null
            },
            onSaveLostFound = {
                lostFound = it
                if (category == "校园动态") category = "失物招领"
                activeModuleDialog = null
            },
            onSaveErrand = {
                errand = it
                if (category == "校园动态") category = "跑腿互助"
                activeModuleDialog = null
            },
            onSaveCourse = {
                courseReview = it
                if (category == "校园动态") category = "选课评价"
                activeModuleDialog = null
            },
            onSaveCarpool = {
                carpool = it
                if (category == "校园动态") category = "组队"
                activeModuleDialog = null
            },
            onSaveFood = {
                foodReview = it
                if (category == "校园动态") category = "美食点评"
                activeModuleDialog = null
            },
            onSaveWanted = {
                wanted = it
                if (category == "校园动态") category = "闲置交易"
                activeModuleDialog = null
            }
        )
    }
    if (confirmExitDraft) {
        ImChoiceDialog(
            title = "保存本次编辑？",
            subtitle = "直接退出会丢失当前编辑的内容",
            options = listOf(
                ImDialogChoice(label = "保存草稿", hint = "下次打开发帖时自动恢复", emoji = "💾"),
                ImDialogChoice(label = "不保存退出", hint = "本次修改将丢失", emoji = "🗑", danger = true),
                ImDialogChoice(label = "继续编辑", hint = "返回发帖页面", emoji = "↩")
            ),
            onSelect = { index ->
                when (index) {
                    0 -> {
                        val draft = buildCurrentDraft()
                        val encoded = runCatching { draftJson.encodeToString(draft) }.getOrNull()
                        if (encoded != null) {
                            draftPrefs.edit().putString(draftKey, encoded).apply()
                        }
                        onSaveDraft?.invoke(draft, draftId)
                        confirmExitDraft = false
                        onBack()
                    }
                    1 -> {
                        clearSavedDraft()
                        confirmExitDraft = false
                        onBack()
                    }
                    else -> confirmExitDraft = false
                }
            },
            onDismiss = { confirmExitDraft = false }
        )
    }
    }
}
}

/**
 * 透明分组：把一段 UI 编译进独立的 lambda 方法，降低单个 composable 的寄存器压力。
 * 线上曾因 PostComposerPage 的 216 寄存器 × 16186 指令超过 ART 校验上限而
 * VerifyError: copy-cat1，拆组后每个方法都远低于阈值。不产生任何布局节点。
 */
@Composable
private fun ComposerSection(content: @Composable () -> Unit) {
    content()
}

@Composable
private fun PostActivityEditorDialog(
    enabled: Boolean,
    initialTitle: String,
    initialTime: String,
    initialStartAt: Long,
    initialPlace: String,
    initialMax: String,
    onDismiss: () -> Unit,
    onSave: (SocialPostActivity?) -> Unit
) {
    var actEnabled by remember { mutableStateOf(enabled) }
    var title by remember { mutableStateOf(initialTitle) }
    var time by remember { mutableStateOf(initialTime) }
    var startAt by remember { mutableLongStateOf(initialStartAt) }
    var place by remember { mutableStateOf(initialPlace) }
    var maxStr by remember { mutableStateOf(initialMax) }
    var error by remember { mutableStateOf("") }
    val context = LocalContext.current
    val timeFormat = remember { SimpleDateFormat("M月d日 HH:mm", Locale.getDefault()) }

    fun pickStartAt() {
        val seed = Calendar.getInstance().apply {
            timeInMillis = if (startAt > 0L) startAt else (System.currentTimeMillis() + 60 * 60 * 1000L)
        }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                val base = Calendar.getInstance().apply {
                    timeInMillis = seed.timeInMillis
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, day)
                }
                TimePickerDialog(
                    context,
                    { _, hour, minute ->
                        base.set(Calendar.HOUR_OF_DAY, hour)
                        base.set(Calendar.MINUTE, minute)
                        base.set(Calendar.SECOND, 0)
                        base.set(Calendar.MILLISECOND, 0)
                        startAt = base.timeInMillis
                        if (time.isBlank()) time = timeFormat.format(Date(startAt))
                    },
                    seed.get(Calendar.HOUR_OF_DAY),
                    seed.get(Calendar.MINUTE),
                    true
                ).show()
            },
            seed.get(Calendar.YEAR),
            seed.get(Calendar.MONTH),
            seed.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    ImFormDialog(
        title = "组队 / 活动报名",
        subtitle = "在帖子里挂一张报名卡，同学可一键加入",
        onDismiss = onDismiss,
        primaryText = "完成",
        onPrimary = {
            when {
                !actEnabled -> onSave(null)
                title.isBlank() -> error = "请填写组队或活动主题"
                else -> {
                    val max = maxStr.toIntOrNull()?.coerceIn(2, 50) ?: 4
                    onSave(
                        SocialPostActivity(
                            title = title.trim(),
                            timeText = time.trim().ifBlank {
                                if (startAt > 0L) timeFormat.format(Date(startAt)) else ""
                            },
                            startAt = startAt,
                            place = place.trim(),
                            maxMembers = max
                        )
                    )
                }
            }
        }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("开启报名卡", color = ImColors.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(3.dp))
                Text("同学可一键报名并拉群", color = ImColors.textMuted, fontSize = 12.sp)
            }
            Switch(
                checked = actEnabled,
                onCheckedChange = { actEnabled = it; error = "" },
                colors = SwitchDefaults.colors(
                    checkedTrackColor = ImColors.green,
                    checkedThumbColor = Color.White
                )
            )
        }
        if (actEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(ImColors.hairline)
            )
            ComposerField("主题", title, "例如：周末图书馆刷高数 / 拼车去机场", { title = it.take(60) })
            ComposerField("时间（选填）", time, "例如：周六 14:00", { time = it.take(40) })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "开始时间（用于本地提醒）",
                        color = ImColors.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        if (startAt > 0L) {
                            timeFormat.format(Date(startAt)) + " · 开始前 1 天 / 1 小时提醒"
                        } else {
                            "未设置，选一个具体时间后在活动开始前提醒你"
                        },
                        color = ImColors.textMuted,
                        fontSize = 11.sp
                    )
                }
                if (startAt > 0L) {
                    TextButton(onClick = { startAt = 0L }) {
                        Text("清除", color = ImColors.textMuted, fontSize = 12.sp)
                    }
                }
                TextButton(onClick = { pickStartAt() }) {
                    Text("选择", color = ImColors.greenText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                ComposerField("地点（选填）", place, "东门集合", { place = it.take(40) }, Modifier.weight(1f))
                ComposerField(
                    "人数上限",
                    maxStr,
                    "2-50",
                    { v -> if (v.all { it.isDigit() } && v.length <= 2) maxStr = v },
                    Modifier.weight(1f)
                )
            }
        }
        if (error.isNotBlank()) {
            Text(error, color = ImColors.iconRed, fontSize = 12.sp)
        }
    }
}

@Composable
private fun PostComposerTopBar(
    title: String,
    subtitle: String,
    secondaryLabel: String = "",
    onSecondary: (() -> Unit)? = null,
    actionLabel: String,
    enabled: Boolean,
    onClose: () -> Unit,
    onPublish: () -> Unit
) {
    Column(modifier = Modifier.background(SquareColors.surface)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .heightIn(min = 56.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = "关闭",
                    tint = SquareColors.ink,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    color = SquareColors.ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(subtitle, color = SquareColors.muted, fontSize = 10.sp)
            }
            if (secondaryLabel.isNotBlank() && onSecondary != null) {
                Text(
                    text = secondaryLabel,
                    color = SquareColors.muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onSecondary)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (enabled) SquareColors.brand else SquareColors.line)
                    .clickable(enabled = enabled, onClick = onPublish)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = actionLabel,
                    color = if (enabled) Color.White else SquareColors.muted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
        HorizontalDivider(color = SquareColors.line, thickness = 0.5.dp)
    }
}

@Composable
private fun ComposerSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = ImColors.text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = ImColors.textMuted, fontSize = 10.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = SquareColors.brand,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color(0xFFD5D9D6),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun PostComposerDock(
    imageEnabled: Boolean,
    videoEnabled: Boolean,
    publishEnabled: Boolean,
    schoolBound: Boolean,
    productEnabled: Boolean,
    onImage: () -> Unit,
    onVideo: () -> Unit,
    onTag: () -> Unit,
    onProduct: () -> Unit,
    onProductBlocked: () -> Unit,
    onOpenSchool: () -> Unit,
    onPublish: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SquareColors.surface)
    ) {
        HorizontalDivider(color = SquareColors.line, thickness = 0.5.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ComposerDockAction(
                icon = Icons.Outlined.AddPhotoAlternate,
                label = "图片",
                enabled = imageEnabled,
                onClick = onImage
            )
            ComposerDockAction(
                icon = Icons.Outlined.Videocam,
                label = "视频",
                enabled = videoEnabled,
                onClick = onVideo
            )
            ComposerDockAction(
                icon = Icons.Outlined.Label,
                label = "标签",
                enabled = true,
                onClick = onTag
            )
            ComposerDockAction(
                icon = Icons.Outlined.Storefront,
                label = "商品",
                enabled = true,
                onClick = {
                    when {
                        !productEnabled -> onProductBlocked()
                        schoolBound -> onProduct()
                        else -> onOpenSchool()
                    }
                }
            )
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (publishEnabled) SquareColors.brand else SquareColors.line)
                    .clickable(enabled = publishEnabled, onClick = onPublish)
                    .padding(horizontal = 20.dp, vertical = 9.dp)
            ) {
                Text(
                    text = "发布",
                    color = if (publishEnabled) Color.White else SquareColors.muted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
private fun ComposerDockAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(52.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (enabled) SquareColors.sub else SquareColors.line,
            modifier = Modifier.size(19.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            color = if (enabled) SquareColors.muted else SquareColors.line,
            fontSize = 9.sp
        )
    }
}

@Composable
private fun ComposerPendingUploadTile(
    upload: ComposerPendingUpload,
    onRetry: () -> Unit,
    onRemove: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(82.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (upload.failed) ImColors.iconRed.copy(alpha = 0.1f) else SquareColors.bg)
            .clickable(enabled = upload.failed, onClick = onRetry),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (upload.failed) {
                Icon(
                    Icons.Outlined.Refresh,
                    contentDescription = "重试上传",
                    tint = ImColors.iconRed,
                    modifier = Modifier.size(21.dp)
                )
                Spacer(Modifier.height(4.dp))
                Text("上传失败", color = ImColors.iconRed, fontSize = 10.sp)
                Text("点此重试", color = ImColors.textMuted, fontSize = 10.sp)
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = SquareColors.brand
                )
                Spacer(Modifier.height(5.dp))
                Text("上传中", color = SquareColors.sub, fontSize = 10.sp)
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(18.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.Close,
                contentDescription = "取消上传",
                tint = Color.White,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

@Composable
private fun ComposerImageTile(
    fileId: String,
    index: Int,
    onRemove: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(82.dp)
            .clip(RoundedCornerShape(12.dp))
    ) {
        SocialMediaImage(
            fileId = fileId,
            modifier = Modifier.fillMaxSize(),
            contentDescription = "图片 ${index + 1}",
            decodeMaxDim = 240
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(18.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.Close,
                contentDescription = "移除图片",
                tint = Color.White,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

@Composable
private fun ComposerVideoTile(
    index: Int,
    onRemove: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(82.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(SquareColors.bg)
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Outlined.Videocam,
                contentDescription = null,
                tint = SquareColors.sub,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text("视频 ${index + 1}", color = SquareColors.sub, fontSize = 10.sp)
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(18.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.Close,
                contentDescription = "移除视频",
                tint = Color.White,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

@Composable
private fun ComposerAddMediaTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .size(82.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(SquareColors.surface)
            .border(1.dp, SquareColors.dashed, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(25.dp)
                .clip(CircleShape)
                .background(SquareColors.bg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = SquareColors.sub,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = label,
            color = SquareColors.muted,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun PostComposerAttributeRow(
    label: String,
    onClick: () -> Unit,
    value: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = SquareColors.sub,
            fontSize = 12.sp,
            modifier = Modifier.width(44.dp)
        )
        Box(modifier = Modifier.weight(1f)) {
            value()
        }
        Spacer(Modifier.width(8.dp))
        Text("›", color = Color(0xFFC3CBC6), fontSize = 22.sp)
    }
}

@Composable
private fun ComposerValueTag(
    text: String,
    highlight: Boolean = false
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (highlight) SquareColors.brandSoft else SquareColors.bg)
            .padding(horizontal = 7.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = if (highlight) SquareColors.brandDeep else SquareColors.sub,
            fontSize = 11.sp,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PostCategoryPickerDialog(
    current: String,
    categories: List<String>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择分类") },
        text = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { item ->
                    ComposerChip(item, current == item) {
                        onSelect(item)
                        onDismiss()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        }
    )
}

@Composable
private fun PostVisibilityPickerDialog(
    current: String,
    schoolBound: Boolean,
    schoolName: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("发布到") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    Triple(
                        "school",
                        "本校广场",
                        if (schoolBound) {
                            "${schoolName.ifBlank { "我的学校" }} · 仅同校同学可见"
                        } else {
                            "尚未绑定学校，绑定后才能发布"
                        }
                    ),
                    Triple(
                        "public",
                        "公共广场",
                        "所有学校的同学都能看到 · 独立内容池"
                    )
                ).forEach { (key, title, subtitle) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (current == key) SquareColors.brandSoft else SquareColors.bg
                            )
                            .clickable { onSelect(key) }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                color = if (current == key) SquareColors.brandDeep else SquareColors.ink,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = subtitle,
                                color = SquareColors.muted,
                                fontSize = 11.sp
                            )
                        }
                        if (current == key) {
                            Icon(
                                Icons.Outlined.Check,
                                contentDescription = null,
                                tint = SquareColors.brandDeep,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PostTagPickerDialog(
    tags: MutableList<String>,
    onDismiss: () -> Unit
) {
    var input by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加标签") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(ImColors.press)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (input.isBlank()) {
                            Text(
                                "输入自定义标签",
                                color = ImColors.textMuted,
                                fontSize = 13.sp
                            )
                        }
                        BasicTextField(
                            value = input,
                            onValueChange = { input = it.take(12) },
                            singleLine = true,
                            textStyle = TextStyle(color = ImColors.text, fontSize = 13.sp),
                            cursorBrush = SolidColor(ImColors.green),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = { addPostTag(input, tags) { input = "" } }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text(
                        "添加",
                        color = if (input.isBlank() || tags.size >= 5) ImColors.textMuted else ImColors.link,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(enabled = input.isNotBlank() && tags.size < 5) {
                                addPostTag(input, tags) { input = "" }
                            }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text("推荐标签", color = ImColors.textMuted, fontSize = 11.sp)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    (tags + SocialConfig.POST_TAGS.filter { it !in tags }).forEach { item ->
                        val selected = item in tags
                        ComposerChip(
                            text = if (selected) "#$item ×" else "#$item",
                            selected = selected
                        ) {
                            if (selected) {
                                tags.remove(item)
                            } else if (tags.size < 5) {
                                tags.add(item)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "已选 ${tags.size}/5，最多添加 5 个标签",
                    color = ImColors.textMuted,
                    fontSize = 11.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("完成")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PostProductEditorDialog(
    enabled: Boolean,
    schoolBound: Boolean,
    schoolName: String,
    initialTitle: String,
    initialPrice: String,
    initialCampus: String,
    initialCategory: String,
    initialCondition: String,
    onDismiss: () -> Unit,
    onOpenSchool: () -> Unit,
    onSave: (SocialPostProduct?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var productEnabled by remember { mutableStateOf(enabled) }
    var title by remember { mutableStateOf(initialTitle) }
    var price by remember { mutableStateOf(initialPrice) }
    var campus by remember { mutableStateOf(initialCampus) }
    var productCategory by remember { mutableStateOf(initialCategory) }
    var condition by remember { mutableStateOf(initialCondition) }
    var error by remember { mutableStateOf("") }
    var rulesAccepted by remember { mutableStateOf(false) }
    var rulesSynced by remember { mutableStateOf(false) }
    var rulesVersion by remember { mutableStateOf(1) }
    var savingRules by remember { mutableStateOf(false) }

    LaunchedEffect(productEnabled, schoolBound) {
        if (productEnabled && schoolBound && !rulesAccepted) {
            runCatching {
                com.pocketagent.app.data.social.SocialRepository.get(context)
                    .callSocial("market.rules")
            }.onSuccess {
                rulesAccepted = it["accepted"]?.jsonPrimitive?.booleanOrNull == true
                rulesSynced = rulesAccepted
                rulesVersion = it["version"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 1
            }
        }
    }

    ImFormDialog(
        title = "商品信息",
        subtitle = "商品卡会展示在帖子底部、标签上方",
        onDismiss = onDismiss,
        primaryText = if (savingRules) "保存中…" else "完成",
        onPrimary = {
            if (!productEnabled) {
                onSave(null)
            } else {
                val cents = parseYuanPrice(price)
                when {
                    !schoolBound -> error = "请先绑定学校后再发布商品"
                    title.isBlank() -> error = "请输入商品标题"
                    cents == null -> error = "价格格式不对"
                    !rulesAccepted -> error = "请先阅读并同意集市规则"
                    else -> {
                        val product = SocialPostProduct(
                            title = title.trim(),
                            priceCents = cents,
                            condition = condition,
                            category = productCategory,
                            campus = campus.trim()
                        )
                        if (rulesSynced) {
                            onSave(product)
                        } else {
                            savingRules = true
                            scope.launch {
                                runCatching {
                                    com.pocketagent.app.data.social.SocialRepository.get(context)
                                        .callSocial("market.rules.accept")
                                }.onSuccess {
                                    rulesSynced = true
                                    error = ""
                                    onSave(product)
                                }.onFailure {
                                    error = it.message ?: "规则同意记录失败"
                                }
                                savingRules = false
                            }
                        }
                    }
                }
            }
        }
    ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("在帖子里添加商品", color = ImColors.text, fontSize = 14.sp)
                        Text(
                            if (schoolBound) {
                                "发布到：${schoolName.ifBlank { "我的学校" }}"
                            } else {
                                "发布商品前需要先绑定学校"
                            },
                            color = if (schoolBound) ImColors.textMuted else ImColors.iconRed,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = productEnabled && schoolBound,
                        enabled = schoolBound,
                        onCheckedChange = {
                            productEnabled = it
                            error = ""
                        }
                    )
                }
                if (!schoolBound) {
                    Spacer(Modifier.height(10.dp))
                    ImPrimaryButton(text = "去绑定学校", onClick = onOpenSchool)
                }
                if (productEnabled && schoolBound) {
                    Spacer(Modifier.height(12.dp))
                    ComposerField(
                        label = "商品标题",
                        value = title,
                        placeholder = "例如：高数教材第七版，笔记齐全",
                        onChange = { if (it.length <= 60) title = it }
                    )
                    Spacer(Modifier.height(9.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        ComposerField(
                            label = "价格",
                            value = price,
                            placeholder = "0 表示免费送",
                            onChange = { value ->
                                if (value.length <= 9 && value.all { it.isDigit() || it == '.' }) {
                                    price = value
                                    error = ""
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ComposerField(
                            label = "交易地点",
                            value = campus,
                            placeholder = "三食堂门口",
                            onChange = { if (it.length <= 40) campus = it },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("商品分类", color = ImColors.textSub, fontSize = 12.sp)
                    Spacer(Modifier.height(7.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        SocialConfig.MARKET_CATEGORIES.forEach { item ->
                            ComposerChip(item, productCategory == item) {
                                productCategory = item
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("成色", color = ImColors.textSub, fontSize = 12.sp)
                    Spacer(Modifier.height(7.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        SocialConfig.MARKET_CONDITIONS.forEach { item ->
                            ComposerChip(item, condition == item) {
                                condition = item
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ImColors.press)
                            .clickable { rulesAccepted = !rulesAccepted }
                            .padding(11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (rulesAccepted) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
                            contentDescription = null,
                            tint = if (rulesAccepted) ImColors.greenText else ImColors.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            "我已阅读并同意集市规则 v$rulesVersion：平台仅提供信息撮合，不收款、不担保；禁止违禁品；纠纷可举报并申诉。",
                            color = ImColors.textSub,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (error.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(error, color = ImColors.iconRed, fontSize = 12.sp)
                }
        }
}

@Composable
private fun ComposerChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) ImColors.green else ImColors.press)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            color = if (selected) Color.White else ImColors.textSub,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun ComposerField(
    label: String,
    value: String,
    placeholder: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(ImColors.press)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(label, color = ImColors.textMuted, fontSize = 11.sp)
        Spacer(Modifier.height(3.dp))
        Box {
            if (value.isBlank()) {
                Text(placeholder, color = ImColors.textMuted, fontSize = 13.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = ImColors.text, fontSize = 13.sp),
                cursorBrush = SolidColor(ImColors.green),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun addPostTag(raw: String, tags: MutableList<String>, onAdded: () -> Unit) {
    val value = raw.trim().trimStart('#').take(12)
    if (value.isBlank() || value in tags || tags.size >= 5) return
    tags.add(value)
    onAdded()
}

private fun parseYuanPrice(raw: String): Long? {
    val value = raw.trim().removePrefix("¥").replace(",", "")
    if (value.isBlank()) return 0L
    val yuan = value.toDoubleOrNull() ?: return null
    if (yuan < 0 || yuan > 1_000_000) return null
    return (yuan * 100).roundToLong()
}

private fun yuanText(cents: Long): String {
    val safe = cents.coerceAtLeast(0)
    val yuan = safe / 100
    val fen = (safe % 100).toInt()
    return if (fen == 0) "$yuan" else "$yuan.${fen.toString().padStart(2, '0')}"
}

@Composable
private fun SocialPostCardPreview(card: CardPayload) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(ImColors.bg)
            .padding(6.dp)
    ) {
        com.pocketagent.app.ui.components.RichCard(card = card)
    }
}

// ------------------------------------------------------------------ 帖子详情

/** 帖子详情里的「热门话题」：灰底隔断 + 白卡，排行按关联动态数。 */
@Composable
private fun DetailsHotTopicsSection(
    topics: List<Pair<String, Int>>,
    onOpenTopic: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SquareColors.bg)
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SquareColors.surface)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "热门话题",
                    color = SquareColors.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "大家都在聊",
                    color = SquareColors.muted,
                    fontSize = 11.sp
                )
            }
            Spacer(Modifier.height(8.dp))
            topics.forEachIndexed { index, item ->
                val tag = item.first
                val count = item.second
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .auraSquish(pressedScale = 0.97f) { onOpenTopic(tag) }
                        .padding(vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(
                                if (index < 3) SquareColors.brandSoft else Color.Transparent
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${index + 1}",
                            color = if (index < 3) SquareColors.brandDeep else SquareColors.muted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "#$tag",
                        color = SquareColors.ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (count > 0) {
                        Text(
                            text = "$count 条",
                            color = SquareColors.muted,
                            fontSize = 11.sp
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = "›",
                        color = SquareColors.muted,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

private enum class CommentSort { HOT, TIME }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PostDetailPage(
    post: SocialPost,
    me: SocialProfile?,
    onBack: () -> Unit,
    onLike: () -> Unit,
    onToggleFavorite: () -> Unit = {},
    onOpenPerson: (SocialProfile) -> Unit = {},
    onToggleActivityJoin: () -> Unit = {},
    onCreateActivityGroup: () -> Unit = {},
    onClickTag: (String) -> Unit = {},
    onModuleAction: (String, String) -> Unit = { _, _ -> },
    onAcceptComment: (String, (String) -> Unit) -> Unit = { _, done -> done("") },
    onMakeOffer: (Long, String) -> Unit = { _, _ -> },
    onSummarizeCourse: (String) -> Unit = {},
    onAskFoodAi: (String) -> Unit = {},
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onLoad: ((List<SocialComment>, Boolean) -> Unit) -> Unit,
    onLoadMore: (Long, (List<SocialComment>, Boolean) -> Unit) -> Unit = { _, _ -> },
    onSend: (String, String?, Boolean, (String) -> Unit) -> Unit,
    onDeleteComment: (String, () -> Unit) -> Unit = { _, done -> done() },
    onLikeComment: (String, (Boolean, Int) -> Unit, () -> Unit) -> Unit = { _, _, _ -> },
    onReportComment: (String, String) -> Unit = { _, _ -> },
    onReport: (String) -> Unit = {},
    onFeedback: (String) -> Unit = {},
    onContactSeller: (String) -> Unit = {},
    onToggleProductSold: () -> Unit = {},
    onRecordTrade: (note: String) -> Unit = {},
    onOpenMarketOrders: () -> Unit = {},
    onShareToChat: () -> Unit = {},
    onAuditSafety: ((String) -> Unit) -> Unit = {},
    onOpenQuiz: (String) -> Unit = {},
    /** 评论区下方的「热门话题」：话题名 to 关联动态数（0 表示只有话题没有统计）。 */
    hotTopics: List<Pair<String, Int>> = emptyList()
) {
    val context = LocalContext.current
    val comments = remember { mutableStateListOf<SocialComment>() }
    val inputFocus = remember { FocusRequester() }
    var input by remember { mutableStateOf("") }
    var commentAnonymous by remember { mutableStateOf(false) }
    var showOfferDialog by remember { mutableStateOf(false) }
    var replyTarget by remember { mutableStateOf<SocialComment?>(null) }
    var replyFocusTick by remember { mutableStateOf(0) }
    var confirmDelete by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var reportOpen by remember { mutableStateOf(false) }
    var reportCommentTarget by remember { mutableStateOf<SocialComment?>(null) }
    var showSafetyAudit by remember { mutableStateOf(false) }
    var showTradeDialog by remember(post.id) { mutableStateOf(false) }
    var tradeNote by remember(post.id) { mutableStateOf("") }
    var auditingSafety by remember { mutableStateOf(false) }
    var safetyReport by remember { mutableStateOf("") }
    var commentsHasMore by remember(post.id) { mutableStateOf(false) }
    var commentsLoadingMore by remember(post.id) { mutableStateOf(false) }
    // 下拉刷新：重新拉一遍评论（帖子本体由上层列表刷新）。
    var refreshing by remember(post.id) { mutableStateOf(false) }
    var refreshTick by remember(post.id) { mutableStateOf(0) }
    var commentSort by remember(post.id) { mutableStateOf(CommentSort.TIME) }
    val commentsListState = rememberLazyListState()
    var favorited by remember(post.id, post.favorited) { mutableStateOf(post.favorited) }
    val toggleFavorite: () -> Unit = {
        favorited = !favorited
        onToggleFavorite()
    }
    fun toggleCommentLike(comment: SocialComment) {
        val index = comments.indexOfFirst { it.id == comment.id }
        if (index < 0) return
        val previous = comments[index]
        val optimisticLiked = !previous.liked
        comments[index] = previous.copy(
            liked = optimisticLiked,
            likeCount = (previous.likeCount + if (optimisticLiked) 1 else -1).coerceAtLeast(0)
        )
        onLikeComment(
            comment.id,
            { liked, count ->
                val nextIndex = comments.indexOfFirst { it.id == comment.id }
                if (nextIndex >= 0) {
                    comments[nextIndex] = comments[nextIndex].copy(liked = liked, likeCount = count)
                }
            },
            {
                val nextIndex = comments.indexOfFirst { it.id == comment.id }
                if (nextIndex >= 0) comments[nextIndex] = previous
            }
        )
    }
    val mine = post.mine ||
        (me != null && me.uid.isNotBlank() && post.author.uid == me.uid)
    var hasCommented by remember(post.id, post.commentedByMe) { mutableStateOf(post.commentedByMe) }
    var chatLockNotice by remember(post.id) { mutableStateOf(false) }
    val chatLocked = post.commentToChat && !mine && !hasCommented
    fun tryContactAuthor(prefill: String, onAllowed: () -> Unit = { onContactSeller(prefill) }) {
        if (chatLocked) {
            chatLockNotice = true
            runCatching { inputFocus.requestFocus() }
        } else {
            onAllowed()
        }
    }
    // 删除评论后 post.commentCount 是快照值，必须用本地覆盖值，否则数字不会跟着减。
    var commentCountOverride by remember(post.id) { mutableStateOf<Int?>(null) }
    val commentCount = commentCountOverride ?: maxOf(post.commentCount, comments.size)
    val baseThreads = buildCommentThreads(comments)
    val threads = if (commentSort == CommentSort.HOT) {
        baseThreads.sortedWith(
            compareByDescending<SocialCommentThread> { it.root.accepted }
                .thenByDescending { it.root.likeCount }
                .thenByDescending { it.replies.size }
                .thenByDescending { it.root.createdAt }
        )
    } else {
        baseThreads
    }
    // 触底自动加载更早的评论；底部那一行只作为失败后的手动重试入口。
    fun loadMoreComments() {
        if (commentsLoadingMore || !commentsHasMore) return
        val oldest = comments.minOfOrNull { it.createdAt } ?: 0L
        if (oldest <= 0L) {
            commentsHasMore = false
            return
        }
        commentsLoadingMore = true
        onLoadMore(oldest) { older, hasMore ->
            // 服务端按时间倒序返回，直接追加即可；
            // 这里再排序会让整个列表翻转、新内容跑到看不见的位置。
            val existing = comments.mapTo(mutableSetOf()) { it.id }
            comments.addAll(older.filter { it.id !in existing })
            commentsHasMore = hasMore
            commentsLoadingMore = false
        }
    }
    LaunchedEffect(commentsListState) {
        snapshotFlow {
            val info = commentsListState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: -1) to info.totalItemsCount
        }.collect { (lastVisible, total) ->
            if (total > 0 && lastVisible >= total - 3) loadMoreComments()
        }
    }
    val coverTint = rememberPostCoverTint(post.id, post.images.firstOrNull().orEmpty())

    LaunchedEffect(post.id, refreshTick) {
        onLoad { list, hasMore ->
            comments.clear()
            comments.addAll(list)
            commentsHasMore = hasMore
            refreshing = false
            if (list.any { it.mine || (me != null && me.uid.isNotBlank() && it.author.uid == me.uid) }) {
                hasCommented = true
            }
        }
    }

    // 兜底：服务端没回调时别让下拉动画一直转。
    LaunchedEffect(refreshTick) {
        if (refreshTick > 0) {
            kotlinx.coroutines.delay(4000)
            refreshing = false
        }
    }

    LaunchedEffect(replyFocusTick) {
        if (replyTarget != null) inputFocus.requestFocus()
    }

    ImPageScaffold(
        title = "详情",
        subtitle = null,
        onBack = onBack,
        // 顶栏和正文同色（白），高度收窄，视图更沉浸。
        topBarTint = ImColors.surface,
        compactTopBar = true,
        solidTopBar = true,
        trailing = {
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(40.dp)) {
                    Icon(
                        Icons.Outlined.MoreHoriz,
                        contentDescription = "更多",
                        tint = ImColors.text,
                        modifier = Modifier.size(21.dp)
                    )
                }
                ImDropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("转发到聊天") },
                        onClick = {
                            menuOpen = false
                            onShareToChat()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("🔊 朗读帖子") },
                        onClick = {
                            menuOpen = false
                            val headline = post.product?.title
                                ?: post.activity?.title
                                ?: post.courseReview?.courseName
                                ?: ""
                            val body = listOf(headline, post.text).filter { it.isNotBlank() }.joinToString("。")
                            if (body.isNotBlank()) SocialTtsHelper.speak(context, body)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("🛡️ AI 防骗避坑体检") },
                        onClick = {
                            menuOpen = false
                            showSafetyAudit = true
                            auditingSafety = true
                            safetyReport = ""
                            onAuditSafety { report ->
                                auditingSafety = false
                                safetyReport = report
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("📝 AI 一键生成自测题") },
                        onClick = {
                            menuOpen = false
                            val seed = listOfNotNull(post.courseReview?.courseName, post.activity?.title, post.text)
                                .filter { it.isNotBlank() }
                                .joinToString("\n")
                            onOpenQuiz(seed)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (favorited) "取消收藏" else "收藏帖子") },
                        onClick = {
                            menuOpen = false
                            toggleFavorite()
                        }
                    )
                    if (mine) {
                        DropdownMenuItem(
                            text = { Text("编辑帖子") },
                            onClick = {
                                menuOpen = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("删除", color = ImColors.iconRed) },
                            onClick = {
                                menuOpen = false
                                confirmDelete = true
                            }
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text("不感兴趣") },
                            onClick = {
                                menuOpen = false
                                onFeedback("less")
                                onBack()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("屏蔽此人的动态", color = ImColors.iconRed) },
                            onClick = {
                                menuOpen = false
                                onFeedback("hide_author")
                                onBack()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("举报帖子", color = ImColors.iconRed) },
                            onClick = {
                                menuOpen = false
                                reportOpen = true
                            }
                        )
                    }
                }
            }
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .background(ImColors.surface)
            ) {
            AuraFollowPullRefresh(
                isRefreshing = refreshing,
                onRefresh = {
                    refreshing = true
                    refreshTick++
                },
                listState = commentsListState,
                modifier = Modifier.weight(1f),
                indicatorBg = ImColors.surface
            ) {
            LazyColumn(
                state = commentsListState,
                modifier = Modifier
                    .fillMaxSize()
                    .background(ImColors.surface),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                item(key = "post") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ImColors.surface)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            Row(verticalAlignment = Alignment.Top) {
                                SquareAvatar(
                                    text = post.author.nickName.ifBlank { "?" },
                                    seed = post.author.avatarSeed,
                                    size = 38.dp,
                                    avatarUrl = post.author.avatarUrl,
                                    modifier = Modifier.clickable(
                                        enabled = !post.anonymous && post.author.uid.isNotBlank()
                                    ) { onOpenPerson(post.author) }
                                )
                                Spacer(Modifier.width(9.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = post.author.nickName.ifBlank { "用户" },
                                            color = SquareColors.sub,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        val badge = if (post.anonymous) post.campus
                                        else post.author.campusBadge.ifBlank { post.campus }
                                        if (badge.isNotBlank()) {
                                            Spacer(Modifier.width(6.dp))
                                            DetailAuthorBadge(text = badge)
                                        }
                                        if (!mine && !post.anonymous && post.author.uid.isNotBlank()) {
                                            Spacer(Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .border(0.5.dp, SquareColors.line, RoundedCornerShape(14.dp))
                                                    .clickable { tryContactAuthor("") }
                                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        if (chatLocked) Icons.Outlined.Lock
                                                        else Icons.Outlined.ChatBubbleOutline,
                                                        contentDescription = null,
                                                        tint = SquareColors.sub,
                                                        modifier = Modifier.size(11.dp)
                                                    )
                                                    Spacer(Modifier.width(3.dp))
                                                    Text(
                                                        text = "私聊",
                                                        color = SquareColors.sub,
                                                        fontSize = 11.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (post.commentToChat || post.updatedAt > 0) {
                                        Spacer(Modifier.height(3.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (post.commentToChat) {
                                                Text(
                                                    text = when {
                                                        mine -> "评论后私聊"
                                                        hasCommented -> "已解锁私聊"
                                                        else -> "仅评论后私聊"
                                                    },
                                                    color = if (chatLocked) SquareColors.orangeDeep else SquareColors.muted,
                                                    fontSize = 10.sp
                                                )
                                            }
                                            if (post.updatedAt > 0) {
                                                if (post.commentToChat) Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = "已编辑",
                                                    color = SquareColors.muted,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.width(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (mine) {
                                        Text(
                                            text = "编辑",
                                            color = SquareColors.sub,
                                            fontSize = 12.sp,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable(onClick = onEdit)
                                                .padding(horizontal = 5.dp, vertical = 4.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "更多",
                                            color = SquareColors.sub,
                                            fontSize = 12.sp,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable { menuOpen = true }
                                                .padding(horizontal = 5.dp, vertical = 4.dp)
                                        )
                                    } else {
                                        Text(
                                            text = "拉黑",
                                            color = SquareColors.sub,
                                            fontSize = 12.sp,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable {
                                                    onFeedback("hide_author")
                                                }
                                                .padding(horizontal = 5.dp, vertical = 4.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "举报",
                                            color = SquareColors.sub,
                                            fontSize = 12.sp,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable { reportOpen = true }
                                                .padding(horizontal = 5.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            if (chatLockNotice && chatLocked) {
                                Spacer(Modifier.height(9.dp))
                                Text(
                                    text = "作者已开启「仅评论后允许私聊」，先在下方发表 1 条评论即可解锁私聊。",
                                    color = SquareColors.orangeDeep,
                                    fontSize = 12.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(SquareColors.orangeSoft)
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                            Spacer(Modifier.height(11.dp))
                            val rawText = post.text.trim()
                            val textLines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
                            val structuredTitle = post.product?.title
                                ?: post.activity?.title
                                ?: post.courseReview?.courseName
                            val title = structuredTitle
                                ?: textLines.firstOrNull()?.takeIf { textLines.size > 1 && it.length <= 48 }
                            val body = when {
                                structuredTitle != null && rawText == structuredTitle -> ""
                                structuredTitle != null -> rawText
                                title != null -> textLines.drop(1).joinToString("\n")
                                else -> rawText
                            }
                            if (!title.isNullOrBlank()) {
                                Text(
                                    text = title,
                                    color = SquareColors.ink,
                                    fontSize = 17.sp,
                                    lineHeight = 23.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (body.isNotBlank()) {
                                if (!title.isNullOrBlank()) Spacer(Modifier.height(6.dp))
                                Text(
                                    text = body,
                                    color = SquareColors.ink,
                                    fontSize = 15.sp,
                                    lineHeight = 22.sp,
                                    letterSpacing = 0.1.sp
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            SocialPostContent(
                                post = post,
                                showText = false,
                                showTags = false,
                                selfUid = me?.uid.orEmpty(),
                                onToggleActivityJoin = onToggleActivityJoin,
                                onCreateActivityGroup = onCreateActivityGroup,
                                onClickTag = onClickTag,
                                onModuleAction = onModuleAction,
                                onContactAuthor = { msg -> tryContactAuthor(msg) },
                                onSummarizeCourse = onSummarizeCourse,
                                onAskFoodAi = onAskFoodAi
                            )
                            post.product?.let { product ->
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    if (!mine) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (chatLocked) SquareColors.orange else SquareColors.brand)
                                                .clickable {
                                                    tryContactAuthor("我对你发布的【${product.title} ${product.priceText}】感兴趣，还在吗？")
                                                }
                                                .padding(vertical = 9.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                if (chatLocked) "🔒 评论后联系卖家" else "联系卖家",
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                        if (!product.sold) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(SquareColors.orange)
                                                    .clickable { tryContactAuthor("") { showOfferDialog = true } }
                                                    .padding(vertical = 9.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    "小刀出价",
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            }
                                        }
                                    }
                                    if (mine) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(SquareColors.bg)
                                                .clickable(onClick = onToggleProductSold)
                                                .padding(vertical = 9.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (product.sold) "重新上架" else "标记为已售",
                                                color = SquareColors.sub,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(SquareColors.surface)
                                            .border(1.dp, SquareColors.line, RoundedCornerShape(10.dp))
                                            .clickable(onClick = toggleFavorite)
                                            .padding(vertical = 9.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (favorited) "已收藏" else "收藏",
                                            color = if (favorited) SquareColors.brandDeep else SquareColors.sub,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (!mine && !product.sold) {
                                        Text(
                                            text = "已线下成交？记录交易",
                                            color = SquareColors.brandDeep,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable {
                                                    tradeNote = ""
                                                    showTradeDialog = true
                                                }
                                                .padding(vertical = 4.dp)
                                        )
                                    }
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        text = "我的交易 ›",
                                        color = SquareColors.sub,
                                        fontSize = 11.sp,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable(onClick = onOpenMarketOrders)
                                            .padding(vertical = 4.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(9.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                if (post.category.isNotBlank()) {
                                    Text(
                                        text = "#${post.category}#",
                                        color = SquareColors.sub,
                                        fontSize = 12.sp
                                    )
                                }
                                post.tags.take(4).forEach { tag ->
                                    Text(
                                        text = "#$tag",
                                        color = SquareColors.sub,
                                        fontSize = 12.sp,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .clickable { onClickTag(tag) }
                                    )
                                }
                                Text(
                                    text = squareTime(post.createdAt),
                                    color = SquareColors.muted,
                                    fontSize = 12.sp
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            DetailPostActionRow(
                                postLiked = post.liked,
                                favorited = favorited,
                                likeCount = post.likeCount,
                                shareCount = post.shareCount,
                                onLike = onLike,
                                onFavorite = toggleFavorite,
                                onShare = onShareToChat
                            )
                        }
                        Spacer(
                            Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .background(SquareColors.bg)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 11.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "共${commentCount}条评论",
                                color = SquareColors.ink,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "≡",
                                color = SquareColors.muted,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.weight(1f))
                            DetailCommentSort(
                                sort = commentSort,
                                onSort = { commentSort = it }
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SquareAvatar(
                                text = me?.nickName?.ifBlank { "我" } ?: "我",
                                seed = me?.avatarSeed ?: 0,
                                size = 32.dp,
                                avatarUrl = me?.avatarUrl.orEmpty()
                            )
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(SquareColors.inputFill)
                                    .clickable { inputFocus.requestFocus() }
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = replyTarget?.let {
                                        "回复 @${it.author.nickName.ifBlank { "好友" }}"
                                    } ?: "说好话的人运气都很好",
                                    color = SquareColors.muted,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (commentAnonymous) SquareColors.brandSoft else Color.Transparent)
                                    .clickable { commentAnonymous = !commentAnonymous }
                                    .padding(horizontal = 7.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = if (commentAnonymous) "匿名中" else "匿名",
                                    color = if (commentAnonymous) SquareColors.brandDeep else SquareColors.muted,
                                    fontSize = 11.sp,
                                    fontWeight = if (commentAnonymous) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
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

                items(threads, key = { it.root.id }) { thread ->
                    val rootIsSelf = thread.root.mine || (!thread.root.anonymous && thread.root.author.uid == me?.uid)
                    CommentRow(
                        comment = thread.root,
                        isReply = false,
                        canDelete = rootIsSelf || mine,
                        isSelf = rootIsSelf,
                        isPostAuthor = !post.anonymous && post.author.uid.isNotBlank() &&
                            thread.root.author.uid == post.author.uid,
                        canAccept = mine,
                        onAccept = {
                            onAcceptComment(thread.root.id) { nextId ->
                                val list = comments.map { it.copy(accepted = it.id == nextId) }
                                    .sortedWith(compareByDescending<SocialComment> { it.accepted }.thenBy { it.createdAt })
                                comments.clear()
                                comments.addAll(list)
                            }
                        },
                        onReply = {
                            replyTarget = thread.root
                            replyFocusTick++
                        },
                        onLike = { toggleCommentLike(thread.root) },
                        onDelete = {
                            val removing = comments.count {
                                it.id == thread.root.id ||
                                    it.replyToId == thread.root.id ||
                                    it.rootId == thread.root.id
                            }
                            onDeleteComment(thread.root.id) {
                                comments.removeAll {
                                    it.id == thread.root.id ||
                                        it.replyToId == thread.root.id ||
                                        it.rootId == thread.root.id
                                }
                                commentCountOverride =
                                    (commentCount - removing).coerceAtLeast(0)
                            }
                        },
                        onReport = { reportCommentTarget = thread.root }
                    )
                    thread.replies.forEach { reply ->
                        val replyIsSelf = reply.mine || (!reply.anonymous && reply.author.uid == me?.uid)
                        CommentRow(
                            comment = reply,
                            isReply = true,
                            canDelete = replyIsSelf || mine,
                            isSelf = replyIsSelf,
                            isPostAuthor = !post.anonymous && post.author.uid.isNotBlank() &&
                                reply.author.uid == post.author.uid,
                            onReply = {
                                replyTarget = reply
                                replyFocusTick++
                            },
                            onLike = { toggleCommentLike(reply) },
                            onDelete = {
                                val removing = comments.count {
                                    it.id == reply.id || it.replyToId == reply.id
                                }
                                onDeleteComment(reply.id) {
                                    comments.removeAll { it.id == reply.id || it.replyToId == reply.id }
                                    commentCountOverride =
                                        (commentCount - removing).coerceAtLeast(0)
                                }
                            },
                            onReport = { reportCommentTarget = reply }
                        )
                    }
                }

                if (commentsHasMore) {
                    item(key = "comments_load_more") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !commentsLoadingMore) { loadMoreComments() }
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (commentsLoadingMore) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = SquareColors.brand
                                )
                            } else {
                                Text(
                                    "加载更早的评论",
                                    color = SquareColors.brandDeep,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // 评论区之下：热门话题模块，点话题直接进话题页。
                if (hotTopics.isNotEmpty()) {
                    item(key = "hot_topics") {
                        DetailsHotTopicsSection(
                            topics = hotTopics,
                            onOpenTopic = { tag -> onClickTag(tag) }
                        )
                    }
                }
            }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SquareColors.surface)
                    .navigationBarsPadding()
            ) {
                HorizontalDivider(color = SquareColors.line, thickness = 0.5.dp)
                if (!post.allowComments) {
                    Text(
                        text = "作者已关闭评论",
                        color = SquareColors.muted,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                } else {
                replyTarget?.let { target ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "回复 @${target.author.nickName.ifBlank { "好友" }}",
                            color = SquareColors.sub,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "取消",
                            color = SquareColors.brandDeep,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { replyTarget = null }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SquareAvatar(
                        text = me?.nickName?.ifBlank { "我" } ?: "我",
                        seed = me?.avatarSeed ?: 0,
                        size = 32.dp,
                        avatarUrl = me?.avatarUrl.orEmpty()
                    )
                    Spacer(Modifier.width(7.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(19.dp))
                            .background(SquareColors.inputFill)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (input.isEmpty()) {
                                    Text(
                                        text = replyTarget?.let {
                                            "回复 @${it.author.nickName.ifBlank { "好友" }}"
                                        } ?: if (commentAnonymous) "匿名发表评论" else "友善评论 传递温暖",
                                        color = SquareColors.muted,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = input,
                                    onValueChange = { input = it },
                                    singleLine = true,
                                    textStyle = TextStyle(color = SquareColors.ink, fontSize = 13.sp),
                                    cursorBrush = SolidColor(SquareColors.brand),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(inputFocus)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(if (input.isBlank()) SquareColors.surface else SquareColors.brand)
                                    .clickable(enabled = input.isNotBlank()) {
                                        val text = input.trim()
                                        val target = replyTarget
                                        val isAnon = commentAnonymous
                                        onSend(text, target?.id, isAnon) { commentId ->
                                            comments.add(
                                                SocialComment(
                                                    id = commentId.ifBlank {
                                                        "local_" + System.currentTimeMillis()
                                                    },
                                                    text = text,
                                                    createdAt = System.currentTimeMillis(),
                                                    author = if (isAnon) SocialProfile(nickName = "匿名同学")
                                                    else (me ?: SocialProfile(nickName = "我")),
                                                    rootId = when {
                                                        target == null -> ""
                                                        target.rootId.isNotBlank() -> target.rootId
                                                        else -> target.id
                                                    },
                                                    replyToId = target?.id.orEmpty(),
                                                    replyToName = target?.author?.nickName.orEmpty(),
                                                    anonymous = isAnon,
                                                    mine = true
                                                )
                                            )
                                            input = ""
                                            replyTarget = null
                                            hasCommented = true
                                            chatLockNotice = false
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "发送",
                                    tint = if (input.isBlank()) SquareColors.muted else Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                    DetailBottomAction(
                        icon = Icons.Outlined.Share,
                        label = "分享",
                        onClick = onShareToChat
                    )
                    DetailBottomAction(
                        icon = Icons.Outlined.BookmarkBorder,
                        label = "马住",
                        active = favorited,
                        onClick = toggleFavorite
                    )
                    DetailBottomAction(
                        icon = Icons.Outlined.ThumbUp,
                        label = "赞噢",
                        active = post.liked,
                        onClick = onLike
                    )
                }
                }
            }
        }
        }
    }

    if (showOfferDialog && post.product != null) {
        OfferBargainDialog(
            productTitle = post.product.title,
            originalPriceCents = post.product.priceCents,
            onDismiss = { showOfferDialog = false },
            onSubmit = { offerCents, note ->
                showOfferDialog = false
                onMakeOffer(offerCents, note)
            }
        )
    }

    if (showSafetyAudit) {
        AlertDialog(
            onDismissRequest = { if (!auditingSafety) showSafetyAudit = false },
            title = { Text("🛡️ AI 防骗避坑安全体检", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (auditingSafety) {
                        AiThinkingPill(label = "安全官正在核验交易/约伴风险…")
                    } else {
                        MarkdownText(
                            text = safetyReport.ifBlank { "暂未发现明显风险，线下面交/约伴仍请注意核实校内身份。" },
                            color = ImColors.text
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSafetyAudit = false }, enabled = !auditingSafety) {
                    Text("知道了")
                }
            },
            dismissButton = {
                if (!auditingSafety && safetyReport.isNotBlank()) {
                    TextButton(onClick = { SocialTtsHelper.speak(context, safetyReport) }) {
                        Text("🔊 朗读提醒")
                    }
                }
            }
        )
    }

    if (confirmDelete) {
        ImActionDialog(
            title = "删除帖子",
            message = "删除后这条动态及其评论将不可恢复，确定删除吗？",
            icon = Icons.Outlined.Delete,
            confirmText = "删除帖子",
            danger = true,
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false }
        )
    }

    if (showTradeDialog) {
        ImFormDialog(
            title = "记录这笔交易",
            subtitle = "记录后双方可在「我的交易」确认完成；有纠纷可发起申诉。",
            onDismiss = { showTradeDialog = false },
            primaryText = "确认记录",
            onPrimary = {
                showTradeDialog = false
                onRecordTrade(tradeNote.trim())
            }
        ) {
            Text(
                text = post.product?.let { "${it.title} ${it.priceText}" } ?: post.text.take(30),
                color = ImColors.textSub,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(14.dp))
            ImTextField(
                value = tradeNote,
                onValueChange = { tradeNote = it.take(300) },
                label = "交易备注（选填）",
                placeholder = "例如：今晚 7 点三食堂门口面交",
                singleLine = false,
                minLines = 3,
                maxLines = 5
            )
        }
    }

    if (reportOpen) {
        val reasons = listOf("垃圾广告", "色情低俗", "人身攻击", "诈骗信息", "其他")
        ImChoiceDialog(
            title = "举报帖子",
            subtitle = "请选择举报原因，提交后会进入人工审核",
            options = reasons.map { ImDialogChoice(label = it, emoji = "🚩", danger = true) },
            onSelect = { index ->
                reportOpen = false
                onReport(reasons[index])
            },
            onDismiss = { reportOpen = false }
        )
    }

    reportCommentTarget?.let { target ->
        val reasons = listOf("垃圾广告", "色情低俗", "人身攻击", "诈骗信息", "其他")
        ImChoiceDialog(
            title = "举报评论",
            subtitle = "「${target.author.nickName.ifBlank { "用户" }}」：${target.text.take(30)}",
            options = reasons.map { ImDialogChoice(label = it, emoji = "🚩", danger = true) },
            onSelect = { index ->
                reportCommentTarget = null
                onReportComment(target.id, reasons[index])
            },
            onDismiss = { reportCommentTarget = null }
        )
    }
}

@Composable
private fun DetailAuthorBadge(text: String) {
    Text(
        text = text,
        color = SquareColors.sub,
        fontSize = 10.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .widthIn(max = 84.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(0.5.dp, SquareColors.line, RoundedCornerShape(10.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp)
    )
}

@Composable
private fun DetailCommentSort(
    sort: CommentSort,
    onSort: (CommentSort) -> Unit
) {
    Row(
        modifier = Modifier
            .width(136.dp)
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(SquareColors.inputFill)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(
            CommentSort.HOT to "按赞数",
            CommentSort.TIME to "按时间"
        ).forEach { (value, label) ->
            val selected = sort == value
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(13.dp))
                    .background(if (selected) SquareColors.surface else Color.Transparent)
                    .clickable { onSort(value) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (selected) SquareColors.ink else SquareColors.sub,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun DetailPostActionRow(
    postLiked: Boolean,
    favorited: Boolean,
    likeCount: Int,
    shareCount: Int,
    onLike: () -> Unit,
    onFavorite: () -> Unit,
    onShare: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        DetailPostAction(
            icon = Icons.Outlined.ArrowUpward,
            label = if (likeCount > 0) "帮顶 $likeCount" else "帮顶",
            active = postLiked,
            onClick = onLike,
            modifier = Modifier.weight(1f)
        )
        DetailPostAction(
            icon = Icons.Outlined.BookmarkBorder,
            label = "马住",
            active = favorited,
            onClick = onFavorite,
            modifier = Modifier.weight(1f)
        )
        DetailPostAction(
            icon = Icons.Outlined.Share,
            label = if (shareCount > 0) "分享 $shareCount" else "分享",
            active = false,
            onClick = onShare,
            modifier = Modifier.weight(1f)
        )
        DetailPostAction(
            icon = Icons.Outlined.ThumbUp,
            label = "赞噢",
            active = postLiked,
            onClick = onLike,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun DetailPostAction(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) SquareColors.brandDeep else SquareColors.sub,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            color = if (active) SquareColors.brandDeep else SquareColors.sub,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DetailBottomAction(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) SquareColors.brandDeep else SquareColors.sub,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = label,
            color = if (active) SquareColors.brandDeep else SquareColors.sub,
            fontSize = 9.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun CommentRow(
    comment: SocialComment,
    isReply: Boolean,
    canDelete: Boolean = false,
    isSelf: Boolean = false,
    isPostAuthor: Boolean = false,
    canAccept: Boolean = false,
    onAccept: () -> Unit = {},
    onReply: () -> Unit,
    onLike: () -> Unit = {},
    onDelete: () -> Unit = {},
    onReport: () -> Unit = {}
) {
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (isReply) 50.dp else 16.dp,
                end = 16.dp
            )
            .clip(RoundedCornerShape(10.dp))
            .background(if (comment.accepted) SquareColors.brandSoft else Color.Transparent)
            .clickable(onClick = onReply)
            .padding(
                horizontal = 4.dp,
                vertical = 8.dp
            ),
        verticalAlignment = Alignment.Top
    ) {
        SquareAvatar(
            text = comment.author.nickName.ifBlank { "?" },
            seed = comment.author.avatarSeed,
            size = if (isReply) 28.dp else 34.dp,
            avatarUrl = comment.author.avatarUrl
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = comment.author.nickName.ifBlank { "好友" },
                            color = SquareColors.sub,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        val badge = when {
                            comment.anonymous -> "匿名"
                            comment.author.campusBadge.isNotBlank() -> comment.author.campusBadge
                            comment.author.campus.isNotBlank() -> comment.author.campus
                            else -> ""
                        }
                        if (badge.isNotBlank()) {
                            Spacer(Modifier.width(5.dp))
                            DetailAuthorBadge(text = badge)
                        }
                        if (isPostAuthor) {
                            Spacer(Modifier.width(5.dp))
                            DetailAuthorBadge(text = "作者")
                        }
                        if (comment.accepted) {
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "最佳回答",
                                color = SquareColors.brandDeep,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(SquareColors.brandSoft)
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(1.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = imListTime(comment.createdAt),
                            color = SquareColors.muted,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                        if (comment.replyToName.isNotBlank() && isReply) {
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "回复 @${comment.replyToName}",
                                color = SquareColors.muted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Box {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "评论操作",
                        tint = SquareColors.muted,
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { menuOpen = true }
                            .padding(4.dp)
                    )
                    ImDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        if (canAccept && !isReply) {
                            DropdownMenuItem(
                                text = { Text(if (comment.accepted) "取消采纳" else "采纳最佳") },
                                onClick = {
                                    menuOpen = false
                                    onAccept()
                                }
                            )
                        }
                        if (canDelete) {
                            DropdownMenuItem(
                                text = { Text("删除评论", color = ImColors.iconRed) },
                                onClick = {
                                    menuOpen = false
                                    onDelete()
                                }
                            )
                        }
                        if (!isSelf) {
                            DropdownMenuItem(
                                text = { Text("举报评论", color = ImColors.iconRed) },
                                onClick = {
                                    menuOpen = false
                                    onReport()
                                }
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = comment.text,
                color = SquareColors.ink,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onLike)
                        .padding(horizontal = 4.dp, vertical = 3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ThumbUp,
                        contentDescription = if (comment.liked) "取消点赞" else "点赞",
                        tint = if (comment.liked) SquareColors.brandDeep else SquareColors.sub,
                        modifier = Modifier.size(16.dp)
                    )
                    if (comment.likeCount > 0) {
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${comment.likeCount}",
                            color = if (comment.liked) SquareColors.brandDeep else SquareColors.sub,
                            fontSize = 11.sp
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = "回复",
                    tint = SquareColors.sub,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onReply)
                        .padding(1.dp)
                )
            }
        }
    }
}

// ------------------------------------------------------------------ 群聊信息

/** 群应用中心里的单个图标入口。 */
@Composable
private fun GroupAppEntry(
    label: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            color = ImColors.textSub,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** 群设置里带开关的一行。 */
@Composable
private fun ImSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = ImColors.text,
            fontSize = 15.sp,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = ImColors.green,
                checkedThumbColor = Color.White
            )
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GroupChatInfoPage(
    conversation: SocialConversation?,
    selfUid: String,
    selfIsAdmin: Boolean = false,
    friends: List<SocialProfile>,
    botContacts: List<SocialProfile> = emptyList(),
    blockedUids: Set<String> = emptySet(),
    onBack: () -> Unit,
    onLoadMembers: ((List<SocialProfile>) -> Unit) -> Unit,
    onAddMembers: (List<String>) -> Unit,
    onRenameGroup: (String) -> Unit = {},
    onUpdateAnnouncement: (String) -> Unit = {},
    onKickMember: (String) -> Unit = {},
    onOpenSingleChat: (String) -> Unit = {},
    onRequestFriend: (String, String) -> Unit = { _, _ -> },
    onBlockUser: (String) -> Unit = {},
    onUnblockUser: (String) -> Unit = {},
    onDeleteFriend: (String) -> Unit = {},
    onReportUser: (String, String) -> Unit = { _, _ -> },
    onToggleFlag: (String) -> Unit,
    onTransferOwner: (String) -> Unit = {},
    onDismissGroup: () -> Unit = {},
    onUpdateVisibility: (Boolean, String, List<String>) -> Unit = { _, _, _ -> },
    onSuggestDiscovery: ((String, List<String>) -> Unit) -> Unit = {},
    onOpenMediaGallery: () -> Unit = {},
    onOpenAlbum: () -> Unit = {},
    onOpenFiles: () -> Unit = {},
    onOpenEssence: () -> Unit = {},
    onSetSlowMode: (Int) -> Unit = {},
    onUpdateButler: (SocialGroupButler) -> Unit = {},
    onGenerateDigest: ((String) -> Unit) -> Unit = {},
    onSetFriendPermission: (String, Boolean, Boolean) -> Unit = { _, _, _ -> },
    onClearLocal: () -> Unit = {},
    onReportGroup: (String) -> Unit = {},
    onOpenToolbox: () -> Unit = {},
    onLeave: () -> Unit
) {
    val members = remember { mutableStateListOf<SocialProfile>() }
    var picking by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var confirmDismiss by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }
    var showTransferPicker by remember { mutableStateOf(false) }
    var transferTarget by remember { mutableStateOf<SocialProfile?>(null) }
    var showVisibilityDialog by remember { mutableStateOf(false) }
    var showSlowModeDialog by remember { mutableStateOf(false) }
    var showButlerDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var editingName by remember { mutableStateOf(false) }
    var nameInput by remember(conversation?.name) { mutableStateOf(conversation?.name.orEmpty()) }
    var editingAnnouncement by remember { mutableStateOf(false) }
    var announcementInput by remember(conversation?.announcement) {
        mutableStateOf(conversation?.announcement.orEmpty())
    }
    var viewingMember by remember { mutableStateOf<SocialProfile?>(null) }
    var kickingMember by remember { mutableStateOf<SocialProfile?>(null) }
    var membersExpanded by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var showHideConfirm by remember { mutableStateOf(false) }
    var reportGroupOpen by remember { mutableStateOf(false) }
    var editingGroupRemark by remember { mutableStateOf(false) }
    var groupRemarkInput by remember { mutableStateOf("") }
    val groupPrefs = remember {
        context.getSharedPreferences("im_group_settings", Context.MODE_PRIVATE)
    }
    val remarkKey = "remark_${conversation?.id.orEmpty()}"
    var groupRemark by remember(conversation?.id) {
        mutableStateOf(groupPrefs.getString(remarkKey, "").orEmpty())
    }
    val muted = conversation?.muted == true
    val pinned = conversation?.pinned == true
    val ownerUid = conversation?.owner.orEmpty()
    val isOwner = ownerUid.isNotBlank() && ownerUid == selfUid
    val memberUids = members.map { it.uid }.toSet()
    val friendUids = friends.map { it.uid }.toSet()
    val visibleMembers = if (membersExpanded) members else members.take(14)
    val groupNo = conversation?.id.orEmpty().takeLast(9).ifBlank { conversation?.id.orEmpty() }

    LaunchedEffect(conversation?.id, conversation?.memberCount) {
        onLoadMembers { list ->
            members.clear()
            members.addAll(list)
        }
    }

    viewingMember?.let { member ->
        PersonProfilePage(
            profile = member,
            isFriend = member.uid in friendUids,
            isBlocked = member.uid in blockedUids,
            isSelf = member.uid == selfUid,
            onBack = { viewingMember = null },
            onSendMessage = {
                viewingMember = null
                onOpenSingleChat(member.uid)
            },
            onAddFriend = { note -> onRequestFriend(member.uid, note) },
            onDeleteFriend = { onDeleteFriend(member.uid) },
            onToggleBlock = {
                if (member.uid in blockedUids) onUnblockUser(member.uid)
                else onBlockUser(member.uid)
            },
            onReportUser = { reason -> onReportUser(member.uid, reason) },
            onSetPermission = { chatOnly, hideTimeline ->
                onSetFriendPermission(member.uid, chatOnly, hideTimeline)
            }
        )
        return
    }

    if (picking) {
        ContactsPickerPage(
            title = "选择联系人",
            friends = friends.filter { it.uid !in memberUids },
            specialContacts = botContacts.filter { it.uid !in memberUids },
            specialLabel = "我的机器人",
            confirmLabel = "添加",
            onBack = { picking = false },
            onConfirm = { _, uids ->
                if (uids.isNotEmpty()) onAddMembers(uids)
                picking = false
            }
        )
        return
    }

    ImPageScaffold(
        title = "群聊设置",
        onBack = onBack,
        trailing = {
            IconButton(
                onClick = {
                    conversation?.id?.takeIf { it.isNotBlank() }?.let { convId ->
                        clipboard.setText(AnnotatedString("pocketagent://group/$convId"))
                        AuraTip.success("已复制群邀请链接")
                    }
                },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    Icons.Outlined.Share,
                    contentDescription = "分享群聊",
                    tint = ImColors.text,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item(key = "group_header") {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ImColors.surface)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ImAvatar(
                        text = conversation?.avatarText?.ifBlank { conversation?.name.orEmpty() }
                            ?: conversation?.name.orEmpty(),
                        seed = conversation?.avatarSeed ?: 0,
                        size = 52.dp,
                        avatarUrl = conversation?.avatarUrl.orEmpty()
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = conversation?.name?.ifBlank { "未命名群聊" } ?: "未命名群聊",
                            color = ImColors.text,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = conversation?.description?.ifBlank {
                                "${conversation?.memberCount ?: members.size} 位成员 · 群号 $groupNo"
                            } ?: "${members.size} 位成员 · 群号 $groupNo",
                            color = ImColors.textMuted,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "›",
                        color = ImColors.textMuted,
                        fontSize = 20.sp
                    )
                }
            }

            item(key = "members") {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ImColors.surface)
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "群聊成员",
                            color = ImColors.text,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = if (membersExpanded) "收起 ›"
                            else "查看${conversation?.memberCount ?: members.size}名群成员 ›",
                            color = ImColors.textMuted,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { membersExpanded = !membersExpanded }
                                .padding(horizontal = 4.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        maxItemsInEachRow = 5
                    ) {
                        visibleMembers.forEach { member ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(52.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable {
                                        if (member.uid != selfUid) viewingMember = member
                                    }
                                    .padding(vertical = 2.dp)
                            ) {
                                Box {
                                    ImAvatar(
                                        text = member.nickName.ifBlank { "?" },
                                        seed = member.avatarSeed,
                                        size = 42.dp,
                                        avatarUrl = member.avatarUrl
                                    )
                                    if (member.uid == ownerUid) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(ImColors.iconOrange)
                                                .padding(horizontal = 3.dp, vertical = 1.dp)
                                        ) {
                                            Text("群主", color = Color.White, fontSize = 8.sp)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (member.uid == selfUid) "我"
                                    else member.nickName.ifBlank { "群友" },
                                    color = ImColors.textMuted,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (SocialConfig.isBotUid(member.uid)) {
                                    Text("机器人", color = ImColors.aiAccent, fontSize = 8.sp)
                                }
                                if (isOwner && member.uid != selfUid) {
                                    Text(
                                        text = "移出",
                                        color = ImColors.iconRed,
                                        fontSize = 9.sp,
                                        modifier = Modifier
                                            .clickable { kickingMember = member }
                                            .padding(top = 1.dp)
                                    )
                                }
                            }
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(52.dp)
                                .clickable { picking = true }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(21.dp))
                                    .background(ImColors.fieldFill),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.Add,
                                    contentDescription = "添加成员",
                                    tint = ImColors.textMuted,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("添加", color = ImColors.textMuted, fontSize = 10.sp)
                        }
                    }
                    if (members.isEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text("成员加载中…", color = ImColors.textMuted, fontSize = 12.sp)
                    }
                }
            }

            item(key = "info") {
                ImSectionLabel("群聊信息")
                Column(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ImColors.surface)
                ) {
                    ImCell(
                        title = "群聊名称",
                        value = conversation?.name?.ifBlank { "未命名群聊" } ?: "-",
                        onClick = {
                            nameInput = conversation?.name.orEmpty()
                            editingName = true
                        }
                    )
                    ImDivider()
                    ImCell(
                        title = "群号和二维码",
                        value = groupNo,
                        onClick = { showQrDialog = true },
                        trailing = {
                            Icon(
                                Icons.Outlined.QrCode2,
                                contentDescription = null,
                                tint = ImColors.textMuted,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(17.dp)
                            )
                        }
                    )
                    ImDivider()
                    ImCell(
                        title = "群公告",
                        value = conversation?.announcement?.ifBlank { "未设置" } ?: "未设置",
                        onClick = {
                            announcementInput = conversation?.announcement.orEmpty()
                            editingAnnouncement = true
                        }
                    )
                    ImDivider()
                    ImCell(
                        title = "群聊备注",
                        value = groupRemark.ifBlank { "未设置" },
                        onClick = {
                            groupRemarkInput = groupRemark
                            editingGroupRemark = true
                        }
                    )
                }
            }

            item(key = "apps") {
                ImSectionLabel("群内功能")
                Column(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ImColors.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "群应用中心",
                            color = ImColors.text,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "更多 ›",
                            color = ImColors.textMuted,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onOpenFiles() }
                                .padding(horizontal = 4.dp, vertical = 3.dp)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        GroupAppEntry(
                            label = "文件",
                            icon = Icons.Outlined.Description,
                            tint = ImColors.iconYellow,
                            modifier = Modifier.weight(1f)
                        ) { onOpenFiles() }
                        GroupAppEntry(
                            label = "相册",
                            icon = Icons.Outlined.PhotoLibrary,
                            tint = ImColors.iconBlue,
                            modifier = Modifier.weight(1f)
                        ) { onOpenAlbum() }
                        GroupAppEntry(
                            label = "精华消息",
                            icon = Icons.Outlined.Star,
                            tint = ImColors.iconGreen,
                            modifier = Modifier.weight(1f)
                        ) { onOpenEssence() }
                        GroupAppEntry(
                            label = "闪传文件",
                            icon = Icons.Outlined.Storage,
                            tint = ImColors.iconPurple,
                            modifier = Modifier.weight(1f)
                        ) { onOpenFiles() }
                    }
                    ImDivider(start = 16)
                    ImCell(
                        title = "群文件",
                        value = "查看本群共享文件",
                        onClick = onOpenFiles
                    )
                }
            }

            item(key = "session") {
                ImSectionLabel("聊天会话")
                Column(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ImColors.surface)
                ) {
                    ImCell(
                        title = "查找聊天记录",
                        value = "图片、视频、文件等",
                        onClick = onOpenMediaGallery
                    )
                    ImDivider()
                    ImSwitchRow(
                        title = "设为置顶",
                        checked = pinned,
                        onCheckedChange = { onToggleFlag("pinned") }
                    )
                    ImDivider()
                    ImSwitchRow(
                        title = "隐藏会话",
                        checked = false,
                        onCheckedChange = { if (it) showHideConfirm = true }
                    )
                    ImDivider()
                    ImSwitchRow(
                        title = "消息免打扰",
                        checked = muted,
                        onCheckedChange = { onToggleFlag("muted") }
                    )
                    if (muted) {
                        ImDivider()
                        ImCell(
                            title = "消息提醒方式",
                            value = "接收消息但不提醒",
                            chevron = false
                        )
                    }
                }
            }

            if (isOwner || selfIsAdmin) {
                item(key = "manage") {
                    ImSectionLabel("群管理")
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ImColors.surface)
                    ) {
                        ImCell(
                            title = "慢速模式",
                            value = conversation?.slowModeSeconds?.let {
                                if (it > 0) "每 ${it} 秒 1 条" else "已关闭"
                            } ?: "已关闭",
                            onClick = { showSlowModeDialog = true }
                        )
                        ImDivider()
                        ImCell(
                            title = "置顶消息",
                            value = conversation?.pinnedMessage?.text?.take(18)?.ifBlank { null }
                                ?: "未设置",
                            subtitle = "在聊天中长按任意消息即可置顶或取消",
                            chevron = false
                        )
                        ImDivider()
                        ImCell(
                            title = "群 AI 管家",
                            value = if (conversation?.aiButler?.enabled == true) "已开启" else "未开启",
                            onClick = { showButlerDialog = true }
                        )
                        if (isOwner) {
                            ImDivider()
                            ImCell(
                                title = "极搜公开收录",
                                value = if (conversation?.discoverable == true) "已公开" else "仅限内部",
                                onClick = { showVisibilityDialog = true }
                            )
                            if (members.any { it.uid != selfUid }) {
                                ImDivider()
                                ImCell(
                                    title = "转让群主",
                                    value = "移交给其他成员",
                                    onClick = { showTransferPicker = true }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "other") {
                ImSectionLabel("个性设置和其他")
                Column(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ImColors.surface)
                ) {
                    ImCell(
                        title = "AI 与聊天工具",
                        value = "总结、回忆海报、主题等",
                        onClick = onOpenToolbox
                    )
                }
            }

            item(key = "danger") {
                Spacer(Modifier.height(14.dp))
                Column(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ImColors.surface)
                ) {
                    ImCell(
                        title = "删除聊天记录",
                        chevron = false,
                        onClick = { confirmClear = true }
                    )
                }
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ImColors.surface)
                ) {
                    ImCell(
                        title = "退出该群",
                        danger = true,
                        chevron = false,
                        onClick = { confirmLeave = true }
                    )
                }
                if (isOwner) {
                    Spacer(Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ImColors.surface)
                    ) {
                        ImCell(
                            title = "解散群聊",
                            danger = true,
                            chevron = false,
                            onClick = { confirmDismiss = true }
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "被骚扰了？举报该群",
                    color = ImColors.link,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { reportGroupOpen = true }
                        .padding(vertical = 8.dp)
                )
            }
        }
    }

    if (confirmClear) {
        ImActionDialog(
            title = "删除聊天记录",
            message = "将清除本机的群聊记录，其他成员不受影响。删除后无法恢复。",
            icon = Icons.Outlined.Delete,
            confirmText = "删除",
            danger = true,
            onConfirm = {
                confirmClear = false
                onClearLocal()
            },
            onDismiss = { confirmClear = false }
        )
    }

    if (showHideConfirm) {
        ImActionDialog(
            title = "隐藏会话",
            message = "隐藏后该群不会出现在会话列表，收到新消息时会重新出现。",
            icon = Icons.Outlined.Lock,
            confirmText = "隐藏",
            onConfirm = {
                showHideConfirm = false
                onToggleFlag("hide")
            },
            onDismiss = { showHideConfirm = false }
        )
    }

    if (editingGroupRemark) {
        ImFormDialog(
            title = "群聊备注",
            subtitle = "仅自己可见，用来区分名字相近的群",
            onDismiss = { editingGroupRemark = false },
            onPrimary = {
                val value = groupRemarkInput.trim().take(20)
                groupPrefs.edit().putString(remarkKey, value).apply()
                groupRemark = value
                editingGroupRemark = false
            }
        ) {
            ImTextField(
                value = groupRemarkInput,
                onValueChange = { if (it.length <= 20) groupRemarkInput = it },
                label = "备注名",
                placeholder = "例如：考研资料群"
            )
        }
    }

    if (reportGroupOpen) {
        val reasons = listOf("垃圾广告", "诈骗信息", "色情低俗", "人身攻击", "其他")
        ImChoiceDialog(
            title = "举报该群",
            subtitle = "请选择举报「${conversation?.name?.ifBlank { "该群聊" } ?: "该群聊"}」的原因",
            options = reasons.map { ImDialogChoice(label = it, emoji = "🚩", danger = true) },
            onSelect = { index ->
                reportGroupOpen = false
                onReportGroup(reasons[index])
            },
            onDismiss = { reportGroupOpen = false }
        )
    }

    if (showButlerDialog) {
        GroupButlerDialog(
            initial = conversation?.aiButler ?: SocialGroupButler(),
            onDismiss = { showButlerDialog = false },
            onSave = { butler ->
                showButlerDialog = false
                onUpdateButler(butler)
            },
            onGenerateDigest = onGenerateDigest
        )
    }

    if (confirmLeave) {
        ImActionDialog(
            title = "退出群聊",
            message = "退出后不再收到这个群的消息，聊天记录会留在本机。",
            icon = Icons.Outlined.Logout,
            confirmText = "退出群聊",
            danger = true,
            onConfirm = {
                confirmLeave = false
                onLeave()
            },
            onDismiss = { confirmLeave = false }
        )
    }

    if (editingName) {
        ImFormDialog(
            title = "修改群名称",
            subtitle = "一个清晰的群名更容易被找到",
            onDismiss = { editingName = false },
            primaryEnabled = nameInput.isNotBlank(),
            onPrimary = {
                val value = nameInput.trim()
                editingName = false
                onRenameGroup(value)
            }
        ) {
            ImTextField(
                value = nameInput,
                onValueChange = { if (it.length <= 20) nameInput = it },
                label = "群名称",
                placeholder = "请输入群名称"
            )
            Text(
                text = "${nameInput.length}/20",
                color = ImColors.textMuted,
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.End)
            )
        }
    }

    if (editingAnnouncement) {
        if (isOwner || ownerUid.isBlank()) {
            ImFormDialog(
                title = "发布群公告",
                subtitle = "发布后所有群成员都能看到",
                onDismiss = { editingAnnouncement = false },
                primaryText = "发布公告",
                onPrimary = {
                    val value = announcementInput.trim()
                    editingAnnouncement = false
                    onUpdateAnnouncement(value)
                }
            ) {
                ImTextField(
                    value = announcementInput,
                    onValueChange = { if (it.length <= 300) announcementInput = it },
                    label = "公告内容",
                    placeholder = "填写群公告（留空表示清空）",
                    singleLine = false,
                    minLines = 6,
                    maxLines = 8
                )
                Text(
                    text = "${announcementInput.length}/300",
                    color = ImColors.textMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        } else {
            AlertDialog(
                onDismissRequest = { editingAnnouncement = false },
                title = { Text("群公告") },
                text = {
                    Text(
                        text = conversation?.announcement?.ifBlank { "群主暂未发布公告" } ?: "群主暂未发布公告",
                        color = ImColors.text,
                        fontSize = 14.sp,
                        lineHeight = 22.sp
                    )
                },
                confirmButton = {
                    TextButton(onClick = { editingAnnouncement = false }) { Text("知道了") }
                }
            )
        }
    }

    if (showSlowModeDialog) {
        val options = listOf(0 to "关闭", 5 to "5 秒", 10 to "10 秒", 30 to "30 秒", 60 to "60 秒")
        AlertDialog(
            onDismissRequest = { showSlowModeDialog = false },
            title = { Text("慢速模式") },
            text = {
                Column {
                    Text(
                        "开启后，普通成员每 N 秒只能发送一条消息，适合人多的公共频道。",
                        color = ImColors.textSub,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    options.forEach { (seconds, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    showSlowModeDialog = false
                                    onSetSlowMode(seconds)
                                }
                                .padding(vertical = 11.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                label,
                                color = if (conversation?.slowModeSeconds == seconds) {
                                    ImColors.greenText
                                } else {
                                    ImColors.text
                                },
                                fontSize = 15.sp,
                                fontWeight = if (conversation?.slowModeSeconds == seconds) {
                                    FontWeight.Bold
                                } else {
                                    FontWeight.Normal
                                },
                                modifier = Modifier.weight(1f)
                            )
                            if (conversation?.slowModeSeconds == seconds) {
                                Icon(
                                    Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = ImColors.greenText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSlowModeDialog = false }) { Text("取消") }
            }
        )
    }

    kickingMember?.let { target ->
        ImActionDialog(
            title = "移出群聊",
            message = "确定将「${target.nickName.ifBlank { "该成员" }}」移出群聊吗？对方将不能再在群里发言。",
            icon = Icons.Outlined.PersonRemove,
            confirmText = "移出群聊",
            danger = true,
            onConfirm = {
                kickingMember = null
                members.removeAll { it.uid == target.uid }
                onKickMember(target.uid)
            },
            onDismiss = { kickingMember = null }
        )
    }

    if (showQrDialog && conversation != null) {
        val groupCode = "pocketagent://group/${conversation.id}"
        val bitmap = remember(groupCode) { qrBitmap(groupCode, 520) }
        AlertDialog(
            onDismissRequest = { showQrDialog = false },
            title = { Text("群二维码与口令") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = conversation.name.ifBlank { "群聊" },
                        color = ImColors.text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = "群二维码",
                            modifier = Modifier
                                .size(190.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White)
                                .padding(8.dp)
                        )
                    }
                    Text(
                        text = groupCode,
                        color = ImColors.textSub,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(groupCode))
                    showQrDialog = false
                    AuraTip.success("已复制群口令")
                }) { Text("复制口令") }
            },
            dismissButton = {
                TextButton(onClick = { showQrDialog = false }) { Text("关闭") }
            }
        )
    }

    if (showTransferPicker) {
        val candidates = members.filter { it.uid != selfUid }
        AlertDialog(
            onDismissRequest = { showTransferPicker = false },
            title = { Text("选择新群主") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    candidates.forEach { member ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showTransferPicker = false
                                    transferTarget = member
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ImAvatar(
                                text = member.nickName.ifBlank { "?" },
                                seed = member.avatarSeed,
                                size = 34.dp,
                                avatarUrl = member.avatarUrl
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = member.nickName.ifBlank { member.uid },
                                color = ImColors.text,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTransferPicker = false }) { Text("取消") }
            }
        )
    }

    transferTarget?.let { target ->
        ImActionDialog(
            title = "转让群主",
            message = "确定将群主身份转让给「${target.nickName.ifBlank { "该成员" }}」吗？转让后你将成为普通成员。",
            icon = Icons.Outlined.Group,
            confirmText = "确认转让",
            danger = true,
            onConfirm = {
                transferTarget = null
                onTransferOwner(target.uid)
            },
            onDismiss = { transferTarget = null }
        )
    }

    if (confirmDismiss) {
        ImActionDialog(
            title = "解散群聊",
            message = "解散后所有成员都将无法继续在此群发消息，聊天记录也将被清理。该操作不可撤销。",
            icon = Icons.Outlined.Delete,
            confirmText = "确认解散",
            danger = true,
            onConfirm = {
                confirmDismiss = false
                onDismissGroup()
            },
            onDismiss = { confirmDismiss = false }
        )
    }

    if (showVisibilityDialog && conversation != null) {
        var discoverable by remember(conversation.id, showVisibilityDialog) {
            mutableStateOf(conversation.discoverable)
        }
        var desc by remember(conversation.id, showVisibilityDialog) {
            mutableStateOf(conversation.description)
        }
        var tagInput by remember(conversation.id, showVisibilityDialog) {
            mutableStateOf(conversation.tags.joinToString(" "))
        }
        var generating by remember { mutableStateOf(false) }

        ImFormDialog(
            title = "极搜公开收录",
            subtitle = "让同学通过 AI 极搜找到并加入这个群",
            onDismiss = { showVisibilityDialog = false },
            primaryText = "保存设置",
            onPrimary = {
                val parsedTags = tagInput.split(' ', ',', '，', '、', '#')
                    .map { it.trim().take(12) }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .take(5)
                showVisibilityDialog = false
                onUpdateVisibility(discoverable, desc.trim(), parsedTags)
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("允许通过 AI 极搜发现", color = ImColors.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "开启后，全校同学可通过极搜关键词找到本群并一键加群",
                        color = ImColors.textMuted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = discoverable,
                    onCheckedChange = { discoverable = it },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = ImColors.green,
                        checkedThumbColor = Color.White
                    )
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(ImColors.hairline)
            )
            ImTextField(
                value = desc,
                onValueChange = { if (it.length <= 160) desc = it },
                label = "群简介",
                placeholder = "例如：26考研计算机抱团学习与资料分享",
                singleLine = false,
                minLines = 3,
                maxLines = 5
            )
            ImTextField(
                value = tagInput,
                onValueChange = { if (it.length <= 60) tagInput = it },
                label = "群标签",
                placeholder = "空格或逗号隔开，例如：考研 计算机 资料"
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("不知道怎么写？", color = ImColors.textSub, fontSize = 12.sp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ImColors.aiBubble)
                            .clickable(enabled = !generating) {
                                generating = true
                                onSuggestDiscovery { genDesc, genTags ->
                                    generating = false
                                    if (genDesc.isNotBlank()) desc = genDesc
                                    if (genTags.isNotEmpty()) tagInput = genTags.joinToString(" ")
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = ImColors.aiAccent,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (generating) "AI 正在生成…" else "AI 自动总结简介与标签",
                            color = ImColors.aiAccent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
            }
        }
    }
}

// ------------------------------------------------------------------ 单聊信息

@Composable
internal fun SingleChatInfoPage(
    conversation: SocialConversation?,
    peerProfile: SocialProfile,
    isBlocked: Boolean,
    onBack: () -> Unit,
    onOpenProfile: () -> Unit,
    onCreateGroupWithPeer: () -> Unit,
    onOpenMediaGallery: () -> Unit,
    onToggleFlag: (String) -> Unit,
    onClearLocal: () -> Unit,
    onToggleBlock: () -> Unit,
    onReportUser: (String) -> Unit
) {
    var confirmClear by remember { mutableStateOf(false) }
    var reportOpen by remember { mutableStateOf(false) }
    val muted = conversation?.muted == true
    val pinned = conversation?.pinned == true

    ImPageScaffold(title = "聊天信息", onBack = onBack) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(ImColors.bg),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            item(key = "peer_card") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ImColors.surface)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(56.dp)
                            .clickable(onClick = onOpenProfile)
                    ) {
                        ImAvatar(
                            text = peerProfile.displayName.ifBlank { "?" },
                            seed = peerProfile.avatarSeed,
                            size = 46.dp,
                            avatarUrl = peerProfile.avatarUrl
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = peerProfile.displayName.ifBlank { "好友" },
                            color = ImColors.textSub,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(56.dp)
                            .clickable(onClick = onCreateGroupWithPeer)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(ImColors.fieldFill),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.Add,
                                contentDescription = "发起群聊",
                                tint = ImColors.textMuted,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        Text("拉群聊", color = ImColors.textMuted, fontSize = 11.sp)
                    }
                }
            }

            item(key = "media") {
                Spacer(Modifier.height(10.dp))
                Column(modifier = Modifier.fillMaxWidth().background(ImColors.surface)) {
                    ImCell(
                        title = "查找聊天内容",
                        value = "图 / 视 / 文件 / 卡片",
                        chevron = true,
                        onClick = onOpenMediaGallery
                    )
                }
            }

            item(key = "switches") {
                Spacer(Modifier.height(10.dp))
                Column(modifier = Modifier.fillMaxWidth().background(ImColors.surface)) {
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
                        Text("消息免打扰", color = ImColors.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Switch(
                            checked = muted,
                            onCheckedChange = { onToggleFlag("muted") },
                            colors = SwitchDefaults.colors(checkedTrackColor = ImColors.green, checkedThumbColor = Color.White)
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
                        Text("置顶聊天", color = ImColors.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Switch(
                            checked = pinned,
                            onCheckedChange = { onToggleFlag("pinned") },
                            colors = SwitchDefaults.colors(checkedTrackColor = ImColors.green, checkedThumbColor = Color.White)
                        )
                    }
                }
            }

            item(key = "actions") {
                Spacer(Modifier.height(10.dp))
                Column(modifier = Modifier.fillMaxWidth().background(ImColors.surface)) {
                    ImCell(
                        title = "清空本机聊天记录",
                        danger = true,
                        chevron = false,
                        onClick = { confirmClear = true }
                    )
                    ImDivider()
                    ImCell(
                        title = if (isBlocked) "移出黑名单" else "加入黑名单",
                        danger = !isBlocked,
                        chevron = false,
                        onClick = onToggleBlock
                    )
                    ImDivider()
                    ImCell(
                        title = "投诉 / 举报",
                        danger = true,
                        chevron = false,
                        onClick = { reportOpen = true }
                    )
                }
            }
        }
    }

    if (confirmClear) {
        ImActionDialog(
            title = "清空本机记录",
            message = "只清除当前设备缓存里的聊天记录，不影响对方或云端。",
            icon = Icons.Outlined.Delete,
            confirmText = "清空记录",
            danger = true,
            onConfirm = {
                confirmClear = false
                onClearLocal()
            },
            onDismiss = { confirmClear = false }
        )
    }

    if (reportOpen) {
        val reasons = listOf("骚扰 / 垃圾广告", "诈骗 / 欺诈", "人身攻击", "违规违法内容", "其他")
        ImChoiceDialog(
            title = "举报用户",
            subtitle = "请选择最符合的举报原因，我们会尽快核实处理",
            options = reasons.map { ImDialogChoice(label = it, emoji = "🚩", danger = true) },
            onSelect = { index ->
                reportOpen = false
                onReportUser(reasons[index])
            },
            onDismiss = { reportOpen = false }
        )
    }
}

// ------------------------------------------------------------------ 群聊列表

@Composable
internal fun GroupListPage(
    conversations: List<SocialConversation>,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit,
    onCreateGroup: () -> Unit,
    onJoinByCode: (String) -> Unit = {}
) {
    val groups = conversations.filter { it.isGroup && !it.isPublic }
    var joinDialogOpen by remember { mutableStateOf(false) }
    var codeInput by remember { mutableStateOf("") }

    ImPageScaffold(
        title = "群聊",
        onBack = onBack,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { joinDialogOpen = true }) {
                    Text("口令进群", color = ImColors.link, fontSize = 13.sp)
                }
                IconButton(onClick = onCreateGroup, modifier = Modifier.size(40.dp)) {
                    Icon(
                        Icons.Outlined.Group,
                        contentDescription = "发起群聊",
                        tint = ImColors.text,
                        modifier = Modifier.size(22.dp)
                    )
                }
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
                Text("选几个好友，或输入群口令加入", color = ImColors.textMuted, fontSize = 12.sp)
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        ImPrimaryButton(text = "发起群聊", onClick = onCreateGroup)
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        ImPrimaryButton(text = "口令进群") { joinDialogOpen = true }
                    }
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

    if (joinDialogOpen) {
        ImFormDialog(
            title = "口令进群",
            subtitle = "粘贴同学分享的群口令或群号",
            onDismiss = { joinDialogOpen = false },
            primaryText = "加入群聊",
            primaryEnabled = codeInput.trim().isNotEmpty(),
            onPrimary = {
                val value = codeInput.trim()
                joinDialogOpen = false
                codeInput = ""
                onJoinByCode(value)
            }
        ) {
            ImTextField(
                value = codeInput,
                onValueChange = { if (it.length <= 120) codeInput = it },
                label = "群口令",
                placeholder = "例如：g_xxxx 或 pocketagent://group/..."
            )
        }
    }
}

// ------------------------------------------------------------------ 设置

private data class SettingsHubEntry(
    val icon: ImageVector,
    val title: String,
    val subtitle: String? = null,
    val value: String? = null,
    val tint: Color = ImColors.green,
    val danger: Boolean = false,
    val onClick: (() -> Unit)? = null
)

@Composable
private fun SettingsHubRow(entry: SettingsHubEntry) {
    val textColor = if (entry.danger) ImColors.iconRed else ImColors.text
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (entry.onClick != null) Modifier.clickable(onClick = entry.onClick)
                else Modifier
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(entry.tint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = entry.icon,
                contentDescription = null,
                tint = entry.tint,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                color = textColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!entry.subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = entry.subtitle,
                    color = ImColors.textMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!entry.value.isNullOrBlank()) {
            Text(
                text = entry.value,
                color = ImColors.textMuted,
                fontSize = 12.sp,
                maxLines = 1,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
        if (entry.onClick != null) {
            Text("›", color = ImColors.textMuted, fontSize = 18.sp, modifier = Modifier.padding(start = 4.dp))
        }
    }
}

@Composable
private fun SettingsHubGroup(title: String, entries: List<SettingsHubEntry>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
    ) {
        Text(
            text = title,
            color = ImColors.textMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 18.dp, bottom = 6.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(ImColors.surface)
        ) {
            entries.forEachIndexed { index, entry ->
                if (index > 0) ImDivider(start = 60)
                SettingsHubRow(entry)
            }
        }
    }
}

/** 关于 PocketAgent：版本信息、检查更新与协议入口。 */
@Composable
private fun AboutPocketAgentPanel(
    version: String,
    checkingUpdate: Boolean,
    onCheckUpdate: () -> Unit,
    onBack: () -> Unit,
    onOpenUpdateHistory: () -> Unit,
    onOpenFeedback: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    ImPageScaffold(title = "关于 PocketAgent", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(ImColors.surface)
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            androidx.compose.ui.graphics.Brush.linearGradient(
                                listOf(ImColors.green, ImColors.aiAccent)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "PocketAgent",
                    color = ImColors.text,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "口袋里的 AI 智能体 · 校园社交与工具",
                    color = ImColors.textMuted,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "版本 v$version · 构建 ${com.pocketagent.app.BuildConfig.VERSION_CODE}",
                    color = ImColors.textMuted,
                    fontSize = 11.sp
                )
            }

            SettingsHubGroup(
                "版本与更新",
                listOf(
                    SettingsHubEntry(
                        icon = Icons.Outlined.SystemUpdateAlt,
                        title = "检查更新",
                        subtitle = if (checkingUpdate) {
                            "正在连接更新服务器…"
                        } else {
                            "当前版本 v$version，点击检查新版本"
                        },
                        value = if (checkingUpdate) "检查中…" else null,
                        tint = ImColors.green
                    ) { onCheckUpdate() },
                    SettingsHubEntry(
                        icon = Icons.Outlined.History,
                        title = "更新历史",
                        subtitle = "查看每个版本新增和修复了什么",
                        tint = Color(0xFF0EA5E9)
                    ) { onOpenUpdateHistory() },
                    SettingsHubEntry(
                        icon = Icons.Outlined.Info,
                        title = "运行环境",
                        subtitle = "Android ${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT}",
                        tint = Color(0xFF0EA5E9)
                    )
                )
            )

            SettingsHubGroup(
                "服务与协议",
                listOf(
                    SettingsHubEntry(
                        icon = Icons.Outlined.HelpOutline,
                        title = "意见反馈",
                        subtitle = "问题上报或功能建议",
                        tint = Color(0xFF06B6D4)
                    ) { onOpenFeedback() },
                    SettingsHubEntry(
                        icon = Icons.Outlined.Description,
                        title = "用户服务协议",
                        tint = Color(0xFF64748B)
                    ) { onOpenTerms() },
                    SettingsHubEntry(
                        icon = Icons.Outlined.PrivacyTip,
                        title = "隐私政策",
                        tint = Color(0xFF64748B)
                    ) { onOpenPrivacy() }
                )
            )

            Text(
                text = "PocketAgent 仍在持续迭代，欢迎通过意见反馈告诉我们你的想法。",
                color = ImColors.textMuted.copy(alpha = 0.72f),
                fontSize = 11.sp,
                lineHeight = 16.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 18.dp)
            )
        }
    }
}

/**
 * 关于 → 更新历史：按版本倒序展示更新内容。
 * 数据优先来自更新清单里的 history 字段，断网时用内置记录兜底。
 */
@Composable
private fun UpdateHistoryPanel(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val entries = remember {
        com.pocketagent.app.data.update.AppUpdateHistory.load(context)
    }
    ImPageScaffold(title = "更新历史", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "PocketAgent 的每次更新都会记录在这里，方便你回顾新增功能与修复内容。",
                color = ImColors.textMuted,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
            )
            entries.forEach { entry ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(ImColors.surface)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(ImColors.green.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "v${entry.versionName}",
                                color = ImColors.greenText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (entry.date.isNotBlank()) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = entry.date,
                                color = ImColors.textMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                    if (entry.notes.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        entry.notes.forEach { note ->
                            Row(
                                modifier = Modifier.padding(vertical = 2.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 7.dp)
                                        .size(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(ImColors.greenText)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = note,
                                    color = ImColors.textSub,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = ImColors.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = ImColors.textMuted, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = ImColors.green
            )
        )
    }
}

@Composable
internal fun MyToolsPage(
    onBack: () -> Unit,
    onOpen: (ImRoute) -> Unit
) {
    ImPageScaffold(title = "校园工具", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp)
        ) {
            SettingsHubGroup(
                "学习",
                listOf(
                    SettingsHubEntry(Icons.Outlined.DateRange, "课表与 DDL 管家", "课程、作业截止提醒", tint = ImColors.green) {
                        onOpen(ImRoute.Schedule)
                    },
                    SettingsHubEntry(Icons.Outlined.CheckCircle, "倒数与纪念日", "考试、生日和重要日子", tint = ImColors.green) {
                        onOpen(ImRoute.Countdowns)
                    },
                    SettingsHubEntry(Icons.Outlined.Star, "习惯打卡", "21 天养成一个小习惯", tint = Color(0xFFF59E0B)) {
                        onOpen(ImRoute.Habits)
                    },
                    SettingsHubEntry(Icons.Outlined.AutoAwesome, "AI 面试陪练", "模拟面试与复盘评分", tint = Color(0xFF7C5CFF)) {
                        onOpen(ImRoute.AiCoach)
                    }
                )
            )
            SettingsHubGroup(
                "记录",
                listOf(
                    SettingsHubEntry(Icons.Outlined.Storefront, "消费账本", "记录每天的花销", tint = Color(0xFFF59E0B)) {
                        onOpen(ImRoute.Ledger)
                    },
                    SettingsHubEntry(Icons.Outlined.FavoriteBorder, "心愿墙", "写下想完成的小目标", tint = Color(0xFFEC4899)) {
                        onOpen(ImRoute.WishWall)
                    },
                    SettingsHubEntry(Icons.Outlined.PhotoLibrary, "回忆墙", "把校园时光存档", tint = Color(0xFF06B6D4)) {
                        onOpen(ImRoute.Memories)
                    }
                )
            )
            SettingsHubGroup(
                "内容",
                listOf(
                    SettingsHubEntry(Icons.Outlined.Info, "校园周报", "一周热门与好友动态", tint = ImColors.green) {
                        onOpen(ImRoute.WeeklyReport)
                    },
                    SettingsHubEntry(Icons.Outlined.AutoAwesome, "卡片模板", "发帖时套用精美卡片", tint = Color(0xFF7C5CFF)) {
                        onOpen(ImRoute.TemplateMarket)
                    },
                    SettingsHubEntry(Icons.Outlined.ChatBubbleOutline, "每日情报早报", "AI 汇总今天值得看的事", tint = Color(0xFF06B6D4)) {
                        onOpen(ImRoute.DailyBrief)
                    }
                )
            )
            SettingsHubGroup(
                "连接",
                listOf(
                    SettingsHubEntry(Icons.Outlined.QrCodeScanner, "扫一扫", "识别同学码、群码和普通二维码", tint = ImColors.green) {
                        onOpen(ImRoute.Scan)
                    },
                    SettingsHubEntry(Icons.Outlined.QrCode2, "我的二维码", "让同学扫码加你", tint = Color(0xFF7C5CFF)) {
                        onOpen(ImRoute.MyQr)
                    }
                )
            )
        }
    }
}

@Composable
internal fun MyCollectionsPage(
    favoriteCount: Int,
    bookmarkCount: Int,
    onBack: () -> Unit,
    onOpen: (ImRoute) -> Unit
) {
    ImPageScaffold(title = "我的收藏", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp)
        ) {
            SettingsHubGroup(
                "内容收藏",
                listOf(
                    SettingsHubEntry(
                        Icons.Outlined.Star,
                        "收藏的动态",
                        "收藏过的广场帖子",
                        value = if (favoriteCount > 0) "$favoriteCount 篇" else null,
                        tint = Color(0xFFF59E0B)
                    ) { onOpen(ImRoute.Favorites) },
                    SettingsHubEntry(
                        Icons.Outlined.ChatBubbleOutline,
                        "收藏的消息",
                        "聊天里保存下来的消息",
                        value = if (bookmarkCount > 0) "$bookmarkCount 条" else null,
                        tint = Color(0xFF7C5CFF)
                    ) { onOpen(ImRoute.Bookmarks) }
                )
            )
            SettingsHubGroup(
                "我发布的",
                listOf(
                    SettingsHubEntry(
                        Icons.Outlined.Person,
                        "我的动态",
                        "查看、编辑或删除自己发布的帖子",
                        tint = ImColors.green
                    ) { onOpen(ImRoute.MyPosts) }
                )
            )
        }
    }
}

private data class SettingsSearchEntry(
    val title: String,
    val subtitle: String,
    val action: () -> Unit
)

private enum class SettingsPanel {
    ACCOUNT,
    APPEARANCE,
    FONT_SIZE,
    NOTIFICATIONS,
    CHAT_AI,
    STORAGE,
    PERMISSIONS,
    STORE,
    PHOTO_FRAME,
    PHOTO_EDITOR,
    ID_PHOTO,
    RAW_INFO,
    ABOUT,
    UPDATE_HISTORY,
    SESSION_POLICY
}

/** 二级设置页的系统返回目标；返回 null 表示回到设置首页。 */
private fun settingsPanelParent(panel: SettingsPanel): SettingsPanel? = when (panel) {
    SettingsPanel.FONT_SIZE -> SettingsPanel.APPEARANCE
    SettingsPanel.SESSION_POLICY -> SettingsPanel.ACCOUNT
    SettingsPanel.UPDATE_HISTORY -> SettingsPanel.ABOUT
    else -> null
}

@Composable
internal fun SettingsPage(
    me: SocialProfile?,
    blockedCount: Int = 0,
    onBack: () -> Unit,
    onOpenRemoteControl: () -> Unit = {},
    onOpenBlacklist: () -> Unit = {},
    onOpenInterests: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onOpenIdentity: () -> Unit = {},
    onOpenModeration: () -> Unit = {},
    onOpenMyReports: () -> Unit = {},
    onOpenMyData: () -> Unit = {},
    onOpenAppeals: () -> Unit = {},
    onOpenComplianceContact: () -> Unit = {},
    onOpenMarketRules: () -> Unit = {},
    onToggleModeration: (Boolean) -> Unit = {},
    onChangePassword: (oldPwd: String, newPwd: String, onDone: () -> Unit) -> Unit = { _, _, _ -> },
    onUpdateAutoReply: (Boolean, String) -> Unit = { _, _ -> },
    onDeleteAccount: (password: String, onResult: (Boolean, String) -> Unit) -> Unit = { _, cb -> cb(false, "暂不支持") },
    onSubmitFeedback: (content: String, contact: String, onDone: () -> Unit) -> Unit = { _, _, done -> done() },
    onRefresh: () -> Unit,
    onLogout: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var cacheSize by remember { mutableStateOf("计算中…") }
    var version by remember { mutableStateOf("-") }
    var confirmLogout by remember { mutableStateOf(false) }
    var showDeleteAccount by remember { mutableStateOf(false) }
    var deletePwd by remember { mutableStateOf("") }
    var deleteErr by remember { mutableStateOf("") }
    var deletingAccount by remember { mutableStateOf(false) }
    var showFeedbackDialog by remember { mutableStateOf(false) }
    var feedbackText by remember { mutableStateOf("") }
    var feedbackContact by remember { mutableStateOf("") }
    var legalDialogType by remember { mutableStateOf<String?>(null) }
    var showClearCache by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }
    val updateScope = rememberCoroutineScope()
    val minorToggle: (Boolean) -> Unit = { enabled ->
        com.pocketagent.app.data.social.MinorModeStore.setEnabled(context, enabled)
        updateScope.launch {
            runCatching {
                com.pocketagent.app.data.social.SocialRepository.get(context)
                    .callSocial("user.minorMode", mapOf("enabled" to enabled))
            }.onFailure {
                AuraTip.error(it.message ?: "未成年人模式同步失败")
            }
        }
    }
    var changingPwd by remember { mutableStateOf(false) }
    var oldPwd by remember { mutableStateOf("") }
    var newPwd by remember { mutableStateOf("") }
    var confirmPwd by remember { mutableStateOf("") }
    var pwdError by remember { mutableStateOf("") }
    var showAutoReplyDialog by remember { mutableStateOf(false) }
    var notifyEnabled by remember { mutableStateOf(SocialNotifier.isEnabled(context)) }
    val minorMode by com.pocketagent.app.data.social.MinorModeStore.flow(context).collectAsState()
    val initialPullStyle = rememberAuraPullStyle()
    var pullStyle by remember { mutableStateOf(initialPullStyle) }
    var settingsQuery by remember { mutableStateOf("") }
    var settingsPanel by remember { mutableStateOf<SettingsPanel?>(null) }
    // RAW 信息页「转入修图」时携带的源文件，避免用户二次选图。
    var photoEditorSeed by remember { mutableStateOf<android.net.Uri?>(null) }
    var photoEditorSeedRaw by remember { mutableStateOf(false) }
    val profileStyle by ProfileStyleStore.style.collectAsState()
    var showProfileStyleDialog by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { ProfileStyleStore.init(context) }
    val showSidebarHandle by
        com.pocketagent.app.ui.aura.AuraSidebarHandleStore.showHandle.collectAsState()
    LaunchedEffect(Unit) {
        com.pocketagent.app.ui.aura.AuraSidebarHandleStore.init(context)
    }
    val fontIndex by com.pocketagent.app.ui.theme.FontScaleStore.index.collectAsState()
    val askNotifyPerm = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            SocialNotifier.setEnabled(context, true)
            notifyEnabled = true
            com.pocketagent.app.data.social.SocialGuardService.start(context)
        } else {
            android.widget.Toast.makeText(context, "请在系统设置里允许通知权限", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    val toggleNotifications: () -> Unit = {
        if (notifyEnabled) {
            SocialNotifier.setEnabled(context, false)
            notifyEnabled = false
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                askNotifyPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                SocialNotifier.setEnabled(context, true)
                notifyEnabled = true
                com.pocketagent.app.data.social.SocialGuardService.start(context)
            }
        }
    }

    val openSystemSettings: () -> Unit = {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.fromParts("package", context.packageName, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    val sendTestNotification: () -> Unit = {
        val posted = runCatching { SocialNotifier(context).notifyTest() }.getOrDefault(false)
        if (posted) {
            android.widget.Toast.makeText(context, "已发送，去通知栏看看", android.widget.Toast.LENGTH_SHORT).show()
        } else {
            android.widget.Toast.makeText(context, "通知被系统关闭了，请到系统设置里允许", android.widget.Toast.LENGTH_SHORT).show()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            } else {
                openSystemSettings()
            }
        }
    }

    val requestTestNotification: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            askNotifyPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            if (!notifyEnabled) {
                SocialNotifier.setEnabled(context, true)
                notifyEnabled = true
                com.pocketagent.app.data.social.SocialGuardService.start(context)
            }
            sendTestNotification()
        }
    }

    val checkForUpdate: () -> Unit = {
        if (!checkingUpdate) {
            checkingUpdate = true
            updateScope.launch {
                val result = com.pocketagent.app.data.update.AppUpdater.checkResult(allowPrompted = true)
                checkingUpdate = false
                when (result) {
                    is com.pocketagent.app.data.update.UpdateCheckResult.Available ->
                        com.pocketagent.app.data.update.UpdatePromptBus.request(result.info)
                    is com.pocketagent.app.data.update.UpdateCheckResult.Failed ->
                        AuraTip.error("检查失败：${result.reason}")
                    else -> AuraTip.show("当前已是最新版本 v$version")
                }
            }
        }
    }

    val searchEntries = buildList {
        add(SettingsSearchEntry("账号与安全", "账号资料、修改密码、复制账号 ID") { settingsPanel = SettingsPanel.ACCOUNT })
        add(SettingsSearchEntry("登录设备管理", "手机 / Web / 电脑 / 小程序允许同时登录的数量") {
            settingsPanel = SettingsPanel.SESSION_POLICY
        })
        add(SettingsSearchEntry("身份认证", "校园实名认证（测试阶段非必填）") { onOpenIdentity() })
        add(SettingsSearchEntry("外观与显示", "AURA 风格与液态玻璃参数") { settingsPanel = SettingsPanel.APPEARANCE })
        add(SettingsSearchEntry("主页侧栏按钮", "显示或隐藏主页左下角的侧栏快捷入口") {
            settingsPanel = SettingsPanel.APPEARANCE
        })
        add(SettingsSearchEntry("个人主页样式", "聊天头像进入的个人主页：经典 / 展开封面") { showProfileStyleDialog = true })
        add(SettingsSearchEntry("字体大小", "调整聊天和广场动态的字号") { settingsPanel = SettingsPanel.FONT_SIZE })
        add(SettingsSearchEntry("通知与提醒", "新消息、@你、好友申请的通知开关") { settingsPanel = SettingsPanel.NOTIFICATIONS })
        add(SettingsSearchEntry("聊天与 AI", "AI 分身、兴趣偏好、举报与内容审核") { settingsPanel = SettingsPanel.CHAT_AI })
        add(SettingsSearchEntry("存储与同步", "刷新云端数据、清理本机缓存") { settingsPanel = SettingsPanel.STORAGE })
        add(SettingsSearchEntry("兴趣偏好", "影响广场推荐与灵魂匹配破冰") { onOpenInterests() })
        add(SettingsSearchEntry("隐私设置", "动态可见范围、在线状态、加好友与私聊权限") { onOpenPrivacy() })
        add(SettingsSearchEntry("未成年人模式", "隐藏交易入口，限制陌生人私聊与附近发现") {
            settingsQuery = ""
        })
        add(SettingsSearchEntry("举报记录", "查看自己提交的举报处理进度") { onOpenMyReports() })
        add(SettingsSearchEntry("我的数据", "查看、导出和更正个人数据") { onOpenMyData() })
        add(SettingsSearchEntry("申诉", "对账号处罚或内容下架提交独立申诉") { onOpenAppeals() })
        add(SettingsSearchEntry("举报与申诉渠道", "公开举报邮箱、热线和规则版本") { onOpenComplianceContact() })
        add(SettingsSearchEntry("集市规则", "交易风险提示、禁止品类、举报和下架规则") {
            onOpenMarketRules()
        })
        if (me?.isAdmin == true) {
            add(SettingsSearchEntry("内容审核", "举报处理、违规内容下架") { onOpenModeration() })
        }
        add(SettingsSearchEntry("AI 分身托管", "忙碌或离线时由 AI 分身礼貌代回") { showAutoReplyDialog = true })
        add(SettingsSearchEntry("系统通知栏提醒", "新消息、@你、好友申请的通知开关") {
            settingsPanel = SettingsPanel.NOTIFICATIONS
        })
        add(SettingsSearchEntry("黑名单", "被拉黑的用户和屏蔽关系") { onOpenBlacklist() })
        add(SettingsSearchEntry("复制我的账号 ID", "复制 PocketAgent 微信号") {
            val id = me?.uid.orEmpty()
            if (id.isNotBlank()) clipboard.setText(AnnotatedString(id))
        })
        add(SettingsSearchEntry("修改密码", "定期更换密码，账号更安全") {
            oldPwd = ""
            newPwd = ""
            confirmPwd = ""
            pwdError = ""
            changingPwd = true
        })
        add(SettingsSearchEntry("刷新云端数据", "会话、好友、动态重新拉一遍") { onRefresh() })
        add(SettingsSearchEntry("清理本机缓存", "清理图片缓存与临时文件") { showClearCache = true })
        add(SettingsSearchEntry("退出登录", "退出后需要账号密码重新登录") { confirmLogout = true })
        add(SettingsSearchEntry("注销账号", "永久删除账号与关联云端数据") {
            deletePwd = ""
            deleteErr = ""
            showDeleteAccount = true
        })
        add(SettingsSearchEntry("意见反馈", "问题上报或功能建议") {
            feedbackText = ""
            feedbackContact = ""
            showFeedbackDialog = true
        })
        add(SettingsSearchEntry("用户服务协议", "查看用户服务协议") { legalDialogType = "terms" })
        add(SettingsSearchEntry("隐私政策", "查看隐私政策") { legalDialogType = "privacy" })
        add(SettingsSearchEntry("社区公约", "社区规范、违规处理与申诉时限") { legalDialogType = "community" })
        add(SettingsSearchEntry("关于 PocketAgent", "版本信息、检查更新与协议") { settingsPanel = SettingsPanel.ABOUT })
        add(SettingsSearchEntry("更新历史", "查看每个版本新增和修复了什么") { settingsPanel = SettingsPanel.UPDATE_HISTORY })
        add(SettingsSearchEntry("系统权限", "通知、相机、存储等系统授权") { settingsPanel = SettingsPanel.PERMISSIONS })
        add(SettingsSearchEntry("应用商店", "下载并安装云端提供的安装包") { settingsPanel = SettingsPanel.STORE })
        add(SettingsSearchEntry("图片工具", "加边框、圆角、模糊背景、水印") { settingsPanel = SettingsPanel.PHOTO_FRAME })
        add(SettingsSearchEntry("证件照", "一寸二寸、自动对齐、换底色、排版打印") { settingsPanel = SettingsPanel.ID_PHOTO })
        add(SettingsSearchEntry("RAW 信息", "读 DNG、拍摄参数、亮度与色彩分布") { settingsPanel = SettingsPanel.RAW_INFO })
        add(SettingsSearchEntry("手机远程连接", "用电脑网页控制这台手机") { onOpenRemoteControl() })
    }
    val normalizedQuery = settingsQuery.trim()
    val filteredEntries = if (normalizedQuery.isBlank()) {
        emptyList()
    } else {
        searchEntries.filter {
            it.title.contains(normalizedQuery, ignoreCase = true) ||
                it.subtitle.contains(normalizedQuery, ignoreCase = true)
        }
    }

    if (confirmLogout) {
        ImActionDialog(
            title = "退出登录",
            message = "退出后要用账号密码重新登录，好友和聊天记录都还在云端。",
            icon = Icons.Outlined.Logout,
            confirmText = "退出登录",
            danger = true,
            onConfirm = {
                confirmLogout = false
                onLogout()
            },
            onDismiss = { confirmLogout = false }
        )
    }

    LaunchedEffect(Unit) {
        cacheSize = runCatching {
            val internalBytes = context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            val extBytes = context.externalCacheDir?.walkTopDown()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
            val bytes = internalBytes + extBytes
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

    BackHandler(enabled = settingsPanel != null) {
        settingsPanel = settingsPanel?.let(::settingsPanelParent)
    }

    val panel = settingsPanel
    if (panel == null) {
        ImPageScaffold(title = "设置", onBack = onBack) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                item(key = "settings_search") {
                    Spacer(Modifier.height(10.dp))
                    ImTextField(
                        value = settingsQuery,
                        onValueChange = { settingsQuery = it },
                        label = "搜索设置",
                        placeholder = "搜索功能名，如 隐私 / 通知 / 缓存 / 更新",
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
                if (normalizedQuery.isNotBlank()) {
                    item(key = "search_result_header") {
                        Text(
                            text = if (filteredEntries.isEmpty()) {
                                "没有找到相关设置"
                            } else {
                                "搜索结果 · ${filteredEntries.size} 项"
                            },
                            color = ImColors.textMuted,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(start = 18.dp, top = 12.dp)
                        )
                    }
                    if (filteredEntries.isNotEmpty()) {
                        item(key = "search_results") {
                            SettingsHubGroup(
                                "匹配项",
                                filteredEntries.map { entry ->
                                    SettingsHubEntry(
                                        icon = Icons.Outlined.Settings,
                                        title = entry.title,
                                        subtitle = entry.subtitle
                                    ) {
                                        settingsQuery = ""
                                        entry.action()
                                    }
                                }
                            )
                        }
                    }
                } else {
                    item(key = "group_account") {
                        SettingsHubGroup(
                            "账号",
                            listOf(
                                SettingsHubEntry(
                                    icon = Icons.Outlined.Person,
                                    title = "账号与安全",
                                    subtitle = "账号资料、修改密码、复制账号 ID"
                                ) { settingsPanel = SettingsPanel.ACCOUNT },
                                SettingsHubEntry(
                                    icon = Icons.Outlined.PrivacyTip,
                                    title = "隐私设置",
                                    subtitle = "动态可见范围、在线状态、加好友与私聊权限",
                                    tint = Color(0xFF7C5CFF)
                                ) { onOpenPrivacy() },
                                SettingsHubEntry(
                                    icon = Icons.Outlined.Block,
                                    title = "黑名单",
                                    subtitle = "被拉黑的用户和屏蔽关系",
                                    value = if (blockedCount > 0) "$blockedCount 人" else null,
                                    tint = Color(0xFFEC4899)
                                ) { onOpenBlacklist() },
                                SettingsHubEntry(
                                    icon = Icons.Outlined.Storage,
                                    title = "我的数据",
                                    subtitle = "查看数据量、导出副本、更正个人资料",
                                    tint = Color(0xFF06B6D4)
                                ) { onOpenMyData() }
                            )
                        )
                    }
                    item(key = "group_general") {
                        SettingsHubGroup(
                            "通用",
                            listOf(
                                SettingsHubEntry(
                                    icon = Icons.Outlined.Link,
                                    title = "手机远程连接",
                                    subtitle = "用电脑网页控制这台手机，需开启无障碍权限",
                                    tint = Color(0xFF7C5CFF)
                                ) { onOpenRemoteControl() },
                                SettingsHubEntry(
                                    icon = Icons.Outlined.Palette,
                                    title = "外观与显示",
                                    subtitle = "AURA 双模、液态玻璃参数",
                                    tint = Color(0xFF7C5CFF)
                                ) { settingsPanel = SettingsPanel.APPEARANCE },
                                SettingsHubEntry(
                                    icon = Icons.Outlined.Person,
                                    title = "个人主页样式",
                                    subtitle = "聊天头像进入时的个人主页样式",
                                    value = profileStyle.label,
                                    tint = ImColors.green
                                ) { showProfileStyleDialog = true },
                                SettingsHubEntry(
                                    icon = Icons.Outlined.Notifications,
                                    title = "通知与提醒",
                                    subtitle = "新消息、@你、好友申请的通知开关",
                                    value = if (notifyEnabled) "已开启" else "已关闭",
                                    tint = Color(0xFFF59E0B)
                                ) { settingsPanel = SettingsPanel.NOTIFICATIONS },
                                SettingsHubEntry(
                                    icon = Icons.Outlined.AutoAwesome,
                                    title = "聊天与 AI",
                                    subtitle = "AI 分身、兴趣偏好、举报与内容审核",
                                    tint = ImColors.green
                                ) { settingsPanel = SettingsPanel.CHAT_AI },
                                SettingsHubEntry(
                                    icon = Icons.Outlined.Storage,
                                    title = "存储与同步",
                                    subtitle = "刷新云端数据、清理本机缓存",
                                    value = cacheSize,
                                    tint = Color(0xFF06B6D4)
                                ) { settingsPanel = SettingsPanel.STORAGE },
                                SettingsHubEntry(
                                    icon = Icons.Outlined.Settings,
                                    title = "系统权限",
                                    subtitle = "通知、相机、相册、位置等授权状态",
                                    tint = Color(0xFF64748B)
                                ) { settingsPanel = SettingsPanel.PERMISSIONS },
                                SettingsHubEntry(
                                    icon = Icons.Outlined.Storefront,
                                    title = "应用商店",
                                    subtitle = "下载并安装云端提供的安装包",
                                    tint = Color(0xFF7C5CFF)
                                ) { settingsPanel = SettingsPanel.STORE },
                                SettingsHubEntry(
                                    icon = Icons.Outlined.PhotoLibrary,
                                    title = "图片工具",
                                    subtitle = "给照片加边框、圆角、模糊背景和水印",
                                    tint = Color(0xFF0EA5A5)
                                ) { settingsPanel = SettingsPanel.PHOTO_FRAME },
                                SettingsHubEntry(
                                    icon = Icons.Outlined.Tune,
                                    title = "照片修图",
                                    subtitle = "曝光、调色、曲线、细节、裁剪，LR 风格调整",
                                    tint = Color(0xFF8B7CFF)
                                ) { settingsPanel = SettingsPanel.PHOTO_EDITOR },
                                SettingsHubEntry(
                                    icon = Icons.Outlined.Badge,
                                    title = "证件照",
                                    subtitle = "一寸二寸、自动对齐人脸、换底色、排版打印",
                                    tint = Color(0xFF2F7DF6)
                                ) { settingsPanel = SettingsPanel.ID_PHOTO },
                                SettingsHubEntry(
                                    icon = Icons.Outlined.Analytics,
                                    title = "RAW 信息",
                                    subtitle = "读 DNG、看拍摄参数、亮度和色彩分布",
                                    tint = Color(0xFF0F766E)
                                ) { settingsPanel = SettingsPanel.RAW_INFO }
                            )
                        )
                    }
                    item(key = "pull_style") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ImColors.surface)
                                .padding(14.dp)
                        ) {
                            AuraPullStylePicker(
                                current = pullStyle,
                                onSelect = { style ->
                                    pullStyle = style
                                    saveAuraPullStyle(context, style)
                                }
                            )
                        }
                    }
                    item(key = "group_about") {
                        SettingsHubGroup(
                            "关于",
                            listOf(
                                SettingsHubEntry(
                                    icon = Icons.Outlined.Info,
                                    title = "关于 PocketAgent",
                                    subtitle = "版本信息、检查更新与协议",
                                    tint = ImColors.green
                                ) { settingsPanel = SettingsPanel.ABOUT },
                                SettingsHubEntry(
                                    icon = Icons.Outlined.HelpOutline,
                                    title = "意见反馈",
                                    subtitle = "问题上报或功能建议",
                                    tint = Color(0xFF06B6D4)
                                ) {
                                    feedbackText = ""
                                    feedbackContact = ""
                                    showFeedbackDialog = true
                                },
                                SettingsHubEntry(
                                    icon = Icons.Outlined.Gavel,
                                    title = "申诉",
                                    subtitle = "账号处罚、内容下架与交易纠纷申诉",
                                    tint = Color(0xFFF59E0B)
                                ) { onOpenAppeals() },
                                SettingsHubEntry(
                                    icon = Icons.Outlined.Email,
                                    title = "举报与申诉渠道",
                                    subtitle = "公开举报邮箱、热线和规则版本",
                                    tint = Color(0xFFEC4899)
                                ) { onOpenComplianceContact() },
                                SettingsHubEntry(
                                    icon = Icons.Outlined.Description,
                                    title = "用户服务协议",
                                    tint = Color(0xFF64748B)
                                ) { legalDialogType = "terms" },
                                SettingsHubEntry(
                                    icon = Icons.Outlined.PrivacyTip,
                                    title = "隐私政策",
                                    tint = Color(0xFF64748B)
                                ) { legalDialogType = "privacy" }
                            )
                        )
                    }
                    item(key = "group_login") {
                        SettingsHubGroup(
                            "登录",
                            listOf(
                                SettingsHubEntry(
                                    icon = Icons.Outlined.Logout,
                                    title = "退出登录",
                                    subtitle = "退出后需要账号密码重新登录",
                                    danger = true,
                                    tint = ImColors.iconRed
                                ) { confirmLogout = true }
                            )
                        )
                    }
                    item(key = "group_danger") {
                        SettingsHubGroup(
                            "危险操作",
                            listOf(
                                SettingsHubEntry(
                                    icon = Icons.Outlined.Delete,
                                    title = "注销账号",
                                    subtitle = "永久删除账号与关联云端数据，无法恢复",
                                    danger = true,
                                    tint = ImColors.iconRed
                                ) {
                                    deletePwd = ""
                                    deleteErr = ""
                                    showDeleteAccount = true
                                }
                            )
                        )
                    }
                    item(key = "version_footer") {
                        Text(
                            text = "PocketAgent v$version",
                            color = ImColors.textMuted.copy(alpha = 0.6f),
                            fontSize = 11.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 24.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    } else {
        when (panel) {
            SettingsPanel.ACCOUNT -> ImPageScaffold(
                title = "账号与安全",
                onBack = { settingsPanel = null }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 28.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(ImColors.surface)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ImAvatar(
                            text = me?.nickName.orEmpty().ifBlank { "?" },
                            seed = me?.avatarSeed ?: 0,
                            size = 52.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = me?.nickName?.ifBlank { "未命名" } ?: "正在登录…",
                                color = ImColors.text,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "账号：${me?.account.orEmpty().ifBlank { "未绑定" }}",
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
                            contentDescription = "复制账号 ID",
                            tint = ImColors.textMuted,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable {
                                    val id = me?.uid.orEmpty()
                                    if (id.isNotBlank()) clipboard.setText(AnnotatedString(id))
                                }
                        )
                    }
                    SettingsHubGroup(
                        "登录安全",
                        listOf(
                            SettingsHubEntry(
                                icon = Icons.Outlined.Badge,
                                title = "身份认证",
                                subtitle = when {
                                    me?.identityVerified == true -> "已认证 · 校园身份已核验"
                                    me?.identityStatus == "pending" -> "审核中 · 请等待人工审核"
                                    me?.identityStatus == "rejected" -> "未通过 · 点击查看原因并重新提交"
                                    else -> "测试阶段非必填，可随时补充认证"
                                },
                                tint = ImColors.green
                            ) {
                                onOpenIdentity()
                            },
                            SettingsHubEntry(
                                icon = Icons.Outlined.Lock,
                                title = "修改密码",
                                subtitle = "定期更换密码，账号更安全",
                                tint = ImColors.green
                            ) {
                                oldPwd = ""
                                newPwd = ""
                                confirmPwd = ""
                                pwdError = ""
                                changingPwd = true
                            },
                            SettingsHubEntry(
                                icon = Icons.Outlined.PhoneAndroid,
                                title = "登录设备管理",
                                subtitle = "手机 / Web / 电脑 / 小程序分别设置同时在线数量",
                                tint = Color(0xFF0EA5E9)
                            ) {
                                settingsPanel = SettingsPanel.SESSION_POLICY
                            },
                            SettingsHubEntry(
                                icon = Icons.Outlined.ContentCopy,
                                title = "复制账号 ID",
                                subtitle = me?.uid.orEmpty().ifBlank { "-" },
                                tint = Color(0xFF7C5CFF)
                            ) {
                                val id = me?.uid.orEmpty()
                                if (id.isNotBlank()) clipboard.setText(AnnotatedString(id))
                            }
                        )
                    )
                    SettingsHubGroup(
                        "登录",
                        listOf(
                            SettingsHubEntry(
                                icon = Icons.Outlined.Logout,
                                title = "退出登录",
                                danger = true,
                                tint = ImColors.iconRed
                            ) { confirmLogout = true }
                        )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(ImColors.surface)
                    ) {
                        SettingsSwitchRow(
                            title = "未成年人模式",
                            subtitle = "阻止陌生人私聊，隐藏集市/消费，限制同校发现并每 40 分钟提醒休息",
                            checked = minorMode,
                            onCheckedChange = minorToggle
                        )
                    }
                    SettingsHubGroup(
                        "危险操作",
                        listOf(
                            SettingsHubEntry(
                                icon = Icons.Outlined.Delete,
                                title = "注销账号",
                                subtitle = "永久删除账号与关联云端数据，无法恢复",
                                danger = true,
                                tint = ImColors.iconRed
                            ) {
                                deletePwd = ""
                                deleteErr = ""
                                showDeleteAccount = true
                            }
                        )
                    )
                }
            }
            SettingsPanel.SESSION_POLICY -> LoginSessionPolicyPage(
                onBack = { settingsPanel = SettingsPanel.ACCOUNT }
            )
            SettingsPanel.APPEARANCE -> ImPageScaffold(
                title = "外观与显示",
                onBack = { settingsPanel = null }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    UiStyleSwitcherCard(
                        current = LocalUiStyle.current,
                        onSelect = { UiStyleStore.set(context, it) }
                    )
                    SettingsHubGroup(
                        "显示",
                        listOf(
                            SettingsHubEntry(
                                icon = Icons.Outlined.FormatSize,
                                title = "字体大小",
                                subtitle = "调整聊天和广场动态的字号",
                                value = com.pocketagent.app.ui.theme.FontScaleStore.labelOf(fontIndex),
                                tint = Color(0xFF0EA5E9)
                            ) { settingsPanel = SettingsPanel.FONT_SIZE }
                        )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp)
                    ) {
                        Text(
                            text = "主页",
                            color = ImColors.textMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 18.dp, bottom = 6.dp)
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(ImColors.surface)
                        ) {
                            SettingsSwitchRow(
                                title = "显示主页侧栏按钮",
                                subtitle = "关闭后隐藏左下角把手，仍可从左边缘右滑打开侧栏",
                                checked = showSidebarHandle,
                                onCheckedChange = { visible ->
                                    com.pocketagent.app.ui.aura.AuraSidebarHandleStore
                                        .set(context, visible)
                                }
                            )
                        }
                    }
                    val glassConfig by AuraGlassStore.config.collectAsState()
                    val dockStyle by com.pocketagent.app.ui.aura.AuraDockStyleStore.style.collectAsState()
                    com.pocketagent.app.ui.aura.AuraDockStyleCard(
                        current = dockStyle,
                        onSelect = { com.pocketagent.app.ui.aura.AuraDockStyleStore.set(context, it) }
                    )
                    AuraGlassSettingsCard(
                        config = glassConfig,
                        onUpdate = { AuraGlassStore.set(context, it) }
                    )
                }
            }
            SettingsPanel.FONT_SIZE -> FontSizePage(
                onBack = { settingsPanel = SettingsPanel.APPEARANCE },
                onDone = { next ->
                    com.pocketagent.app.ui.theme.FontScaleStore.set(context, next)
                    settingsPanel = SettingsPanel.APPEARANCE
                }
            )
            SettingsPanel.NOTIFICATIONS -> ImPageScaffold(
                title = "通知与提醒",
                onBack = { settingsPanel = null }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 28.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    ) {
                        Text(
                            text = "通知",
                            color = ImColors.textMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 18.dp, bottom = 6.dp)
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(ImColors.surface)
                        ) {
                            SettingsSwitchRow(
                                title = "系统通知栏提醒",
                                subtitle = "收到新消息、@你、好友申请时弹出通知栏提醒",
                                checked = notifyEnabled,
                                onCheckedChange = { toggleNotifications() }
                            )
                            ImDivider(start = 16)
                            SettingsHubRow(
                                SettingsHubEntry(
                                    icon = Icons.Outlined.Settings,
                                    title = "系统通知设置",
                                    subtitle = "通知渠道、声音与免打扰",
                                    tint = Color(0xFF64748B)
                                ) { openSystemSettings() }
                            )
                            if (com.pocketagent.app.BuildConfig.DEBUG) {
                                ImDivider(start = 16)
                                SettingsHubRow(
                                    SettingsHubEntry(
                                        icon = Icons.Outlined.Notifications,
                                        title = "发送测试通知",
                                        subtitle = "验证通知权限、渠道和静音设置是否正常",
                                        tint = Color(0xFFF59E0B)
                                    ) { requestTestNotification() }
                                )
                            }
                        }
                    }
                    Text(
                        text = "关闭后仍可在应用内查看消息；重新开启会启动后台消息守护。",
                        color = ImColors.textMuted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                    )
                }
            }
            SettingsPanel.CHAT_AI -> ImPageScaffold(
                title = "聊天与 AI",
                onBack = { settingsPanel = null }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 28.dp)
                ) {
                    SettingsHubGroup(
                        "AI 与推荐",
                        listOf(
                            SettingsHubEntry(
                                icon = Icons.Outlined.AutoAwesome,
                                title = "AI 分身托管",
                                subtitle = "忙碌或离线时由 AI 分身礼貌代回单聊消息",
                                value = if (me?.autoReplyEnabled == true) "已开启" else "未开启",
                                tint = ImColors.green
                            ) { showAutoReplyDialog = true },
                            SettingsHubEntry(
                                icon = Icons.Outlined.Star,
                                title = "兴趣偏好",
                                subtitle = "影响广场推荐与灵魂匹配破冰",
                                value = me?.interests?.size?.let { if (it > 0) "$it 个" else "未选择" } ?: "未选择",
                                tint = Color(0xFFF59E0B)
                            ) { onOpenInterests() }
                        )
                    )
                    SettingsHubGroup(
                        "安全与审核",
                        buildList {
                            add(
                                SettingsHubEntry(
                                    icon = Icons.Outlined.ChatBubbleOutline,
                                    title = "举报记录",
                                    subtitle = "查看自己提交的举报处理进度",
                                    tint = Color(0xFFEC4899)
                                ) { onOpenMyReports() }
                            )
                            if (me?.isAdmin == true) {
                                add(
                                    SettingsHubEntry(
                                        icon = Icons.Outlined.Shield,
                                        title = "内容审核",
                                        subtitle = "举报处理、违规内容下架",
                                        tint = Color(0xFF7C5CFF)
                                    ) { onOpenModeration() }
                                )
                            }
                        }
                    )
                    SettingsSwitchRow(
                        title = "自动违规词审核",
                        subtitle = "发送聊天、评论或发布帖子前自动检查违规词；关闭后不再拦截",
                        checked = me?.moderationEnabled != false,
                        onCheckedChange = onToggleModeration
                    )
                }
            }
            SettingsPanel.STORAGE -> ImPageScaffold(
                title = "存储与同步",
                onBack = { settingsPanel = null }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 28.dp)
                ) {
                    SettingsHubGroup(
                        "数据同步",
                        listOf(
                            SettingsHubEntry(
                                icon = Icons.Outlined.Refresh,
                                title = "刷新云端数据",
                                subtitle = "会话、好友、动态重新拉一遍",
                                tint = ImColors.green
                            ) { onRefresh() },
                            SettingsHubEntry(
                                icon = Icons.Outlined.Storage,
                                title = "清理本机缓存",
                                subtitle = "图片缓存、临时文件与预览缓存",
                                value = cacheSize,
                                tint = Color(0xFF06B6D4)
                            ) { showClearCache = true }
                        )
                    )
                    Text(
                        text = "清理缓存不会删除聊天记录、收藏或已下载的更新安装包。",
                        color = ImColors.textMuted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                    )
                }
            }
            SettingsPanel.PERMISSIONS -> SystemPermissionsPage(
                onBack = { settingsPanel = null }
            )
            SettingsPanel.STORE -> AppStorePage(
                onBack = { settingsPanel = null }
            )
            SettingsPanel.PHOTO_FRAME -> com.pocketagent.app.ui.screens.photo.PhotoFramePage(
                onBack = { settingsPanel = null }
            )
            SettingsPanel.PHOTO_EDITOR -> com.pocketagent.app.ui.screens.photo.PhotoEditorPage(
                onBack = {
                    settingsPanel = null
                    photoEditorSeed = null
                    photoEditorSeedRaw = false
                },
                initialUri = photoEditorSeed,
                initialRaw = photoEditorSeedRaw
            )
            SettingsPanel.ID_PHOTO -> com.pocketagent.app.ui.screens.photo.IdPhotoPage(
                onBack = { settingsPanel = null }
            )
            SettingsPanel.RAW_INFO -> com.pocketagent.app.ui.screens.photo.RawInfoPage(
                onBack = { settingsPanel = null },
                onOpenEditor = { uri ->
                    photoEditorSeed = uri
                    photoEditorSeedRaw = true
                    settingsPanel = SettingsPanel.PHOTO_EDITOR
                }
            )
            SettingsPanel.ABOUT -> AboutPocketAgentPanel(
                version = version,
                checkingUpdate = checkingUpdate,
                onCheckUpdate = checkForUpdate,
                onBack = { settingsPanel = null },
                onOpenUpdateHistory = { settingsPanel = SettingsPanel.UPDATE_HISTORY },
                onOpenFeedback = {
                    feedbackText = ""
                    feedbackContact = ""
                    showFeedbackDialog = true
                },
                onOpenTerms = { legalDialogType = "terms" },
                onOpenPrivacy = { legalDialogType = "privacy" }
            )
            SettingsPanel.UPDATE_HISTORY -> UpdateHistoryPanel(
                onBack = { settingsPanel = SettingsPanel.ABOUT }
            )
        }
    }

    if (false) {
    ImPageScaffold(title = "设置", onBack = onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item(key = "search") {
                Spacer(Modifier.height(10.dp))
                ImTextField(
                    value = settingsQuery,
                    onValueChange = { settingsQuery = it },
                    label = "搜索设置",
                    placeholder = "输入功能名或关键词，如 隐私 / 缓存 / 更新",
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
            if (normalizedQuery.isNotBlank()) {
                item(key = "search_result_header") {
                    Text(
                        text = if (filteredEntries.isEmpty()) {
                            "没有找到相关设置"
                        } else {
                            "搜索结果 · ${filteredEntries.size} 项"
                        },
                        color = ImColors.textMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
                items(filteredEntries, key = { it.title }) { entry ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ImColors.surface)
                    ) {
                        ImCell(
                            title = entry.title,
                            subtitle = entry.subtitle,
                            onClick = {
                                settingsQuery = ""
                                entry.action()
                            }
                        )
                        ImDivider()
                    }
                }
            }
            if (normalizedQuery.isBlank()) {
            item(key = "account") {
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(20.dp))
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

            item(key = "ui_style") {
                Spacer(Modifier.height(10.dp))
                UiStyleSwitcherCard(
                    current = LocalUiStyle.current,
                    onSelect = { UiStyleStore.set(context, it) },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }

            item(key = "dock_style") {
                val dockStyle by com.pocketagent.app.ui.aura.AuraDockStyleStore.style.collectAsState()
                Spacer(Modifier.height(10.dp))
                com.pocketagent.app.ui.aura.AuraDockStyleCard(
                    current = dockStyle,
                    onSelect = { com.pocketagent.app.ui.aura.AuraDockStyleStore.set(context, it) },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }

            item(key = "glass") {
                val glassConfig by AuraGlassStore.config.collectAsState()
                Spacer(Modifier.height(10.dp))
                AuraGlassSettingsCard(
                    config = glassConfig,
                    onUpdate = { AuraGlassStore.set(context, it) },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }

            item(key = "general") {
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(ImColors.surface)
                ) {
                    Text(
                        text = "社交与隐私",
                        color = ImColors.textMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp)
                    )
                    ImCell(
                        title = "兴趣偏好",
                        value = me?.interests?.size?.let { if (it > 0) "$it 个" else "未选择" } ?: "未选择",
                        subtitle = "影响广场推荐与灵魂匹配破冰",
                        onClick = onOpenInterests
                    )
                    ImDivider()
                    ImCell(
                        title = "隐私设置",
                        subtitle = "动态可见范围、在线状态、加好友与私聊权限",
                        onClick = onOpenPrivacy
                    )
                    ImDivider()
                    ImCell(
                        title = "未成年人模式",
                        subtitle = "隐藏交易入口，限制陌生人私聊与附近发现",
                        chevron = false,
                        onClick = {
                            com.pocketagent.app.data.social.MinorModeStore.setEnabled(context, !minorMode)
                        },
                        trailing = {
                            Switch(
                                checked = minorMode,
                                onCheckedChange = { checked ->
                                    com.pocketagent.app.data.social.MinorModeStore.setEnabled(context, checked)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = ImColors.green
                                )
                            )
                        }
                    )
                    ImDivider()
                    ImCell(
                        title = "举报记录",
                        subtitle = "查看自己提交的举报处理进度",
                        onClick = onOpenMyReports
                    )
                    ImDivider()
                    if (me?.isAdmin == true) {
                        ImCell(
                            title = "内容审核",
                            subtitle = "举报处理、违规内容下架",
                            onClick = onOpenModeration
                        )
                        ImDivider()
                    }
                    ImCell(
                        title = "AI 分身托管",
                        value = if (me?.autoReplyEnabled == true) "已开启" else "未开启",
                        subtitle = "忙碌/离线时由 AI 分身礼貌代回单聊消息",
                        onClick = { showAutoReplyDialog = true }
                    )
                    ImDivider()
                    Text(
                        text = "通知",
                        color = ImColors.textMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp)
                    )
                    ImCell(
                        title = "系统通知栏提醒",
                        subtitle = "收到新消息、@你、好友申请时弹出通知栏提醒",
                        chevron = false,
                        onClick = {
                            if (notifyEnabled) {
                                SocialNotifier.setEnabled(context, false)
                                notifyEnabled = false
                            } else {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    androidx.core.content.ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    askNotifyPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    SocialNotifier.setEnabled(context, true)
                                    notifyEnabled = true
                                    com.pocketagent.app.data.social.SocialGuardService.start(context)
                                }
                            }
                        },
                        trailing = {
                            Switch(
                                checked = notifyEnabled,
                                onCheckedChange = null,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = ImColors.green
                                )
                            )
                        }
                    )
                    if (com.pocketagent.app.BuildConfig.DEBUG) {
                    ImCell(
                        title = "发送测试通知",
                        value = "点一下试试",
                        subtitle = "验证通知权限、渠道和静音设置是否正常",
                        onClick = {
                            val sendTest = {
                                val posted = runCatching {
                                    SocialNotifier(context).notifyTest()
                                }.getOrDefault(false)
                                if (posted) {
                                    android.widget.Toast.makeText(
                                        context,
                                        "已发送，去通知栏看看",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    android.widget.Toast.makeText(
                                        context,
                                        "通知被系统关闭了，请到系统设置里允许",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                    runCatching {
                                        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        } else {
                                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                                .setData(Uri.fromParts("package", context.packageName, null))
                                        }
                                        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    }
                                }
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                androidx.core.content.ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) != PackageManager.PERMISSION_GRANTED
                            ) {
                                askNotifyPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                if (!notifyEnabled) {
                                    SocialNotifier.setEnabled(context, true)
                                    notifyEnabled = true
                                    com.pocketagent.app.data.social.SocialGuardService.start(context)
                                }
                                sendTest()
                            }
                        }
                    )
                    ImDivider()
                    }
                    Text(
                        text = "安全与黑名单",
                        color = ImColors.textMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp)
                    )
                    ImCell(
                        title = "黑名单",
                        value = if (blockedCount > 0) "$blockedCount 人" else "空",
                        onClick = onOpenBlacklist
                    )
                    ImDivider()
                    ImCell(
                        title = "修改密码",
                        onClick = {
                            oldPwd = ""
                            newPwd = ""
                            confirmPwd = ""
                            pwdError = ""
                            changingPwd = true
                        }
                    )
                    ImDivider()
                    Text(
                        text = "存储与同步",
                        color = ImColors.textMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp)
                    )
                    ImCell(
                        title = "刷新云端数据",
                        subtitle = "会话、好友、动态重新拉一遍",
                        onClick = onRefresh
                    )
                    ImDivider()
                    ImCell(
                        title = "清理本机缓存",
                        value = cacheSize,
                        onClick = { showClearCache = true }
                    )
                }
            }

            item(key = "logout") {
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(ImColors.surface)
                ) {
                    ImCell(
                        title = "退出登录",
                        danger = true,
                        chevron = false,
                        onClick = { confirmLogout = true }
                    )
                    ImDivider()
                    ImCell(
                        title = "注销账号",
                        subtitle = "永久删除账号与关联云端数据",
                        danger = true,
                        onClick = {
                            deletePwd = ""
                            deleteErr = ""
                            showDeleteAccount = true
                        }
                    )
                }
            }

            item(key = "about") {
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(ImColors.surface)
                ) {
                    ImCell(
                        title = "意见反馈",
                        subtitle = "问题上报或功能建议",
                        onClick = {
                            feedbackText = ""
                            feedbackContact = ""
                            showFeedbackDialog = true
                        }
                    )
                    ImDivider()
                    ImCell(
                        title = "用户服务协议",
                        onClick = { legalDialogType = "terms" }
                    )
                    ImDivider()
                    ImCell(
                        title = "隐私政策",
                        onClick = { legalDialogType = "privacy" }
                    )
                    ImDivider()
                    ImCell(
                        title = "社区公约与违规处理规则",
                        subtitle = "违法内容 24 小时内处理，其他举报 7 天内答复",
                        onClick = { legalDialogType = "community" }
                    )
                    ImDivider()
                    ImCell(
                        title = "检查更新",
                        value = if (checkingUpdate) "检查中…" else "v$version",
                        onClick = {
                            if (!checkingUpdate) {
                                checkingUpdate = true
                                updateScope.launch {
                                    val result = com.pocketagent.app.data.update.AppUpdater.checkResult(allowPrompted = true)
                                    checkingUpdate = false
                                    when (result) {
                                        is com.pocketagent.app.data.update.UpdateCheckResult.Available ->
                                            com.pocketagent.app.data.update.UpdatePromptBus.request(result.info)
                                        is com.pocketagent.app.data.update.UpdateCheckResult.Failed ->
                                            AuraTip.error("检查失败：${result.reason}")
                                        else -> AuraTip.show("当前已是最新版本 v$version")
                                    }
                                }
                            }
                        }
                    )
                }
            }
            }
        }
    }
    }

    legalDialogType?.let { kind ->
        com.pocketagent.app.ui.components.LegalAgreementDialog(
            isPrivacy = false,
            kind = kind,
            onDismiss = { legalDialogType = null }
        )
    }

    if (showClearCache) {
        AlertDialog(
            onDismissRequest = { showClearCache = false },
            title = { Text("清理本机缓存") },
            text = {
                Text("将清理图片缓存与临时文件，当前约 $cacheSize。已下载的更新安装包会保留。")
            },
            confirmButton = {
                TextButton(onClick = {
                    runCatching {
                        context.cacheDir.listFiles()?.forEach { file ->
                            if (file.name != "updates") file.deleteRecursively()
                        }
                        context.externalCacheDir?.listFiles()?.forEach { it.deleteRecursively() }
                    }
                    cacheSize = "0 B"
                    showClearCache = false
                    AuraTip.success("本机缓存已清理")
                }) { Text("清理") }
            },
            dismissButton = {
                TextButton(onClick = { showClearCache = false }) { Text("取消") }
            }
        )
    }

    if (showDeleteAccount) {
        ImFormDialog(
            title = "永久注销账号",
            subtitle = "注销后账号、好友关系、动态与聊天数据将无法恢复，请输入当前登录密码确认",
            onDismiss = { if (!deletingAccount) showDeleteAccount = false },
            primaryText = if (deletingAccount) "正在注销…" else "确认注销",
            onPrimary = {
                if (deletingAccount) return@ImFormDialog
                if (deletePwd.length < 6) {
                    deleteErr = "请输入 6-64 位密码"
                    return@ImFormDialog
                }
                deletingAccount = true
                deleteErr = ""
                onDeleteAccount(deletePwd) { ok, err ->
                    deletingAccount = false
                    if (ok) {
                        showDeleteAccount = false
                    } else {
                        deleteErr = err
                    }
                }
            }
        ) {
            ImTextField(
                value = deletePwd,
                onValueChange = { deletePwd = it; deleteErr = "" },
                label = "当前密码",
                placeholder = "请输入 6-64 位密码"
            )
            if (deleteErr.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(deleteErr, color = ImColors.iconRed, fontSize = 12.sp)
            }
        }
    }

    if (showFeedbackDialog) {
        ImFormDialog(
            title = "意见反馈",
            subtitle = "告诉我们遇到的问题或想要的新功能",
            onDismiss = { showFeedbackDialog = false },
            primaryText = "提交反馈",
            primaryEnabled = feedbackText.trim().length >= 3,
            onPrimary = {
                if (feedbackText.trim().length < 3) {
                    AuraTip.error("请至少输入 3 个字反馈内容")
                    return@ImFormDialog
                }
                onSubmitFeedback(feedbackText.trim(), feedbackContact.trim()) {
                    showFeedbackDialog = false
                }
            }
        ) {
            ImTextField(
                value = feedbackText,
                onValueChange = { feedbackText = it },
                label = "反馈内容",
                placeholder = "请描述具体场景或建议…",
                singleLine = false,
                minLines = 3
            )
            Spacer(Modifier.height(10.dp))
            ImTextField(
                value = feedbackContact,
                onValueChange = { feedbackContact = it },
                label = "联系方式（选填）",
                placeholder = "微信号 / 邮箱，方便回访"
            )
        }
    }

    if (showProfileStyleDialog) {
        val styles = ProfileUiStyle.entries
        ImChoiceDialog(
            title = "个人主页样式",
            subtitle = "选择从聊天头像进入个人主页时使用的界面，随时可以切换",
            options = styles.map { style ->
                ImDialogChoice(
                    label = style.label,
                    emoji = if (style == profileStyle) "✅" else "▫️"
                )
            },
            onSelect = { index ->
                styles.getOrNull(index)?.let { style ->
                    ProfileStyleStore.set(context, style)
                }
                showProfileStyleDialog = false
            },
            onDismiss = { showProfileStyleDialog = false }
        )
    }

    if (changingPwd) {
        ImFormDialog(
            title = "修改密码",
            subtitle = "定期更换密码，账号更安全",
            onDismiss = { changingPwd = false },
            primaryText = "保存新密码",
            onPrimary = {
                when {
                    oldPwd.isEmpty() -> pwdError = "请输入原密码"
                    newPwd.length !in 6..64 -> pwdError = "新密码需 6-64 位"
                    newPwd != confirmPwd -> pwdError = "两次输入的新密码不一致"
                    else -> onChangePassword(oldPwd, newPwd) { changingPwd = false }
                }
            }
        ) {
            ImTextField(
                value = oldPwd,
                onValueChange = { oldPwd = it; pwdError = "" },
                label = "原密码",
                placeholder = "输入当前登录密码",
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next
                )
            )
            ImTextField(
                value = newPwd,
                onValueChange = { newPwd = it; pwdError = "" },
                label = "新密码",
                placeholder = "6-64 位，建议字母 + 数字",
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next
                )
            )
            ImTextField(
                value = confirmPwd,
                onValueChange = { confirmPwd = it; pwdError = "" },
                label = "确认新密码",
                placeholder = "再输入一次新密码",
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                )
            )
            if (pwdError.isNotBlank()) {
                Text(pwdError, color = ImColors.iconRed, fontSize = 12.sp)
            }
        }
    }

    if (showAutoReplyDialog) {
        var enabled by remember(showAutoReplyDialog, me?.autoReplyEnabled) {
            mutableStateOf(me?.autoReplyEnabled == true)
        }
        var ruleInput by remember(showAutoReplyDialog, me?.autoReplyRule) {
            mutableStateOf(me?.autoReplyRule.orEmpty())
        }
        val presets = listOf(
            "正在上课，下课后统一回复",
            "忙碌中，急事请直接留言",
            "约饭请说晚上7点后有空"
        )
        ImFormDialog(
            title = "AI 分身自动代回",
            subtitle = "让 AI 在你忙碌时替你礼貌回应",
            onDismiss = { showAutoReplyDialog = false },
            primaryText = "保存设置",
            onPrimary = {
                showAutoReplyDialog = false
                onUpdateAutoReply(enabled, ruleInput.trim())
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("开启托管代回", color = ImColors.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "开启后，单聊新消息将结合你的状态规则礼貌代回（在线时用大模型生成，离线时云端兜底）",
                        color = ImColors.textMuted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = enabled,
                    onCheckedChange = { enabled = it },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = ImColors.green,
                        checkedThumbColor = Color.White
                    )
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(ImColors.hairline)
            )
            ImTextField(
                value = ruleInput,
                onValueChange = { if (it.length <= 160) ruleInput = it },
                label = "托管指示",
                placeholder = "例如：正在写论文，急事请留言",
                singleLine = false,
                minLines = 3,
                maxLines = 5
            )
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("快捷模板", color = ImColors.textSub, fontSize = 12.sp)
                presets.forEach { preset ->
                    Text(
                        text = preset,
                        color = ImColors.greenText,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ImColors.greenSoft)
                            .clickable { ruleInput = preset }
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun BlacklistPage(
    users: List<SocialProfile>,
    onBack: () -> Unit,
    onUnblock: (String) -> Unit
) {
    ImPageScaffold(title = "黑名单", onBack = onBack) {
        if (users.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 90.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("黑名单是空的", color = ImColors.textSub, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                Text("拉黑的用户会出现在这里，不再接收对方私聊和好友申请", color = ImColors.textMuted, fontSize = 12.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ImColors.surface)
            ) {
                items(users, key = { it.uid }) { user ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ImAvatar(
                            text = user.nickName.ifBlank { "?" },
                            seed = user.avatarSeed,
                            size = 42.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = user.nickName.ifBlank { "未命名" },
                                color = ImColors.text,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "微信号：${user.uid}",
                                color = ImColors.textMuted,
                                fontSize = 12.sp
                            )
                        }
                        TextButton(onClick = { onUnblock(user.uid) }) {
                            Text("移出", color = ImColors.link)
                        }
                    }
                    ImDivider(start = 70)
                }
            }
        }
    }
}

@Composable
internal fun MyPostsPage(
    me: SocialProfile?,
    onBack: () -> Unit,
    onLoad: ((List<SocialPost>) -> Unit) -> Unit,
    onOpenPost: (SocialPost) -> Unit,
    onLike: (SocialPost) -> Unit,
    onEdit: (SocialPost) -> Unit,
    onDelete: (SocialPost) -> Unit
) {
    var list by remember { mutableStateOf<List<SocialPost>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()

    LaunchedEffect(me?.uid) {
        onLoad {
            list = it
            loaded = true
        }
    }
    LaunchedEffect(refreshTick) {
        if (refreshTick > 0) {
            onLoad {
                list = it
                loaded = true
                refreshing = false
            }
        }
    }
    LaunchedEffect(refreshing) {
        if (refreshing) {
            // 正常由 onLoad 回调收起；8 秒仅兜底请求异常。
            delay(8_000)
            refreshing = false
        }
    }

    ImPageScaffold(title = "我的动态", onBack = onBack) {
        when {
            !loaded -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.dp, color = ImColors.green)
            }
            else -> AuraFollowPullRefresh(
                isRefreshing = refreshing,
                onRefresh = {
                    refreshing = true
                    refreshTick++
                },
                listState = listState
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().background(SquareColors.bg),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (list.isEmpty()) {
                        item(key = "empty") {
                            Box(
                                modifier = Modifier.fillParentMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("还没有发布过动态，下拉刷新试试", color = ImColors.textMuted, fontSize = 14.sp)
                            }
                        }
                    } else {
                        items(list, key = { it.id }) { post ->
                            AuraPostCard(
                                post = post,
                                selfUid = me?.uid.orEmpty(),
                                onOpen = { onOpenPost(post) },
                                onOpenPerson = { onOpenPost(post) },
                                onLike = { onLike(post) },
                                onComment = { onOpenPost(post) },
                                onShareToChat = null,
                                onEdit = { onEdit(post) },
                                onDelete = {
                                    onDelete(post)
                                    list = list.filterNot { it.id == post.id }
                                },
                                onFeedback = null,
                                onClickTag = { onOpenPost(post) },
                                onToggleActivityJoin = { onOpenPost(post) },
                                onCreateActivityGroup = { onOpenPost(post) },
                                onModuleAction = { _, _ -> onOpenPost(post) },
                                onContactAuthor = { onOpenPost(post) },
                                onSummarizeCourse = { onOpenPost(post) },
                                onAskFoodAi = { onOpenPost(post) },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun FavoritesPage(
    posts: List<SocialPost>,
    me: SocialProfile?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenPost: (SocialPost) -> Unit,
    onLike: (SocialPost) -> Unit,
    onEdit: (SocialPost) -> Unit,
    onDelete: (SocialPost) -> Unit
) {
    var refreshing by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) { onRefresh() }
    LaunchedEffect(posts) {
        if (refreshing) refreshing = false
    }
    LaunchedEffect(refreshing) {
        if (refreshing) {
            // 列表没有变化时（例如仍为空）由这里的超时收起，避免指示器一直转。
            delay(8_000)
            refreshing = false
        }
    }

    ImPageScaffold(title = "我的收藏", onBack = onBack) {
        AuraFollowPullRefresh(
            isRefreshing = refreshing,
            onRefresh = {
                refreshing = true
                onRefresh()
            },
            listState = listState
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().background(SquareColors.bg),
                contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (posts.isEmpty()) {
                    item(key = "empty") {
                        Box(
                            modifier = Modifier.fillParentMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("还没有收藏过帖子，下拉刷新试试", color = ImColors.textMuted, fontSize = 14.sp)
                        }
                    }
                } else {
                    items(posts, key = { it.id }) { post ->
                        AuraPostCard(
                            post = post,
                            selfUid = me?.uid.orEmpty(),
                            onOpen = { onOpenPost(post) },
                            onOpenPerson = { onOpenPost(post) },
                            onLike = { onLike(post) },
                            onComment = { onOpenPost(post) },
                            onShareToChat = null,
                            onEdit = { onEdit(post) },
                            onDelete = { onDelete(post) },
                            onFeedback = null,
                            onClickTag = { onOpenPost(post) },
                            onToggleActivityJoin = { onOpenPost(post) },
                            onCreateActivityGroup = { onOpenPost(post) },
                            onModuleAction = { _, _ -> onOpenPost(post) },
                            onContactAuthor = { onOpenPost(post) },
                            onSummarizeCourse = { onOpenPost(post) },
                            onAskFoodAi = { onOpenPost(post) },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun DraftsPage(
    drafts: List<SocialDraft>,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenDraft: (SocialDraft) -> Unit,
    onDeleteDraft: (String) -> Unit
) {
    var refreshing by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) { onRefresh() }
    LaunchedEffect(drafts) {
        if (refreshing) refreshing = false
    }
    LaunchedEffect(refreshing) {
        if (refreshing) {
            delay(8_000)
            refreshing = false
        }
    }
    ImPageScaffold(title = "草稿箱", onBack = onBack) {
        AuraFollowPullRefresh(
            isRefreshing = refreshing,
            onRefresh = {
                refreshing = true
                onRefresh()
            },
            listState = listState
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().background(SquareColors.surface)
            ) {
                if (drafts.isEmpty()) {
                    item(key = "empty") {
                        Box(
                            modifier = Modifier.fillParentMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("还没有草稿，发帖时可随时存入草稿箱", color = ImColors.textMuted, fontSize = 14.sp)
                        }
                    }
                } else {
                    items(drafts, key = { it.id }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenDraft(item) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.draft.text.ifBlank {
                                        if (item.draft.images.isNotEmpty()) "[图片草稿]" else "未命名草稿"
                                    },
                                    color = SquareColors.ink,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    text = "${item.draft.category} · " +
                                        android.text.format.DateUtils.getRelativeTimeSpanString(
                                            item.updatedAt,
                                            System.currentTimeMillis(),
                                            android.text.format.DateUtils.MINUTE_IN_MILLIS
                                        ),
                                    color = ImColors.textMuted,
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(
                                onClick = { onDeleteDraft(item.id) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Delete,
                                    contentDescription = "删除草稿",
                                    tint = ImColors.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        HorizontalDivider(color = SquareColors.line, thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun VisitorsPage(
    visitors: List<SocialVisitor>,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenPerson: (SocialProfile) -> Unit
) {
    var refreshing by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) { onRefresh() }
    LaunchedEffect(visitors) {
        if (refreshing) refreshing = false
    }
    LaunchedEffect(refreshing) {
        if (refreshing) {
            delay(8_000)
            refreshing = false
        }
    }
    ImPageScaffold(title = "主页访客", onBack = onBack) {
        AuraFollowPullRefresh(
            isRefreshing = refreshing,
            onRefresh = {
                refreshing = true
                onRefresh()
            },
            listState = listState
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().background(SquareColors.surface)
            ) {
                if (visitors.isEmpty()) {
                    item(key = "empty") {
                        Box(
                            modifier = Modifier.fillParentMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("最近还没有人来看过你", color = ImColors.textMuted, fontSize = 14.sp)
                        }
                    }
                } else {
                    items(visitors, key = { it.profile.uid }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenPerson(item.profile) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SquareAvatar(
                                text = item.profile.nickName.ifBlank { "?" },
                                seed = item.profile.avatarSeed,
                                size = 46.dp,
                                avatarUrl = item.profile.avatarUrl
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.profile.nickName.ifBlank { "同学" },
                                    color = SquareColors.ink,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.profile.signature.ifBlank { item.profile.campusBadge },
                                    color = ImColors.textMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = android.text.format.DateUtils.getRelativeTimeSpanString(
                                    item.at,
                                    System.currentTimeMillis(),
                                    android.text.format.DateUtils.MINUTE_IN_MILLIS
                                ).toString(),
                                color = ImColors.textMuted,
                                fontSize = 11.sp
                            )
                        }
                        HorizontalDivider(color = SquareColors.line, thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun DraftsRouteContent(
    drafts: List<SocialDraft>,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenDraft: (SocialDraft) -> Unit,
    onDeleteDraft: (String) -> Unit
) {
    DraftsPage(
        drafts = drafts,
        onBack = onBack,
        onRefresh = onRefresh,
        onOpenDraft = onOpenDraft,
        onDeleteDraft = onDeleteDraft
    )
}

@Composable
internal fun VisitorsRouteContent(
    visitors: List<SocialVisitor>,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenPerson: (SocialProfile) -> Unit
) {
    VisitorsPage(
        visitors = visitors,
        onBack = onBack,
        onRefresh = onRefresh,
        onOpenPerson = onOpenPerson
    )
}

@Composable
internal fun NotificationsPage(
    items: List<SocialNotification>,
    unreadCount: Int = 0,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onMarkAllRead: () -> Unit = {},
    onMarkRead: (String) -> Unit = {},
    onOpenPostId: (String) -> Unit,
    onOpenGroupId: (String) -> Unit = {}
) {
    LaunchedEffect(Unit) { onRefresh() }
    var refreshing by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    LaunchedEffect(items) {
        if (refreshing) refreshing = false
    }
    LaunchedEffect(refreshing) {
        if (refreshing) {
            delay(8_000)
            refreshing = false
        }
    }

    ImPageScaffold(
        title = "互动消息",
        onBack = onBack,
        trailing = {
            if (unreadCount > 0) {
                TextButton(onClick = {
                    onMarkAllRead()
                }) {
                    Text(
                        text = "全部已读",
                        color = ImColors.greenText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    ) {
        AuraFollowPullRefresh(
            isRefreshing = refreshing,
            onRefresh = {
                refreshing = true
                onRefresh()
            },
            listState = listState
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().background(ImColors.surface)
            ) {
                if (items.isEmpty()) {
                    item(key = "empty") {
                        Box(
                            modifier = Modifier.fillParentMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("暂时没有新消息", color = ImColors.textMuted, fontSize = 14.sp)
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "刷新试试",
                                    color = ImColors.greenText,
                                    fontSize = 13.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            refreshing = true
                                            onRefresh()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                } else {
                items(items, key = { it.id }) { item ->
                    val label = when (item.type) {
                        "like" -> "赞了你的动态"
                        "reply" -> "回复了你的评论：${item.text}"
                        "radar_group" -> "📡 ${item.text} · 点击加群"
                        "radar_post" -> "📡 ${item.text}"
                        else -> "评论了你的动态：${item.text}"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (!item.read) ImColors.greenSoft.copy(alpha = 0.35f)
                                else Color.Transparent
                            )
                            .clickable {
                                if (!item.read) onMarkRead(item.id)
                                if (item.postId.isBlank()) return@clickable
                                if (item.type == "radar_group") onOpenGroupId(item.postId)
                                else onOpenPostId(item.postId)
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ImAvatar(
                            text = item.actor.nickName.ifBlank { "?" },
                            seed = item.actor.avatarSeed,
                            size = 42.dp,
                            avatarUrl = item.actor.avatarUrl
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!item.read) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(ImColors.iconRed)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(
                                    text = item.actor.nickName.ifBlank { "同学" },
                                    color = ImColors.text,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = imListTime(item.createdAt),
                                    color = ImColors.textMuted,
                                    fontSize = 11.sp
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = label,
                                color = ImColors.textSub,
                                fontSize = 13.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (item.postPreview.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "原帖：${item.postPreview}",
                                    color = ImColors.textMuted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    ImDivider(start = 70)
                }
                }
            }
        }
    }
}

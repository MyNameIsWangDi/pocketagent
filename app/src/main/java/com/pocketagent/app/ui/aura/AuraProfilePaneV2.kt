package com.pocketagent.app.ui.aura

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketagent.app.data.social.SocialAccount
import com.pocketagent.app.data.social.SocialDraft
import com.pocketagent.app.data.social.SocialFollowStats
import com.pocketagent.app.data.social.SocialPost
import com.pocketagent.app.data.social.SocialProfile
import com.pocketagent.app.data.social.SocialRepository
import com.pocketagent.app.data.social.SocialStory
import com.pocketagent.app.data.social.SocialVisitor
import com.pocketagent.app.ui.components.ImAvatar
import com.pocketagent.app.ui.components.RemoteImage
import com.pocketagent.app.ui.components.rememberActiveLoop
import com.pocketagent.app.ui.screens.im.ImRoute
import com.pocketagent.app.ui.screens.im.ImImagePickerDialog
import com.pocketagent.app.ui.screens.im.StoryViewerDialog
import com.pocketagent.app.ui.theme.PocketMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

// ---- 头部几何（360dp 基准；参考图 0–43dp 为状态栏，下面所有值都相对状态栏底边） ----

/** 顶栏内容区高度（胶囊 30dp 居中）。 */
private val TopBarContentHeight = 48.dp
private val AvatarSizeExpanded = 100.dp
private val AvatarSizeCollapsed = 34.dp
private val AvatarLeftExpanded = 17.dp
private val AvatarLeftCollapsed = 14.dp
/** 头像顶边相对状态栏底边：展开 54dp，折叠后落进顶栏。 */
private val AvatarTopExpanded = 54.dp
private val AvatarTopCollapsed = 7.dp
/**
 * 滚动内容起始位置（相对状态栏底边）。
 * 头像展开态占 54→154dp，这里留 18dp 间隙后接列表。
 */
private val HeaderContentTop = 172.dp
/**
 * 封面底边（相对状态栏底边），参考图 258dp − 43dp。
 * 列表从 172dp 起覆盖在封面上，所以封面可见区是 0→172dp。
 */
private val CoverBelowInset = 215.dp
/** 封面总高 = CoverBelowInset + 这个值；多出的部分是遮罩过渡区，被列表盖住。 */
private val CoverFadeExtra = 40.dp
/** 头部完成折叠所需的滚动距离（头像从 54dp 移到 7dp + 封面视差）。 */
private val CollapseRange = 130.dp
private val BottomContentPad = 128.dp

private fun coverKey(uid: String): String = "cover_${uid.ifBlank { "guest" }}"
private fun coverUrlKey(uid: String): String = "cover_url_${uid.ifBlank { "guest" }}"

private const val CoverMaxDim = 1440

/** 把相册里的封面图压到 1440px 内落盘，避免原图十几 MB 常驻内存。 */
private fun saveCoverImage(context: Context, uri: Uri, uid: String): String? = runCatching {
    val bitmap = decodeCoverSource(context, uri) ?: return@runCatching null
    val dir = File(context.filesDir, "profile_covers").apply { mkdirs() }
    val prefix = "cover_${uid.hashCode()}_"
    dir.listFiles()?.forEach { if (it.name.startsWith(prefix)) it.delete() }
    val file = File(dir, prefix + System.currentTimeMillis() + ".jpg")
    val ok = file.outputStream().use { out ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
    }
    if (ok) file.absolutePath else null
}.getOrNull()

/** 相册 URI 解码：API 28+ 走 ImageDecoder（支持 HEIC/EXIF 旋转），旧版本退回采样解码。 */
private fun decodeCoverSource(context: Context, uri: Uri): Bitmap? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        ImageDecoder.decodeBitmap(
            ImageDecoder.createSource(context.contentResolver, uri)
        ) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            applyCoverTargetSize(decoder, info.size.width, info.size.height)
        }
    } else {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return@runCatching null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            sampledBitmapOptions(bounds.outWidth, bounds.outHeight)
        )
    }
}.getOrNull()

/** 本地封面文件解码：用于二次进入「我的」页时快速恢复。 */
private fun decodeCoverFile(path: String): Bitmap? = runCatching {
    val file = File(path.removePrefix("file://"))
    if (!file.isFile) {
        android.util.Log.w("AuraCover", "封面文件不存在: ${file.absolutePath}")
        return@runCatching null
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        ImageDecoder.decodeBitmap(
            ImageDecoder.createSource(file)
        ) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            applyCoverTargetSize(decoder, info.size.width, info.size.height)
        }
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        BitmapFactory.decodeFile(
            file.absolutePath,
            sampledBitmapOptions(bounds.outWidth, bounds.outHeight)
        )
    }
}.onFailure { e ->
    android.util.Log.e("AuraCover", "封面解码失败: ${e.message}", e)
}.getOrNull()

private fun applyCoverTargetSize(decoder: ImageDecoder, width: Int, height: Int) {
    val longest = maxOf(width, height)
    if (longest <= CoverMaxDim) return
    val scale = CoverMaxDim.toFloat() / longest
    decoder.setTargetSize(
        (width * scale).roundToInt().coerceAtLeast(1),
        (height * scale).roundToInt().coerceAtLeast(1)
    )
}

private fun sampledBitmapOptions(width: Int, height: Int): BitmapFactory.Options {
    var sample = 1
    while (width / sample > CoverMaxDim || height / sample > CoverMaxDim) {
        sample *= 2
    }
    return BitmapFactory.Options().apply { inSampleSize = sample }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AuraProfilePane(
    me: SocialProfile?,
    friendCount: Int,
    notifyUnread: Int,
    favoriteCount: Int,
    stories: List<SocialStory>,
    favoritePosts: List<SocialPost>,
    likedPosts: List<SocialPost>,
    drafts: List<SocialDraft>,
    visitors: List<SocialVisitor>,
    accounts: List<SocialAccount>,
    onLoadMyPosts: ((List<SocialPost>) -> Unit) -> Unit,
    onLoadLiked: () -> Unit,
    onLoadDrafts: () -> Unit,
    onLoadVisitors: () -> Unit,
    onLoadFollowStats: ((SocialFollowStats) -> Unit) -> Unit,
    onSwitchAccount: (String) -> Unit,
    onAddAccount: (String, String, (String?) -> Unit) -> Unit,
    onRemoveAccount: (String) -> Unit,
    onOpenContacts: () -> Unit,
    onOpenRoute: (ImRoute) -> Unit,
    onEdit: () -> Unit,
    onOpenScan: () -> Unit,
    onOpenMyQr: () -> Unit,
    onOpenCompanion: () -> Unit,
    onOpenAiChat: () -> Unit,
    onOpenBots: () -> Unit,
    onOpenReputation: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenMyPosts: () -> Unit,
    onOpenCollections: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenCountdowns: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenWeekly: () -> Unit,
    onOpenInterests: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenSettings: () -> Unit,
    onCopyId: () -> Unit,
    onPublishStory: () -> Unit,
    onReactStory: (String, String) -> Unit,
    onReplyStory: (SocialStory) -> Unit
) {
    val aura = LocalAuraColors.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    var myPosts by remember { mutableStateOf<List<SocialPost>>(emptyList()) }
    var myPostsLoaded by remember { mutableStateOf(false) }
    var stats by remember { mutableStateOf<SocialFollowStats?>(null) }
    var statsLoaded by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var showAccounts by remember { mutableStateOf(false) }
    var showAddAccount by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    // 顶栏右侧控件组的实测宽度，供折叠标题留白。
    var controlsWidthPx by remember { mutableStateOf(0f) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var viewingStory by remember { mutableStateOf<SocialStory?>(null) }
    var seenStoryIds by remember { mutableStateOf(StorySeenStore.seen(context)) }
    val visitPrefs = remember(context) {
        context.getSharedPreferences("aura_profile_visits", 0)
    }
    var visitSeenAt by remember { mutableStateOf(visitPrefs.getLong("seen_at", 0L)) }
    val newVisitors = remember(visitors, visitSeenAt) {
        visitors.count { it.at > visitSeenAt }
    }
    val selfUid = me?.uid.orEmpty()
    val coverPrefs = remember(context) {
        context.getSharedPreferences("aura_profile_cover", Context.MODE_PRIVATE)
    }
    var coverPath by remember(selfUid) {
        mutableStateOf(coverPrefs.getString(coverKey(selfUid), "").orEmpty())
    }
    var coverUrl by remember(selfUid) {
        mutableStateOf(
            me?.coverUrl?.takeIf { it.isNotBlank() }
                ?: coverPrefs.getString(coverUrlKey(selfUid), "").orEmpty()
        )
    }
    var coverBitmap by remember(selfUid) { mutableStateOf<ImageBitmap?>(null) }
    var showCoverPicker by remember { mutableStateOf(false) }
    val coverScope = rememberCoroutineScope()
    // 服务端封面优先：换设备登录后自动恢复，无需重新选图。
    LaunchedEffect(selfUid, me?.coverUrl) {
        val remote = me?.coverUrl.orEmpty()
        if (remote.isNotBlank() && remote != coverUrl) {
            coverPrefs.edit().putString(coverUrlKey(selfUid), remote).apply()
            coverUrl = remote
        }
    }
    LaunchedEffect(coverPath, coverUrl) {
        coverBitmap = if (coverUrl.isNotBlank() || coverPath.isBlank()) {
            null
        } else {
            val decoded = withContext(Dispatchers.IO) { decodeCoverFile(coverPath) }
            if (decoded == null) {
                // 路径有值但解不出来：清掉脏路径，避免每次进页面都重试失败。
                android.util.Log.w("AuraCover", "封面加载失败，清除保存的路径: $coverPath")
                coverPrefs.edit().remove(coverKey(selfUid)).apply()
                coverPath = ""
            }
            decoded?.asImageBitmap()
        }
    }
    // 离开页面时释放解码后的封面位图，避免 1440px 大图常驻内存。
    DisposableEffect(Unit) {
        onDispose { coverBitmap = null }
    }
    val myStory = stories.firstOrNull { it.mine || (selfUid.isNotBlank() && it.uid == selfUid) }
    val friendStories = stories.filterNot { it.mine || (selfUid.isNotBlank() && it.uid == selfUid) }

    LaunchedEffect(me?.uid) {
        myPostsLoaded = false
        statsLoaded = false
        onLoadMyPosts {
            myPosts = it
            myPostsLoaded = true
            refreshing = false
        }
        onLoadFollowStats {
            stats = it
            statsLoaded = true
        }
        onLoadLiked()
        onLoadDrafts()
        onLoadVisitors()
    }
    // 手动刷新：重新拉当前账号的全部数据；2 秒兜底，避免指示器卡住。
    val reload: () -> Unit = {
        refreshing = true
        onLoadMyPosts {
            myPosts = it
            myPostsLoaded = true
            refreshing = false
        }
        onLoadFollowStats {
            stats = it
            statsLoaded = true
        }
        onLoadLiked()
        onLoadDrafts()
        onLoadVisitors()
    }
    // 跟随式下拉刷新：环随手指下拉移动，过阈值松手触发刷新，否则回弹。
    val pullThresholdPx = with(density) { 64.dp.toPx() }
    val pullHoldPx = with(density) { 52.dp.toPx() }
    val pullMaxPx = with(density) { 160.dp.toPx() }
    var pullDragPx by remember { mutableFloatStateOf(0f) }
    var pullSettling by remember { mutableStateOf(false) }
    var pullSettleTarget by remember { mutableFloatStateOf(0f) }
    val pullShownPx by animateFloatAsState(
        targetValue = if (pullSettling) pullSettleTarget else pullDragPx,
        animationSpec = PocketMotion.move(),
        label = "profilePull"
    )
    LaunchedEffect(refreshing) {
        if (refreshing) {
            // 兜底：10 秒内没等到回调也要收环，避免指示器卡住。
            kotlinx.coroutines.delay(10_000)
            refreshing = false
        } else {
            // 刷新结束：环回弹到顶部。
            pullSettling = true
            pullSettleTarget = 0f
        }
    }
    val pullConnection = remember(pullThresholdPx, pullHoldPx, pullMaxPx, refreshing) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                val atTop = listState.firstVisibleItemIndex == 0 &&
                    listState.firstVisibleItemScrollOffset == 0
                if (source == NestedScrollSource.UserInput && available.y > 0f && atTop) {
                    if (pullSettling) {
                        pullSettling = false
                        pullDragPx = pullShownPx
                    }
                    pullDragPx = (pullDragPx + available.y * 0.55f).coerceAtMost(pullMaxPx)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && pullDragPx > 0f) {
                    val take = (-available.y).coerceAtMost(pullDragPx)
                    pullDragPx -= take
                    return Offset(0f, -take)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pullDragPx <= 0f && !pullSettling) return Velocity.Zero
                val trigger = pullDragPx >= pullThresholdPx && !refreshing
                pullSettling = true
                pullSettleTarget = if (trigger || refreshing) pullHoldPx else 0f
                pullDragPx = 0f
                if (trigger) reload()
                return available
            }
        }
    }

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topInsetPx = with(density) { topInset.toPx() }
    val collapseRangePx = with(density) { CollapseRange.toPx() }

    // 折叠进度完全由滚动偏移推导，不用计时器。
    // 只在子 composable 里通过 lambda 读取，避免整页每帧重组。
    val collapseState = remember(collapseRangePx) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / collapseRangePx).coerceIn(0f, 1f)
        }
    }
    val coverScrollState = remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex == 0) {
                listState.firstVisibleItemScrollOffset.coerceAtMost(600)
            } else {
                600
            }
        }
    }
    // 传给子组件的是只读 lambda：滚动时不触发父级重组。
    val collapse: () -> Float = { collapseState.value }
    val coverScroll: () -> Int = { coverScrollState.value }

    val seed = me?.avatarSeed ?: 0
    val coverStart = remember(seed) {
        Color.hsv((seed * 37f + 160f) % 360f, 0.42f, 0.55f)
    }
    val coverEnd = remember(seed) {
        Color.hsv((seed * 37f + 250f) % 360f, 0.36f, 0.30f)
    }
    val privateCount = myPosts.count { !it.syncToProfile }

    Box(modifier = Modifier.fillMaxSize().background(aura.bg)) {
        // 封面：0.5× 视差，折叠时整体压向页面底色。
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(topInset + CoverBelowInset + CoverFadeExtra)
                .offset { IntOffset(0, -(coverScroll() * 0.5f).roundToInt()) }
                .background(Brush.verticalGradient(listOf(coverStart, coverEnd)))
        ) {
            val cover = coverBitmap
            if (coverUrl.isNotBlank() || cover != null) {
                if (coverUrl.isNotBlank()) {
                    RemoteImage(
                        url = coverUrl,
                        modifier = Modifier.fillMaxSize(),
                        contentDescription = "我的封面",
                        contentScale = ContentScale.Crop,
                        fillBounds = true
                    )
                } else if (cover != null) {
                    Image(
                        bitmap = cover,
                        contentDescription = "我的封面",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                // 有封面：顶部压暗保证白色昵称可读，底部只在最后 12% 过渡到页面底色。
                // 原来这里叠了两层 aura.bg 遮罩（0.96 + 0.92），把封面下半部分整片盖成纯色。
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.30f),
                                0.22f to Color.Black.copy(alpha = 0.08f),
                                0.78f to Color.Transparent,
                                0.92f to aura.bg.copy(alpha = 0.55f),
                                1f to aura.bg.copy(alpha = 0.92f)
                            )
                        )
                )
            } else {
                // 无封面：渐变占位，底部过渡到页面底色。
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.62f to Color.Transparent,
                                1f to aura.bg.copy(alpha = 0.92f)
                            )
                        )
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayerAlpha(remember(collapse) { derivedStateOf { collapse() * 0.5f } })
                    .background(aura.bg)
            )
        }

        // Tab 切换动效：180ms 淡入 + 12dp 沿切换方向的水平位移。
        // 进度放在外层作用域，用 remember(tab) 每次切换同步新建（初值 0f），
        // 因此新内容首帧就是透明状态，不会出现「先完整显示再闪回」的跳动。
        // 各项在绘制阶段（graphicsLayer）读取进度，滚动与切换都不触发重组。
        var prevTab by remember { mutableIntStateOf(tab) }
        val tabDirection = if (tab >= prevTab) 1 else -1
        SideEffect { prevTab = tab }
        val tabEnter = remember(tab) { Animatable(0f) }
        LaunchedEffect(tabEnter) {
            tabEnter.animateTo(
                1f,
                tween(durationMillis = 180, easing = PocketMotion.decelEasing)
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(pullConnection),
            contentPadding = PaddingValues(bottom = BottomContentPad)
        ) {
            item(key = "headerSpacer") {
                Spacer(Modifier.height(topInset + HeaderContentTop))
            }
            item(key = "stats") {
                StatsCard(
                    postCount = myPosts.size,
                    following = stats?.following ?: 0,
                    followers = stats?.followers ?: 0,
                    friendCount = friendCount,
                    loaded = statsLoaded,
                    onEdit = onEdit
                )
            }
            item(key = "myStatus") {
                MyStatusCard(story = myStory, onPublish = onPublishStory)
            }
            item(key = "friendStatus") {
                FriendStatusRow(
                    stories = friendStories,
                    seenStoryIds = seenStoryIds,
                    onOpen = { story ->
                        viewingStory = story
                        seenStoryIds = StorySeenStore.mark(context, story.id)
                    },
                    onOpenAll = { tab = 1 }
                )
            }
            item(key = "funcGroupMain") {
                FunctionGroupCard(
                    rows = listOf(
                        ProfileFuncRow("我的动态", AuraIconKey.SQUARE, onOpenMyPosts),
                        ProfileFuncRow("我的收藏", AuraIconKey.FLEA, onOpenCollections),
                        ProfileFuncRow("隐私设置", AuraIconKey.SHIELD, onOpenPrivacy),
                        ProfileFuncRow("账号与安全", AuraIconKey.PROFILE, onClick = { onOpenRoute(ImRoute.Settings) })
                    )
                )
            }
            item(key = "funcGroupSettings") {
                FunctionGroupCard(
                    rows = listOf(
                        ProfileFuncRow("设置", AuraIconKey.STUDY, onOpenSettings),
                        ProfileFuncRow("帮助与反馈", AuraIconKey.QUIZ, onClick = { onOpenRoute(ImRoute.Settings) }),
                        ProfileFuncRow(
                            "关于 PocketAgent",
                            AuraIconKey.LOGO,
                            { onOpenRoute(ImRoute.Settings) },
                            "v" + com.pocketagent.app.BuildConfig.VERSION_NAME
                        )
                    )
                )
            }
            item(key = "tabs") {
                ProfileTabs(tab = tab, onSelect = { tab = it })
            }
            if (tab == 0 && privateCount > 0) {
                item(key = "privateRow") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tabContentEnter({ tabEnter.value }, tabDirection)
                            .animateItem(
                                fadeInSpec = null,
                                fadeOutSpec = tween(PocketMotion.quickMs)
                            )
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(aura.card)
                            .border(1.dp, aura.border, RoundedCornerShape(10.dp))
                            .auraSquish(pressedScale = 0.98f) { tab = 3 }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🔒", fontSize = 13.sp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "私密作品",
                            color = aura.text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Text("$privateCount ›", color = aura.sub, fontSize = 12.sp)
                    }
                }
            }
            // Tab 内容切换：每个 tab 的内容都用带 tab 前缀的 key，
            // 切换时旧内容 animateItem 淡出、新内容淡入（LazyColumn 原生支持）。
            when (tab) {
                1 -> item(key = "stories|1") {
                    StoriesTab(
                        myStory = myStory,
                        friendStories = friendStories,
                        seenStoryIds = seenStoryIds,
                        onPublish = onPublishStory,
                        onOpen = { story ->
                            viewingStory = story
                            seenStoryIds = StorySeenStore.mark(context, story.id)
                        },
                        modifier = Modifier
                            .tabContentEnter({ tabEnter.value }, tabDirection)
                            .animateItem(
                                fadeInSpec = null,
                                placementSpec = PocketMotion.move(),
                                fadeOutSpec = tween(PocketMotion.quickMs)
                            )
                    )
                }
                else -> {
                    val source = when (tab) {
                        2 -> favoritePosts
                        3 -> myPosts.filter { !it.syncToProfile }
                        4 -> likedPosts
                        else -> myPosts
                    }
                    val rows = source.chunked(3)
                    if (tab == 0 && drafts.isNotEmpty()) {
                        item(key = "drafts") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tabContentEnter({ tabEnter.value }, tabDirection)
                                    .animateItem(
                                        fadeInSpec = null,
                                        fadeOutSpec = tween(PocketMotion.quickMs)
                                    )
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(aura.card)
                                        .border(1.dp, aura.border, RoundedCornerShape(12.dp))
                                        .auraSquish(pressedScale = 0.96f) {
                                            onOpenRoute(ImRoute.Drafts)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        "草稿箱 · ${drafts.size}",
                                        color = aura.text,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                    if (rows.isEmpty()) {
                        item(key = "empty|$tab") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tabContentEnter({ tabEnter.value }, tabDirection)
                                    .animateItem(
                                        fadeInSpec = null,
                                        fadeOutSpec = tween(PocketMotion.quickMs)
                                    )
                                    .padding(vertical = 44.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                // 我的动态 / 私密 首次加载完成前显示加载态，避免把"还没加载"当成"还没有动态"。
                                val tabLoading = (tab == 0 || tab == 3) && !myPostsLoaded
                                if (tabLoading) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.dp,
                                            color = aura.brand
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text("加载中…", color = aura.sub, fontSize = 13.sp)
                                    }
                                } else {
                                    Text(
                                        text = when (tab) {
                                            2 -> "还没有收藏"
                                            3 -> "没有私密作品"
                                            4 -> "还没有喜欢的内容"
                                            else -> "还没有动态"
                                        },
                                        color = aura.sub,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                    items(
                        items = rows,
                        key = { row -> row.joinToString("|") { it.id } }
                    ) { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp, vertical = 1.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            row.forEach { post ->
                                PostGridCell(
                                    post = post,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onOpenRoute(ImRoute.PostDetail(post)) }
                                )
                            }
                            repeat(3 - row.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // 跟随式刷新条：与应用商店页同一套箭头 / 转圈和文案。
        val ringBasePx = topInsetPx + with(density) { (TopBarContentHeight + 14.dp).toPx() }
        val indicatorSizePx = with(density) { 26.dp.toPx() }
        val pullPast = pullShownPx >= pullThresholdPx
        val arrowRotation by animateFloatAsState(
            targetValue = if (pullPast) 180f else 0f,
            animationSpec = tween(200),
            label = "profilePullArrow"
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset {
                    IntOffset(0, (ringBasePx + pullShownPx - indicatorSizePx).roundToInt())
                }
                .clip(CircleShape)
                .background(aura.bg.copy(alpha = 0.92f))
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .graphicsLayer { alpha = (pullShownPx / (pullThresholdPx * 0.6f)).coerceIn(0f, 1f) }
        ) {
            if (refreshing) {
                AuraPullSpinner(tint = aura.brand, track = aura.border)
            } else {
                AuraPullArrow(tint = aura.sub, rotation = arrowRotation)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = when {
                    refreshing -> "正在刷新…"
                    pullPast -> "释放刷新"
                    else -> "下拉刷新"
                },
                color = aura.sub,
                fontSize = 12.sp
            )
        }

        // ---- 固定头部覆盖层（顺序：背景 → 控件 → 折叠标题 → 头像 → FAB → 展开身份） ----

        ProfileTopBarBackground(collapse = collapse, topInset = topInset)

        ProfileTopBarControls(
            collapse = collapse,
            topInset = topInset,
            newVisitors = newVisitors,
            onOpenContacts = onOpenContacts,
            onOpenCompanion = onOpenCompanion,
            onOpenVisitors = {
                visitSeenAt = System.currentTimeMillis()
                visitPrefs.edit().putLong("seen_at", visitSeenAt).apply()
                onOpenRoute(ImRoute.Visitors)
            },
            onOpenSearch = { onOpenRoute(ImRoute.OmniSearch()) },
            menuOpen = showMore,
            onMenuOpen = { showMore = it },
            onControlsWidth = { controlsWidthPx = it },
            menuActions = listOf(
                "更换封面" to { showCoverPicker = true },
                "扫一扫" to onOpenScan,
                "AI 聊天" to onOpenAiChat,
                "兴趣偏好" to onOpenInterests,
                "身份认证" to { onOpenRoute(ImRoute.IdentityVerify) },
                "隐私与安全" to onOpenPrivacy,
                "设置" to onOpenSettings
            )
        )

        ProfileCollapsedTitle(
            collapse = collapse,
            topInset = topInset,
            name = me?.nickName.orEmpty(),
            endPadding = with(density) { controlsWidthPx.toDp() } + 12.dp
        )

        ProfileAvatar(
            collapse = collapse,
            topInset = topInset,
            seed = seed,
            name = me?.nickName.orEmpty(),
            avatarUrl = me?.avatarUrl.orEmpty(),
            onClick = onOpenMyQr
        )

        ProfileComposeFab(
            collapse = collapse,
            topInset = topInset,
            onClick = { onOpenRoute(ImRoute.Composer()) }
        )

        ProfileExpandedIdentity(
            collapse = collapse,
            topInset = topInset,
            uid = me?.uid.orEmpty(),
            name = me?.nickName.orEmpty(),
            onSwitchAccount = { showAccounts = true },
            onCopyId = onCopyId,
            onOpenMyQr = onOpenMyQr,
            onOpenBots = onOpenBots
        )

        ProfileCoverAction(
            collapse = collapse,
            topInset = topInset,
            onClick = { showCoverPicker = true }
        )
    }

    val syncedViewingStory = viewingStory?.let { cur ->
        stories.firstOrNull { it.id == cur.id } ?: cur
    }
    if (syncedViewingStory != null) {
        StoryViewerDialog(
            story = syncedViewingStory,
            selfUid = selfUid,
            onDismiss = { viewingStory = null },
            onReact = { em -> onReactStory(syncedViewingStory.id, em) },
            onReplyChat = { st ->
                viewingStory = null
                onReplyStory(st)
            }
        )
    }

    if (showCoverPicker) {
        ImImagePickerDialog(
            title = "选择封面",
            maxSelection = 1,
            onDismiss = { showCoverPicker = false },
            onPicked = { uris ->
                showCoverPicker = false
                val uri = uris.firstOrNull()
                if (uri != null) {
                    coverScope.launch {
                        val saved = withContext(Dispatchers.IO) {
                            saveCoverImage(context, uri, selfUid)
                        }
                        if (saved != null) {
                            // 同步上传到账号媒体库，换设备后仍能恢复；失败时保留本地缓存。
                            val uploaded = if (selfUid.isNotBlank()) {
                                runCatching {
                                    SocialRepository.get(context)
                                        .uploadPostMedia(uri, "image")
                                        .getOrNull()
                                }.getOrNull()
                            } else {
                                null
                            }
                            coverPrefs.edit().putString(coverKey(selfUid), saved).apply()
                            if (!uploaded.isNullOrBlank()) {
                                coverPrefs.edit().putString(coverUrlKey(selfUid), uploaded).apply()
                                coverUrl = uploaded
                                // 写回账号资料，换设备时自动恢复封面。
                                me?.let { profile ->
                                    SocialRepository.get(context).updateProfile(
                                        nickName = profile.nickName,
                                        avatarSeed = profile.avatarSeed,
                                        signature = profile.signature,
                                        avatarUrl = profile.avatarUrl,
                                        coverUrl = uploaded
                                    )
                                }
                            } else {
                                coverPrefs.edit().remove(coverUrlKey(selfUid)).apply()
                                coverUrl = ""
                            }
                            coverPath = saved
                            Toast.makeText(context, "封面已更新", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "封面设置失败，请换一张图片试试", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        )
    }

    if (showAccounts) {
        AccountSwitcherSheet(
            accounts = accounts,
            activeUid = me?.uid.orEmpty(),
            onDismiss = { showAccounts = false },
            onSwitch = {
                showAccounts = false
                onSwitchAccount(it)
            },
            onAdd = {
                showAccounts = false
                showAddAccount = true
            },
            onRemove = { onRemoveAccount(it) }
        )
    }
    if (showAddAccount) {
        AddAccountDialog(
            onDismiss = { showAddAccount = false },
            onSubmit = { account, password, onResult ->
                onAddAccount(account, password, onResult)
            }
        )
    }
}

// ============================================================================
// 头部覆盖层
//
// 折叠进度只通过 derivedStateOf 下沉到绘制阶段（graphicsLayer / offset lambda /
// drawBehind）读取：滚动时这里没有任何 composable 逐帧重组，顶栏里 LivingAiOrb 的
// 呼吸动画不会被滚动打断。
// ============================================================================

/** 折叠态顶栏底色 + 发丝线；未滚动时完全透明。 */
@Composable
private fun ProfileTopBarBackground(collapse: () -> Float, topInset: Dp) {
    val aura = LocalAuraColors.current
    val alphaState = remember(collapse) { derivedStateOf { collapse() } }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(topInset + TopBarContentHeight)
            .graphicsLayerAlpha(alphaState)
            .background(aura.bg)
    ) {
        HorizontalDivider(
            modifier = Modifier.align(Alignment.BottomCenter),
            color = aura.border,
            thickness = 1.dp
        )
    }
}

/** 顶栏文字胶囊：底色从「压在封面上的半透明黑」过渡到页面软底。 */
@Composable
private fun ProfilePill(
    collapse: () -> Float,
    label: String,
    onClick: () -> Unit
) {
    val aura = LocalAuraColors.current
    val bg = lerp(Color.Black.copy(alpha = 0.28f), aura.soft, collapse())
    val fg = lerp(Color.White, aura.text, collapse())
    Row(
        modifier = Modifier
            .height(30.dp)
            .clip(CircleShape)
            .drawBehind { drawRect(bg) }
            .auraSquish(pressedScale = 0.94f, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 直接使用混合后的前景色：SrcIn 会把整个胶囊（含底色）涂成纯色，图标会消失。
        Text(label, color = fg, fontSize = 12.sp)
    }
}

/** 顶栏圆形图标按钮：与胶囊同一套底色/前景过渡。 */
@Composable
private fun ProfileIconPill(
    collapse: () -> Float,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit
) {
    val aura = LocalAuraColors.current
    val bg = lerp(Color.Black.copy(alpha = 0.28f), aura.soft, collapse())
    val fg = lerp(Color.White, aura.text, collapse())
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .drawBehind { drawRect(bg) }
            .auraSquish(pressedScale = 0.92f, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        icon(fg)
    }
}

/** 「好友」入口：折叠后让位给左侧小头像，直接移出布局，避免透明药丸拦截点击。 */
@Composable
private fun ProfileFriendPill(collapse: () -> Float, onClick: () -> Unit) {
    val aura = LocalAuraColors.current
    val visible by remember(collapse) { derivedStateOf { collapse() < 0.45f } }
    if (!visible) return
    val alphaState = remember(collapse) {
        derivedStateOf { (1f - collapse() * 2.2f).coerceIn(0f, 1f) }
    }
    val bg = lerp(Color.Black.copy(alpha = 0.28f), aura.soft, collapse())
    val fg = lerp(Color.White, aura.text, collapse())
    Row(
        modifier = Modifier
            .height(30.dp)
            .graphicsLayerAlpha(alphaState)
            .clip(CircleShape)
            .drawBehind { drawRect(bg) }
            .auraSquish(pressedScale = 0.94f, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Outlined.PersonAdd,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text("好友", color = fg, fontSize = 12.sp)
    }
}

/**
 * 顶栏控件。右侧一组（AI orb / 访客 / 搜索 / 菜单）始终可见；
 * 折叠后左侧「好友」淡出，空间让给小头像 + 小昵称。
 */
@Composable
private fun ProfileTopBarControls(
    collapse: () -> Float,
    topInset: Dp,
    newVisitors: Int,
    onOpenContacts: () -> Unit,
    onOpenCompanion: () -> Unit,
    onOpenVisitors: () -> Unit,
    onOpenSearch: () -> Unit,
    menuOpen: Boolean,
    onMenuOpen: (Boolean) -> Unit,
    onControlsWidth: (Float) -> Unit,
    menuActions: List<Pair<String, () -> Unit>>
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = topInset)
            .height(TopBarContentHeight)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProfileFriendPill(collapse = collapse, onClick = onOpenContacts)
        Spacer(Modifier.weight(1f))
        // 右侧控件组整体测量宽度，折叠标题据此留白，长昵称不会被挤压或重叠。
        Row(
            modifier = Modifier.onSizeChanged { onControlsWidth(it.width.toFloat()) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            LivingAiOrb(size = 30.dp, onClick = onOpenCompanion)
            Spacer(Modifier.width(8.dp))
            ProfilePill(
                collapse = collapse,
                label = if (newVisitors > 0) "新访客 $newVisitors" else "访客",
                onClick = onOpenVisitors
            )
            Spacer(Modifier.width(8.dp))
            ProfileIconPill(collapse = collapse, onClick = onOpenSearch) { tint ->
                Icon(
                    Icons.Outlined.Search,
                    contentDescription = "搜索",
                    tint = tint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(6.dp))
            Box {
                ProfileIconPill(collapse = collapse, onClick = { onMenuOpen(true) }) { tint ->
                    Icon(
                        Icons.Outlined.Menu,
                        contentDescription = "菜单",
                        tint = tint,
                        modifier = Modifier.size(19.dp)
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { onMenuOpen(false) }) {
                    menuActions.forEach { (label, action) ->
                        DropdownMenuItem(
                            text = { Text(label, fontSize = 14.sp) },
                            onClick = {
                                onMenuOpen(false)
                                action()
                            }
                        )
                    }
                }
            }
        }
    }
}

/** 折叠后出现在顶栏的小昵称，紧跟折叠态头像右侧。 */
@Composable
private fun ProfileCollapsedTitle(
    collapse: () -> Float,
    topInset: Dp,
    name: String,
    endPadding: Dp
) {
    val aura = LocalAuraColors.current
    val alphaState = remember(collapse) {
        derivedStateOf { ((collapse() - 0.55f) / 0.45f).coerceIn(0f, 1f) }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = topInset)
            .height(TopBarContentHeight)
            .padding(
                start = AvatarLeftCollapsed + AvatarSizeCollapsed + 8.dp,
                end = endPadding
            )
            .graphicsLayerAlpha(alphaState),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = name.ifBlank { "我的" },
            color = aura.text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 头像：100dp → 34dp，从封面左侧移到顶栏左侧。
 * 缩放与位移都在绘制阶段完成，内部 ImAvatar 尺寸恒定，不会因滚动重新加载图片。
 */
@Composable
private fun ProfileAvatar(
    collapse: () -> Float,
    topInset: Dp,
    seed: Int,
    name: String,
    avatarUrl: String,
    onClick: () -> Unit
) {
    val scaleState = remember(collapse) {
        derivedStateOf {
            1f + (AvatarSizeCollapsed / AvatarSizeExpanded - 1f) * collapse()
        }
    }
    val offsetState = remember(collapse, topInset) {
        derivedStateOf {
            val p = collapse()
            val left = AvatarLeftExpanded + (AvatarLeftCollapsed - AvatarLeftExpanded) * p
            val top = topInset + AvatarTopExpanded + (AvatarTopCollapsed - AvatarTopExpanded) * p
            left to top
        }
    }
    Box(
        modifier = Modifier
            .offset {
                val (left, top) = offsetState.value
                IntOffset(left.toPx().roundToInt(), top.toPx().roundToInt())
            }
            .size(AvatarSizeExpanded)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
                transformOrigin = TransformOrigin(0f, 0f)
            }
            .clip(CircleShape)
            .border(2.5.dp, Color.White, CircleShape)
            .auraSquish(pressedScale = 0.96f, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        ImAvatar(
            text = name.ifBlank { "?" },
            seed = seed,
            size = AvatarSizeExpanded - 5.dp,
            avatarUrl = avatarUrl,
            shape = CircleShape
        )
    }
}

/** 发帖 FAB：首次组合 spring 弹入，折叠时收掉。 */
@Composable
private fun ProfileComposeFab(collapse: () -> Float, topInset: Dp, onClick: () -> Unit) {
    val aura = LocalAuraColors.current
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val posState = remember(collapse, topInset) {
        derivedStateOf {
            val p = collapse()
            val size = AvatarSizeExpanded + (AvatarSizeCollapsed - AvatarSizeExpanded) * p
            val left = AvatarLeftExpanded + (AvatarLeftCollapsed - AvatarLeftExpanded) * p
            val top = topInset + AvatarTopExpanded + (AvatarTopCollapsed - AvatarTopExpanded) * p
            (left + size - 26.dp) to (top + size - 26.dp)
        }
    }
    val visible by remember(collapse) { derivedStateOf { collapse() < 0.6f } }
    val scale by animateFloatAsState(
        targetValue = if (appeared && visible) 1f else 0f,
        animationSpec = PocketMotion.move(),
        label = "profileFab"
    )
    Box(
        modifier = Modifier
            // 外层 44dp 是点击热区，圆点本身仍是 26dp，位置不变。
            .offset {
                val (x, y) = posState.value
                IntOffset((x - 9.dp).toPx().roundToInt(), (y - 9.dp).toPx().roundToInt())
            }
            .size(44.dp)
            .graphicsLayerScale(rememberUpdatedStateCompat(scale))
            .auraSquish(pressedScale = 0.92f, enabled = visible, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(aura.brand)
                .border(2.dp, aura.bg, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.Add,
                contentDescription = "发帖",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/** 展开态身份区：大昵称 + ID + 我的机器人，折叠时快速淡出并移出布局。 */
@Composable
private fun ProfileExpandedIdentity(
    collapse: () -> Float,
    topInset: Dp,
    uid: String,
    name: String,
    onSwitchAccount: () -> Unit,
    onCopyId: () -> Unit,
    onOpenMyQr: () -> Unit,
    onOpenBots: () -> Unit
) {
    val visible by remember(collapse) { derivedStateOf { collapse() < 0.4f } }
    if (!visible) return
    val aura = LocalAuraColors.current
    val alphaState = remember(collapse) {
        derivedStateOf { (1f - collapse() * 2.4f).coerceIn(0f, 1f) }
    }
    Column(
        modifier = Modifier
            // 用可约束的容器代替固定 x + 固定宽度：320dp 窄屏也不会顶出右边缘。
            .padding(
                start = AvatarLeftExpanded + AvatarSizeExpanded + 23.dp,
                top = topInset + AvatarTopExpanded + 8.dp,
                end = 16.dp
            )
            .widthIn(max = 220.dp)
            .fillMaxWidth()
            .graphicsLayerAlpha(alphaState)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = name.ifBlank { "正在登录…" },
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(
                Icons.Outlined.ArrowDropDown,
                contentDescription = "切换账号",
                tint = Color.White,
                modifier = Modifier
                    .size(22.dp)
                    .auraSquish(pressedScale = 0.9f, onClick = onSwitchAccount)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "ID：${uid.ifBlank { "-" }}",
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 12.sp,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clickable(onClick = onCopyId)
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                Icons.Outlined.QrCode2,
                contentDescription = "我的二维码",
                tint = Color.White.copy(alpha = 0.8f),
                modifier = Modifier
                    .size(15.dp)
                    .auraSquish(pressedScale = 0.9f, onClick = onOpenMyQr)
            )
        }
        Spacer(Modifier.height(7.dp))
        Row {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f))
                    .auraSquish(pressedScale = 0.95f, onClick = onOpenBots)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "我的机器人",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(" ›", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
            }
        }
    }
}

/** 封面右下角的相机胶囊：始终浮在封面之上，不依赖折叠状态。 */
@Composable
private fun ProfileCoverAction(
    collapse: () -> Float,
    topInset: Dp,
    onClick: () -> Unit
) {
    // 折叠后移出布局，避免 alpha=0 的按钮仍挡住下方列表点击。
    val visible by remember(collapse) { derivedStateOf { collapse() < 0.34f } }
    if (!visible) return
    val alphaState = remember(collapse) {
        derivedStateOf { (1f - collapse() * 2.6f).coerceIn(0f, 1f) }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            // 按钮底边留在列表起点上方，不再压进 banner / 数据卡。
            .height(topInset + HeaderContentTop)
            .padding(end = 16.dp, bottom = 10.dp),
        contentAlignment = Alignment.BottomEnd
    ) {
        Row(
            modifier = Modifier
                .graphicsLayerAlpha(alphaState)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.34f))
                .auraSquish(pressedScale = 0.94f, onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.PhotoCamera,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                "换封面",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

// ============================================================================
// 内容区组件
// ============================================================================

@Composable
private fun StatsCard(
    postCount: Int,
    following: Int,
    followers: Int,
    friendCount: Int,
    loaded: Boolean,
    onEdit: () -> Unit
) {
    val aura = LocalAuraColors.current
    val countSpec = tween<Int>(durationMillis = 600, easing = PocketMotion.decelEasing)
    val posts by animateIntAsState(postCount, animationSpec = countSpec, label = "posts")
    val followings by animateIntAsState(following, animationSpec = countSpec, label = "following")
    val followersCount by animateIntAsState(followers, animationSpec = countSpec, label = "followers")
    val friends by animateIntAsState(friendCount, animationSpec = countSpec, label = "friends")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(aura.card)
            .border(1.dp, aura.border, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(
            posts.toString() to "动态",
            followings.toString() to "关注",
            followersCount.toString() to "粉丝",
            friends.toString() to "好友"
        ).forEach { (value, label) ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = if (loaded) value else "…",
                    color = if (loaded) aura.text else aura.sub,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = label,
                    color = aura.sub,
                    fontSize = 11.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        Text(
            text = "编辑主页",
            color = aura.text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(CircleShape)
                .background(aura.soft)
                .border(1.dp, aura.border, CircleShape)
                .auraSquish(pressedScale = 0.95f, onClick = onEdit)
                .padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

/** 功能分组里的单行：左侧语义色图标底板 + 标签 + 右箭头。 */
private data class ProfileFuncRow(
    val label: String,
    val icon: AuraIconKey,
    val onClick: () -> Unit,
    val trailing: String? = null
)

@Composable
private fun FunctionGroupCard(rows: List<ProfileFuncRow>) {
    val aura = LocalAuraColors.current
    val colors = listOf(aura.brand, aura.coral, aura.iris, aura.amber)
    val softs = listOf(aura.brandSoft, aura.coral.copy(alpha = 0.14f), aura.irisSoft, aura.amber.copy(alpha = 0.16f))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(aura.card)
            .border(1.dp, aura.border, RoundedCornerShape(16.dp))
    ) {
        rows.forEachIndexed { index, row ->
            if (index > 0) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 62.dp, end = 16.dp)
                        .height(1.dp)
                        .background(aura.border)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .auraSquish(pressedScale = 0.98f) { row.onClick() }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(softs[index % softs.size]),
                    contentAlignment = Alignment.Center
                ) {
                    AuraIcon(row.icon, tint = colors[index % colors.size], duotone = false, size = 19.dp)
                }
                Spacer(Modifier.width(13.dp))
                Text(
                    text = row.label,
                    color = aura.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (row.trailing != null) {
                    Text(text = row.trailing!!, color = aura.sub, fontSize = 11.sp)
                    Spacer(Modifier.width(4.dp))
                }
                Text("›", color = aura.sub, fontSize = 18.sp)
            }
        }
    }
}

/** 「我的状态」独立卡：品牌浅底 + 加号发布入口。 */
@Composable
private fun MyStatusCard(story: SocialStory?, onPublish: () -> Unit) {
    val aura = LocalAuraColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(aura.brandSoft)
            .border(1.dp, aura.brand.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
            .auraSquish(pressedScale = 0.98f) { onPublish() }
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = story?.emoji?.ifBlank { "✨" } ?: "✨", fontSize = 26.sp)
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = story?.text?.ifBlank { "发布我的状态" } ?: "发布我的状态",
                color = aura.brandInk,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "分享此刻的心情，让好友看到你",
                color = aura.sub,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(aura.brand),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "发布状态", tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

/** 「好友状态」独立横排：标题 + 查看全部 + 横滑头像。 */
@Composable
private fun FriendStatusRow(
    stories: List<SocialStory>,
    seenStoryIds: Set<String>,
    onOpen: (SocialStory) -> Unit,
    onOpenAll: () -> Unit
) {
    val aura = LocalAuraColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(aura.card)
            .border(1.dp, aura.border, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("好友状态", color = aura.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(
                "查看全部 ›",
                color = aura.brandInk,
                fontSize = 11.sp,
                modifier = Modifier.auraSquish(pressedScale = 0.94f) { onOpenAll() }
            )
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(stories, key = { it.id }) { story ->
                val unseen = story.id !in seenStoryIds
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(60.dp)
                        .auraSquish { onOpen(story) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.linearGradient(listOf(aura.brandSoft, aura.irisSoft))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(story.emoji.ifBlank { "✨" }, fontSize = 20.sp)
                        if (unseen) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(aura.coral)
                                    .border(1.5.dp, aura.card, CircleShape)
                            )
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = story.nickName.ifBlank { "同学" },
                        color = aura.sub,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            item(key = "friendStatusMore") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(60.dp).auraSquish { onOpenAll() }
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(aura.soft),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("···", color = aura.sub, fontSize = 18.sp)
                    }
                    Spacer(Modifier.height(5.dp))
                    Text("更多", color = aura.sub, fontSize = 10.sp)
                }
            }
        }
    }
}

/** 功能图标行：首次组合按 index 错峰入场（40ms × index，220ms 淡入 + 8dp 上移）。 */
@Composable
private fun ProfileEntryRow(
    notifyUnread: Int,
    favoriteCount: Int,
    onOpenSchedule: () -> Unit,
    onOpenCountdowns: () -> Unit,
    onOpenCollections: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenTools: () -> Unit
) {
    val aura = LocalAuraColors.current
    val entries = listOf(
        Triple(AuraIconKey.STUDY, "课表与DDL", onOpenSchedule),
        Triple(AuraIconKey.CHECKIN, "倒数纪念日", onOpenCountdowns),
        Triple(
            AuraIconKey.FLEA,
            if (favoriteCount > 0) "收藏 $favoriteCount" else "我的收藏",
            onOpenCollections
        ),
        Triple(
            AuraIconKey.MESSAGES,
            if (notifyUnread > 0) "互动 $notifyUnread" else "互动消息",
            onOpenNotifications
        ),
        Triple(AuraIconKey.SQUARE, "全部功能", onOpenTools)
    )
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        entries.forEachIndexed { index, entry ->
            val (icon, label, action) = entry
            val progress by animateFloatAsState(
                targetValue = if (appeared) 1f else 0f,
                animationSpec = tween(
                    durationMillis = PocketMotion.mediumMs,
                    delayMillis = index * 40,
                    easing = PocketMotion.decelEasing
                ),
                label = "profileEntryIn"
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayerEntrance(rememberUpdatedStateCompat(progress))
                    .auraSquish(pressedScale = 0.94f) { action() },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AuraIcon(icon, tint = aura.text, duotone = false, size = 24.dp)
                Spacer(Modifier.height(5.dp))
                Text(
                    text = label,
                    color = aura.sub,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Tab：单一指示条滑动到选中项下方，标签颜色用 animateColorAsState 过渡。 */
@Composable
private fun ProfileTabs(tab: Int, onSelect: (Int) -> Unit) {
    val aura = LocalAuraColors.current
    val density = LocalDensity.current
    val labels = listOf("动态", "状态", "收藏", "私密", "喜欢")
    val indicatorWidth = 24.dp
    val indicatorWidthPx = with(density) { indicatorWidth.toPx() }
    var rowWidthPx by remember { mutableStateOf(0f) }
    val slotPx = if (rowWidthPx > 0f) rowWidthPx / labels.size else 0f
    val indicatorOffsetPx by animateFloatAsState(
        targetValue = tab * slotPx + (slotPx - indicatorWidthPx) / 2f,
        animationSpec = PocketMotion.move(),
        label = "tabIndicator"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, start = 8.dp, end = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { rowWidthPx = it.width.toFloat() }
        ) {
            labels.forEachIndexed { index, label ->
                val selected = tab == index
                val labelColor by animateColorAsState(
                    targetValue = if (selected) aura.text else aura.sub,
                    animationSpec = tween(PocketMotion.quickMs),
                    label = "tabLabelColor"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .auraSquish(pressedScale = 0.94f) { onSelect(index) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = label,
                        color = labelColor,
                        fontSize = 15.sp,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                    )
                    Spacer(Modifier.height(7.dp))
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset { IntOffset(indicatorOffsetPx.roundToInt(), 0) }
                .width(indicatorWidth)
                .height(2.5.dp)
                .clip(CircleShape)
                .background(aura.brand)
        )
    }
}

@Composable
private fun StoriesTab(
    myStory: SocialStory?,
    friendStories: List<SocialStory>,
    seenStoryIds: Set<String>,
    onPublish: () -> Unit,
    onOpen: (SocialStory) -> Unit,
    modifier: Modifier = Modifier
) {
    val aura = LocalAuraColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(aura.card)
                .border(1.dp, aura.border, RoundedCornerShape(12.dp))
                .auraSquish(pressedScale = 0.98f, onClick = onPublish)
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(myStory?.emoji?.ifBlank { "✨" } ?: "✨", fontSize = 20.sp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = myStory?.text?.ifBlank { "发布我的状态" } ?: "发布我的状态",
                    color = aura.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text("24 小时后自动消失", color = aura.sub, fontSize = 11.sp)
            }
            Text(
                if (myStory == null) "发布" else "更新",
                color = aura.brandInk,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
        if (friendStories.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text("好友状态", color = aura.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(friendStories, key = { it.id }) { story ->
                    val unseen = story.id !in seenStoryIds
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(56.dp)
                            .auraSquish { onOpen(story) }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(aura.brand, aura.iris)
                                    )
                                )
                                .padding(2.5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(aura.card),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(story.emoji.ifBlank { "✨" }, fontSize = 19.sp)
                            }
                            if (unseen) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(aura.coral)
                                        .border(1.5.dp, aura.bg, CircleShape)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = story.nickName.ifBlank { "同学" },
                            color = aura.sub,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PostGridCell(
    post: SocialPost,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val aura = LocalAuraColors.current
    val image = post.images.firstOrNull()
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(2.dp))
            .background(aura.card)
            .auraSquish(pressedScale = 0.97f, onClick = onClick)
    ) {
        if (image != null) {
            RemoteImage(
                url = image,
                modifier = Modifier.fillMaxSize(),
                height = null,
                contentScale = ContentScale.Crop,
                fillBounds = true
            )
        } else {
            Text(
                text = post.text.ifBlank { post.category },
                color = aura.text,
                fontSize = 12.sp,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp)
            )
        }
        if (post.videos.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.46f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.PlayArrow,
                    contentDescription = "视频",
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

// ============================================================================
// 账号切换
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AccountSwitcherSheet(
    accounts: List<SocialAccount>,
    activeUid: String,
    onDismiss: () -> Unit,
    onSwitch: (String) -> Unit,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit
) {
    val aura = LocalAuraColors.current
    // 移除 / 退出都要二次确认，避免误触直接登出。
    var confirmRemoveUid by remember { mutableStateOf<String?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = aura.card) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
            Text("切换账号", color = aura.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            accounts.forEach { account ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { if (account.uid != activeUid) onSwitch(account.uid) }
                        .padding(vertical = 10.dp, horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ImAvatar(
                        text = account.nickName.ifBlank { "?" },
                        seed = 0,
                        size = 40.dp,
                        avatarUrl = account.avatarUrl
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            account.nickName.ifBlank { account.account.ifBlank { account.uid } },
                            color = aura.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            account.account.ifBlank { account.uid },
                            color = aura.sub,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                    if (account.uid == activeUid) {
                        Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = "当前账号",
                            tint = aura.brand,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        TextButton(onClick = { confirmRemoveUid = account.uid }) {
                            Text("移除", color = aura.sub, fontSize = 12.sp)
                        }
                    }
                }
                HorizontalDivider(color = aura.border, thickness = 0.5.dp)
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onAdd)
                    .padding(vertical = 12.dp, horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Outlined.Add,
                    contentDescription = null,
                    tint = aura.brand,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "添加账号",
                    color = aura.brandInk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (activeUid.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { confirmRemoveUid = activeUid }
                        .padding(vertical = 12.dp, horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "退出当前账号",
                        color = aura.coral,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
    confirmRemoveUid?.let { uid ->
        val isActive = uid == activeUid
        AlertDialog(
            onDismissRequest = { confirmRemoveUid = null },
            title = { Text(if (isActive) "退出当前账号" else "移除账号") },
            text = {
                Text(
                    if (isActive) "退出后需要重新登录才能继续使用，确定退出吗？"
                    else "移除后需要重新登录才能切回这个账号，确定移除吗？"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmRemoveUid = null
                        onRemove(uid)
                    }
                ) { Text(if (isActive) "退出" else "移除", color = aura.coral) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemoveUid = null }) { Text("取消") }
            }
        )
    }
}

@Composable
internal fun AddAccountDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String, (String?) -> Unit) -> Unit
) {
    var account by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("添加账号") },
        text = {
            Column {
                OutlinedTextField(
                    value = account,
                    onValueChange = { account = it },
                    label = { Text("账号") },
                    singleLine = true,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("密码") },
                    singleLine = true,
                    enabled = !busy,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { message ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = message,
                        color = Color(0xFFE5484D),
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    busy = true
                    error = null
                    onSubmit(account.trim(), password) { failure ->
                        busy = false
                        if (failure == null) onDismiss() else error = failure
                    }
                },
                enabled = !busy && account.isNotBlank() && password.isNotBlank()
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("登录并切换")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("取消") }
        }
    )
}

// ============================================================================
// 绘制阶段读取滚动状态的修饰器（不触发重组）
// ============================================================================

/** 在绘制阶段应用透明度，避免滚动时每帧重组。 */
private fun Modifier.graphicsLayerAlpha(alpha: State<Float>): Modifier =
    graphicsLayer { this.alpha = alpha.value }

private fun Modifier.graphicsLayerScale(scale: State<Float>): Modifier =
    graphicsLayer {
        val s = scale.value
        scaleX = s
        scaleY = s
    }

/** 入场：淡入 + 8dp 上移。 */
private fun Modifier.graphicsLayerEntrance(progress: State<Float>): Modifier =
    graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * 8.dp.toPx()
    }

/**
 * Tab 内容入场：180ms 淡入 + 12dp 沿切换方向的水平位移。
 *
 * 进度在绘制阶段读取，不触发重组；direction 为 +1 时新内容从右侧 12dp 滑入，
 * 为 -1 时从左侧滑入，与 Tab 指示条的移动方向一致。
 */
private fun Modifier.tabContentEnter(progress: () -> Float, direction: Int): Modifier =
    graphicsLayer {
        val p = progress()
        alpha = p
        translationX = (1f - p) * 12.dp.toPx() * direction
    }

/** 把 animate*AsState 的 by 委托值包成 State，供绘制阶段读取。 */
@Composable
private fun <T> rememberUpdatedStateCompat(value: T): State<T> =
    androidx.compose.runtime.rememberUpdatedState(value)

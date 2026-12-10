package com.pocketagent.app.ui.aura

import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketagent.app.data.social.SocialCanteen
import com.pocketagent.app.data.social.SocialDish
import com.pocketagent.app.data.social.SocialDishReview
import com.pocketagent.app.data.social.SocialRepository
import com.pocketagent.app.ui.screens.im.SocialMediaImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ===================================================================== 校园食堂
// 学校 → 食堂 → 楼层 → 菜品，评分与图片由学生共建。

private val DISH_SORTS = listOf(
    "week" to "推荐",
    "new" to "最新",
    "score" to "评分",
    "cheap" to "便宜"
)

private fun dishTimeAgo(ms: Long): String {
    if (ms <= 0) return ""
    return DateUtils.getRelativeTimeSpanString(
        ms,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS
    ).toString()
}

private fun starText(score: Int): String = buildString {
    for (i in 1..5) append(if (i <= score) "★" else "☆")
}

// ------------------------------------------------------------------ 通用件

@Composable
private fun AuraCanteenScaffold(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    trailing: @Composable () -> Unit = {},
    content: @Composable () -> Unit
) {
    val aura = LocalAuraColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(aura.bg)
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 8.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "返回",
                    tint = aura.text,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = aura.text,
                    fontSize = AuraType.title,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = aura.sub,
                        fontSize = AuraType.caption,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            trailing()
        }
        content()
    }
}

@Composable
private fun AuraCanteenInput(
    value: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    numeric: Boolean = false,
    height: Dp = 44.dp,
    onValueChange: (String) -> Unit
) {
    val aura = LocalAuraColors.current
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(AuraRadius.control))
            .background(aura.card)
            .border(1.dp, aura.border, RoundedCornerShape(AuraRadius.control))
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) {
            Text(placeholder, color = aura.sub, fontSize = AuraType.bodySm)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = TextStyle(color = aura.text, fontSize = 14.sp),
            cursorBrush = SolidColor(aura.brand),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun AuraCanteenPill(
    text: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val aura = LocalAuraColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(AuraRadius.pill))
            .background(if (active) aura.text else aura.card)
            .border(1.dp, if (active) Color.Transparent else aura.border, RoundedCornerShape(AuraRadius.pill))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = text,
            color = if (active) aura.bg else aura.sub,
            fontSize = AuraType.label,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
private fun AuraCanteenEmpty(text: String, action: String? = null, onAction: (() -> Unit)? = null) {
    val aura = LocalAuraColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("🍚", fontSize = 34.sp)
        Spacer(Modifier.height(10.dp))
        Text(text, color = aura.sub, fontSize = AuraType.bodySm)
        if (action != null && onAction != null) {
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(AuraRadius.pill))
                    .background(aura.text)
                    .clickable { onAction() }
                    .padding(horizontal = 18.dp, vertical = 9.dp)
            ) {
                Text(action, color = aura.bg, fontSize = AuraType.bodySm, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun AuraRatingStars(avg: Double, count: Int, size: Float = 12f) {
    val aura = LocalAuraColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = if (count <= 0) "☆☆☆☆☆" else starText(avg.toInt().coerceIn(0, 5)),
            color = aura.amber,
            fontSize = size.sp
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = if (count <= 0) "暂无评分" else "%.1f".format(avg) + " · $count 人评",
            color = aura.sub,
            fontSize = (size - 1).sp
        )
    }
}

// ------------------------------------------------------------------ 入口容器

private sealed interface CanteenNav {
    data object Home : CanteenNav
    data class Detail(val id: String) : CanteenNav
    data class Dish(val id: String) : CanteenNav
    data class Composer(val canteenId: String, val canteenName: String, val floors: Int, val floor: Int) : CanteenNav
}

/**
 * 食堂入口容器：广场里点「食堂美食」进来，内部自己维护一层返回栈，
 * 不占用应用的 ImRoute 路由。
 */
@Composable
fun AuraCanteenHost(onClose: () -> Unit) {
    val aura = LocalAuraColors.current
    var stack by remember { mutableStateOf<List<CanteenNav>>(listOf(CanteenNav.Home)) }

    fun back() {
        if (stack.size > 1) stack = stack.dropLast(1) else onClose()
    }

    fun open(nav: CanteenNav) {
        stack = stack + nav
    }

    BackHandler { back() }

    Box(modifier = Modifier.fillMaxSize().background(aura.bg)) {
        when (val top = stack.last()) {
            CanteenNav.Home -> AuraCanteenPage(
                onBack = onClose,
                onOpenCanteen = { open(CanteenNav.Detail(it)) },
                onOpenDish = { open(CanteenNav.Dish(it)) }
            )
            is CanteenNav.Detail -> AuraCanteenDetailPage(
                canteenId = top.id,
                onBack = { back() },
                onOpenDish = { open(CanteenNav.Dish(it)) },
                onAddDish = { canteen, floor ->
                    open(CanteenNav.Composer(canteen.id, canteen.name, canteen.floors, floor))
                }
            )
            is CanteenNav.Dish -> AuraDishDetailPage(dishId = top.id, onBack = { back() })
            is CanteenNav.Composer -> AuraDishComposerPage(
                canteenId = top.canteenId,
                canteenName = top.canteenName,
                floors = top.floors,
                initialFloor = top.floor,
                onBack = { back() },
                onSaved = { dish -> stack = listOf(CanteenNav.Home, CanteenNav.Dish(dish.id)) }
            )
        }
    }
}

// ------------------------------------------------------------------ 食堂首页

@Composable
fun AuraCanteenPage(
    onBack: () -> Unit,
    onOpenCanteen: (String) -> Unit,
    onOpenDish: (String) -> Unit
) {
    val aura = LocalAuraColors.current
    val context = LocalContext.current
    val repo = remember { SocialRepository.get(context) }
    val scope = rememberCoroutineScope()

    var canteens by remember { mutableStateOf<List<SocialCanteen>>(emptyList()) }
    var hotDishes by remember { mutableStateOf<List<SocialDish>>(emptyList()) }
    var needSchool by remember { mutableStateOf(false) }
    var schoolName by remember { mutableStateOf("") }
    var keyword by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var showCreate by remember { mutableStateOf(false) }
    var reloadTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(keyword, reloadTick) {
        loading = true
        if (keyword.isNotBlank()) delay(300)
        repo.canteenHome(keyword)
            .onSuccess { home ->
                canteens = home.canteens
                hotDishes = home.hotDishes
                needSchool = home.needSchool
                schoolName = home.schoolName
            }
            .onFailure { if (keyword.isBlank()) Toast.makeText(context, it.message ?: "食堂加载失败", Toast.LENGTH_SHORT).show() }
        loading = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
    AuraCanteenScaffold(
        title = "校园食堂",
        subtitle = if (schoolName.isBlank()) "本校同学共建的菜品清单" else schoolName,
        onBack = onBack,
        trailing = {
            if (!needSchool) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(aura.card)
                        .border(1.dp, aura.border, CircleShape)
                        .clickable { showCreate = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "添加食堂", tint = aura.text, modifier = Modifier.size(20.dp))
                }
            }
        }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "canteen_search") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(AuraRadius.control))
                        .background(aura.card)
                        .border(1.dp, aura.border, RoundedCornerShape(AuraRadius.control))
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Search, contentDescription = null, tint = aura.sub, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        AuraCanteenInput(
                            value = keyword,
                            placeholder = "搜菜名、窗口或食堂",
                            modifier = Modifier.weight(1f),
                            onValueChange = { keyword = it }
                        )
                    }
                }
            }

            if (needSchool) {
                item(key = "canteen_need_school") {
                    AuraCanteenEmpty("绑定学校后就能看到本校的食堂和菜品")
                }
            } else if (!loading && canteens.isEmpty() && hotDishes.isEmpty()) {
                item(key = "canteen_empty") {
                    AuraCanteenEmpty(
                        text = if (keyword.isBlank()) "本校还没有食堂，先建一个吧" else "没搜到「$keyword」",
                        action = if (keyword.isBlank()) "添加食堂" else null,
                        onAction = if (keyword.isBlank()) ({ showCreate = true }) else null
                    )
                }
            }

            if (canteens.isNotEmpty()) {
                item(key = "canteen_header") {
                    Text(
                        "餐厅",
                        color = aura.text,
                        fontSize = AuraType.titleSm,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                items(canteens, key = { it.id }) { canteen ->
                    CanteenCard(canteen = canteen, onClick = { onOpenCanteen(canteen.id) })
                }
            }

            if (hotDishes.isNotEmpty()) {
                item(key = "hot_header") {
                    Text(
                        "本周热门菜",
                        color = aura.text,
                        fontSize = AuraType.titleSm,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                items(hotDishes, key = { "hot_" + it.id }) { dish ->
                    DishRow(dish = dish, onClick = { onOpenDish(dish.id) })
                }
            }
        }
    }

    if (showCreate) {
        AuraCreateCanteenSheet(
            onDismiss = { showCreate = false },
            onSubmit = { name, floors, location, done ->
                scope.launch {
                    repo.createCanteen(name, floors, location)
                        .onSuccess {
                            showCreate = false
                            reloadTick++
                            done(null)
                        }
                        .onFailure { done(it.message ?: "创建失败") }
                }
            }
        )
    }
    }
}

@Composable
private fun CanteenCard(canteen: SocialCanteen, onClick: () -> Unit) {
    val aura = LocalAuraColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AuraRadius.card))
            .background(aura.card)
            .border(1.dp, aura.border, RoundedCornerShape(AuraRadius.card))
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(AuraRadius.squircle))
                .background(aura.brandSoft),
            contentAlignment = Alignment.Center
        ) {
            Text("🍜", fontSize = 22.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                canteen.name,
                color = aura.text,
                fontSize = AuraType.body,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                if (canteen.location.isBlank()) canteen.summary else "${canteen.location} · ${canteen.summary}",
                color = aura.sub,
                fontSize = AuraType.caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                if (canteen.ratingCount <= 0) "—" else "%.1f".format(canteen.ratingAvg),
                color = if (canteen.ratingCount <= 0) aura.sub else aura.amber,
                fontSize = AuraType.titleSm,
                fontWeight = FontWeight.Bold
            )
            Text("${canteen.dishCount} 道菜", color = aura.sub, fontSize = AuraType.micro)
        }
    }
}

@Composable
private fun DishRow(dish: SocialDish, onClick: () -> Unit, trailing: (@Composable () -> Unit)? = null) {
    val aura = LocalAuraColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AuraRadius.card))
            .background(aura.card)
            .border(1.dp, aura.border, RoundedCornerShape(AuraRadius.card))
            .clickable { onClick() }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(AuraRadius.squircle))
                .background(aura.soft),
            contentAlignment = Alignment.Center
        ) {
            if (dish.cover.isNotBlank()) {
                SocialMediaImage(
                    fileId = dish.cover,
                    modifier = Modifier.fillMaxSize(),
                    height = 58.dp
                )
            } else {
                Text("🍚", fontSize = 20.sp)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                dish.name,
                color = aura.text,
                fontSize = AuraType.body,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                dish.placeText,
                color = aura.sub,
                fontSize = AuraType.micro,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            AuraRatingStars(avg = dish.ratingAvg, count = dish.ratingCount, size = 11f)
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                dish.priceText,
                color = if (dish.priceCents > 0) aura.coral else aura.sub,
                fontSize = AuraType.bodySm,
                fontWeight = FontWeight.SemiBold
            )
            if (dish.weekReviews > 0) {
                Spacer(Modifier.height(3.dp))
                Text("本周 ${dish.weekReviews} 评", color = aura.sub, fontSize = AuraType.micro)
            }
            trailing?.invoke()
        }
    }
}

// ------------------------------------------------------------------ 食堂详情

@Composable
fun AuraCanteenDetailPage(
    canteenId: String,
    onBack: () -> Unit,
    onOpenDish: (String) -> Unit,
    onAddDish: (SocialCanteen, Int) -> Unit
) {
    val aura = LocalAuraColors.current
    val context = LocalContext.current
    val repo = remember { SocialRepository.get(context) }

    var canteen by remember { mutableStateOf(SocialCanteen()) }
    var dishes by remember { mutableStateOf<List<SocialDish>>(emptyList()) }
    var floor by remember { mutableIntStateOf(0) }
    var sort by remember { mutableStateOf("week") }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(canteenId, floor, sort) {
        loading = true
        repo.canteenDetail(canteenId, floor, sort)
            .onSuccess { (info, list) ->
                canteen = info
                dishes = list
            }
            .onFailure { Toast.makeText(context, it.message ?: "加载失败", Toast.LENGTH_SHORT).show() }
        loading = false
    }

    AuraCanteenScaffold(
        title = canteen.name.ifBlank { "食堂" },
        subtitle = canteen.location.ifBlank { canteen.summary },
        onBack = onBack,
        trailing = {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(AuraRadius.pill))
                    .background(aura.text)
                    .clickable { onAddDish(canteen, if (floor <= 0) 1 else floor) }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text("加菜", color = aura.bg, fontSize = AuraType.label, fontWeight = FontWeight.SemiBold)
            }
        }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "detail_summary") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(AuraRadius.card))
                        .background(aura.card)
                        .border(1.dp, aura.border, RoundedCornerShape(AuraRadius.card))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        AuraRatingStars(canteen.ratingAvg, canteen.ratingCount, 13f)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${canteen.dishCount} 道菜 · ${canteen.floors} 层 · 学生共建",
                            color = aura.sub,
                            fontSize = AuraType.caption
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(AuraRadius.pill))
                            .background(aura.brandSoft)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("本校可见", color = aura.brandInk, fontSize = AuraType.micro, fontWeight = FontWeight.Medium)
                    }
                }
            }

            item(key = "detail_floors") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AuraCanteenPill("全部", floor == 0) { floor = 0 }
                    val maxFloor = canteen.floors.coerceAtLeast(1)
                    for (f in 1..maxFloor) {
                        AuraCanteenPill("${f}F", floor == f) { floor = f }
                    }
                }
            }

            item(key = "detail_sorts") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DISH_SORTS.forEach { (key, label) ->
                        AuraCanteenPill(label, sort == key) { sort = key }
                    }
                }
            }

            if (!loading && dishes.isEmpty()) {
                item(key = "detail_empty") {
                    AuraCanteenEmpty(
                        text = "这一层还没有菜，来加第一道",
                        action = "添加菜品",
                        onAction = { onAddDish(canteen, if (floor <= 0) 1 else floor) }
                    )
                }
            }

            items(dishes, key = { it.id }) { dish ->
                DishRow(dish = dish, onClick = { onOpenDish(dish.id) })
            }
        }
    }
}

// ------------------------------------------------------------------ 菜品详情

@Composable
fun AuraDishDetailPage(dishId: String, onBack: () -> Unit) {
    val aura = LocalAuraColors.current
    val context = LocalContext.current
    val repo = remember { SocialRepository.get(context) }
    val scope = rememberCoroutineScope()

    var dish by remember { mutableStateOf(SocialDish()) }
    var reviews by remember { mutableStateOf<List<SocialDishReview>>(emptyList()) }
    var distribution by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var myScore by remember { mutableIntStateOf(0) }
    var myText by remember { mutableStateOf("") }
    var hasMine by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }

    fun reload() {
        scope.launch {
            loading = true
            repo.dishDetail(dishId)
                .onSuccess { detail ->
                    dish = detail.dish
                    reviews = detail.reviews
                    distribution = detail.distribution
                    hasMine = detail.mine.exists
                    if (detail.mine.exists) {
                        myScore = detail.mine.score
                        myText = detail.mine.text
                    }
                }
                .onFailure { Toast.makeText(context, it.message ?: "加载失败", Toast.LENGTH_SHORT).show() }
            loading = false
        }
    }

    LaunchedEffect(dishId) { reload() }

    AuraCanteenScaffold(
        title = dish.name.ifBlank { "菜品" },
        subtitle = dish.placeText,
        onBack = onBack
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "dish_cover") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(AuraRadius.heroCard))
                        .background(aura.soft),
                    contentAlignment = Alignment.Center
                ) {
                    if (dish.cover.isNotBlank()) {
                        SocialMediaImage(
                            fileId = dish.cover,
                            modifier = Modifier.fillMaxSize(),
                            height = 200.dp,
                            previewList = dish.images,
                            previewIndex = 0
                        )
                    } else {
                        Text("🍱", fontSize = 44.sp)
                    }
                }
            }

            item(key = "dish_head") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(AuraRadius.card))
                        .background(aura.card)
                        .border(1.dp, aura.border, RoundedCornerShape(AuraRadius.card))
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            dish.name,
                            color = aura.text,
                            fontSize = AuraType.title,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            dish.priceText,
                            color = if (dish.priceCents > 0) aura.coral else aura.sub,
                            fontSize = AuraType.titleSm,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    AuraRatingStars(dish.ratingAvg, dish.ratingCount, 13f)
                    if (dish.tags.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            dish.tags.take(4).forEach { tag ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(AuraRadius.micro))
                                        .background(aura.soft)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(tag, color = aura.sub, fontSize = AuraType.micro)
                                }
                            }
                        }
                    }
                }
            }

            item(key = "dish_dist") {
                val total = (1..5).sumOf { distribution[it.toString()] ?: 0 }
                if (total > 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(AuraRadius.card))
                            .background(aura.card)
                            .border(1.dp, aura.border, RoundedCornerShape(AuraRadius.card))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("评分分布", color = aura.text, fontSize = AuraType.bodySm, fontWeight = FontWeight.SemiBold)
                        for (star in 5 downTo 1) {
                            val count = distribution[star.toString()] ?: 0
                            val ratio = if (total <= 0) 0f else count.toFloat() / total
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("$star ★", color = aura.sub, fontSize = AuraType.micro, modifier = Modifier.width(28.dp))
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(AuraRadius.pill))
                                        .background(aura.soft)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(ratio.coerceIn(0f, 1f))
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(AuraRadius.pill))
                                            .background(aura.amber)
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text("$count", color = aura.sub, fontSize = AuraType.micro, modifier = Modifier.width(20.dp))
                            }
                        }
                    }
                }
            }

            item(key = "dish_review_form") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(AuraRadius.card))
                        .background(aura.card)
                        .border(1.dp, aura.border, RoundedCornerShape(AuraRadius.card))
                        .padding(14.dp)
                ) {
                    Text(
                        if (hasMine) "修改我的评价" else "我也来评",
                        color = aura.text,
                        fontSize = AuraType.bodySm,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    Row {
                        for (i in 1..5) {
                            Text(
                                text = if (i <= myScore) "★" else "☆",
                                color = aura.amber,
                                fontSize = 26.sp,
                                modifier = Modifier
                                    .clickable { myScore = i }
                                    .padding(end = 6.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    AuraCanteenInput(
                        value = myText,
                        placeholder = "味道、分量、踩雷点…（可不填）",
                        singleLine = false,
                        height = 72.dp,
                        onValueChange = { if (it.length <= 500) myText = it }
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(AuraRadius.control))
                            .background(if (submitting || myScore <= 0) aura.soft else aura.text)
                            .clickable(enabled = !submitting && myScore > 0) {
                                submitting = true
                                scope.launch {
                                    repo.submitDishReview(dishId, myScore, myText)
                                        .onSuccess {
                                            hasMine = true
                                            Toast.makeText(context, "已提交", Toast.LENGTH_SHORT).show()
                                            reload()
                                        }
                                        .onFailure { Toast.makeText(context, it.message ?: "提交失败", Toast.LENGTH_SHORT).show() }
                                    submitting = false
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            when {
                                submitting -> "提交中…"
                                myScore <= 0 -> "先点星星打分"
                                hasMine -> "更新评价"
                                else -> "发布评价"
                            },
                            color = if (submitting || myScore <= 0) aura.sub else aura.bg,
                            fontSize = AuraType.bodySm,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            item(key = "dish_review_header") {
                Text(
                    "同学评价 · ${reviews.size}",
                    color = aura.text,
                    fontSize = AuraType.titleSm,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (!loading && reviews.isEmpty()) {
                item(key = "dish_review_empty") {
                    AuraCanteenEmpty("还没有人评价，你来当第一个")
                }
            }

            items(reviews, key = { it.id }) { review ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(AuraRadius.card))
                        .background(aura.card)
                        .border(1.dp, aura.border, RoundedCornerShape(AuraRadius.card))
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            review.author.nickName.ifBlank { "同学" },
                            color = aura.text,
                            fontSize = AuraType.bodySm,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(starText(review.score), color = aura.amber, fontSize = 11.sp)
                        Spacer(Modifier.weight(1f))
                        Text(dishTimeAgo(review.createdAt), color = aura.sub, fontSize = AuraType.micro)
                    }
                    if (review.text.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(review.text, color = aura.text, fontSize = AuraType.bodySm)
                    }
                    if (review.images.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        com.pocketagent.app.ui.screens.im.SocialPostImageGrid(
                            images = review.images,
                            spacing = 4.dp
                        )
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ 添加菜品

@Composable
fun AuraDishComposerPage(
    canteenId: String,
    canteenName: String,
    floors: Int,
    initialFloor: Int,
    onBack: () -> Unit,
    onSaved: (SocialDish) -> Unit
) {
    val aura = LocalAuraColors.current
    val context = LocalContext.current
    val repo = remember { SocialRepository.get(context) }
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var stall by remember { mutableStateOf("") }
    var floor by remember { mutableIntStateOf(initialFloor.coerceAtLeast(1)) }
    var duplicate by remember { mutableStateOf<List<SocialDish>>(emptyList()) }
    var submitting by remember { mutableStateOf(false) }

    // 菜名查重：停顿 400ms 再查，避免每敲一个字都打一次接口。
    LaunchedEffect(canteenId, name) {
        val trimmed = name.trim()
        if (trimmed.length < 2) {
            duplicate = emptyList()
            return@LaunchedEffect
        }
        delay(400)
        repo.dishLookup(canteenId, trimmed).onSuccess { duplicate = it }
    }

    fun submit(bindTo: SocialDish? = null) {
        if (submitting) return
        if (bindTo == null && name.trim().isEmpty()) {
            Toast.makeText(context, "先写下菜名", Toast.LENGTH_SHORT).show()
            return
        }
        submitting = true
        scope.launch {
            repo.createDish(
                canteenId = canteenId,
                name = bindTo?.name ?: name,
                floor = if (bindTo != null) bindTo.floor else floor,
                priceCents = ((priceText.trim().toDoubleOrNull() ?: 0.0) * 100).toLong(),
                stall = stall,
                tags = emptyList(),
                images = emptyList()
            )
                .onSuccess { (_, dish) -> onSaved(dish) }
                .onFailure { Toast.makeText(context, it.message ?: "保存失败", Toast.LENGTH_SHORT).show() }
            submitting = false
        }
    }

    AuraCanteenScaffold(
        title = "加一道菜",
        subtitle = canteenName,
        onBack = onBack
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("菜名", color = aura.sub, fontSize = AuraType.caption)
            AuraCanteenInput(
                value = name,
                placeholder = "例如：番茄鸡蛋盖饭",
                onValueChange = { if (it.length <= 40) name = it }
            )

            if (duplicate.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(AuraRadius.card))
                        .background(aura.brandSoft)
                        .padding(12.dp)
                ) {
                    Text("可能已经有人加了：", color = aura.brandInk, fontSize = AuraType.caption)
                    duplicate.take(3).forEach { exist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { submit(exist) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                exist.name,
                                color = aura.text,
                                fontSize = AuraType.bodySm,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${exist.floorText} · ${exist.ratingText}",
                                color = aura.sub,
                                fontSize = AuraType.micro
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("就是这道", color = aura.brandInk, fontSize = AuraType.micro, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (floors > 1) {
                Text("楼层", color = aura.sub, fontSize = AuraType.caption)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (f in 1..floors) {
                        AuraCanteenPill("${f}F", floor == f) { floor = f }
                    }
                }
            }

            Text("价格（元）", color = aura.sub, fontSize = AuraType.caption)
            AuraCanteenInput(
                value = priceText,
                placeholder = "例如 12",
                numeric = true,
                onValueChange = { priceText = it.filter { c -> c.isDigit() || c == '.' }.take(7) }
            )

            Text("窗口（可不填）", color = aura.sub, fontSize = AuraType.caption)
            AuraCanteenInput(
                value = stall,
                placeholder = "例如 3 号窗口 / 麻辣烫档口",
                onValueChange = { if (it.length <= 20) stall = it }
            )

            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(AuraRadius.control))
                    .background(if (submitting) aura.soft else aura.text)
                    .clickable(enabled = !submitting) { submit() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (submitting) "保存中…" else "提交",
                    color = if (submitting) aura.sub else aura.bg,
                    fontSize = AuraType.body,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                "菜品由本校同学共建，重复的菜会自动合并到同一条评分里。",
                color = aura.sub,
                fontSize = AuraType.micro
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ------------------------------------------------------------------ 新建食堂

@Composable
private fun AuraCreateCanteenSheet(
    onDismiss: () -> Unit,
    onSubmit: (String, Int, String, (String?) -> Unit) -> Unit
) {
    val aura = LocalAuraColors.current
    var name by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var floors by remember { mutableIntStateOf(2) }
    var error by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x66000000))
            .clickable { onDismiss() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(aura.bg)
                .clickable(enabled = false) {}
                .padding(20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("添加食堂", color = aura.text, fontSize = AuraType.title, fontWeight = FontWeight.SemiBold)
            Text("食堂由本校同学共建，建好后大家就能往里加菜。", color = aura.sub, fontSize = AuraType.caption)
            AuraCanteenInput(
                value = name,
                placeholder = "食堂名称，如「一食堂」",
                onValueChange = { if (it.length <= 30) name = it }
            )
            AuraCanteenInput(
                value = location,
                placeholder = "位置，如「东门内 50 米」",
                onValueChange = { if (it.length <= 60) location = it }
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("楼层数", color = aura.sub, fontSize = AuraType.caption)
                Spacer(Modifier.width(10.dp))
                for (f in 1..4) {
                    AuraCanteenPill("$f", floors == f) { floors = f }
                }
            }
            if (error != null) {
                Text(error!!, color = aura.coral, fontSize = AuraType.caption)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(AuraRadius.control))
                    .background(if (submitting || name.isBlank()) aura.soft else aura.text)
                    .clickable(enabled = !submitting && name.isNotBlank()) {
                        submitting = true
                        onSubmit(name, floors, location) { err ->
                            submitting = false
                            error = err
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (submitting) "创建中…" else "创建",
                    color = if (submitting || name.isBlank()) aura.sub else aura.bg,
                    fontSize = AuraType.body,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
package com.pocketagent.app.ui.aura

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketagent.app.ui.screens.im.ImDropdownMenu
import com.pocketagent.app.ui.theme.PocketMotion

@Composable
internal fun AuraSquareEmptyCard(
    title: String,
    subtitle: String,
    primaryText: String,
    onPrimary: () -> Unit,
    secondaryText: String,
    onSecondary: () -> Unit,
    dark: Boolean = false
) {
    val aura = LocalAuraColors.current
    // 图文 / 视频页是固定黑底，空态卡改用深色面，避免浅色主题下浅卡压黑底。
    val surface = if (dark) MediaCardBg else aura.card
    val borderColor = if (dark) Color.White.copy(alpha = 0.08f) else aura.border
    val titleColor = if (dark) MediaText else aura.text
    val subColor = if (dark) MediaSub else aura.sub
    val softColor = if (dark) Color.White.copy(alpha = 0.12f) else aura.soft
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(surface)
            .border(0.5.dp, borderColor, RoundedCornerShape(18.dp))
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AuraIcon(key = AuraIconKey.SQUARE, tint = aura.brand, duotone = true, size = 34.dp)
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            color = titleColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            color = subColor,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(softColor)
                    .auraSquish { onSecondary() }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = secondaryText,
                    color = titleColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(aura.brand)
                    .auraSquish { onPrimary() }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = primaryText,
                    color = if (aura.isDark) aura.bubbleOutText else Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/** 远端筛选 / 刷新失败的提示条：不当成"没有结果"，给一个重试入口。 */
@Composable
internal fun SquareErrorRow(
    dark: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aura = LocalAuraColors.current
    val surface = if (dark) MediaCardBg else aura.card
    val textColor = if (dark) MediaText else aura.text
    val subColor = if (dark) MediaSub else aura.sub
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(surface)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("加载失败", color = textColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text("网络或服务异常，帖子列表没更新", color = subColor, fontSize = 11.sp)
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(aura.brand)
                .auraSquish(pressedScale = 0.95f) { onRetry() }
                .padding(horizontal = 14.dp, vertical = 7.dp)
        ) {
            Text(
                text = "重试",
                color = if (aura.isDark) aura.bubbleOutText else Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** 搜索历史 + 热门话题：输入框为空时展示，点一下直接搜。 */
@Composable
internal fun SquareSearchSuggestRow(
    history: List<String>,
    hotTags: List<String>,
    dark: Boolean,
    onPick: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (history.isEmpty() && hotTags.isEmpty()) return
    val aura = LocalAuraColors.current
    val textColor = if (dark) MediaText else aura.text
    val subColor = if (dark) MediaSub else aura.sub
    val chipBg = if (dark) MediaCardBg else aura.soft
    Column(modifier = modifier.fillMaxWidth()) {
        if (history.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("搜索历史", color = subColor, fontSize = 11.sp, modifier = Modifier.weight(1f))
                Text(
                    text = "清空",
                    color = subColor,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onClearHistory() }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                history.forEach { word ->
                    Text(
                        text = word,
                        color = textColor,
                        fontSize = 12.sp,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(chipBg)
                            .clickable { onPick(word) }
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        if (hotTags.isNotEmpty()) {
            Text("热门搜索", color = subColor, fontSize = 11.sp)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                hotTags.take(8).forEach { tag ->
                    Text(
                        text = "#$tag",
                        color = textColor,
                        fontSize = 12.sp,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(chipBg)
                            .clickable { onPick(tag) }
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

/** 精选卡片右上角的「...」：查看详情 / 不感兴趣 / 屏蔽作者 / 举报。 */
@Composable
internal fun SquareCardMoreButton(
    onOpen: () -> Unit,
    onFeedback: (String) -> Unit,
    onReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.42f))
                .clickable { menuOpen = true },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.MoreHoriz,
                contentDescription = "更多",
                tint = Color.White,
                modifier = Modifier.size(15.dp)
            )
        }
        ImDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(text = { Text("查看详情") }, onClick = { menuOpen = false; onOpen() })
            DropdownMenuItem(text = { Text("不感兴趣") }, onClick = { menuOpen = false; onFeedback("less") })
            DropdownMenuItem(
                text = { Text("屏蔽作者", color = MediaLikeRed) },
                onClick = { menuOpen = false; onFeedback("hide_author") }
            )
            DropdownMenuItem(
                text = { Text("举报", color = MediaLikeRed) },
                onClick = { menuOpen = false; onReport() }
            )
        }
    }
}

/** 搜索结果里把关键词标出来；关键词为空时原样返回。 */
internal fun highlightQuery(text: String, keyword: String, hitColor: Color): AnnotatedString {
    val target = keyword.trim()
    if (target.isBlank() || text.isBlank()) return AnnotatedString(text)
    val lower = text.lowercase()
    val needle = target.lowercase()
    return buildAnnotatedString {
        var start = 0
        while (true) {
            val index = lower.indexOf(needle, start)
            if (index < 0) {
                append(text.substring(start))
                break
            }
            append(text.substring(start, index))
            withStyle(SpanStyle(color = hitColor, fontWeight = FontWeight.Bold)) {
                append(text.substring(index, index + needle.length))
            }
            start = index + needle.length
        }
    }
}

@Composable
internal fun AuraHotTopicsBanner(
    tags: List<String>,
    onClickTag: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val aura = LocalAuraColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                Icons.Outlined.LocalFireDepartment,
                contentDescription = null,
                tint = aura.coral,
                modifier = Modifier.size(14.dp)
            )
            Text("热议", color = aura.coral, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        tags.take(6).forEach { tag ->
            Text(
                text = "#$tag",
                color = aura.text,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(aura.card)
                    .border(0.5.dp, aura.border, CircleShape)
                    .auraSquish(pressedScale = 0.94f) { onClickTag(tag) }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}

@Composable
internal fun AuraSquareCategoryRow(
    categories: List<String>,
    category: String,
    sortMode: String,
    sortOpen: Boolean,
    onOpenSort: () -> Unit,
    onDismissSort: () -> Unit,
    onSelectSort: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    scope: String,
    schoolBound: Boolean,
    schoolName: String,
    onSelectScope: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** 学校范围条是否内嵌在分类条下方；公共广场是独立页，不再需要这一行。 */
    showScopeRow: Boolean = true
) {
    val aura = LocalAuraColors.current
    val sortOptions = listOf(
        "recommended" to "推荐",
        "latest" to "最新",
        "hot" to "最热"
    )
    val categoryScroll = rememberScrollState()
    val categoriesOverflow = categoryScroll.value < categoryScroll.maxValue
    // 记录每个分类标签在滚动行里的位置，切换分类时把选中项滚进可视区。
    val chipLeft = remember(categories) { FloatArray(categories.size) }
    val chipWidth = remember(categories) { FloatArray(categories.size) }
    LaunchedEffect(category, categories) {
        val index = categories.indexOf(category)
        if (index >= 0 && chipWidth[index] > 0f) {
            val viewport = categoryScroll.viewportSize.toFloat()
            if (viewport > 0f) {
                val target = (chipLeft[index] + chipWidth[index] / 2f - viewport / 2f)
                    .coerceIn(0f, categoryScroll.maxValue.toFloat())
                categoryScroll.animateScrollTo(target.toInt())
            }
        }
    }
    // 胶囊宽度：微圆角矩形，和参考图一致（不是全圆角）。
    val chipShape = RoundedCornerShape(9.dp)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 左侧横向轻分类标签：未选中浅灰底深色字，选中实心深底白字，可横滑。
        Box(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.horizontalScroll(categoryScroll),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                categories.forEach { cat ->
                    val selected = cat == category
                    val selectedAmount by animateFloatAsState(
                        targetValue = if (selected) 1f else 0f,
                        animationSpec = PocketMotion.move(),
                        label = "squareCategorySelected"
                    )
                    val bgColor = lerp(aura.soft, aura.text, selectedAmount)
                    val labelColor = lerp(aura.text, aura.card, selectedAmount)
                    Box(
                        modifier = Modifier
                            .onGloballyPositioned { coordinates ->
                                val index = categories.indexOf(cat)
                                if (index >= 0) {
                                    chipLeft[index] = coordinates.positionInParent().x
                                    chipWidth[index] = coordinates.size.width.toFloat()
                                }
                            }
                            .clip(chipShape)
                            .background(bgColor)
                            .auraSquish(pressedScale = 0.95f) { onSelectCategory(cat) }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cat,
                            color = labelColor,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }
            // 右侧还有分类没露出来时给一层渐隐，提示可以横滑。
            if (categoriesOverflow) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(32.dp)
                        .height(38.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, aura.bg)
                            )
                        )
                )
            }
        }

        // 右侧固定排序切换：不随分类滚走，随时一键切换推荐/最新/最热。
        Box {
            val arrowRotation by animateFloatAsState(
                targetValue = if (sortOpen) 180f else 0f,
                animationSpec = PocketMotion.move(),
                label = "squareSortArrow"
            )
            Row(
                modifier = Modifier
                    .clip(chipShape)
                    .background(aura.soft)
                    .auraSquish(pressedScale = 0.95f, onClick = onOpenSort)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Outlined.SwapVert,
                    contentDescription = null,
                    tint = aura.text,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = sortOptions.firstOrNull { it.first == sortMode }?.second ?: "推荐",
                    color = aura.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Icon(
                    Icons.Outlined.ArrowDropDown,
                    contentDescription = "切换排序",
                    tint = aura.sub,
                    modifier = Modifier
                        .size(15.dp)
                        .graphicsLayer { rotationZ = arrowRotation }
                )
            }
            ImDropdownMenu(expanded = sortOpen, onDismissRequest = onDismissSort) {
                sortOptions.forEach { (key, label) ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = label,
                                color = if (key == sortMode) aura.brandInk else aura.text,
                                fontWeight = if (key == sortMode) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        trailingIcon = {
                            if (key == sortMode) {
                                Icon(
                                    Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = aura.brandInk,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        },
                        onClick = { onSelectSort(key) }
                    )
                }
            }
        }
    }

    // 学校范围：常驻在分类条下方，两个选项一眼可见，不再藏进排序菜单。
    // 这里与上面的分类/排序 Row 是同级节点，调用方的 Column 会把它们上下排列。
    // 本校 / 公共广场：两个独立内容池，公共广场不聚合各校帖子。
    if (showScopeRow) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(aura.soft)
                .padding(2.dp)
        ) {
            listOf("school" to "本校", "public" to "公共广场").forEach { (key, label) ->
                val selected = scope == key
                val enabled = key != "school" || schoolBound
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) aura.card else Color.Transparent)
                        .auraSquish(pressedScale = 0.94f) { onSelectScope(key) }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = when {
                            selected -> aura.brandInk
                            enabled -> aura.sub
                            else -> aura.sub.copy(alpha = 0.45f)
                        },
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = when {
                scope == "public" -> "所有学校可见 · 独立内容池"
                schoolName.isNotBlank() -> "只看 $schoolName"
                else -> "绑定学校后开启本校广场"
            },
            color = aura.sub,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
    }
}

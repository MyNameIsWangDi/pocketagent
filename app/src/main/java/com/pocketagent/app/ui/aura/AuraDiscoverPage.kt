package com.pocketagent.app.ui.aura

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AuraDiscoverPane(
    onOpenDiscoverLabel: (String) -> Unit,
    onOpenOrb: () -> Unit
) {
    val aura = LocalAuraColors.current

    data class BentoHeroFeature(
        val title: String,
        val subtitle: String,
        val icon: AuraIconKey,
        val tint: Color,
        val bg: Color
    )

    val featured = remember(aura) {
        listOf(
            BentoHeroFeature("专注自习室", "番茄钟与同学伴学", AuraIconKey.STUDY, aura.brand, aura.brandSoft),
            BentoHeroFeature("辩论擂台", "观点碰撞与校园话题", AuraIconKey.QUIZ, aura.iris, aura.irisSoft),
            BentoHeroFeature("时光胶囊", "写给未来的一封信", AuraIconKey.BOTTLE, aura.amber, aura.amber.copy(alpha = 0.14f)),
            BentoHeroFeature("连载专栏", "追更校园里的故事", AuraIconKey.DISCOVER, aura.cyan, aura.cyan.copy(alpha = 0.14f)),
            BentoHeroFeature("看一看", "同校与同城的新鲜事", AuraIconKey.CITYWALK, aura.coral, aura.coral.copy(alpha = 0.14f)),
            // 临时预览入口：头像展开成封面的资料页（确认替换哪个页面后删掉这一项）
            BentoHeroFeature("资料页演示", "头像展开成封面的资料页", AuraIconKey.PROFILE, aura.brand, aura.brandSoft)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Bento Card（顶栏已明确处于「发现」分区，不再重复绘制第二层发现大标题）
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF4F46E5), Color(0xFF6D5DFB), Color(0xFF00B87C))
                    )
                )
                .auraSquish(pressedScale = 0.97f) { onOpenDiscoverLabel("每日情报早报") }
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "AI 每日情报早报",
                        color = Color.White,
                        fontSize = AuraType.label,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .auraSquish { onOpenOrb() }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("唤起星核 ›", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "今日校园高价值动态",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "汇总广场热议话题、闲置上新与附近自习室动态，帮你一眼看全。",
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White)
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text("阅读今日早报 →", color = Color(0xFF111418), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        // 2×2 对称玩法网格（前 4 项）
        featured.take(4).chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { card ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 112.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(aura.card)
                            .border(0.5.dp, aura.border, RoundedCornerShape(18.dp))
                            .auraSquish { onOpenDiscoverLabel(card.title) }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(card.bg),
                            contentAlignment = Alignment.Center
                        ) {
                            AuraIcon(key = card.icon, tint = card.tint, duotone = true, size = 20.dp)
                        }
                        Spacer(Modifier.height(10.dp))
                        Column {
                            Text(
                                text = card.title,
                                color = aura.text,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = card.subtitle,
                                color = aura.sub,
                                fontSize = AuraType.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 第 5 项及以后改为精致全宽横条，彻底消除单卡孤立失衡感
        featured.drop(4).forEach { card ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(aura.card)
                    .border(0.5.dp, aura.border, RoundedCornerShape(18.dp))
                    .auraSquish { onOpenDiscoverLabel(card.title) }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(card.bg),
                    contentAlignment = Alignment.Center
                ) {
                    AuraIcon(key = card.icon, tint = card.tint, duotone = true, size = 20.dp)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = card.title,
                        color = aura.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = card.subtitle,
                        color = aura.sub,
                        fontSize = AuraType.label
                    )
                }
                Text("›", color = aura.sub, fontSize = 20.sp)
            }
        }

    }
}

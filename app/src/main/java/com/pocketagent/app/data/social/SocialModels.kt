package com.pocketagent.app.data.social

import kotlinx.serialization.Serializable

/** 用户资料，云端 social_users 的一条记录去掉敏感字段后的投影。 */
@Serializable
data class SocialProfile(
    val uid: String = "",
    val nickName: String = "",
    val avatarSeed: Int = 0,
    val signature: String = "",
    val createdAt: Long = 0,
    val account: String = ""
) {
    val avatarText: String get() = nickName.take(1).ifBlank { "?" }
}

/** 会话：单聊由双方 uid 决定 id（幂等），群聊是 g_ 前缀。 */
@Serializable
data class SocialConversation(
    val id: String = "",
    val type: String = "single",
    val name: String = "",
    val avatarSeed: Int = 0,
    val avatarText: String = "",
    val peerUid: String = "",
    val peerOnline: Boolean = false,
    val signature: String = "",
    val unread: Int = 0,
    val pinned: Boolean = false,
    val muted: Boolean = false,
    val lastText: String = "",
    val lastAt: Long = 0,
    val memberCount: Int = 2,
    val peerReadAt: Long = 0
) {
    val isGroup: Boolean get() = type == "group"
}

/** 消息：kind = text / image / voice / transfer / system。 */
@Serializable
data class SocialMessage(
    val id: String = "",
    val convId: String = "",
    val fromUid: String = "",
    val fromMe: Boolean = false,
    val kind: String = "text",
    val text: String = "",
    val imageLabel: String = "",
    val imageUrl: String = "",
    val voiceSeconds: Int = 0,
    val amount: String = "",
    val senderName: String = "",
    val senderSeed: Int = 0,
    val createdAt: Long = 0,
    val recalled: Boolean = false,
    val read: Boolean = false
)

@Serializable
data class SocialFriend(
    val profile: SocialProfile = SocialProfile(),
    val since: Long = 0
)

@Serializable
data class SocialFriendRequest(
    val id: String = "",
    val note: String = "",
    val createdAt: Long = 0,
    val profile: SocialProfile = SocialProfile()
)

@Serializable
data class SocialSearchUser(
    val profile: SocialProfile = SocialProfile(),
    val friend: Boolean = false
)

@Serializable
data class SocialPost(
    val id: String = "",
    val text: String = "",
    val images: List<String> = emptyList(),
    val createdAt: Long = 0,
    val author: SocialProfile = SocialProfile(),
    val likeCount: Int = 0,
    val commentCount: Int = 0,
    val liked: Boolean = false,
    val mine: Boolean = false
)

/** 附近的人：只包含主动共享过位置的用户，距离在客户端按经纬度算。 */
@Serializable
data class SocialNearbyUser(
    val uid: String = "",
    val nickName: String = "",
    val avatarSeed: Int = 0,
    val signature: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val locAt: Long = 0
)

@Serializable
data class SocialComment(
    val id: String = "",
    val text: String = "",
    val createdAt: Long = 0,
    val author: SocialProfile = SocialProfile()
)

// ---------------------------------------------------------------- 校园食堂

/** 菜品价格展示：整数元不带小数，非整数保留两位。 */
private fun canteenPriceText(cents: Long): String {
    if (cents % 100L == 0L) return "¥${cents / 100}"
    return "¥" + String.format("%.2f", cents / 100.0)
}

/** 食堂（餐厅）：学校 → 食堂 → 楼层 → 菜品。 */
@Serializable
data class SocialCanteen(
    val id: String = "",
    val schoolId: String = "",
    val name: String = "",
    val location: String = "",
    val cover: String = "",
    val floors: Int = 1,
    val createdAt: Long = 0L,
    val dishCount: Int = 0,
    val ratingAvg: Double = 0.0,
    val ratingCount: Int = 0
) {
    val ratingText: String get() = if (ratingCount <= 0) "暂无评分" else "%.1f".format(ratingAvg)
    val floorText: String get() = if (floors <= 1) "单层" else "$floors 层"
    val summary: String get() = listOfNotNull(
        floorText,
        "$dishCount 道菜".takeIf { dishCount > 0 },
        "均分 $ratingText".takeIf { ratingCount > 0 }
    ).joinToString(" · ")
}

/** 食堂首页聚合：食堂列表 + 本周热门菜。 */
@Serializable
data class SocialCanteenHome(
    val canteens: List<SocialCanteen> = emptyList(),
    val hotDishes: List<SocialDish> = emptyList(),
    val needSchool: Boolean = false,
    val schoolName: String = ""
)

/** 菜品（一道饭）。评分聚合来自用户点评。 */
@Serializable
data class SocialDish(
    val id: String = "",
    val canteenId: String = "",
    val canteenName: String = "",
    val name: String = "",
    val floor: Int = 1,
    val stall: String = "",
    val priceCents: Long = 0L,
    val priceAt: Long = 0L,
    val tags: List<String> = emptyList(),
    val images: List<String> = emptyList(),
    val ratingAvg: Double = 0.0,
    val ratingCount: Int = 0,
    val photoCount: Int = 0,
    val weekReviews: Int = 0,
    val createdAt: Long = 0L
) {
    val cover: String get() = images.firstOrNull().orEmpty()
    val priceText: String get() =
        if (priceCents <= 0) "价格待补充" else canteenPriceText(priceCents)
    val ratingText: String get() = if (ratingCount <= 0) "暂无评分" else "%.1f".format(ratingAvg)
    val floorText: String get() = if (floor <= 0) "楼层待补充" else "${floor}F"
    val placeText: String get() = listOfNotNull(
        canteenName.takeIf { it.isNotBlank() },
        floorText,
        stall.takeIf { it.isNotBlank() }
    ).joinToString(" · ")
}

/** 菜品点评：一人一菜一条，可修改。 */
@Serializable
data class SocialDishReview(
    val id: String = "",
    val dishId: String = "",
    val score: Int = 0,
    val text: String = "",
    val images: List<String> = emptyList(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val mine: Boolean = false,
    val author: SocialProfile = SocialProfile()
) {
    val exists: Boolean get() = id.isNotBlank()
}

/** 菜品详情：菜品 + 星级分布 + 点评流 + 我的点评。 */
@Serializable
data class SocialDishDetail(
    val dish: SocialDish = SocialDish(),
    val distribution: Map<String, Int> = emptyMap(),
    val reviews: List<SocialDishReview> = emptyList(),
    val mine: SocialDishReview = SocialDishReview()
) {
    fun countOf(star: Int): Int = distribution[star.toString()] ?: 0
    val totalScored: Int get() = (1..5).sumOf { countOf(it) }
}

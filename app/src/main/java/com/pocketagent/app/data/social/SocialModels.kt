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

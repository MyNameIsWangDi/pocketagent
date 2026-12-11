package com.pocketagent.app.ui.screens.forum

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.tooling.preview.Preview
import com.pocketagent.app.data.social.SocialClub
import com.pocketagent.app.data.social.SocialPost
import com.pocketagent.app.data.social.SocialProfile
import com.pocketagent.app.ui.aura.AuraPorcelainColors
import com.pocketagent.app.ui.aura.LocalAuraColors

private fun previewProfile() = SocialProfile(
    uid = "u_preview",
    nickName = "陈一",
    schoolName = "中原工学院",
    campus = "龙湖校区",
    avatarSeed = 12
)

private fun previewPosts(): List<SocialPost> = listOf(
    SocialPost(
        id = "p1",
        text = "社团招新｜总有一个圈子属于你\n从滑板到辩论，从摄影到骑行，在校园里找到同频的伙伴。",
        category = "活动",
        tags = listOf("#社团招新"),
        createdAt = 1796887000000L,
        author = previewProfile(),
        likeCount = 42,
        commentCount = 8
    ),
    SocialPost(
        id = "p2",
        text = "交换生申请经验分享：从准备到出发\n整理了语言成绩、材料清单和时间线，有问题可以直接在评论区问。",
        category = "学习",
        tags = listOf("#交换生"),
        createdAt = 1796886000000L,
        author = SocialProfile(uid = "u2", nickName = "林小满", avatarSeed = 4, campus = "龙湖校区"),
        likeCount = 96,
        commentCount = 23
    ),
    SocialPost(
        id = "p3",
        text = "图书馆开放时间调整公告\n本周起闭馆时间延后到 22:30。",
        category = "校园动态",
        createdAt = 1796885000000L,
        author = SocialProfile(uid = "u3", nickName = "教务处", avatarSeed = 7)
    )
)

private fun previewClubs(): List<SocialClub> = listOf(
    SocialClub(
        id = "c1",
        name = "校园摄影圈",
        category = "兴趣爱好",
        slogan = "分享光影与故事",
        emoji = "📷",
        memberCount = 32000,
        joined = true,
        convId = "conv_c1"
    ),
    SocialClub(
        id = "c2",
        name = "考研互助圈",
        category = "学术科技",
        slogan = "资料共享与经验交流",
        emoji = "📚",
        memberCount = 18000
    ),
    SocialClub(
        id = "c3",
        name = "美食探店团",
        category = "生活休闲",
        slogan = "校园周边好店推荐",
        emoji = "🍜",
        memberCount = 9860
    ),
    SocialClub(
        id = "c4",
        name = "篮球社",
        category = "兴趣爱好",
        slogan = "一起打球，一起赢",
        emoji = "🏀",
        memberCount = 5600,
        joined = true,
        convId = "conv_c4"
    )
)

@Composable
private fun ForumPreview(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAuraColors provides AuraPorcelainColors) {
        content()
    }
}

@Preview(name = "论坛主页-默认", showBackground = true, widthDp = 375, heightDp = 812)
@Composable
private fun PreviewForumHome() {
    ForumPreview {
        SchoolForumHomePage(
            me = previewProfile(),
            posts = previewPosts(),
            friendUids = setOf("u2"),
            notifyUnread = 3,
            loading = false,
            onBack = {},
            onSearch = {},
            onNotifications = {},
            onOpenPost = {},
            onLike = {},
            onCompose = {},
            onOpenCircles = {},
            onQuickEntry = {},
            onExit = {}
        )
    }
}

@Preview(name = "论坛主页-加载", showBackground = true, widthDp = 375, heightDp = 812)
@Composable
private fun PreviewForumHomeLoading() {
    ForumPreview {
        SchoolForumHomePage(
            me = previewProfile(),
            posts = emptyList(),
            friendUids = emptySet(),
            notifyUnread = 0,
            loading = true,
            stateOverride = ForumContentState.Loading,
            onBack = {},
            onSearch = {},
            onNotifications = {},
            onOpenPost = {},
            onLike = {},
            onCompose = {},
            onOpenCircles = {},
            onQuickEntry = {},
            onExit = {}
        )
    }
}

@Preview(name = "论坛主页-空", showBackground = true, widthDp = 375, heightDp = 812)
@Composable
private fun PreviewForumHomeEmpty() {
    ForumPreview {
        SchoolForumHomePage(
            me = previewProfile(),
            posts = emptyList(),
            friendUids = emptySet(),
            notifyUnread = 0,
            loading = false,
            stateOverride = ForumContentState.Empty,
            onBack = {},
            onSearch = {},
            onNotifications = {},
            onOpenPost = {},
            onLike = {},
            onCompose = {},
            onOpenCircles = {},
            onQuickEntry = {},
            onExit = {}
        )
    }
}

@Preview(name = "论坛主页-错误", showBackground = true, widthDp = 375, heightDp = 812)
@Composable
private fun PreviewForumHomeError() {
    ForumPreview {
        SchoolForumHomePage(
            me = previewProfile(),
            posts = emptyList(),
            friendUids = emptySet(),
            notifyUnread = 0,
            loading = false,
            stateOverride = ForumContentState.Error,
            onBack = {},
            onSearch = {},
            onNotifications = {},
            onOpenPost = {},
            onLike = {},
            onCompose = {},
            onOpenCircles = {},
            onQuickEntry = {},
            onExit = {}
        )
    }
}

@Preview(name = "论坛主页-无权限", showBackground = true, widthDp = 375, heightDp = 812)
@Composable
private fun PreviewForumHomeNoPermission() {
    ForumPreview {
        SchoolForumHomePage(
            me = previewProfile(),
            posts = emptyList(),
            friendUids = emptySet(),
            notifyUnread = 0,
            loading = false,
            stateOverride = ForumContentState.NoPermission,
            onBack = {},
            onSearch = {},
            onNotifications = {},
            onOpenPost = {},
            onLike = {},
            onCompose = {},
            onOpenCircles = {},
            onQuickEntry = {},
            onExit = {}
        )
    }
}

@Preview(name = "圈子广场-默认", showBackground = true, widthDp = 375, heightDp = 812)
@Composable
private fun PreviewCircles() {
    ForumPreview {
        CircleSquarePage(
            clubs = previewClubs(),
            identityVerified = true,
            loading = false,
            onBack = {},
            onSearch = {},
            onCreate = {},
            onOpenClub = {},
            onJoinClub = {},
            onOpenAllClubs = {},
            onNeedIdentity = {},
            onOpenHome = {},
            onCompose = {},
            onExit = {}
        )
    }
}

@Preview(name = "圈子广场-加载", showBackground = true, widthDp = 375, heightDp = 812)
@Composable
private fun PreviewCirclesLoading() {
    ForumPreview {
        CircleSquarePage(
            clubs = emptyList(),
            identityVerified = true,
            loading = true,
            stateOverride = ForumContentState.Loading,
            onBack = {},
            onSearch = {},
            onCreate = {},
            onOpenClub = {},
            onJoinClub = {},
            onOpenAllClubs = {},
            onNeedIdentity = {},
            onOpenHome = {},
            onCompose = {},
            onExit = {}
        )
    }
}

@Preview(name = "圈子广场-空", showBackground = true, widthDp = 375, heightDp = 812)
@Composable
private fun PreviewCirclesEmpty() {
    ForumPreview {
        CircleSquarePage(
            clubs = emptyList(),
            identityVerified = true,
            loading = false,
            stateOverride = ForumContentState.Empty,
            onBack = {},
            onSearch = {},
            onCreate = {},
            onOpenClub = {},
            onJoinClub = {},
            onOpenAllClubs = {},
            onNeedIdentity = {},
            onOpenHome = {},
            onCompose = {},
            onExit = {}
        )
    }
}

@Preview(name = "圈子广场-错误", showBackground = true, widthDp = 375, heightDp = 812)
@Composable
private fun PreviewCirclesError() {
    ForumPreview {
        CircleSquarePage(
            clubs = emptyList(),
            identityVerified = true,
            loading = false,
            stateOverride = ForumContentState.Error,
            onBack = {},
            onSearch = {},
            onCreate = {},
            onOpenClub = {},
            onJoinClub = {},
            onOpenAllClubs = {},
            onNeedIdentity = {},
            onOpenHome = {},
            onCompose = {},
            onExit = {}
        )
    }
}

@Preview(name = "圈子广场-无权限", showBackground = true, widthDp = 375, heightDp = 812)
@Composable
private fun PreviewCirclesNoPermission() {
    ForumPreview {
        CircleSquarePage(
            clubs = emptyList(),
            identityVerified = false,
            loading = false,
            stateOverride = ForumContentState.NoPermission,
            onBack = {},
            onSearch = {},
            onCreate = {},
            onOpenClub = {},
            onJoinClub = {},
            onOpenAllClubs = {},
            onNeedIdentity = {},
            onOpenHome = {},
            onCompose = {},
            onExit = {}
        )
    }
}

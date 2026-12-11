package com.pocketagent.app.ui.screens.forum

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.pocketagent.app.data.social.SocialClub
import com.pocketagent.app.data.social.SocialPost
import com.pocketagent.app.data.social.SocialProfile
import com.pocketagent.app.ui.screens.im.ImRoute
import com.pocketagent.app.ui.screens.im.SocialViewModel

/**
 * 论坛主页的路由壳：把发帖、评论、私聊等回调收在这里，
 * 避免 [com.pocketagent.app.ui.screens.im.MessagesScreen] 的 routeContent 超过 JVM 方法体上限。
 */
@Composable
internal fun SchoolForumRoute(
    me: SocialProfile?,
    posts: List<SocialPost>,
    friendUids: Set<String>,
    notifyUnread: Int,
    loading: Boolean,
    viewModel: SocialViewModel,
    onBack: () -> Unit,
    onOpenRoute: (ImRoute) -> Unit,
    onExit: () -> Unit
) {
    SchoolForumHomePage(
        me = me,
        posts = posts,
        friendUids = friendUids,
        notifyUnread = notifyUnread,
        loading = loading,
        onBack = onBack,
        onSearch = { onOpenRoute(ImRoute.OmniSearch()) },
        onNotifications = { onOpenRoute(ImRoute.Notifications) },
        onOpenPost = { onOpenRoute(ImRoute.PostDetail(it)) },
        onLike = { viewModel.toggleLike(it) },
        onCompose = { onOpenRoute(ImRoute.Composer("发帖", "分享校园里的新鲜事…")) },
        onOpenCircles = { onOpenRoute(ImRoute.CircleSquare) },
        onQuickEntry = { label ->
            when (label) {
                "校园通知" -> onOpenRoute(ImRoute.Notifications)
                "二手市场" -> onOpenRoute(
                    ImRoute.Composer(
                        title = "发布闲置",
                        hint = "描述一下物品、成色和价格…",
                        initialTag = "闲置交易"
                    )
                )
                "失物招领" -> onOpenRoute(
                    ImRoute.Composer(
                        title = "失物招领",
                        hint = "丢了什么 / 捡到了什么…",
                        initialTag = "求助",
                        initialText = "【失物招领】"
                    )
                )
                "校园墙" -> onOpenRoute(
                    ImRoute.Composer(
                        title = "校园墙",
                        hint = "想对全校同学说点什么…",
                        initialTag = "校园动态"
                    )
                )
                "课程表" -> onOpenRoute(ImRoute.Schedule)
                else -> onExit()
            }
        },
        onExit = onExit
    )
}

@Composable
internal fun CircleSquareRoute(
    clubs: List<SocialClub>,
    identityVerified: Boolean,
    loading: Boolean,
    viewModel: SocialViewModel,
    onBack: () -> Unit,
    onOpenRoute: (ImRoute) -> Unit,
    onOpenConversation: (String) -> Unit,
    onExit: () -> Unit
) {
    val openClub: (SocialClub) -> Unit = { club ->
        if (club.joined && club.convId.isNotBlank()) {
            onOpenConversation(club.convId)
        } else {
            viewModel.joinClub(club.id) { convId ->
                if (convId.isNotBlank()) onOpenConversation(convId)
            }
        }
    }
    CircleSquarePage(
        clubs = clubs,
        identityVerified = identityVerified,
        loading = loading,
        onBack = onBack,
        onSearch = { onOpenRoute(ImRoute.OmniSearch()) },
        onCreate = { onOpenRoute(ImRoute.Clubs) },
        onOpenClub = openClub,
        onJoinClub = openClub,
        onOpenAllClubs = { onOpenRoute(ImRoute.Clubs) },
        onOpenGroups = { onOpenRoute(ImRoute.GroupSquare) },
        onNeedIdentity = { onOpenRoute(ImRoute.IdentityVerify) },
        onOpenHome = {
            onBack()
            onOpenRoute(ImRoute.SchoolForum)
        },
        onCompose = { onOpenRoute(ImRoute.Composer("发帖", "分享校园里的新鲜事…")) },
        onExit = onExit
    )
}

/**
 * 跨校小组列表壳：加入成功后优先跳到小组群聊，否则留在列表。
 */
@Composable
internal fun GroupSquareRoute(
    clubs: List<SocialClub>,
    posts: List<SocialPost>,
    loading: Boolean,
    viewModel: SocialViewModel,
    onBack: () -> Unit,
    onOpenRoute: (ImRoute) -> Unit,
    onOpenConversation: (String) -> Unit
) {
    GroupSquarePage(
        clubs = clubs,
        posts = posts,
        loading = loading,
        onBack = onBack,
        onJoinClub = { club ->
            viewModel.joinClub(club.id) { convId ->
                if (convId.isNotBlank()) onOpenConversation(convId)
            }
        },
        onOpenChat = { convId -> if (convId.isNotBlank()) onOpenConversation(convId) },
        onOpenDetail = { club -> onOpenRoute(ImRoute.GroupDetail(club)) },
        onSearch = { onOpenRoute(ImRoute.OmniSearch()) }
    )
}

/**
 * 小组详情壳。
 */
@Composable
internal fun GroupDetailRoute(
    club: SocialClub,
    posts: List<SocialPost>,
    loading: Boolean,
    viewModel: SocialViewModel,
    onBack: () -> Unit,
    onOpenRoute: (ImRoute) -> Unit
) {
    GroupDetailPage(
        club = club,
        posts = posts,
        loading = loading,
        onBack = onBack,
        onOpenPost = { onOpenRoute(ImRoute.PostDetail(it)) },
        onLike = { viewModel.toggleLike(it) },
        onJoin = { viewModel.joinClub(club.id) },
        onSearch = { onOpenRoute(ImRoute.OmniSearch()) },
        onShare = { onOpenRoute(ImRoute.Composer("发帖", "分享给小组同学…")) },
        onCompose = {
            onOpenRoute(
                ImRoute.Composer(
                    title = "发到" + club.name,
                    hint = "说说你的想法…",
                    initialTag = club.name
                )
            )
        }
    )
}

/**
 * 在 [MessagesScreen] 的路由分发之外承接论坛页面。
 *
 * MessagesScreen 的 `when(route)` 已经接近 JVM 单方法 64KB 上限，
 * 新页面必须放在独立方法的 Host 里，避免再次触发 MethodTooLarge。
 */
@Composable
internal fun ForumRouteHost(
    route: ImRoute,
    me: SocialProfile?,
    posts: List<SocialPost>,
    friendUids: Set<String>,
    notifyUnread: Int,
    loading: Boolean,
    clubs: List<SocialClub>,
    viewModel: SocialViewModel,
    onBack: () -> Unit,
    onOpenRoute: (ImRoute) -> Unit,
    onOpenConversation: (String) -> Unit,
    onExit: () -> Unit,
    fallback: @Composable () -> Unit
) {
    when (route) {
        ImRoute.SchoolForum -> SchoolForumRoute(
            me = me,
            posts = posts,
            friendUids = friendUids,
            notifyUnread = notifyUnread,
            loading = loading,
            viewModel = viewModel,
            onBack = onBack,
            onOpenRoute = onOpenRoute,
            onExit = onExit
        )
        ImRoute.CircleSquare -> {
            LaunchedEffect(Unit) { viewModel.loadClubs() }
            CircleSquareRoute(
                clubs = clubs,
                identityVerified = me?.identityVerified == true,
                loading = loading,
                viewModel = viewModel,
                onBack = onBack,
                onOpenRoute = onOpenRoute,
                onOpenConversation = onOpenConversation,
                onExit = onExit
            )
        }
        ImRoute.GroupSquare -> {
            LaunchedEffect(Unit) { viewModel.loadClubs() }
            GroupSquareRoute(
                clubs = clubs,
                posts = posts,
                loading = loading,
                viewModel = viewModel,
                onBack = onBack,
                onOpenRoute = onOpenRoute,
                onOpenConversation = onOpenConversation
            )
        }
        is ImRoute.GroupDetail -> GroupDetailRoute(
            club = route.club,
            posts = posts,
            loading = loading,
            viewModel = viewModel,
            onBack = onBack,
            onOpenRoute = onOpenRoute
        )
        else -> fallback()
    }
}

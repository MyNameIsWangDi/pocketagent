package app

import (
	"context"
	"strings"
)

type requestContext struct {
	App    *App
	Ctx    context.Context
	User   *authenticatedUser
	Body   map[string]any
	Token  string
	Remote string
}

type actionHandler func(*requestContext) (map[string]any, error)

var handlers = map[string]actionHandler{
	"ping": func(c *requestContext) (map[string]any, error) {
		return map[string]any{"now": nowMillis()}, nil
	},

	"auth.register":       (*requestContext).actSignup,
	"auth.signup":         (*requestContext).actSignup,
	"auth.login":          (*requestContext).actLogin,
	"auth.logout":         (*requestContext).actLogout,
	"auth.me":             (*requestContext).actMe,
	"auth.update":         (*requestContext).actUpdateProfile,
	"auth.privacy":        (*requestContext).actPrivacy,
	"auth.changePassword": (*requestContext).actChangePassword,
	"auth.resetPassword":  (*requestContext).actResetPassword,
	"auth.deleteAccount":  (*requestContext).actDeleteAccount,
	"auth.autoReply":      (*requestContext).actAutoReply,

	"ai.post":   (*requestContext).actAiPost,
	"ai.bot":    (*requestContext).actAiBot,
	"ai.config": (*requestContext).actAiConfig,
	"ai.usage":  (*requestContext).actAiUsage,
	"ai.report": (*requestContext).actAiReport,

	"bot.create":             (*requestContext).actBotCreate,
	"bot.list":               (*requestContext).actBotList,
	"bot.catalog":            (*requestContext).actBotCatalog,
	"bot.claim":              (*requestContext).actBotClaim,
	"bot.release":            (*requestContext).actBotRelease,
	"bot.update":             (*requestContext).actBotUpdate,
	"bot.delete":             (*requestContext).actBotDelete,
	"bot.memory.list":        (*requestContext).actBotMemoryList,
	"bot.memory.upsert":      (*requestContext).actBotMemoryUpsert,
	"bot.memory.delete":      (*requestContext).actBotMemoryDelete,
	"bot.companion.open":     (*requestContext).actBotCompanionOpen,
	"bot.proactive.schedule": (*requestContext).actBotProactiveSchedule,
	"bot.proactive.cancel":   (*requestContext).actBotProactiveCancel,
	"bot.proactive.nudge":    (*requestContext).actBotProactiveNudge,
	"bot.world.today":        (*requestContext).actBotWorldToday,
	"bot.world.regenerate":   (*requestContext).actBotWorldRegenerate,

	"user.search":      (*requestContext).actUserSearch,
	"user.location":    (*requestContext).actUserLocation,
	"user.nearby":      (*requestContext).actNearby,
	"user.block":       (*requestContext).actUserBlock,
	"user.unblock":     (*requestContext).actUserUnblock,
	"user.blocks":      (*requestContext).actUserBlocks,
	"user.follow":      (*requestContext).actUserFollow,
	"user.followStats": (*requestContext).actUserFollowStats,

	"invite.info":   (*requestContext).actInviteInfo,
	"invite.redeem": (*requestContext).actInviteRedeem,

	"media.prepare": (*requestContext).actMediaPrepare,
	"media.upload":  (*requestContext).actMediaUpload,
	"media.url":     (*requestContext).actMediaURL,

	"friend.list":        (*requestContext).actFriendList,
	"friend.requests":    (*requestContext).actFriendRequests,
	"friend.request":     (*requestContext).actFriendRequest,
	"friend.accept":      (*requestContext).actFriendAccept,
	"friend.reject":      (*requestContext).actFriendReject,
	"friend.remove":      (*requestContext).actFriendRemove,
	"friend.remark":      (*requestContext).actFriendRemark,
	"friend.permission":  (*requestContext).actFriendPermission,
	"friend.star":        (*requestContext).actFriendStar,
	"friend.mutual":      (*requestContext).actFriendMutual,
	"friend.suggestions": (*requestContext).actFriendSuggestions,

	"chat.list":     (*requestContext).actChatList,
	"chat.open":     (*requestContext).actChatOpen,
	"chat.messages": (*requestContext).actChatMessages,
	"chat.media":    (*requestContext).actChatMedia,
	"chat.search":   (*requestContext).actChatSearch,
	"chat.send":     (*requestContext).actChatSend,
	"chat.read":     (*requestContext).actChatRead,
	"chat.typing":   (*requestContext).actChatTyping,
	"chat.recall":   (*requestContext).actChatRecall,
	"chat.flag":     (*requestContext).actChatFlag,
	"chat.message":  (*requestContext).actChatMessage,
	"sync":          (*requestContext).actSync,

	"chat.pollVote":        (*requestContext).actChatPollVote,
	"chat.chainJoin":       (*requestContext).actChatChainJoin,
	"chat.offerRespond":    (*requestContext).actChatOfferRespond,
	"chat.react":           (*requestContext).actChatReact,
	"chat.billAction":      (*requestContext).actChatBillAction,
	"chat.timeVote":        (*requestContext).actChatTimeVote,
	"chat.burnRead":        (*requestContext).actChatBurnRead,
	"chat.nudge":           (*requestContext).actChatNudge,
	"chat.checklistAction": (*requestContext).actChatChecklistAction,
	"chat.claimPacket":     (*requestContext).actChatClaimPacket,
	"chat.guessWord":       (*requestContext).actChatGuessWord,
	"chat.checkinSign":     (*requestContext).actChatCheckinSign,
	"chat.surveySubmit":    (*requestContext).actChatSurveySubmit,
	"chat.schedule":        (*requestContext).actChatSchedule,
	"chat.scheduledList":   (*requestContext).actChatScheduledList,

	"group.create":       (*requestContext).actGroupCreate,
	"group.add":          (*requestContext).actGroupAdd,
	"group.leave":        (*requestContext).actGroupLeave,
	"group.members":      (*requestContext).actGroupMembers,
	"group.rename":       (*requestContext).actGroupRename,
	"group.announcement": (*requestContext).actGroupAnnouncement,
	"group.pinMessage":   (*requestContext).actGroupPinMessage,
	"group.slowMode":     (*requestContext).actGroupSlowMode,
	"group.essence":      (*requestContext).actGroupEssence,
	"group.kick":         (*requestContext).actGroupKick,
	"group.join":         (*requestContext).actGroupJoin,
	"group.transfer":     (*requestContext).actGroupTransfer,
	"group.dismiss":      (*requestContext).actGroupDismiss,
	"group.visibility":   (*requestContext).actGroupVisibility,
	"group.discover":     (*requestContext).actGroupDiscover,
	"group.butler":       (*requestContext).actGroupButler,

	"omni.search": (*requestContext).actOmniSearch,
	"omni.hot":    (*requestContext).actOmniHot,
	"omni.submit": (*requestContext).actOmniSubmit,

	"radar.list":   (*requestContext).actRadarList,
	"radar.add":    (*requestContext).actRadarAdd,
	"radar.remove": (*requestContext).actRadarRemove,

	"match.find":   (*requestContext).actMatchFind,
	"match.status": (*requestContext).actMatchStatus,
	"match.stats":  (*requestContext).actMatchStats,
	"match.cancel": (*requestContext).actMatchCancel,

	"feed.list":          (*requestContext).actFeedList,
	"feed.detail":        (*requestContext).actFeedDetail,
	"feed.userPosts":     (*requestContext).actFeedUserPosts,
	"feed.publish":       (*requestContext).actFeedPublish,
	"feed.update":        (*requestContext).actFeedUpdate,
	"feed.delete":        (*requestContext).actFeedDelete,
	"feed.productStatus": (*requestContext).actFeedProductStatus,
	"feed.like":          (*requestContext).actFeedLike,
	"feed.favorite":      (*requestContext).actFeedFavorite,
	"feed.favorites":     (*requestContext).actFeedFavorites,
	"feed.liked":         (*requestContext).actFeedLiked,
	"draft.save":         (*requestContext).actDraftSave,
	"draft.list":         (*requestContext).actDraftList,
	"draft.delete":       (*requestContext).actDraftDelete,
	"visit.record":       (*requestContext).actVisitRecord,
	"visit.list":         (*requestContext).actVisitList,
	"feed.comment":       (*requestContext).actFeedComment,
	"feed.comments":      (*requestContext).actFeedComments,
	"feed.commentLike":   (*requestContext).actFeedCommentLike,
	"feed.commentDelete": (*requestContext).actFeedCommentDelete,
	"feed.acceptComment": (*requestContext).actFeedAcceptComment,
	"feed.topics":        (*requestContext).actFeedTopics,
	"feed.topicFollow":   (*requestContext).actFeedTopicFollow,
	"feed.topic":         (*requestContext).actFeedTopic,
	"feed.hot":           (*requestContext).actFeedHot,
	"feed.feedback":      (*requestContext).actFeedFeedback,
	"feed.weekly":        (*requestContext).actFeedWeekly,
	"feed.courseBooks":   (*requestContext).actFeedCourseBooks,
	"feed.signup":        (*requestContext).actFeedSignup,
	"feed.moduleAction":  (*requestContext).actFeedModuleAction,

	"notify.list": (*requestContext).actNotifyList,
	"notify.read": (*requestContext).actNotifyRead,

	"report.submit": (*requestContext).actReportSubmit,
	"report.mine":   (*requestContext).actReportMine,

	"market.list":    (*requestContext).actMarketList,
	"market.detail":  (*requestContext).actMarketDetail,
	"market.publish": (*requestContext).actMarketPublish,
	"market.update":  (*requestContext).actMarketUpdate,
	"market.status":  (*requestContext).actMarketStatus,
	"market.delete":  (*requestContext).actMarketDelete,

	"canteen.list":       (*requestContext).actCanteenList,
	"canteen.detail":     (*requestContext).actCanteenDetail,
	"canteen.create":     (*requestContext).actCanteenCreate,
	"dish.list":          (*requestContext).actDishList,
	"dish.lookup":        (*requestContext).actDishLookup,
	"dish.detail":        (*requestContext).actDishDetail,
	"dish.create":        (*requestContext).actDishCreate,
	"dish.review.submit": (*requestContext).actDishReviewSubmit,
	"dish.review.list":   (*requestContext).actDishReviewList,
	"dish.report":        (*requestContext).actDishReport,

	"school.list":           (*requestContext).actSchoolList,
	"school.bind":           (*requestContext).actSchoolBind,
	"school.unbind":         (*requestContext).actSchoolUnbind,
	"school.verify.send":    (*requestContext).actSchoolVerifySend,
	"school.verify.confirm": (*requestContext).actSchoolVerifyConfirm,
	"school.request":        (*requestContext).actSchoolRequest,
	"identity.status":       (*requestContext).actIdentityStatus,
	"identity.submit":       (*requestContext).actIdentitySubmit,

	"admin.reports":       (*requestContext).actAdminReports,
	"admin.reportResolve": (*requestContext).actAdminReportResolve,
	"admin.posts":         (*requestContext).actAdminPosts,
	"admin.postUpdate":    (*requestContext).actAdminPostUpdate,
	"admin.postFlag":      (*requestContext).actAdminPostFlag,
	"admin.postRemove":    (*requestContext).actAdminPostRemove,
	"admin.stats":         (*requestContext).actAdminStats,
	"admin.schoolRequests":        (*requestContext).actAdminSchoolRequests,
	"admin.schoolRequestResolve":  (*requestContext).actAdminSchoolRequestResolve,
	"admin.schoolVerify":          (*requestContext).actAdminSchoolVerify,
	"admin.identityList":          (*requestContext).actAdminIdentityList,
	"admin.identityResolve":       (*requestContext).actAdminIdentityResolve,

	"feedback.submit": (*requestContext).actFeedbackSubmit,

	"remote.device.register":   (*requestContext).actRemoteDeviceRegister,
	"remote.device.heartbeat":  (*requestContext).actRemoteDeviceHeartbeat,
	"remote.device.list":       (*requestContext).actRemoteDeviceList,
	"remote.device.unregister": (*requestContext).actRemoteDeviceUnregister,
	"remote.pair.create":       (*requestContext).actRemotePairCreate,
	"remote.pair.confirm":      (*requestContext).actRemotePairConfirm,
	"remote.session.list":      (*requestContext).actRemoteSessionList,
	"remote.session.revoke":    (*requestContext).actRemoteSessionRevoke,
	"remote.command.send":      (*requestContext).actRemoteCommandSend,
	"remote.command.poll":      (*requestContext).actRemoteCommandPoll,
	"remote.command.ack":       (*requestContext).actRemoteCommandAck,
	"remote.command.result":    (*requestContext).actRemoteCommandResult,
	"remote.command.wait":      (*requestContext).actRemoteCommandWait,

	"companion.load": (*requestContext).actCompanionLoad,
	"companion.save": (*requestContext).actCompanionSave,
	"companion.shared.get":      (*requestContext).actCompanionSharedGet,
	"companion.contribute":      (*requestContext).actCompanionContribute,
	"companion.profile.update":  (*requestContext).actCompanionProfileUpdate,
	"companion.leaderboard":     (*requestContext).actCompanionLeaderboard,
	"reputation.me":  (*requestContext).actReputationMe,

	"schedule.load":    (*requestContext).actScheduleLoad,
	"schedule.save":    (*requestContext).actScheduleSave,
	"schedule.matches": (*requestContext).actScheduleMatches,

	"bottle.throw":   (*requestContext).actBottleThrow,
	"bottle.pick":    (*requestContext).actBottlePick,
	"bottle.mine":    (*requestContext).actBottleMine,
	"bottle.reply":   (*requestContext).actBottleReply,
	"bottle.unlock":  (*requestContext).actBottleUnlock,
	"bottle.discard": (*requestContext).actBottleDiscard,

	"story.list":    (*requestContext).actStoryList,
	"story.publish": (*requestContext).actStoryPublish,
	"story.react":   (*requestContext).actStoryReact,

	"capsule.list":   (*requestContext).actCapsuleList,
	"capsule.create": (*requestContext).actCapsuleCreate,
	"capsule.open":   (*requestContext).actCapsuleOpen,

	"debate.list":    (*requestContext).actDebateList,
	"debate.create":  (*requestContext).actDebateCreate,
	"debate.vote":    (*requestContext).actDebateVote,
	"debate.comment": (*requestContext).actDebateComment,

	"habit.list":    (*requestContext).actHabitList,
	"habit.create":  (*requestContext).actHabitCreate,
	"habit.checkin": (*requestContext).actHabitCheckin,

	"auction.list":   (*requestContext).actAuctionList,
	"auction.create": (*requestContext).actAuctionCreate,
	"auction.bid":    (*requestContext).actAuctionBid,

	"bounty.list":   (*requestContext).actBountyList,
	"bounty.create": (*requestContext).actBountyCreate,
	"bounty.reply":  (*requestContext).actBountyReply,
	"bounty.accept": (*requestContext).actBountyAccept,

	"club.list":   (*requestContext).actClubList,
	"club.create": (*requestContext).actClubCreate,
	"club.join":   (*requestContext).actClubJoin,

	"memory.list":   (*requestContext).actMemoryList,
	"memory.create": (*requestContext).actMemoryCreate,
	"memory.like":   (*requestContext).actMemoryLike,

	"wish.list":    (*requestContext).actWishList,
	"wish.create":  (*requestContext).actWishCreate,
	"wish.support": (*requestContext).actWishSupport,

	"ask.list":   (*requestContext).actAskList,
	"ask.submit": (*requestContext).actAskSubmit,
	"ask.answer": (*requestContext).actAskAnswer,

	"bookmark.list":   (*requestContext).actBookmarkList,
	"bookmark.add":    (*requestContext).actBookmarkAdd,
	"bookmark.remove": (*requestContext).actBookmarkRemove,

	"buddy.list":   (*requestContext).actBuddyList,
	"buddy.create": (*requestContext).actBuddyCreate,
	"buddy.join":   (*requestContext).actBuddyJoin,

	"mood.list": (*requestContext).actMoodList,
	"mood.log":  (*requestContext).actMoodLog,

	"countdown.list":   (*requestContext).actCountdownList,
	"countdown.save":   (*requestContext).actCountdownSave,
	"countdown.delete": (*requestContext).actCountdownDelete,

	"study.status": (*requestContext).actStudyStatus,
	"study.start":  (*requestContext).actStudyStart,
	"study.finish": (*requestContext).actStudyFinish,

	"pawprint.list":  (*requestContext).actPawprintList,
	"pawprint.visit": (*requestContext).actPawprintVisit,

	"ledger.list":   (*requestContext).actLedgerList,
	"ledger.add":    (*requestContext).actLedgerAdd,
	"ledger.delete": (*requestContext).actLedgerDelete,

	"citywalk.list":   (*requestContext).actCitywalkList,
	"citywalk.create": (*requestContext).actCitywalkCreate,
	"citywalk.like":   (*requestContext).actCitywalkLike,

	"cochain.list":   (*requestContext).actCochainList,
	"cochain.create": (*requestContext).actCochainCreate,
	"cochain.append": (*requestContext).actCochainAppend,

	"column.list":       (*requestContext).actColumnList,
	"column.create":     (*requestContext).actColumnCreate,
	"column.addChapter": (*requestContext).actColumnAddChapter,
	"column.subscribe":  (*requestContext).actColumnSubscribe,
}

func (c *requestContext) dispatch(ctx context.Context, action string) (map[string]any, error) {
	c.Ctx = ctx
	handler, ok := handlers[action]
	if !ok {
		return nil, badRequest("UNKNOWN_ACTION", "未知操作："+strings.TrimSpace(action))
	}
	if c.User != nil {
		if p, err := c.me(); err == nil && p.BannedUntil > nowMillis() {
			msg := p.BanReason
			if msg == "" {
				msg = "账号已被封禁"
			}
			return nil, badRequest("BANNED", msg)
		}
	}
	return handler(c)
}

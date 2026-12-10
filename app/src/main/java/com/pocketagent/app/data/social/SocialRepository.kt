package com.pocketagent.app.data.social

import android.content.Context
import kotlinx.serialization.decodeFromString
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * 社交模块的单一数据源：登录态、会话、好友、广场动态、消息缓存。
 *
 * 界面只读 StateFlow，所有写操作都回服务端；失败时把理由抛给 ViewModel 提示。
 */
class SocialRepository private constructor(context: Context) {

    private val api = SocialApi()
    private val session = SocialSession(context)
    private val notifier = SocialNotifier(context)
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }
    private val lock = Mutex()

    private var token: String? = session.token

    private val _me = MutableStateFlow<SocialProfile?>(null)
    val me: StateFlow<SocialProfile?> = _me.asStateFlow()

    private val _conversations = MutableStateFlow<List<SocialConversation>>(emptyList())
    val conversations: StateFlow<List<SocialConversation>> = _conversations.asStateFlow()

    private val _friends = MutableStateFlow<List<SocialProfile>>(emptyList())
    val friends: StateFlow<List<SocialProfile>> = _friends.asStateFlow()

    private val _requests = MutableStateFlow<List<SocialFriendRequest>>(emptyList())
    val requests: StateFlow<List<SocialFriendRequest>> = _requests.asStateFlow()

    private val _posts = MutableStateFlow<List<SocialPost>>(emptyList())
    val posts: StateFlow<List<SocialPost>> = _posts.asStateFlow()

    private val _unreadTotal = MutableStateFlow(0)
    val unreadTotal: StateFlow<Int> = _unreadTotal.asStateFlow()

    private val _messages = MutableStateFlow<Map<String, List<SocialMessage>>>(emptyMap())
    val messages: StateFlow<Map<String, List<SocialMessage>>> = _messages.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    // ---------------------------------------------------------------- 登录态

    /** 没有有效登录态时为 true：界面显示登录 / 注册页，也不再去打云函数省额度 */
    private val _needLogin = MutableStateFlow(session.token.isNullOrBlank())
    val needLogin: StateFlow<Boolean> = _needLogin.asStateFlow()

    private fun applyAuth(res: JsonObject): SocialProfile {
        val newToken = res["token"]?.jsonPrimitive?.contentOrNull
            ?: throw SocialApi.ApiException("NO_TOKEN", "登录失败，请重试")
        val profile = res["profile"]?.let {
            runCatching { json.decodeFromString<SocialProfile>(it.toString()) }.getOrNull()
        } ?: SocialProfile()

        token = newToken
        session.token = newToken
        session.uid = profile.uid
        session.selfNick = profile.nickName
        _me.value = profile
        _needLogin.value = false
        return profile
    }

    /** 注册：账号 + 密码 + 昵称，注册完直接就登录了 */
    suspend fun signup(account: String, password: String, nickName: String): Result<SocialProfile> =
        runCatching {
            lock.withLock {
                applyAuth(
                    api.call(
                        "auth.signup",
                        null,
                        mapOf(
                            "account" to account.trim(),
                            "password" to password,
                            "nickName" to nickName.trim()
                        )
                    )
                )
            }
        }

    /** 登录：账号 + 密码 */
    suspend fun loginWithPassword(account: String, password: String): Result<SocialProfile> =
        runCatching {
            lock.withLock {
                applyAuth(
                    api.call(
                        "auth.login",
                        null,
                        mapOf("account" to account.trim(), "password" to password)
                    )
                )
            }
        }

    /** 退出登录：清掉本地 token 和缓存，回到登录页 */
    fun logout() {
        session.clear()
        token = null
        _me.value = null
        _conversations.value = emptyList()
        _friends.value = emptyList()
        _requests.value = emptyList()
        _posts.value = emptyList()
        _messages.value = emptyMap()
        _unreadTotal.value = 0
        notifier.clear()
        _needLogin.value = true
    }

    /** 登录态被服务端判失效：不再自动建号，退回登录页 */
    private fun forgetLogin() {
        session.clear()
        token = null
        _me.value = null
        _needLogin.value = true
    }

    suspend fun ensureLogin(): SocialProfile {
        val current = _me.value
        if (current != null) return current
        if (token.isNullOrBlank()) {
            _needLogin.value = true
            throw SocialApi.ApiException("NOT_LOGGED_IN", "请先登录")
        }
        val profile = call("auth.me").objOf<SocialProfile>("profile")
            ?: throw SocialApi.ApiException("NO_PROFILE", "读不到账号信息")
        session.uid = profile.uid
        session.selfNick = profile.nickName
        _me.value = profile
        return profile
    }

    private suspend fun call(
        action: String,
        payload: Map<String, Any?> = emptyMap()
    ): JsonObject {
        val current = token
        if (current.isNullOrBlank()) {
            _needLogin.value = true
            throw SocialApi.ApiException("NOT_LOGGED_IN", "请先登录")
        }
        return try {
            api.call(action, current, payload)
        } catch (e: SocialApi.ApiException) {
            if (e.reason != "BAD_TOKEN") throw e
            // token 失效（被别处登录顶掉 / 服务端清库）时只退回登录页，不自动生成新账号
            forgetLogin()
            throw SocialApi.ApiException("NOT_LOGGED_IN", "登录已过期，请重新登录")
        }
    }

    private inline fun <reified T> JsonObject.listOf(key: String): List<T> {
        val element = this[key] ?: return emptyList()
        return runCatching { json.decodeFromString<List<T>>(element.toString()) }.getOrDefault(emptyList())
    }

    private inline fun <reified T> JsonObject.objOf(key: String): T? {
        val element = this[key] ?: return null
        return runCatching { json.decodeFromString<T>(element.toString()) }.getOrNull()
    }

    private fun ingestConversations(res: JsonObject) {
        val list = res.listOf<SocialConversation>("conversations")
        val sorted = list.sortedWith(
            compareByDescending<SocialConversation> { it.pinned }.thenByDescending { it.lastAt }
        )
        val total = sorted.sumOf { it.unread }
        val previous = _unreadTotal.value
        _conversations.value = sorted
        _unreadTotal.value = total

        if (total > previous && total > 0) {
            val top = sorted.firstOrNull { it.unread > 0 }
            notifier.notifyUnread(
                total,
                top?.let { "${it.name}：${it.lastText}" }.orEmpty()
            )
        } else if (total == 0) {
            notifier.clear()
        }
    }

    // ---------------------------------------------------------------- 初始化 / 轮询

    suspend fun bootstrap(): Result<Unit> = runCatching {
        // 没有登录态就什么都不打，等用户在登录页登录，省额度
        if (token.isNullOrBlank()) {
            _needLogin.value = true
            return@runCatching
        }
        lock.withLock {
            try {
                ensureLogin()
                ingestConversations(call("chat.list"))
                _friends.value = call("friend.list").listOf<SocialFriend>("friends").map { it.profile }
                _requests.value = call("friend.requests").listOf<SocialFriendRequest>("requests")
                _posts.value = call("feed.list").listOf<SocialPost>("posts")
            } catch (e: SocialApi.ApiException) {
                if (e.reason == "NOT_LOGGED_IN") return@withLock
                throw e
            }
        }
    }

    /** 轮询用：只拉会话列表，轻量。 */
    suspend fun refreshConversations(): Result<Unit> = runCatching {
        lock.withLock { ingestConversations(call("chat.list")) }
    }

    /**
     * 一次请求同步全套实时数据：会话列表（含未读）+ 好友申请 + 当前会话的新消息。
     * 客户端轮询只调它，避免「会话列表 8 秒、消息 4 秒、申请不刷新」这种割裂。
     */
    suspend fun sync(convId: String? = null): Result<Unit> = runCatching {
        lock.withLock {
            val payload = HashMap<String, Any?>()
            if (!convId.isNullOrBlank()) {
                payload["convId"] = convId
                val after = _messages.value[convId].orEmpty()
                    .filterNot { it.id.startsWith("local_") }
                    .maxOfOrNull { it.createdAt } ?: 0L
                if (after > 0) payload["after"] = after
            }
            val res = call("sync", payload)
            ingestConversations(res)
            _requests.value = res.listOf<SocialFriendRequest>("requests")
            if (!convId.isNullOrBlank()) {
                val incoming = res.listOf<SocialMessage>("messages")
                if (incoming.isNotEmpty()) {
                    _messages.update { cache ->
                        val merged = (cache[convId].orEmpty() + incoming)
                            .distinctBy { it.id }
                            .sortedBy { it.createdAt }
                        cache + (convId to merged)
                    }
                    notifier.clear()
                }
            }
        }
    }

    suspend fun refreshFriends(): Result<Unit> = runCatching {
        _friends.value = call("friend.list").listOf<SocialFriend>("friends").map { it.profile }
        _requests.value = call("friend.requests").listOf<SocialFriendRequest>("requests")
    }

    suspend fun refreshFeed(): Result<Unit> = runCatching {
        _posts.value = call("feed.list").listOf<SocialPost>("posts")
    }

    // ---------------------------------------------------------------- 消息

    suspend fun loadMessages(convId: String, before: Long = 0L): Result<Boolean> = runCatching {
        val res = call(
            "chat.messages",
            mapOf("convId" to convId, "before" to before, "limit" to 40)
        )
        val incoming = res.listOf<SocialMessage>("messages")
        val hasMore = res["hasMore"]?.jsonPrimitive?.booleanOrNull ?: false
        _messages.update { cache ->
            val merged = (cache[convId].orEmpty() + incoming)
                .distinctBy { it.id }
                .sortedBy { it.createdAt }
            cache + (convId to merged)
        }
        hasMore
    }

    suspend fun sendText(convId: String, text: String): Result<Unit> = runCatching {
        val value = text.trim()
        if (value.isEmpty()) return@runCatching Unit
        val mine = _me.value
        val localId = "local_" + System.currentTimeMillis()
        val local = SocialMessage(
            id = localId,
            convId = convId,
            fromUid = mine?.uid.orEmpty(),
            fromMe = true,
            kind = "text",
            text = value,
            senderName = mine?.nickName.orEmpty(),
            senderSeed = mine?.avatarSeed ?: 0,
            createdAt = System.currentTimeMillis()
        )
        _messages.update { cache -> cache + (convId to (cache[convId].orEmpty() + local)) }

        // 服务端只回 id + createdAt，本地直接替换乐观消息，省掉一次 chat.messages + chat.list 往返。
        val ack: JsonObject = try {
            call("chat.send", mapOf("convId" to convId, "kind" to "text", "text" to value))
        } catch (e: Throwable) {
            _messages.update { cache ->
                cache + (convId to cache[convId].orEmpty().filterNot { it.id == localId })
            }
            throw e
        }
        val serverId = ack["id"]?.jsonPrimitive?.contentOrNull ?: localId
        val serverAt = ack["createdAt"]?.jsonPrimitive?.longOrNull ?: System.currentTimeMillis()

        _messages.update { cache ->
            val list = cache[convId].orEmpty().map {
                if (it.id == localId) it.copy(id = serverId, createdAt = serverAt) else it
            }
            cache + (convId to list)
        }
        _conversations.update { list ->
            list.map {
                if (it.id == convId) it.copy(lastText = value, lastAt = serverAt, unread = 0) else it
            }.sortedByDescending { it.lastAt }
        }
        _unreadTotal.value = _conversations.value.sumOf { it.unread }
        Unit
    }

    /**
     * 公开型 @小助手 的后半段：答案已经在客户端（带工具）算好，
     * 交给服务端以 AI_BOT 身份落成一条真消息，会话双方都能看到。
     */
    suspend fun postAiMessage(convId: String, text: String): Result<String> = runCatching {
        val res = call(
            "ai.post",
            mapOf("convId" to convId, "text" to text.trim())
        )
        val id = res["id"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val answer = res["text"]?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { text.trim() }
        val at = System.currentTimeMillis()
        if (id.isNotBlank()) {
            val bot = SocialMessage(
                id = id,
                convId = convId,
                fromUid = SocialConfig.AI_UID,
                fromMe = false,
                kind = "text",
                text = answer,
                senderName = SocialConfig.AI_NAME,
                senderSeed = 5,
                createdAt = at
            )
            _messages.update { cache ->
                val list = cache[convId].orEmpty()
                if (list.any { it.id == id }) cache else cache + (convId to (list + bot))
            }
            _conversations.update { list ->
                list.map {
                    if (it.id == convId) {
                        it.copy(lastText = "${SocialConfig.AI_NAME}：${answer.take(40)}", lastAt = at)
                    } else it
                }.sortedByDescending { it.lastAt }
            }
        }
        answer
    }

    suspend fun markRead(convId: String): Result<Unit> = runCatching {        call("chat.read", mapOf("convId" to convId))
        _conversations.update { list ->
            list.map { if (it.id == convId) it.copy(unread = 0) else it }
        }
        _unreadTotal.value = _conversations.value.sumOf { it.unread }
        notifier.clear()
    }

    suspend fun recall(convId: String, messageId: String): Result<Unit> = runCatching {
        call("chat.recall", mapOf("convId" to convId, "messageId" to messageId))
        loadMessages(convId)
        refreshConversations()
        Unit
    }

    suspend fun toggleFlag(convId: String, flag: String): Result<Unit> = runCatching {
        val res = call("chat.flag", mapOf("convId" to convId, "flag" to flag))
        val value = res["value"]?.jsonPrimitive?.booleanOrNull ?: false
        _conversations.update { list ->
            list.map {
                if (it.id != convId) it
                else if (flag == "pinned") it.copy(pinned = value) else it.copy(muted = value)
            }.sortedWith(
                compareByDescending<SocialConversation> { it.pinned }.thenByDescending { it.lastAt }
            )
        }
    }

    suspend fun openSingle(peerUid: String): Result<String> = runCatching {
        val res = call("chat.open", mapOf("peerUid" to peerUid))
        val convId = res["convId"]?.jsonPrimitive?.contentOrNull
            ?: throw SocialApi.ApiException("NO_CONV", "打开会话失败")
        refreshConversations()
        convId
    }

    // ---------------------------------------------------------------- 好友

    suspend fun searchUsers(keyword: String): Result<List<SocialSearchUser>> = runCatching {
        call("user.search", mapOf("keyword" to keyword.trim())).listOf<SocialSearchUser>("users")
    }

    suspend fun requestFriend(toUid: String, note: String = ""): Result<Unit> = runCatching {
        call("friend.request", mapOf("toUid" to toUid, "note" to note))
        refreshFriends()
        Unit
    }

    suspend fun acceptRequest(requestId: String): Result<String> = runCatching {
        val res = call("friend.accept", mapOf("requestId" to requestId))
        refreshFriends()
        refreshConversations()
        res["convId"]?.jsonPrimitive?.contentOrNull.orEmpty()
    }

    suspend fun rejectRequest(requestId: String): Result<Unit> = runCatching {
        call("friend.reject", mapOf("requestId" to requestId))
        refreshFriends()
        Unit
    }

    suspend fun removeFriend(uid: String): Result<Unit> = runCatching {
        call("friend.remove", mapOf("uid" to uid))
        refreshFriends()
        refreshConversations()
        Unit
    }

    // ---------------------------------------------------------------- 群聊

    suspend fun createGroup(name: String, memberUids: List<String>): Result<String> = runCatching {
        val res = call(
            "group.create",
            mapOf("name" to name.trim(), "memberUids" to memberUids)
        )
        val convId = res["convId"]?.jsonPrimitive?.contentOrNull
            ?: throw SocialApi.ApiException("NO_CONV", "建群失败")
        refreshConversations()
        convId
    }

    suspend fun addGroupMembers(convId: String, memberUids: List<String>): Result<Unit> = runCatching {
        call("group.add", mapOf("convId" to convId, "memberUids" to memberUids))
        loadMessages(convId)
        refreshConversations()
        Unit
    }

    suspend fun leaveGroup(convId: String): Result<Unit> = runCatching {
        call("group.leave", mapOf("convId" to convId))
        refreshConversations()
        Unit
    }

    suspend fun groupMembers(convId: String): Result<List<SocialProfile>> = runCatching {
        call("group.members", mapOf("convId" to convId)).listOf<SocialProfile>("members")
    }

    // ---------------------------------------------------------------- 广场

    suspend fun publishPost(text: String): Result<Unit> = runCatching {
        call("feed.publish", mapOf("text" to text.trim()))
        refreshFeed()
        Unit
    }

    suspend fun toggleLike(post: SocialPost): Result<Unit> = runCatching {
        val res = call("feed.like", mapOf("postId" to post.id))
        val liked = res["liked"]?.jsonPrimitive?.booleanOrNull ?: !post.liked
        _posts.update { list ->
            list.map { item ->
                if (item.id != post.id) item
                else item.copy(
                    liked = liked,
                    likeCount = (item.likeCount + if (liked) 1 else -1).coerceAtLeast(0)
                )
            }
        }
    }

    suspend fun comment(postId: String, text: String): Result<Unit> = runCatching {
        call("feed.comment", mapOf("postId" to postId, "text" to text.trim()))
        _posts.update { list ->
            list.map { if (it.id == postId) it.copy(commentCount = it.commentCount + 1) else it }
        }
    }

    suspend fun comments(postId: String): Result<List<SocialComment>> = runCatching {
        call("feed.comments", mapOf("postId" to postId)).listOf<SocialComment>("comments")
    }

    suspend fun deletePost(postId: String): Result<Unit> = runCatching {
        call("feed.delete", mapOf("postId" to postId))
        _posts.update { list -> list.filterNot { it.id == postId } }
    }

    // ---------------------------------------------------------------- 语音

    /**
     * 发一条语音：先 base64 传到云函数换 fileId，再以 kind=voice 落消息。
     * 本地先插一条乐观消息，界面上听得见「自己刚说的那句」立刻出现。
     */
    suspend fun sendVoice(
        convId: String,
        audio: ByteArray,
        seconds: Int,
        ext: String = "m4a"
    ): Result<Unit> = runCatching {
        if (audio.isEmpty()) return@runCatching Unit
        val mine = _me.value
        val localId = "local_" + System.currentTimeMillis()
        val local = SocialMessage(
            id = localId,
            convId = convId,
            fromUid = mine?.uid.orEmpty(),
            fromMe = true,
            kind = "voice",
            voiceSeconds = seconds,
            senderName = mine?.nickName.orEmpty(),
            senderSeed = mine?.avatarSeed ?: 0,
            createdAt = System.currentTimeMillis()
        )
        _messages.update { cache -> cache + (convId to (cache[convId].orEmpty() + local)) }

        val payload = android.util.Base64.encodeToString(audio, android.util.Base64.NO_WRAP)
        try {
            val up = call("media.upload", mapOf("data" to payload, "ext" to ext))
            val fileId = up["fileId"]?.jsonPrimitive?.contentOrNull
                ?: throw SocialApi.ApiException("UPLOAD_FAILED", "语音上传失败")

            val ack = call(
                "chat.send",
                mapOf(
                    "convId" to convId,
                    "kind" to "voice",
                    "text" to "",
                    "voiceSeconds" to seconds,
                    "imageUrl" to fileId
                )
            )
            val serverId = ack["id"]?.jsonPrimitive?.contentOrNull ?: localId
            val serverAt = ack["createdAt"]?.jsonPrimitive?.longOrNull ?: System.currentTimeMillis()

            _messages.update { cache ->
                val list = cache[convId].orEmpty().map {
                    if (it.id == localId) {
                        it.copy(id = serverId, createdAt = serverAt, imageUrl = fileId)
                    } else it
                }
                cache + (convId to list)
            }
            _conversations.update { list ->
                list.map {
                    if (it.id == convId) {
                        it.copy(lastText = "[语音] ${seconds}″", lastAt = serverAt, unread = 0)
                    } else it
                }.sortedByDescending { it.lastAt }
            }
            _unreadTotal.value = _conversations.value.sumOf { it.unread }
            Unit
        } catch (e: Throwable) {
            _messages.update { cache ->
                cache + (convId to cache[convId].orEmpty().filterNot { it.id == localId })
            }
            throw e
        }
    }

    /** 播放前把 fileId 换成临时地址（同一 fileId 会缓存一小时，避免反复换）。 */
    private val mediaUrlCache = mutableMapOf<String, Pair<String, Long>>()

    suspend fun mediaUrl(fileId: String): Result<String> = runCatching {
        if (fileId.isBlank()) throw SocialApi.ApiException("NO_MEDIA", "这条语音没有文件")
        if (!fileId.startsWith("cloud://")) return@runCatching fileId
        val cached = mediaUrlCache[fileId]
        if (cached != null && System.currentTimeMillis() - cached.second < 50 * 60_000L) {
            return@runCatching cached.first
        }
        val res = call("media.url", mapOf("fileId" to fileId))
        val url = res["url"]?.jsonPrimitive?.contentOrNull
            ?: throw SocialApi.ApiException("NO_URL", "取播放地址失败")
        mediaUrlCache[fileId] = url to System.currentTimeMillis()
        url
    }

    // ---------------------------------------------------------------- 附近

    suspend fun shareLocation(lat: Double, lng: Double): Result<Unit> = runCatching {
        call("user.location", mapOf("lat" to lat, "lng" to lng))
        Unit
    }

    suspend fun nearby(limit: Int = 30): Result<List<SocialNearbyUser>> = runCatching {
        call("user.nearby", mapOf("limit" to limit)).listOf<SocialNearbyUser>("users")
    }

    // ---------------------------------------------------------------- 资料

    suspend fun updateProfile(
        nickName: String,
        avatarSeed: Int,
        signature: String
    ): Result<SocialProfile> = runCatching {
        val res = call(
            "auth.update",
            mapOf(
                "nickName" to nickName.trim(),
                "avatarSeed" to avatarSeed,
                "signature" to signature.trim()
            )
        )
        val profile = res.objOf<SocialProfile>("profile")
            ?: throw SocialApi.ApiException("NO_PROFILE", "保存失败")
        _me.value = profile
        session.selfNick = profile.nickName
        profile
    }

    fun clearNotifier() = notifier.clear()

// ---------------------------------------------------------------- 校园食堂

    suspend fun canteenHome(keyword: String = ""): Result<SocialCanteenHome> = runCatching {
        json.decodeFromString<SocialCanteenHome>(
            call("canteen.list", mapOf("keyword" to keyword.trim())).toString()
        )
    }

    suspend fun canteenDetail(
        canteenId: String,
        floor: Int = 0,
        sort: String = ""
    ): Result<Pair<SocialCanteen, List<SocialDish>>> = runCatching {
        val res = call(
            "canteen.detail",
            mapOf("canteenId" to canteenId, "floor" to floor, "sort" to sort)
        )
        val canteen = res.objOf<SocialCanteen>("canteen")
            ?: throw SocialApi.ApiException("NO_CANTEEN", "食堂不存在或已下架")
        canteen to res.listOf<SocialDish>("dishes")
    }

    suspend fun createCanteen(
        name: String,
        floors: Int,
        location: String = ""
    ): Result<SocialCanteen> = runCatching {
        val res = call(
            "canteen.create",
            mapOf("name" to name.trim(), "floors" to floors, "location" to location.trim())
        )
        res.objOf<SocialCanteen>("canteen")
            ?: throw SocialApi.ApiException("NO_CANTEEN", "食堂创建失败")
    }

    suspend fun dishList(
        canteenId: String = "",
        floor: Int = 0,
        sort: String = "",
        keyword: String = "",
        limit: Int = 40
    ): Result<List<SocialDish>> = runCatching {
        call(
            "dish.list",
            mapOf(
                "canteenId" to canteenId,
                "floor" to floor,
                "sort" to sort,
                "keyword" to keyword.trim(),
                "limit" to limit
            )
        ).listOf<SocialDish>("dishes")
    }

    /** 加菜时的实时查重：返回可能重复的已有菜品。 */
    suspend fun dishLookup(canteenId: String, name: String): Result<List<SocialDish>> = runCatching {
        call("dish.lookup", mapOf("canteenId" to canteenId, "name" to name.trim()))
            .listOf<SocialDish>("matches")
    }

    suspend fun dishDetail(dishId: String): Result<SocialDishDetail> = runCatching {
        json.decodeFromString<SocialDishDetail>(
            call("dish.detail", mapOf("dishId" to dishId)).toString()
        )
    }

    suspend fun createDish(
        canteenId: String,
        name: String,
        floor: Int,
        priceCents: Long,
        stall: String = "",
        tags: List<String> = emptyList(),
        images: List<String> = emptyList()
    ): Result<Pair<Boolean, SocialDish>> = runCatching {
        val res = call(
            "dish.create",
            mapOf(
                "canteenId" to canteenId,
                "name" to name.trim(),
                "floor" to floor,
                "priceCents" to priceCents,
                "stall" to stall.trim(),
                "tags" to tags,
                "images" to images
            )
        )
        val created = res["created"]?.jsonPrimitive?.booleanOrNull ?: true
        val dish = res.objOf<SocialDish>("dish")
            ?: throw SocialApi.ApiException("NO_DISH", "菜品创建失败")
        created to dish
    }

    suspend fun submitDishReview(
        dishId: String,
        score: Int,
        text: String = "",
        images: List<String> = emptyList()
    ): Result<SocialDish> = runCatching {
        val res = call(
            "dish.review.submit",
            mapOf("dishId" to dishId, "score" to score, "text" to text.trim(), "images" to images)
        )
        res.objOf<SocialDish>("dish")
            ?: throw SocialApi.ApiException("NO_DISH", "点评失败")
    }

    suspend fun dishReviews(dishId: String, before: Long = 0L, limit: Int = 20): Result<List<SocialDishReview>> =
        runCatching {
            call(
                "dish.review.list",
                mapOf("dishId" to dishId, "before" to before, "limit" to limit)
            ).listOf<SocialDishReview>("reviews")
        }

    suspend fun reportDish(dishId: String, reason: String): Result<Unit> = runCatching {
        call("dish.report", mapOf("dishId" to dishId, "reason" to reason))
        Unit
    }

    companion object {
        @Volatile
        private var instance: SocialRepository? = null

        fun get(context: Context): SocialRepository {
            return instance ?: synchronized(this) {
                instance ?: SocialRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
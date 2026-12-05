package com.pocketagent.app.ui.screens.im

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pocketagent.app.PocketAgentApp
import com.pocketagent.app.agent.SocialChatAgent
import com.pocketagent.app.data.model.ApiProfile
import com.pocketagent.app.data.model.DefaultApiConfig
import com.pocketagent.app.data.social.SocialApi
import com.pocketagent.app.data.social.SocialConfig
import com.pocketagent.app.data.social.SocialComment
import com.pocketagent.app.data.social.SocialConversation
import com.pocketagent.app.data.social.SocialFriendRequest
import com.pocketagent.app.data.social.SocialMessage
import com.pocketagent.app.data.social.SocialNearbyUser
import com.pocketagent.app.data.social.SocialPost
import com.pocketagent.app.data.social.SocialProfile
import com.pocketagent.app.data.social.SocialRepository
import com.pocketagent.app.data.social.SocialSearchUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 社交模块的 ViewModel：把 [SocialRepository] 的 StateFlow 交给界面，
 * 同时负责轮询（会话未读 / 当前会话新消息）与统一的错误提示。
 */
class SocialViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = SocialRepository.get(app)

    val me: StateFlow<SocialProfile?> = repo.me
    val conversations: StateFlow<List<SocialConversation>> = repo.conversations
    val friends: StateFlow<List<SocialProfile>> = repo.friends
    val requests: StateFlow<List<SocialFriendRequest>> = repo.requests
    val posts: StateFlow<List<SocialPost>> = repo.posts
    val unreadTotal: StateFlow<Int> = repo.unreadTotal
    val messages: StateFlow<Map<String, List<SocialMessage>>> = repo.messages
    val needLogin: StateFlow<Boolean> = repo.needLogin

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    /** 登录 / 注册按钮的转圈状态 */
    private val _authBusy = MutableStateFlow(false)
    val authBusy: StateFlow<Boolean> = _authBusy.asStateFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    private var activeConvId: String? = null

    /** 最近一次「有人真的在操作」的时间：发消息、进会话、切页、收到新消息都会刷新。 */
    @Volatile
    private var lastActivityAt = System.currentTimeMillis()

    /** 界面是否在前台，后台就不要再打云函数了。 */
    @Volatile
    private var foreground = true

    init {
        viewModelScope.launch {
            repo.bootstrap().onFailure { report(it) }
            _loading.value = false

            // 轮询只打一个 sync 接口：会话/未读、好友申请、当前会话新消息一次带回。
            // 频率按「有没有人真的在用」自适应，活跃时够快，闲着时不烧额度。
            var tick = 0
            while (isActive) {
                delay(nextInterval())
                if (!foreground) continue
                // 没登录（在登录页）就不打任何接口
                if (repo.needLogin.value) continue
                tick++
                val active = activeConvId
                val before = repo.messages.value[active].orEmpty().size
                repo.sync(active)
                if (active != null && repo.messages.value[active].orEmpty().size > before) {
                    lastActivityAt = System.currentTimeMillis()
                }
                // 通讯录、广场这类不常变的数据低频补一次
                if (tick % 24 == 0) repo.refreshFriends()
                if (active == null && tick % 12 == 0) repo.refreshFeed()
            }
        }
    }

    private fun nextInterval(): Long {
        if (!foreground) return 30_000L
        val idle = System.currentTimeMillis() - lastActivityAt
        val inChat = activeConvId != null
        return when {
            idle < 30_000 -> if (inChat) 3_000L else 6_000L      // 说话这会儿：3 秒一封
            idle < 180_000 -> if (inChat) 6_000L else 15_000L    // 挂着：放慢
            else -> if (inChat) 10_000L else 30_000L             // 没人动：最省
        }
    }

    /** 界面切到前台 / 后台。后台不再轮询，回前台立刻补一次。 */
    fun setForeground(value: Boolean) {
        foreground = value
        if (value) {
            lastActivityAt = System.currentTimeMillis()
            syncNow()
        }
    }

    /** 界面被切回前台、切 Tab 时立刻同步一次，不用等下一个轮询周期。 */
    fun syncNow() {
        lastActivityAt = System.currentTimeMillis()
        viewModelScope.launch { repo.sync(activeConvId) }
    }

    // ---------------------------------------------------------------- 登录 / 注册

    fun signup(account: String, password: String, nickName: String, onDone: (String?) -> Unit = {}) {
        if (_authBusy.value) return
        _authBusy.value = true
        viewModelScope.launch {
            val result = repo.signup(account, password, nickName)
            if (result.isSuccess) startAfterAuth()
            _authBusy.value = false
            onDone(result.exceptionOrNull()?.message)
        }
    }

    fun login(account: String, password: String, onDone: (String?) -> Unit = {}) {
        if (_authBusy.value) return
        _authBusy.value = true
        viewModelScope.launch {
            val result = repo.loginWithPassword(account, password)
            if (result.isSuccess) startAfterAuth()
            _authBusy.value = false
            onDone(result.exceptionOrNull()?.message)
        }
    }

    fun logout() {
        activeConvId = null
        repo.logout()
        _loading.value = false
    }

    private suspend fun startAfterAuth() {
        lastActivityAt = System.currentTimeMillis()
        repo.bootstrap()
        _loading.value = false
    }

    // ---------------------------------------------------------------- 会话

    fun enterConversation(convId: String) {
        activeConvId = convId
        lastActivityAt = System.currentTimeMillis()
        viewModelScope.launch {
            repo.loadMessages(convId).onFailure { report(it) }
            repo.markRead(convId)
            repo.sync(convId)
        }
    }

    fun leaveConversation() {
        activeConvId = null
    }

    fun loadOlder(convId: String, before: Long) {
        viewModelScope.launch { repo.loadMessages(convId, before).onFailure { report(it) } }
    }

    /** 发文本；带了 aiPrompt 就先把自己的话落库，再叫小助手接着回（保证上下文里有这句）。 */
    fun sendText(convId: String, text: String, aiPrompt: String? = null) {
        lastActivityAt = System.currentTimeMillis()
        viewModelScope.launch {
            repo.sendText(convId, text).onFailure { report(it) }
            if (aiPrompt != null) askAi(convId, aiPrompt)
        }
    }

    fun sendVoice(convId: String, audio: ByteArray, seconds: Int, ext: String = "m4a") {
        viewModelScope.launch { repo.sendVoice(convId, audio, seconds, ext).onFailure { report(it) } }
    }

    // ---------------------------------------------------------------- AI 小助手

    /** 正在跑 AI 的会话 → 当前动作文案（「正在联网搜索…」），用来显示气泡里的进度 */
    private val _aiThinking = MutableStateFlow<Map<String, String>>(emptyMap())
    val aiThinking: StateFlow<Map<String, String>> = _aiThinking.asStateFlow()

    /**
     * 公开型 @小助手：本机用主对话同一套工具跑一轮（搜索/网页/算数/文件/小程序/MCP），
     * 再把答案交给服务端以「小助手」账号落库，会话双方都能看到。
     */
    fun askAi(convId: String, prompt: String) {
        if (_aiThinking.value.containsKey(convId)) return
        lastActivityAt = System.currentTimeMillis()
        _aiThinking.value = _aiThinking.value + (convId to "正在想…")
        viewModelScope.launch {
            try {
                val app = getApplication<Application>() as? PocketAgentApp
                val stored = app?.repository?.getDefaultProfile()
                // 没配过就用内置的默认模型，保证 @小助手 开箱能用
                val profile = ApiProfile(
                    name = stored?.name ?: DefaultApiConfig.NAME,
                    baseUrl = stored?.baseUrl?.takeIf { it.isNotBlank() } ?: DefaultApiConfig.BASE_URL,
                    apiKey = stored?.apiKey?.takeIf { it.isNotBlank() } ?: DefaultApiConfig.API_KEY,
                    model = stored?.model?.takeIf { it.isNotBlank() } ?: DefaultApiConfig.MODEL,
                    temperature = stored?.temperature ?: 0.7f,
                    maxTokens = 1024,
                    supportsToolCalling = stored?.supportsToolCalling ?: true
                )
                if (profile.apiKey.isBlank()) {
                    _toast.value = "先在「设置 - 模型」里配好 API Key，小助手才能说话"
                    return@launch
                }
                if (app == null) {
                    _toast.value = "AI 没启动成功，稍后再试"
                    return@launch
                }

                // 带上前面的聊天记录当上下文（跳过我自己的 @ 召唤句和机器人自己的旧回答）
                val history = repo.messages.value[convId].orEmpty()
                    .filter { it.kind == "text" && !it.recalled && it.text.isNotBlank() }
                    .filterNot { it.fromUid == SocialConfig.AI_UID }
                    .takeLast(12)
                    .map { (if (it.fromMe) "我" else it.senderName.ifBlank { "对方" }) to it.text }

                val agent = SocialChatAgent(
                    profile = profile,
                    tools = app.toolRegistry,
                    client = app.openAiClient
                )
                val reply = withContext(Dispatchers.IO) {
                    agent.run(prompt = prompt, history = history) { status ->
                        _aiThinking.value = _aiThinking.value + (convId to status)
                    }
                }
                repo.postAiMessage(convId, reply.text).onFailure { report(it) }
            } catch (e: Throwable) {
                report(e)
            } finally {
                _aiThinking.value = _aiThinking.value - convId
            }
        }
    }

    fun voiceUrl(fileId: String, onUrl: (String) -> Unit, onFail: () -> Unit) {
        viewModelScope.launch {
            repo.mediaUrl(fileId)
                .onSuccess(onUrl)
                .onFailure {
                    report(it)
                    onFail()
                }
        }
    }

    // ---------------------------------------------------------------- 附近

    fun shareLocation(lat: Double, lng: Double, onDone: () -> Unit) {
        viewModelScope.launch {
            repo.shareLocation(lat, lng)
                .onSuccess { onDone() }
                .onFailure { report(it) }
        }
    }

    fun nearby(onResult: (List<SocialNearbyUser>) -> Unit) {
        viewModelScope.launch {
            repo.nearby()
                .onSuccess(onResult)
                .onFailure {
                    report(it)
                    onResult(emptyList())
                }
        }
    }

    fun recall(convId: String, messageId: String) {
        viewModelScope.launch {
            repo.recall(convId, messageId).onFailure { report(it) }
        }
    }

    fun toggleFlag(convId: String, flag: String) {
        viewModelScope.launch { repo.toggleFlag(convId, flag).onFailure { report(it) } }
    }

    fun openChatWith(peerUid: String, onOpened: (String) -> Unit) {
        viewModelScope.launch {
            repo.openSingle(peerUid)
                .onSuccess(onOpened)
                .onFailure { report(it) }
        }
    }

    // ---------------------------------------------------------------- 好友

    fun searchUsers(keyword: String, onResult: (List<SocialSearchUser>) -> Unit) {
        viewModelScope.launch {
            repo.searchUsers(keyword)
                .onSuccess(onResult)
                .onFailure {
                    report(it)
                    onResult(emptyList())
                }
        }
    }

    fun requestFriend(uid: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            repo.requestFriend(uid)
                .onSuccess { onDone("好友申请已发送") }
                .onFailure { report(it) }
        }
    }

    fun acceptRequest(requestId: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            repo.acceptRequest(requestId)
                .onSuccess { onDone("已添加为好友") }
                .onFailure { report(it) }
        }
    }

    fun rejectRequest(requestId: String) {
        viewModelScope.launch { repo.rejectRequest(requestId).onFailure { report(it) } }
    }

    fun removeFriend(uid: String) {
        viewModelScope.launch { repo.removeFriend(uid).onFailure { report(it) } }
    }

    // ---------------------------------------------------------------- 群聊

    fun createGroup(name: String, memberUids: List<String>, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            repo.createGroup(name, memberUids)
                .onSuccess(onCreated)
                .onFailure { report(it) }
        }
    }

    fun addGroupMembers(convId: String, memberUids: List<String>) {
        viewModelScope.launch { repo.addGroupMembers(convId, memberUids).onFailure { report(it) } }
    }

    fun leaveGroup(convId: String, onLeft: () -> Unit) {
        viewModelScope.launch {
            repo.leaveGroup(convId)
                .onSuccess { onLeft() }
                .onFailure { report(it) }
        }
    }

    fun groupMembers(convId: String, onResult: (List<SocialProfile>) -> Unit) {
        viewModelScope.launch {
            repo.groupMembers(convId)
                .onSuccess(onResult)
                .onFailure { report(it) }
        }
    }

    // ---------------------------------------------------------------- 广场

    fun refreshFeed() {
        viewModelScope.launch { repo.refreshFeed().onFailure { report(it) } }
    }

    fun publishPost(text: String, onDone: () -> Unit) {
        viewModelScope.launch {
            repo.publishPost(text)
                .onSuccess { onDone() }
                .onFailure { report(it) }
        }
    }

    fun toggleLike(post: SocialPost) {
        viewModelScope.launch { repo.toggleLike(post).onFailure { report(it) } }
    }

    fun comment(postId: String, text: String, onDone: () -> Unit) {
        viewModelScope.launch {
            repo.comment(postId, text)
                .onSuccess { onDone() }
                .onFailure { report(it) }
        }
    }

    fun loadComments(postId: String, onResult: (List<SocialComment>) -> Unit) {
        viewModelScope.launch {
            repo.comments(postId)
                .onSuccess(onResult)
                .onFailure {
                    report(it)
                    onResult(emptyList())
                }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch { repo.deletePost(postId).onFailure { report(it) } }
    }

    // ---------------------------------------------------------------- 资料

    fun updateProfile(nickName: String, seed: Int, signature: String, onDone: () -> Unit) {
        viewModelScope.launch {
            repo.updateProfile(nickName, seed, signature)
                .onSuccess { onDone() }
                .onFailure { report(it) }
        }
    }

    fun refreshAll() {
        viewModelScope.launch { repo.bootstrap().onFailure { report(it) } }
    }

    fun consumeToast() {
        _toast.value = null
    }

    private fun report(error: Throwable) {
        _toast.value = when (error) {
            is SocialApi.ApiException -> error.message
            else -> "网络异常，请稍后重试"
        }
    }
}

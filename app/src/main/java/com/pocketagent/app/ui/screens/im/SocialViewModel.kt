package com.pocketagent.app.ui.screens.im

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pocketagent.app.data.social.SocialApi
import com.pocketagent.app.data.social.SocialComment
import com.pocketagent.app.data.social.SocialConversation
import com.pocketagent.app.data.social.SocialFriendRequest
import com.pocketagent.app.data.social.SocialMessage
import com.pocketagent.app.data.social.SocialPost
import com.pocketagent.app.data.social.SocialProfile
import com.pocketagent.app.data.social.SocialRepository
import com.pocketagent.app.data.social.SocialSearchUser
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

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

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    private var activeConvId: String? = null

    init {
        viewModelScope.launch {
            repo.bootstrap().onFailure { report(it) }
            _loading.value = false

            // 云开发按调用次数计资源点，这里刻意把轮询拉稀：
            // 聊天页 6 秒拉一次消息、60 秒补一次会话列表；不在聊天页时 48 秒才拉一次列表。
            var tick = 0
            while (isActive) {
                delay(6_000)
                tick++
                val active = activeConvId
                if (active != null) {
                    repo.loadMessages(active)
                    if (tick % 10 == 0) repo.refreshConversations()
                } else if (tick % 8 == 0) {
                    repo.refreshConversations()
                }
            }
        }
    }

    // ---------------------------------------------------------------- 会话

    fun enterConversation(convId: String) {
        activeConvId = convId
        viewModelScope.launch {
            repo.loadMessages(convId).onFailure { report(it) }
            repo.markRead(convId)
        }
    }

    fun leaveConversation() {
        activeConvId = null
    }

    fun loadOlder(convId: String, before: Long) {
        viewModelScope.launch { repo.loadMessages(convId, before).onFailure { report(it) } }
    }

    fun sendText(convId: String, text: String) {
        viewModelScope.launch { repo.sendText(convId, text).onFailure { report(it) } }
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

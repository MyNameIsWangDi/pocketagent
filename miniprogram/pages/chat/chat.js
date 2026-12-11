const api = require('../../utils/api')
const { chatTime } = require('../../utils/format')

const POLL_MS = 3500
const RECALL_WINDOW = 2 * 60 * 60 * 1000

// 长按消息弹出的快捷表情
const REACT_EMOJIS = ['❤️', '👍', '😂', '😮', '😢', '🎉', '🔥', '👏']

function buildReactions(map, myUid) {
  const out = []
  const raw = map || {}
  Object.keys(raw).forEach(emoji => {
    const uids = raw[emoji] || []
    if (!uids.length) return
    out.push({
      emoji: emoji,
      count: uids.length,
      mine: !!(myUid && uids.indexOf(myUid) >= 0)
    })
  })
  return out.slice(0, 6)
}

function reactionKey(map) {
  const raw = map || {}
  return Object.keys(raw)
    .filter(k => (raw[k] || []).length)
    .sort()
    .map(k => k + ':' + (raw[k] || []).length)
    .join('|')
}

const EMOJIS = [
  '😀', '😄', '😁', '😆', '😅', '🤣', '😊', '😇', '🙂', '🙃',
  '😉', '😌', '😍', '🥰', '😘', '😗', '😙', '😚', '😋', '😛',
  '😜', '🤪', '😝', '🤗', '🤭', '🤫', '🤔', '🤐', '🤨', '😐',
  '😑', '😶', '😏', '😒', '🙄', '😬', '😮‍💨', '🤥', '😴', '😪',
  '😔', '😕', '🙁', '😣', '😖', '😫', '😩', '🥺', '😢', '😭',
  '😤', '😠', '😡', '🤬', '😱', '😨', '😰', '😥', '😓', '🤗',
  '👍', '👎', '👏', '🙏', '💪', '🤝', '✌️', '🤞', '👌', '🤙',
  '❤️', '🧡', '💛', '💚', '💙', '💜', '🤍', '💔', '💯', '🔥',
  '🎉', '🎊', '✨', '🌙', '☀️', '🌊', '🍚', '🍜', '🍗', '🧋',
  '🐳', '🐱', '🐶', '🌱', '🍀', '🚀', '📚', '💤', '✅', '❓'
]

function splitMentions(text) {
  const segs = []
  const raw = String(text || '')
  const re = /@[^\s@]+/g
  let last = 0
  let m
  while ((m = re.exec(raw)) !== null) {
    if (m.index > last) segs.push({ t: raw.slice(last, m.index), at: false })
    segs.push({ t: m[0], at: true })
    last = m.index + m[0].length
  }
  if (last < raw.length) segs.push({ t: raw.slice(last), at: false })
  return segs
}

function formatSize(bytes) {
  const n = Number(bytes) || 0
  if (!n) return ''
  if (n < 1024) return n + ' B'
  if (n < 1024 * 1024) return (n / 1024).toFixed(1) + ' KB'
  return (n / 1024 / 1024).toFixed(1) + ' MB'
}

function extOf(name) {
  const parts = String(name || '').split('.')
  if (parts.length < 2) return 'FILE'
  return parts.pop().slice(0, 4).toUpperCase()
}

Page({
  data: {
    convId: '',
    title: '',
    type: 'single',
    messages: [],
    draft: '',
    reply: null,
    hasMore: false,
    anchor: '',
    emojis: EMOJIS,
    showEmoji: false,
    pickingMention: false,
    members: [],
    mentions: [],
    voiceMode: false,
    recording: false,
    recordSeconds: 0,
    playingId: '',
    pinned: null,
    isOwner: false,
    reactFor: '',
    reactEmojis: REACT_EMOJIS
  },

  onLoad(query) {
    const title = decodeURIComponent(query.name || '聊天')
    wx.setNavigationBarTitle({ title: title })
    this.setData({ convId: query.id || '', title: title, type: query.type || 'single' })
    this.mediaCache = {}
    if (!api.ensureLogin() || !query.id) return
    this.loadLatest()
    this.loadConvMeta()
    this.startPolling()
  },

  loadConvMeta() {
    const me = api.cachedProfile() || {}
    api.request('chat.list')
      .then(res => {
        const conv = (res.conversations || []).find(c => c.id === this.data.convId)
        if (!conv) return
        this.setData({
          pinned: conv.pinnedMessage || null,
          isOwner: !!(conv.owner && conv.owner === me.uid) && conv.type === 'group'
        })
      })
      .catch(() => {})
  },

  openPinned() {
    const pinned = this.data.pinned
    if (!pinned) return
    const exists = this.data.messages.some(m => m.id === pinned.id)
    if (exists) {
      this.setData({ anchor: 'm' + pinned.id })
      return
    }
    wx.showModal({
      title: pinned.senderName || '置顶消息',
      content: pinned.text || '（这条消息已不在当前会话里）',
      showCancel: false,
      confirmText: '知道了'
    })
  },

  unpin() {
    wx.showModal({
      title: '取消置顶',
      content: '把这条消息从群置顶里去掉？',
      success: r => {
        if (!r.confirm) return
        api.request('group.pinMessage', { convId: this.data.convId, messageId: '' })
          .then(() => {
            this.setData({ pinned: null })
            wx.showToast({ title: '已取消', icon: 'none' })
          })
          .catch(api.toastError)
      }
    })
  },

  openGroup() {
    wx.navigateTo({ url: '/pages/group/group?id=' + this.data.convId })
  },

  goSearch() {
    wx.navigateTo({
      url: '/pages/chatsearch/chatsearch?convId=' + this.data.convId +
        '&name=' + encodeURIComponent(this.data.title)
    })
  },

  // 聊天图片/视频是私密媒体，直链会 403，必须用 media.url 换带签名的临时地址。
  resolveImages(list) {
    const todo = (list || []).filter(m =>
      (m.kind === 'image' || m.kind === 'video') && m.imageUrl && !m.mediaResolved
    )
    todo.slice(0, 20).forEach(m => {
      const raw = m.imageUrl
      const cached = this.mediaCache[raw]
      if (cached) {
        this.patchMedia(m.id, cached)
        return
      }
      api.request('media.url', { fileId: raw })
        .then(res => {
          const url = (res && res.url) || raw
          this.mediaCache[raw] = url
          this.patchMedia(m.id, url)
        })
        .catch(() => this.patchMedia(m.id, raw))
    })
  },

  patchMedia(id, url) {
    const index = this.data.messages.findIndex(m => m.id === id)
    if (index < 0) return
    this.setData({
      ['messages[' + index + '].imageUrl']: url,
      ['messages[' + index + '].mediaResolved']: true
    })
  },

  onShow() {
    if (this.data.convId) this.markRead()
  },

  onUnload() {
    this.stopPolling()
    this.stopAudio()
    if (this.timerRecord) clearInterval(this.timerRecord)
  },

  onHide() {
    this.stopPolling()
  },

  loadLatest() {
    api.request('chat.messages', { convId: this.data.convId, limit: 30 })
      .then(res => {
        const list = (res.messages || []).map(m => this.decorate(m))
        this.setData({ messages: list, hasMore: !!res.hasMore })
        this.resolveImages(list)
        this.scrollToBottom()
        this.markRead()
      })
      .catch(api.toastError)
  },

  loadMore() {
    const list = this.data.messages
    if (!list.length) return
    api.request('chat.messages', {
      convId: this.data.convId,
      before: list[0].createdAt,
      limit: 30
    })
      .then(res => {
        const older = (res.messages || []).map(m => this.decorate(m))
        this.setData({ messages: older.concat(list), hasMore: !!res.hasMore })
        this.resolveImages(older)
      })
      .catch(api.toastError)
  },

  decorate(m) {
    if (!this.myUid) this.myUid = (api.cachedProfile() || {}).uid || ''
    const recalled = !!m.recalled
    const text = recalled
      ? (m.fromMe ? '你撤回了一条消息' : '对方撤回了一条消息')
      : (m.text || '')
    const segs = recalled ? [] : splitMentions(m.text)
    const voiceSeconds = Math.max(1, m.voiceSeconds || 1)
    const raw = m.reactions || {}
    return Object.assign({}, m, {
      timeText: chatTime(m.createdAt),
      text: text,
      segs: segs,
      recalled: recalled,
      showName: !m.fromMe,
      canRecall: !!m.fromMe && !recalled && Date.now() - m.createdAt < RECALL_WINDOW,
      voiceSeconds: voiceSeconds,
      voiceWidth: Math.min(360, 150 + voiceSeconds * 14),
      sizeText: formatSize(m.fileSize),
      extLabel: extOf(m.text),
      reactions: recalled ? [] : buildReactions(raw, this.myUid),
      reactionKey: reactionKey(raw)
    })
  },

  startPolling() {
    this.stopPolling()
    this.timer = setInterval(() => this.poll(), POLL_MS)
  },

  stopPolling() {
    if (this.timer) {
      clearInterval(this.timer)
      this.timer = null
    }
  },

  poll() {
    const list = this.data.messages
    const after = list.length ? list[list.length - 1].createdAt - 1 : 0
    if (!after) return
    api.request('chat.messages', { convId: this.data.convId, after: after, limit: 50 })
      .then(res => {
        const incoming = (res.messages || []).map(m => this.decorate(m))
        if (!incoming.length) return
        const known = {}
        list.forEach(m => { known[m.id] = true })
        const fresh = incoming.filter(m => !known[m.id])
        // 服务端把撤回消息也当成一条记录，本地已存在的要就地更新（撤回状态、表情回应）
        const patch = {}
        const next = list.map((m, i) => {
          const updated = incoming.find(x => x.id === m.id)
          if (!updated) return m
          const changed = updated.recalled !== m.recalled ||
            updated.reactionKey !== m.reactionKey
          if (!changed) return m
          patch['messages[' + i + ']'] = updated
          return updated
        })
        if (Object.keys(patch).length) this.setData(patch)
        if (!fresh.length) return
        const merged = next.concat(fresh)
        this.setData({ messages: merged })
        this.resolveImages(fresh)
        this.scrollToBottom()
        this.markRead()
      })
      .catch(() => {})
  },

  scrollToBottom() {
    this.setData({ anchor: '' }, () => {
      this.setData({ anchor: 'bottom' })
    })
  },

  markRead() {
    api.request('chat.read', { convId: this.data.convId }).catch(() => {})
  },

  onDraft(e) {
    this.setData({ draft: e.detail.value })
  },

  send() {
    const text = (this.data.draft || '').trim()
    if (!text) return
    const payload = { convId: this.data.convId, kind: 'text', text: text }
    if (this.data.reply) payload.replyToId = this.data.reply.id
    if (this.data.mentions.length) payload.mentions = this.data.mentions
    this.setData({ draft: '', reply: null, mentions: [], showEmoji: false, pickingMention: false })
    api.request('chat.send', payload)
      .then(() => this.poll())
      .catch(err => {
        api.toastError(err)
        this.setData({ draft: text })
      })
  },

  onLongPress(e) {
    const index = Number(e.currentTarget.dataset.index)
    const msg = this.data.messages[index]
    if (!msg || msg.recalled) return
    const actions = []
    if (msg.kind === 'text') actions.push({ label: '复制', act: 'copy' })
    actions.push({ label: '回复', act: 'reply' })
    actions.push({ label: '表情回应', act: 'react' })
    if (this.data.isOwner) {
      const isPinned = this.data.pinned && this.data.pinned.id === msg.id
      actions.push({ label: isPinned ? '取消置顶' : '置顶该消息', act: 'pin' })
      actions.push({ label: '加入群精华', act: 'essence' })
    }
    if (msg.canRecall) actions.push({ label: '撤回', act: 'recall' })

    wx.showActionSheet({
      itemList: actions.map(a => a.label),
      success: r => {
        const act = (actions[r.tapIndex] || {}).act
        if (act === 'copy') {
          wx.setClipboardData({ data: msg.text || '' })
          return
        }
        if (act === 'reply') {
          this.setData({
            reply: {
              id: msg.id,
              name: msg.fromMe ? '我' : (msg.senderName || '对方'),
              text: msg.kind === 'image' ? '[图片]'
                : msg.kind === 'video' ? '[视频]'
                : msg.kind === 'voice' ? '[语音]'
                : msg.kind === 'file' ? '[' + (msg.text || '文件') + ']'
                : (msg.text || '')
            }
          })
          return
        }
        if (act === 'pin') this.togglePin(msg)
        if (act === 'essence') this.addEssence(msg)
        if (act === 'recall') this.confirmRecall(msg)
        if (act === 'react') this.setData({ reactFor: msg.id })
      }
    })
  },

  closeReaction() {
    this.setData({ reactFor: '' })
  },

  // 点已有表情 = 再点一次取消，点快捷表情 = 加上
  toggleReaction(e) {
    const { id, emoji } = e.currentTarget.dataset
    if (!id || !emoji) return
    this.sendReaction(id, emoji)
  },

  pickReaction(e) {
    const emoji = e.currentTarget.dataset.emoji
    const id = this.data.reactFor
    if (!id || !emoji) return
    this.setData({ reactFor: '' })
    this.sendReaction(id, emoji)
  },

  sendReaction(messageId, emoji) {
    api.request('chat.react', {
      convId: this.data.convId,
      messageId: messageId,
      emoji: emoji
    })
      .then(res => this.applyReactions(messageId, res.reactions))
      .catch(api.toastError)
  },

  applyReactions(messageId, map) {
    const index = this.data.messages.findIndex(m => m.id === messageId)
    if (index < 0) return
    this.setData({
      ['messages[' + index + '].reactions']: buildReactions(map, this.myUid),
      ['messages[' + index + '].reactionKey']: reactionKey(map)
    })
  },

  togglePin(msg) {
    const isPinned = this.data.pinned && this.data.pinned.id === msg.id
    api.request('group.pinMessage', {
      convId: this.data.convId,
      messageId: isPinned ? '' : msg.id
    })
      .then(res => {
        this.setData({ pinned: res.pinnedMessage || null })
        wx.showToast({ title: isPinned ? '已取消置顶' : '已置顶', icon: 'none' })
      })
      .catch(api.toastError)
  },

  addEssence(msg) {
    api.request('group.essence', {
      convId: this.data.convId,
      op: 'add',
      messageId: msg.id
    })
      .then(() => wx.showToast({ title: '已加入群精华', icon: 'none' }))
      .catch(api.toastError)
  },

  confirmRecall(msg) {
    wx.showModal({
      title: '撤回这条消息？',
      content: '撤回后双方都看不到内容',
      confirmText: '撤回',
      confirmColor: '#F25C54',
      success: r => {
        if (!r.confirm) return
        api.request('chat.recall', { convId: this.data.convId, messageId: msg.id })
          .then(() => {
            const index = this.data.messages.findIndex(m => m.id === msg.id)
            if (index >= 0) {
              const patched = this.decorate(Object.assign({}, this.data.messages[index], {
                recalled: true,
                text: '',
                replyTo: null
              }))
              this.setData({ ['messages[' + index + ']']: patched })
            }
            wx.showToast({ title: '已撤回', icon: 'none' })
          })
          .catch(api.toastError)
      }
    })
  },

  cancelReply() {
    this.setData({ reply: null })
  },

  toggleEmoji() {
    const open = !this.data.showEmoji
    this.setData({ showEmoji: open, pickingMention: false })
  },

  pickEmoji(e) {
    const emoji = e.currentTarget.dataset.emoji
    this.setData({ draft: (this.data.draft || '') + emoji })
  },

  delDraft() {
    const draft = this.data.draft || ''
    this.setData({ draft: draft.slice(0, -1) })
  },

  toggleMention() {
    if (this.data.type !== 'group') return
    const open = !this.data.pickingMention
    this.setData({ pickingMention: open, showEmoji: false })
    if (open && !this.data.members.length) this.loadMembers()
  },

  loadMembers() {
    api.request('group.members', { convId: this.data.convId })
      .then(res => {
        const list = (res.members || [])
          .filter(m => m && m.uid && !m.isBot)
          .slice(0, 60)
          .map(m => ({
            uid: m.uid,
            name: m.remark || m.nickName || '同学',
            initial: String(m.remark || m.nickName || '同').slice(0, 1)
          }))
        this.setData({ members: list })
      })
      .catch(api.toastError)
  },

  pickMention(e) {
    const uid = e.currentTarget.dataset.uid
    const name = e.currentTarget.dataset.name
    const mentions = this.data.mentions.slice()
    if (mentions.indexOf(uid) < 0) mentions.push(uid)
    this.setData({
      draft: (this.data.draft || '') + '@' + name + ' ',
      mentions: mentions,
      pickingMention: false
    })
  },

  sendImage() {
    wx.chooseMedia({
      count: 1,
      mediaType: ['image'],
      sizeType: ['compressed'],
      success: res => {
        const path = res.tempFiles[0].tempFilePath
        wx.showLoading({ title: '发送中' })
        api.uploadFile(path, 'image', 'image/jpeg')
          .then(fileId => {
            const payload = { convId: this.data.convId, kind: 'image', imageUrl: fileId }
            if (this.data.reply) payload.replyToId = this.data.reply.id
            return api.request('chat.send', payload)
          })
          .then(() => {
            wx.hideLoading()
            this.setData({ reply: null })
            this.poll()
          })
          .catch(err => {
            wx.hideLoading()
            api.toastError(err)
          })
      }
    })
  },

  openMediaMenu() {
    wx.showActionSheet({
      itemList: ['相册选图', '拍视频/选视频', '发文件'],
      success: r => {
        if (r.tapIndex === 0) this.sendImage()
        else if (r.tapIndex === 1) this.sendVideo()
        else if (r.tapIndex === 2) this.pickFile()
      }
    })
  },

  sendVideo() {
    wx.chooseMedia({
      count: 1,
      mediaType: ['video'],
      sourceType: ['album', 'camera'],
      maxDuration: 60,
      camera: 'back',
      success: res => {
        const file = res.tempFiles[0] || {}
        const size = file.size || 0
        if (size > 80 * 1024 * 1024) {
          wx.showToast({ title: '视频请控制在 80MB 内', icon: 'none' })
          return
        }
        const seconds = Math.max(1, Math.round(file.duration || 0))
        wx.showLoading({ title: '发送中' })
        api.uploadFile(file.tempFilePath, 'video', 'video/mp4', 'mp4')
          .then(fileId => {
            const payload = {
              convId: this.data.convId,
              kind: 'video',
              imageUrl: fileId,
              mime: 'video/mp4',
              fileSize: size,
              voiceSeconds: seconds
            }
            if (this.data.reply) payload.replyToId = this.data.reply.id
            return api.request('chat.send', payload)
          })
          .then(() => {
            wx.hideLoading()
            this.setData({ reply: null })
            this.poll()
          })
          .catch(err => {
            wx.hideLoading()
            api.toastError(err)
          })
      }
    })
  },

  pickFile() {
    wx.chooseMessageFile({
      count: 1,
      type: 'file',
      success: res => {
        const file = res.tempFiles[0]
        const name = file.name || '文件'
        const ext = (name.split('.').pop() || 'bin').toLowerCase()
        wx.showLoading({ title: '上传中' })
        api.uploadFile(file.path, 'file', file.type || 'application/octet-stream', ext)
          .then(fileId => {
            const payload = {
              convId: this.data.convId,
              kind: 'file',
              imageUrl: fileId,
              text: name,
              mime: file.type || 'application/octet-stream',
              fileSize: file.size || 0
            }
            if (this.data.reply) payload.replyToId = this.data.reply.id
            return api.request('chat.send', payload)
          })
          .then(() => {
            wx.hideLoading()
            this.setData({ reply: null })
            this.poll()
          })
          .catch(err => {
            wx.hideLoading()
            api.toastError(err)
          })
      }
    })
  },

  toggleVoice() {
    this.setData({ voiceMode: !this.data.voiceMode, showEmoji: false, pickingMention: false })
  },

  ensureRecorder() {
    if (this.recorder) return this.recorder
    const rm = wx.getRecorderManager()
    rm.onStart(() => {
      this.setData({ recording: true, recordSeconds: 0 })
      this.timerRecord = setInterval(() => {
        this.setData({ recordSeconds: this.data.recordSeconds + 1 })
        if (this.data.recordSeconds >= 60) this.stopRecord()
      }, 1000)
    })
    rm.onStop(res => {
      if (this.timerRecord) {
        clearInterval(this.timerRecord)
        this.timerRecord = null
      }
      const seconds = Math.max(1, Math.round((res.duration || 0) / 1000))
      const cancelled = this.cancelRecord
      this.cancelRecord = false
      this.setData({ recording: false, recordSeconds: 0 })
      if (cancelled) return
      if ((res.duration || 0) < 1000) {
        wx.showToast({ title: '说话时间太短', icon: 'none' })
        return
      }
      wx.showLoading({ title: '发送中' })
      api.uploadFile(res.tempFilePath, 'audio', 'audio/mp3', 'mp3')
        .then(fileId => {
          const payload = {
            convId: this.data.convId,
            kind: 'voice',
            imageUrl: fileId,
            voiceSeconds: seconds,
            mime: 'audio/mp3'
          }
          if (this.data.reply) payload.replyToId = this.data.reply.id
          return api.request('chat.send', payload)
        })
        .then(() => {
          wx.hideLoading()
          this.setData({ reply: null })
          this.poll()
        })
        .catch(err => {
          wx.hideLoading()
          api.toastError(err)
        })
    })
    rm.onError(() => {
      if (this.timerRecord) {
        clearInterval(this.timerRecord)
        this.timerRecord = null
      }
      this.setData({ recording: false, recordSeconds: 0 })
      wx.showToast({ title: '录音失败，检查麦克风权限', icon: 'none' })
    })
    this.recorder = rm
    return rm
  },

  startRecord() {
    if (this.data.recording) return
    this.cancelRecord = false
    this.ensureRecorder().start({
      duration: 60000,
      format: 'mp3',
      sampleRate: 16000,
      numberOfChannels: 1,
      encodeBitRate: 48000
    })
  },

  stopRecord() {
    if (!this.data.recording) return
    this.ensureRecorder().stop()
  },

  cancelRecordTap() {
    this.cancelRecord = true
    this.stopRecord()
    wx.showToast({ title: '已取消', icon: 'none' })
  },

  stopAudio() {
    if (this.audio) {
      try {
        this.audio.stop()
      } catch (e) {}
    }
    if (this.data.playingId) this.setData({ playingId: '' })
  },

  playVoice(e) {
    const { id, url } = e.currentTarget.dataset
    if (this.data.playingId === id) {
      this.stopAudio()
      return
    }
    this.stopAudio()
    this.resolveMedia(url)
      .then(real => {
        if (!this.audio) {
          this.audio = wx.createInnerAudioContext()
          this.audio.onEnded(() => this.setData({ playingId: '' }))
          this.audio.onError(() => this.setData({ playingId: '' }))
        }
        this.audio.src = real
        this.audio.play()
        this.setData({ playingId: id })
      })
      .catch(api.toastError)
  },

  resolveMedia(fileId) {
    const cached = this.mediaCache[fileId]
    if (cached) return Promise.resolve(cached)
    return api.request('media.url', { fileId: fileId }).then(res => {
      const url = (res && res.url) || fileId
      this.mediaCache[fileId] = url
      return url
    })
  },

  openFile(e) {
    const { url, name } = e.currentTarget.dataset
    if (!url) return
    wx.showLoading({ title: '准备文件' })
    this.resolveMedia(url)
      .then(real => new Promise((resolve, reject) => {
        wx.downloadFile({
          url: real,
          success(r) {
            if (r.statusCode === 200) resolve(r.tempFilePath)
            else reject(new Error('下载失败(' + r.statusCode + ')'))
          },
          fail() { reject(new Error('下载失败')) }
        })
      }))
      .then(path => {
        wx.hideLoading()
        wx.openDocument({
          filePath: path,
          showMenu: true,
          fileType: (String(name || '').split('.').pop() || '').toLowerCase() || undefined,
          fail() { wx.showToast({ title: '这个格式打不开', icon: 'none' }) }
        })
      })
      .catch(err => {
        wx.hideLoading()
        api.toastError(err)
      })
  },

  previewImage(e) {
    wx.previewImage({ urls: [e.currentTarget.dataset.url] })
  },

  noop() {}
})
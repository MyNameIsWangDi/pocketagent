const api = require('../../utils/api')
const { chatTime } = require('../../utils/format')

const POLL_MS = 3500
const RECALL_WINDOW = 2 * 60 * 60 * 1000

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
    mentions: []
  },

  onLoad(query) {
    const title = decodeURIComponent(query.name || '聊天')
    wx.setNavigationBarTitle({ title: title })
    this.setData({ convId: query.id || '', title: title, type: query.type || 'single' })
    this.mediaCache = {}
    if (!api.ensureLogin() || !query.id) return
    this.loadLatest()
    this.startPolling()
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

  // 聊天图片是私密媒体，直链会 403，必须用 media.url 换带签名的临时地址。
  resolveImages(list) {
    const todo = (list || []).filter(m => m.kind === 'image' && m.imageUrl && !m.mediaResolved)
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
    const recalled = !!m.recalled
    const text = recalled
      ? (m.fromMe ? '你撤回了一条消息' : '对方撤回了一条消息')
      : (m.text || '')
    const segs = recalled ? [] : splitMentions(m.text)
    return Object.assign({}, m, {
      timeText: chatTime(m.createdAt),
      text: text,
      segs: segs,
      recalled: recalled,
      showName: !m.fromMe,
      canRecall: !!m.fromMe && !recalled && Date.now() - m.createdAt < RECALL_WINDOW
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
        // 服务端把撤回消息也当成一条记录，本地已存在的要就地更新
        const patch = {}
        const next = list.map((m, i) => {
          const updated = incoming.find(x => x.id === m.id)
          if (!updated) return m
          if (updated.recalled === m.recalled) return m
          patch['messages[' + i + ']'] = updated
          return m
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
    const items = []
    if (msg.kind === 'text') items.push('复制')
    items.push('回复')
    if (msg.canRecall) items.push('撤回')

    wx.showActionSheet({
      itemList: items,
      success: r => {
        const pick = items[r.tapIndex]
        if (pick === '复制') {
          wx.setClipboardData({ data: msg.text || '' })
          return
        }
        if (pick === '回复') {
          this.setData({
            reply: {
              id: msg.id,
              name: msg.fromMe ? '我' : (msg.senderName || '对方'),
              text: msg.kind === 'image' ? '[图片]' : (msg.text || '')
            }
          })
          return
        }
        if (pick === '撤回') this.confirmRecall(msg)
      }
    })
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

  previewImage(e) {
    wx.previewImage({ urls: [e.currentTarget.dataset.url] })
  }
})
const api = require('../../utils/api')
const { chatTime } = require('../../utils/format')

const POLL_MS = 3500

Page({
  data: {
    convId: '',
    title: '',
    type: 'single',
    messages: [],
    draft: '',
    hasMore: false,
    anchor: ''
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
    return Object.assign({}, m, {
      timeText: chatTime(m.createdAt),
      text: m.recalled ? '对方撤回了一条消息' : (m.text || ''),
      showName: !m.fromMe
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
        const merged = list.concat(incoming.filter(m => !known[m.id]))
        this.setData({ messages: merged })
        this.resolveImages(incoming)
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
    this.setData({ draft: '' })
    api.request('chat.send', { convId: this.data.convId, kind: 'text', text: text })
      .then(() => this.poll())
      .catch(err => {
        api.toastError(err)
        this.setData({ draft: text })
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
          .then(fileId => api.request('chat.send', {
            convId: this.data.convId,
            kind: 'image',
            imageUrl: fileId
          }))
          .then(() => {
            wx.hideLoading()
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

const api = require('../../utils/api')
const { relativeTime } = require('../../utils/format')
const { avatarOf } = require('../../utils/avatar')

const FILTERS = [
  { key: 'all', label: '全部' },
  { key: 'me', label: '我发的' },
  { key: 'others', label: '别人发的' },
  { key: 'media', label: '图片文件' }
]

Page({
  data: {
    keyword: '',
    filters: FILTERS,
    sender: 'all',
    convId: '',
    convName: '',
    items: [],
    searched: false,
    loading: false,
    error: ''
  },

  onLoad(query) {
    if (!api.ensureLogin()) return
    if (query.convId) {
      this.setData({
        convId: query.convId,
        convName: decodeURIComponent(query.name || '')
      })
    }
  },

  onKeyword(e) {
    this.setData({ keyword: e.detail.value })
  },

  pickFilter(e) {
    this.setData({ sender: e.currentTarget.dataset.key })
    if (this.data.searched) this.search()
  },

  clearScope() {
    this.setData({ convId: '', convName: '' })
    if (this.data.searched) this.search()
  },

  search() {
    const keyword = (this.data.keyword || '').trim()
    if (!keyword) {
      this.setData({ items: [], searched: false })
      return
    }
    this.setData({ loading: true, error: '' })
    const payload = { keyword: keyword, limit: 60 }
    if (this.data.sender !== 'all') payload.sender = this.data.sender
    if (this.data.sender === 'media') payload.kind = 'media'
    if (this.data.convId) payload.convId = this.data.convId

    api.request('chat.search', payload)
      .then(res => {
        const items = (res.items || res.messages || []).map(it => {
          const av = avatarOf(it.avatarSeed || it.convId, it.convName || '会话')
          let preview = it.text || ''
          if (!preview) preview = it.kind === 'image' ? '[图片]' : (it.kind === 'file' ? '[文件]' : '[消息]')
          return Object.assign({}, it, {
            from: av.from,
            to: av.to,
            avatarText: it.avatarText || av.text,
            preview: preview,
            timeText: relativeTime(it.createdAt),
            whoText: it.fromMe ? '我' : (it.convType === 'group' ? (it.senderName || '群成员') : (it.convName || '对方'))
          })
        })
        this.setData({ items: items, searched: true, loading: false })
      })
      .catch(err => this.setData({ loading: false, searched: true, error: err.message }))
  },

  openResult(e) {
    const { convid, convname, convtype } = e.currentTarget.dataset
    wx.navigateTo({
      url: '/pages/chat/chat?id=' + convid +
        '&name=' + encodeURIComponent(convname || '') +
        '&type=' + (convtype || 'single')
    })
  },

  clear() {
    this.setData({ keyword: '', items: [], searched: false, error: '' })
  }
})
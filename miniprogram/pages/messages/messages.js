const api = require('../../utils/api')
const { relativeTime } = require('../../utils/format')
const { avatarOf } = require('../../utils/avatar')

Page({
  data: {
    conversations: [],
    loading: false,
    error: ''
  },

  onShow() {
    if (!api.ensureLogin()) return
    this.load()
  },

  onPullDownRefresh() {
    this.load().then(() => wx.stopPullDownRefresh())
  },

  load() {
    this.setData({ loading: true })
    return api.request('chat.list')
      .then(res => {
        const list = (res.conversations || []).map(c => {
          const av = avatarOf(c.avatarSeed || c.id, c.name || '群聊')
          return Object.assign({}, c, {
            avatarText: av.text,
            from: av.from,
            to: av.to,
            timeText: relativeTime(c.lastAt),
            avatarUrl: c.avatarUrl || ''
          })
        })
        this.setData({ conversations: list, loading: false, error: '' })
        getApp().setUnread(res.unreadTotal || 0)
      })
      .catch(err => this.setData({ loading: false, error: err.message }))
  },

  openChat(e) {
    const { id, name, type } = e.currentTarget.dataset
    wx.navigateTo({
      url: '/pages/chat/chat?id=' + id +
        '&name=' + encodeURIComponent(name || '') +
        '&type=' + (type || 'single')
    })
  }
})

const api = require('../../utils/api')
const store = require('../../utils/store')
const { relativeTime } = require('../../utils/format')
const { avatarOf } = require('../../utils/avatar')

Page({
  data: {
    conversations: [],
    loading: false,
    error: '',
    pinnedCount: 0,
    mutedCount: 0
  },

  onShow() {
    if (!api.ensureLogin()) return
    this.load()
  },

  onPullDownRefresh() {
    this.load().then(() => wx.stopPullDownRefresh())
  },

  load() {
    if (!this.data.conversations.length) this.setData({ loading: true })
    return api.request('chat.list')
      .then(res => res.conversations || [])
      .then(list => this.apply(list))
      .catch(err => this.setData({ loading: false, error: err.message }))
  },

  apply(raw) {
    const pins = store.pinned()
    const mutes = store.muted()
    let pinnedCount = 0
    let mutedCount = 0
    const list = raw.map(c => {
      const av = avatarOf(c.avatarSeed || c.id, c.name || '群聊')
      const pinned = !!pins[c.id]
      const muted = !!mutes[c.id]
      if (pinned) pinnedCount++
      if (muted) mutedCount++
      return Object.assign({}, c, {
        avatarText: av.text,
        from: av.from,
        to: av.to,
        timeText: relativeTime(c.lastAt),
        avatarUrl: c.avatarUrl || '',
        pinned: pinned,
        muted: muted,
        unread: muted ? 0 : (c.unread || 0)
      })
    })

    list.sort((a, b) => {
      if (a.pinned !== b.pinned) return a.pinned ? -1 : 1
      return (b.lastAt || 0) - (a.lastAt || 0)
    })

    const total = list.reduce((sum, c) => sum + (c.unread || 0), 0)
    this.setData({
      conversations: list,
      loading: false,
      error: '',
      pinnedCount: pinnedCount,
      mutedCount: mutedCount
    })
    getApp().setUnread(total)
  },

  openChat(e) {
    const { id, name, type } = e.currentTarget.dataset
    wx.navigateTo({
      url: '/pages/chat/chat?id=' + id +
        '&name=' + encodeURIComponent(name || '') +
        '&type=' + (type || 'single')
    })
  },

  onLongPress(e) {
    const { id, name } = e.currentTarget.dataset
    if (!id) return
    const isPinned = store.isPinned(id)
    const isMuted = store.isMuted(id)
    const actions = [
      isPinned ? '取消置顶' : '置顶该会话',
      isMuted ? '关闭免打扰' : '开启免打扰'
    ]
    wx.showActionSheet({
      itemList: actions,
      success: r => {
        if (r.tapIndex === 0) {
          const on = store.togglePin(id)
          wx.showToast({ title: on ? '已置顶' : '已取消置顶', icon: 'none' })
          this.load()
        } else if (r.tapIndex === 1) {
          const on = store.toggleMute(id)
          wx.showToast({ title: on ? '已免打扰' : '恢复提醒', icon: 'none' })
          this.load()
        }
      }
    })
  },

  clearAll() {
    if (!this.data.pinnedCount && !this.data.mutedCount) return
    wx.showModal({
      title: '重置设置',
      content: '把所有会话的置顶和免打扰都取消',
      success: r => {
        if (!r.confirm) return
        store.clearAll()
        this.load()
      }
    })
  }
})
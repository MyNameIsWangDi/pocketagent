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
      .then(res => ({ list: res.conversations || [] }))
      .then(res => this.apply(res.list))
      .catch(err => this.setData({ loading: false, error: err.message }))
  },

  apply(raw) {
    const localPins = store.pinned()
    const localMutes = store.muted()
    let pinnedCount = 0
    let mutedCount = 0

    const list = raw.map(c => {
      const av = avatarOf(c.avatarSeed || c.id, c.name || '群聊')
      // 服务端有 pinned/muted 就用服务端的，老数据回落到本地缓存
      const pinned = typeof c.pinned === 'boolean' ? c.pinned : !!localPins[c.id]
      const muted = typeof c.muted === 'boolean' ? c.muted : !!localMutes[c.id]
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
        mention: !!c.hasMention,
        unread: muted ? 0 : (c.unread || 0)
      })
    })

    list.sort((a, b) => {
      if (a.pinned !== b.pinned) return a.pinned ? -1 : 1
      return (b.lastAt || 0) - (a.lastAt || 0)
    })

    const localTotal = list.reduce((sum, c) => sum + (c.unread || 0), 0)
    this.setData({
      conversations: list,
      loading: false,
      error: '',
      pinnedCount: pinnedCount,
      mutedCount: mutedCount
    })
    getApp().setUnread(localTotal)
  },

  goSearch() {
    wx.navigateTo({ url: '/pages/chatsearch/chatsearch' })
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
    const { id } = e.currentTarget.dataset
    if (!id) return
    const item = this.data.conversations.find(c => c.id === id) || {}
    const actions = [
      item.pinned ? '取消置顶' : '置顶该会话',
      item.muted ? '关闭免打扰' : '开启免打扰'
    ]
    wx.showActionSheet({
      itemList: actions,
      success: r => {
        if (r.tapIndex === 0) this.toggle(id, 'pinned', item.pinned)
        else if (r.tapIndex === 1) this.toggle(id, 'muted', item.muted)
      }
    })
  },

  toggle(id, flag, current) {
    api.request('chat.flag', { convId: id, flag: flag })
      .then(res => {
        const on = typeof res.value === 'boolean' ? res.value : !current
        if (flag === 'pinned') {
          wx.showToast({ title: on ? '已置顶' : '已取消置顶', icon: 'none' })
        } else {
          wx.showToast({ title: on ? '已免打扰' : '恢复提醒', icon: 'none' })
        }
        this.load()
      })
      .catch(err => {
        // 服务端没开这个功能时退回本地设置，至少当前设备生效
        const on = flag === 'pinned' ? store.togglePin(id) : store.toggleMute(id)
        wx.showToast({ title: on ? '已设为本地' : '已取消', icon: 'none' })
        this.load()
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
        const list = this.data.conversations.filter(c => c.pinned || c.muted)
        const tasks = []
        list.forEach(c => {
          if (c.pinned) tasks.push(api.request('chat.flag', { convId: c.id, flag: 'pinned' }).catch(() => {}))
          if (c.muted) tasks.push(api.request('chat.flag', { convId: c.id, flag: 'muted' }).catch(() => {}))
        })
        Promise.all(tasks).then(() => this.load())
      }
    })
  }
})
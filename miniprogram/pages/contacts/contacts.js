const api = require('../../utils/api')
const { avatarOf } = require('../../utils/avatar')

Page({
  data: {
    tab: 'friend',
    friends: [],
    groups: [],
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

  switchTab(e) {
    this.setData({ tab: e.currentTarget.dataset.tab })
  },

  load() {
    this.setData({ loading: true })
    const friendsTask = api.request('friend.list').then(res => {
      const list = (res.friends || []).map(row => {
        const p = row.profile || {}
        const av = avatarOf(p.avatarSeed || p.uid, p.nickName || '同学')
        return Object.assign({}, p, { from: av.from, to: av.to, avatarText: av.text })
      })
      this.setData({ friends: list })
    })
    const groupTask = api.request('chat.list').then(res => {
      const groups = (res.conversations || [])
        .filter(c => c.type === 'group')
        .map(c => {
          const av = avatarOf(c.avatarSeed || c.id, c.name || '群聊')
          return Object.assign({}, c, { from: av.from, to: av.to, avatarText: av.text })
        })
      this.setData({ groups: groups })
    })
    return Promise.all([friendsTask, groupTask])
      .catch(err => this.setData({ error: err.message }))
      .then(() => this.setData({ loading: false }))
  },

  chatWith(e) {
    const uid = e.currentTarget.dataset.uid
    wx.showLoading({ title: '打开会话' })
    api.request('chat.open', { peerUid: uid })
      .then(res => {
        wx.hideLoading()
        wx.navigateTo({ url: '/pages/chat/chat?id=' + res.convId + '&name=' + encodeURIComponent((res.peer && res.peer.nickName) || '') })
      })
      .catch(err => {
        wx.hideLoading()
        api.toastError(err)
      })
  },

  openChat(e) {
    const { id, name } = e.currentTarget.dataset
    wx.navigateTo({ url: '/pages/chat/chat?id=' + id + '&name=' + encodeURIComponent(name || '') })
  }
})

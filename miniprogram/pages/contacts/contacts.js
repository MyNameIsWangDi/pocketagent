const api = require('../../utils/api')
const { avatarOf } = require('../../utils/avatar')

Page({
  data: {
    tab: 'friend',
    friends: [],
    groups: [],
    pending: 0,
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
    const requestTask = api.request('friend.requests', { box: 'in' })
      .then(res => this.setData({ pending: (res.requests || []).length }))
      .catch(() => {})
    return Promise.all([friendsTask, groupTask, requestTask])
      .catch(err => this.setData({ error: err.message }))
      .then(() => this.setData({ loading: false }))
  },

  goPeople() {
    wx.navigateTo({ url: '/pages/people/people' })
  },

  goRooms() {
    wx.navigateTo({ url: '/pages/rooms/rooms' })
  },

  goNearby() {
    wx.navigateTo({ url: '/pages/nearby/nearby' })
  },

  createGroup() {
    wx.navigateTo({ url: '/pages/groupcreate/groupcreate' })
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
    wx.navigateTo({ url: '/pages/chat/chat?id=' + id + '&name=' + encodeURIComponent(name || '') + '&type=group' })
  },

  openGroup(e) {
    const id = e.currentTarget.dataset.id
    wx.navigateTo({ url: '/pages/group/group?id=' + id })
  },

  openFriend(e) {
    const d = e.currentTarget.dataset
    if (!d.uid) return
    wx.navigateTo({
      url: '/pages/user/user?uid=' + d.uid +
        '&name=' + encodeURIComponent(d.name || '') +
        '&seed=' + encodeURIComponent(d.seed || '')
    })
  }
})
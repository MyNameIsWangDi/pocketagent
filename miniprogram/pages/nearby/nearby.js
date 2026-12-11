const api = require('../../utils/api')
const { avatarOf } = require('../../utils/avatar')

Page({
  data: {
    users: [],
    loading: false,
    locating: false,
    denied: false,
    error: '',
    hint: ''
  },

  onShow() {
    if (!api.ensureLogin()) return
    this.refresh()
  },

  onPullDownRefresh() {
    this.refresh().then(() => wx.stopPullDownRefresh())
  },

  refresh() {
    this.setData({ locating: true, denied: false, error: '' })
    return this.getLocation()
      .then(pos => api.request('user.location', { lat: pos.latitude, lng: pos.longitude }))
      .then(() => this.load())
      .catch(err => {
        const msg = (err && err.message) || ''
        if (/auth|deny|denied|授权|权限/i.test(msg)) {
          this.setData({ locating: false, denied: true })
          return
        }
        this.setData({ locating: false, error: msg || '定位失败' })
      })
  },

  getLocation() {
    return new Promise((resolve, reject) => {
      wx.getLocation({
        type: 'gcj02',
        success: resolve,
        fail: () => reject(new Error('需要定位权限才能看附近的人'))
      })
    })
  },

  load() {
    this.setData({ loading: true })
    return api.request('user.nearby', { limit: 30 })
      .then(res => {
        const users = (res.users || []).map(u => {
          const name = u.nickName || '同学'
          const av = avatarOf(u.avatarSeed || u.uid, name)
          return {
            uid: u.uid,
            name: name,
            signature: u.signature || '',
            distanceLabel: u.distanceLabel || '未知距离',
            minutesAgo: Math.max(0, Math.round((Date.now() - (u.locAt || 0)) / 60000)),
            avatarText: av.text,
            from: av.from,
            to: av.to,
            avatarUrl: u.avatarUrl || ''
          }
        })
        this.setData({
          users: users,
          loading: false,
          locating: false,
          error: '',
          hint: users.length ? '' : '附近暂时没有人，等同学打开定位就会出现'
        })
      })
      .catch(err => this.setData({ loading: false, locating: false, error: err.message }))
  },

  openSetting() {
    wx.openSetting({
      success: res => {
        if (res.authSetting['scope.userLocation']) this.refresh()
      }
    })
  },

  openUser(e) {
    const d = e.currentTarget.dataset
    if (!d.uid) return
    wx.navigateTo({
      url: '/pages/user/user?uid=' + d.uid +
        '&name=' + encodeURIComponent(d.name || '') +
        '&seed=' + encodeURIComponent(d.uid)
    })
  },

  openChat(e) {
    const uid = e.currentTarget.dataset.uid
    if (!uid) return
    wx.showLoading({ title: '打开聊天' })
    api.request('chat.open', { peerUid: uid })
      .then(res => {
        wx.hideLoading()
        const peerName = ((res.peer || {}).nickName) || '聊天'
        wx.navigateTo({
          url: '/pages/chat/chat?id=' + res.convId +
            '&name=' + encodeURIComponent(peerName) +
            '&type=single'
        })
      })
      .catch(err => {
        wx.hideLoading()
        api.toastError(err)
      })
  }
})
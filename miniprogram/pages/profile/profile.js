const api = require('../../utils/api')
const { avatarOf } = require('../../utils/avatar')
const { API_BASE } = require('../../config')

Page({
  data: {
    me: {},
    avatarText: '?',
    from: '#00B87C',
    to: '#0E9F6E',
    posts: [],
    postCount: 0,
    favoriteCount: 0,
    loaded: false,
    server: API_BASE
  },

  onShow() {
    if (!api.ensureLogin()) return
    this.loadProfile()
    this.loadPosts()
  },

  onPullDownRefresh() {
    Promise.all([this.loadProfile(), this.loadPosts()]).then(() => wx.stopPullDownRefresh())
  },

  loadProfile() {
    return api.request('auth.me')
      .then(res => {
        const me = res.profile || {}
        const av = avatarOf(me.avatarSeed || me.uid, me.nickName || '我')
        this.setData({ me: me, avatarText: av.text, from: av.from, to: av.to })
        getApp().globalData.profile = me
        return api.request('feed.favorites')
      })
      .then(res => {
        if (res && res.posts) this.setData({ favoriteCount: res.posts.length })
      })
      .catch(err => wx.showToast({ title: err.message, icon: 'none' }))
  },

  loadPosts() {
    const me = getApp().globalData.profile || {}
    if (!me.uid) {
      return api.request('auth.me').then(res => {
        getApp().globalData.profile = res.profile
        return this.loadPosts()
      }).catch(() => {})
    }
    return api.request('feed.userPosts', { uid: me.uid, limit: 20 })
      .then(res => {
        const posts = res.posts || []
        this.setData({ posts: posts, postCount: posts.length, loaded: true })
      })
      .catch(() => this.setData({ loaded: true }))
  },

  openPost(e) {
    wx.navigateTo({ url: '/pages/post/post?id=' + e.detail.id })
  },

  openUser(e) {
    const d = e.detail || {}
    if (!d.uid) return
    wx.navigateTo({
      url: '/pages/user/user?uid=' + d.uid +
        '&name=' + encodeURIComponent(d.name || '') +
        '&seed=' + encodeURIComponent(d.seed || '')
    })
  },

  toggleLike(e) {
    const id = e.detail.id
    const index = this.data.posts.findIndex(p => p.id === id)
    if (index < 0) return
    api.request('feed.like', { postId: id })
      .then(res => {
        this.setData({
          ['posts[' + index + '].liked']: !!res.liked,
          ['posts[' + index + '].likeCount']: Math.max(0, this.data.posts[index].likeCount + (res.liked ? 1 : -1))
        })
      })
      .catch(api.toastError)
  },

  goPublish() {
    wx.navigateTo({ url: '/pages/publish/publish' })
  },

  openFavorites() {
    wx.navigateTo({ url: '/pages/favorites/favorites' })
  },

  openLiked() {
    wx.navigateTo({ url: '/pages/liked/liked' })
  },

  openTopics() {
    wx.navigateTo({ url: '/pages/topics/topics' })
  },

  openTopic(e) {
    const tag = (e.detail || {}).tag
    if (!tag) return
    wx.navigateTo({ url: '/pages/topic/topic?tag=' + encodeURIComponent(tag) })
  },

  openNotify() {
    wx.navigateTo({ url: '/pages/notify/notify' })
  },

  openCanteen() {
    wx.navigateTo({ url: '/pages/canteen/canteen' })
  },

  openBottle() {
    wx.navigateTo({ url: '/pages/bottle/bottle' })
  },

  openCapsule() {
    wx.navigateTo({ url: '/pages/capsule/capsule' })
  },

  openMyHome() {
    const me = this.data.me || {}
    if (!me.uid) return
    wx.navigateTo({
      url: '/pages/user/user?uid=' + me.uid +
        '&name=' + encodeURIComponent(me.nickName || '') +
        '&seed=' + encodeURIComponent(me.avatarSeed || me.uid)
    })
  },

  editProfile() {
    wx.navigateTo({ url: '/pages/profileedit/profileedit' })
  },

  aboutServer() {
    wx.showModal({
      title: '服务器地址',
      content: API_BASE,
      showCancel: false
    })
  },

  logout() {
    wx.showModal({
      title: '退出登录',
      content: '确定要退出吗？',
      success: res => {
        if (!res.confirm) return
        api.request('auth.logout').catch(() => {}).then(() => {
          api.clearSession()
          getApp().globalData.profile = null
          wx.reLaunch({ url: '/pages/login/login' })
        })
      }
    })
  }
})

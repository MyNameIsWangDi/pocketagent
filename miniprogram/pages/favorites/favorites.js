const api = require('../../utils/api')

Page({
  data: {
    posts: [],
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
    return api.request('feed.favorites')
      .then(res => this.setData({ posts: res.posts || [], loading: false, error: '' }))
      .catch(err => this.setData({ loading: false, error: err.message }))
  },

  openPost(e) {
    wx.navigateTo({ url: '/pages/post/post?id=' + e.detail.id })
  },

  likePost(e) {
    const id = e.detail.id
    api.request('feed.like', { postId: id })
      .then(res => {
        const liked = !!res.liked
        const posts = this.data.posts.map(p => p.id === id ? Object.assign({}, p, { liked }) : p)
        this.setData({ posts })
      })
      .catch(api.toastError)
  },

  openUser(e) {
    wx.navigateTo({
      url: '/pages/user/user?uid=' + e.detail.uid +
        '&name=' + encodeURIComponent(e.detail.name || '') +
        '&seed=' + encodeURIComponent(e.detail.seed || '')
    })
  },

  openTopic(e) {
    const tag = (e.detail || {}).tag
    if (!tag) return
    wx.navigateTo({ url: '/pages/topic/topic?tag=' + encodeURIComponent(tag) })
  },

  cancelFavorite(e) {
    const id = e.currentTarget.dataset.id
    wx.showModal({
      title: '取消收藏',
      content: '把这条动态从收藏里移除？',
      confirmColor: '#F25C54',
      success: r => {
        if (!r.confirm) return
        api.request('feed.favorite', { postId: id })
          .then(() => {
            this.setData({ posts: this.data.posts.filter(p => p.id !== id) })
            wx.showToast({ title: '已取消', icon: 'none' })
          })
          .catch(api.toastError)
      }
    })
  }
})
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
    return api.request('feed.liked')
      .then(res => this.setData({ posts: res.posts || [], loading: false, error: '' }))
      .catch(err => this.setData({ loading: false, error: err.message }))
  },

  openPost(e) {
    wx.navigateTo({ url: '/pages/post/post?id=' + e.detail.id })
  },

  openTopic(e) {
    const tag = e.detail.tag
    if (!tag) return
    wx.navigateTo({ url: '/pages/topic/topic?tag=' + encodeURIComponent(tag) })
  },

  openUser(e) {
    wx.navigateTo({
      url: '/pages/user/user?uid=' + e.detail.uid +
        '&name=' + encodeURIComponent(e.detail.name || '') +
        '&seed=' + encodeURIComponent(e.detail.seed || '')
    })
  },

  // 点♥ 取消赞，直接把这条从列表里去掉
  likePost(e) {
    const id = e.detail.id
    api.request('feed.like', { postId: id })
      .then(res => {
        if (res.liked) {
          const posts = this.data.posts.map(p => p.id === id
            ? Object.assign({}, p, { liked: true, likeCount: (p.likeCount || 0) + 1 })
            : p)
          this.setData({ posts: posts })
          return
        }
        this.setData({ posts: this.data.posts.filter(p => p.id !== id) })
        wx.showToast({ title: '已取消赞', icon: 'none' })
      })
      .catch(api.toastError)
  }
})
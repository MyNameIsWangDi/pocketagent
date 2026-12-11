const api = require('../../utils/api')

const CATEGORIES = ['全部', '校园动态', '食堂美食', '闲置交易', '求助', '组队', '活动', '学习', '匿名']

Page({
  data: {
    categories: CATEGORIES,
    category: '全部',
    posts: [],
    hasMore: true,
    loading: false,
    error: '',
    unread: 0
  },

  onShow() {
    if (!api.ensureLogin()) return
    if (!this.data.posts.length) this.reload()
    this.loadUnread()
  },

  loadUnread() {
    api.request('notify.list')
      .then(res => {
        const items = res.items || []
        const unread = items.filter(n => !n.read).length
        this.setData({ unread: unread })
      })
      .catch(() => {})
  },

  goNotify() {
    wx.navigateTo({ url: '/pages/notify/notify' })
  },

  goTopics() {
    wx.navigateTo({ url: '/pages/topics/topics' })
  },

  openTopic(e) {
    const tag = (e.detail || {}).tag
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

  onPullDownRefresh() {
    this.reload().then(() => wx.stopPullDownRefresh())
  },

  onShareAppMessage() {
    return {
      title: 'PocketAgent · 校园广场',
      path: '/pages/index/index'
    }
  },

  onShareTimeline() {
    return { title: 'PocketAgent · 校园广场' }
  },

  onReachBottom() {
    if (this.data.hasMore && !this.data.loading) this.loadMore()
  },

  pickCategory(e) {
    const cat = e.currentTarget.dataset.cat
    if (cat === this.data.category) return
    this.setData({ category: cat, posts: [], hasMore: true, error: '' })
    wx.pageScrollTo({ scrollTop: 0, duration: 0 })
    this.reload()
  },

  reload() {
    return this.fetch(true)
  },

  loadMore() {
    return this.fetch(false)
  },

  fetch(reset) {
    if (this.data.loading) return Promise.resolve()
    const posts = this.data.posts
    const before = reset || !posts.length ? 0 : posts[posts.length - 1].createdAt - 1
    this.setData({ loading: true, error: '' })
    const payload = { limit: 20, category: this.data.category }
    if (before > 0) payload.before = before
    return api.request('feed.list', payload)
      .then(res => {
        const list = res.posts || []
        this.setData({
          posts: reset ? list : posts.concat(list),
          hasMore: !!res.hasMore,
          loading: false
        })
      })
      .catch(err => {
        this.setData({ loading: false, error: err.message })
        if (reset) wx.showToast({ title: err.message, icon: 'none' })
      })
  },

  openPost(e) {
    const id = e.detail.id
    if (!id) return
    wx.navigateTo({ url: '/pages/post/post?id=' + id })
  },

  toggleLike(e) {
    const id = e.detail.id
    const index = this.data.posts.findIndex(p => p.id === id)
    if (index < 0) return
    api.request('feed.like', { postId: id })
      .then(res => {
        const liked = typeof res.liked === 'boolean' ? res.liked : !this.data.posts[index].liked
        const count = typeof res.likeCount === 'number' ? res.likeCount : Math.max(0, this.data.posts[index].likeCount + (liked ? 1 : -1))
        this.setData({
          ['posts[' + index + '].liked']: liked,
          ['posts[' + index + '].likeCount']: count
        })
      })
      .catch(api.toastError)
  },

  goPublish() {
    wx.navigateTo({ url: '/pages/publish/publish' })
  },

  goCanteen() {
    wx.navigateTo({ url: '/pages/canteen/canteen' })
  },

  goBottle() {
    wx.navigateTo({ url: '/pages/bottle/bottle' })
  }
})

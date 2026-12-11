const api = require('../../utils/api')

Page({
  data: {
    tag: '',
    posts: [],
    postCount: 0,
    sort: 'latest',
    hasMore: false,
    loading: false,
    followed: false,
    error: ''
  },

  onLoad(query) {
    const tag = decodeURIComponent(query.tag || '').replace(/^#/, '')
    if (!tag) {
      this.setData({ error: '缺少话题' })
      return
    }
    wx.setNavigationBarTitle({ title: '#' + tag })
    this.setData({ tag: tag })
    if (!api.ensureLogin()) return
    this.load()
    this.loadFollow()
  },

  onPullDownRefresh() {
    this.load().then(() => wx.stopPullDownRefresh())
  },

  onReachBottom() {
    if (this.data.hasMore && !this.data.loading) this.loadMore()
  },

  load() {
    this.setData({ loading: true })
    return api.request('feed.topic', {
      tag: this.data.tag,
      sort: this.data.sort,
      limit: 20
    })
      .then(res => {
        this.setData({
          posts: res.posts || [],
          postCount: res.postCount || 0,
          hasMore: (res.posts || []).length >= 20,
          loading: false,
          error: ''
        })
      })
      .catch(err => this.setData({ loading: false, error: err.message }))
  },

  loadMore() {
    const list = this.data.posts
    if (!list.length) return
    this.setData({ loading: true })
    api.request('feed.topic', {
      tag: this.data.tag,
      sort: this.data.sort,
      before: list[list.length - 1].createdAt,
      limit: 20
    })
      .then(res => {
        const more = res.posts || []
        this.setData({
          posts: list.concat(more),
          hasMore: more.length >= 20,
          loading: false
        })
      })
      .catch(err => {
        this.setData({ loading: false })
        api.toastError(err)
      })
  },

  loadFollow() {
    api.request('feed.topics')
      .then(res => {
        const topics = res.topics || []
        this.setData({ followed: topics.indexOf(this.data.tag) >= 0 })
      })
      .catch(() => {})
  },

  toggleFollow() {
    const follow = !this.data.followed
    api.request('feed.topicFollow', { tag: this.data.tag, follow: follow })
      .then(() => {
        this.setData({ followed: follow })
        wx.showToast({ title: follow ? '已关注话题' : '已取消关注', icon: 'none' })
      })
      .catch(api.toastError)
  },

  pickSort(e) {
    const sort = e.currentTarget.dataset.sort
    if (sort === this.data.sort) return
    this.setData({ sort: sort, posts: [] })
    this.load()
  },

  openPost(e) {
    wx.navigateTo({ url: '/pages/post/post?id=' + e.detail.id })
  },

  openTopic(e) {
    const tag = e.detail.tag
    if (!tag || tag === this.data.tag) return
    wx.navigateTo({ url: '/pages/topic/topic?tag=' + encodeURIComponent(tag) })
  },

  openUser(e) {
    wx.navigateTo({
      url: '/pages/user/user?uid=' + e.detail.uid +
        '&name=' + encodeURIComponent(e.detail.name || '') +
        '&seed=' + encodeURIComponent(e.detail.seed || '')
    })
  },

  likePost(e) {
    const id = e.detail.id
    api.request('feed.like', { postId: id })
      .then(res => {
        const liked = !!res.liked
        const posts = this.data.posts.map(p => {
          if (p.id !== id) return p
          return Object.assign({}, p, {
            liked: liked,
            likeCount: Math.max(0, (p.likeCount || 0) + (liked ? 1 : -1))
          })
        })
        this.setData({ posts: posts })
      })
      .catch(api.toastError)
  },

  onShareAppMessage() {
    return {
      title: '#' + this.data.tag + ' · PocketAgent 校园广场',
      path: '/pages/topic/topic?tag=' + encodeURIComponent(this.data.tag)
    }
  }
})
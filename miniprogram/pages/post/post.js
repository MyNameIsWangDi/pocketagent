const api = require('../../utils/api')
const { relativeTime } = require('../../utils/format')
const { avatarOf } = require('../../utils/avatar')

Page({
  data: {
    id: '',
    post: null,
    comments: [],
    draft: '',
    replyTo: null,
    favorited: false,
    error: ''
  },

  onLoad(query) {
    this.setData({ id: query.id || '' })
    if (!api.ensureLogin() || !query.id) return
    this.load()
  },

  load() {
    api.request('feed.detail', { postId: this.data.id })
      .then(res => {
        const post = res.post || null
        this.setData({ post: post, favorited: !!(post && post.favorited) })
      })
      .catch(err => this.setData({ error: err.message }))
    this.loadComments()
  },

  loadComments() {
    api.request('feed.comments', { postId: this.data.id, limit: 50 })
      .then(res => {
        const list = (res.comments || []).map(c => {
          const author = c.author || {}
          const name = c.anonymous ? (c.anonAlias || '匿名') : (author.nickName || '匿名')
          const av = avatarOf(author.avatarSeed || author.uid, name)
          return {
            id: c.id,
            text: c.text,
            authorName: name,
            uid: c.anonymous ? '' : (author.uid || ''),
            seed: author.avatarSeed || '',
            avatarUrl: c.anonymous ? '' : (author.avatarUrl || ''),
            avatarText: av.text,
            from: av.from,
            to: av.to,
            timeText: relativeTime(c.createdAt),
            replyToName: c.replyToName || '',
            mine: !!c.mine
          }
        })
        this.setData({ comments: list.reverse() })
      })
      .catch(() => {})
  },

  onDraft(e) {
    this.setData({ draft: e.detail.value })
  },

  startReply(e) {
    const item = this.data.comments[Number(e.currentTarget.dataset.index)]
    if (!item) return
    this.setData({
      replyTo: { id: item.id, name: item.authorName },
      draft: ''
    })
  },

  cancelReply() {
    this.setData({ replyTo: null })
  },

  sendComment() {
    const text = (this.data.draft || '').trim()
    if (!text) return
    const payload = { postId: this.data.id, text: text }
    if (this.data.replyTo) payload.replyToId = this.data.replyTo.id
    api.request('feed.comment', payload)
      .then(() => {
        this.setData({ draft: '', replyTo: null })
        this.load()
      })
      .catch(api.toastError)
  },

  toggleLike() {
    api.request('feed.like', { postId: this.data.id })
      .then(res => {
        const post = Object.assign({}, this.data.post)
        post.liked = !!res.liked
        post.likeCount = Math.max(0, (post.likeCount || 0) + (res.liked ? 1 : -1))
        this.setData({ post: post })
      })
      .catch(api.toastError)
  },

  toggleFavorite() {
    api.request('feed.favorite', { postId: this.data.id })
      .then(res => {
        const on = typeof res.favorited === 'boolean' ? res.favorited : !this.data.favorited
        this.setData({ favorited: on })
        wx.showToast({ title: on ? '已收藏' : '已取消收藏', icon: 'none' })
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

  openCommentUser(e) {
    const uid = e.currentTarget.dataset.uid
    const name = e.currentTarget.dataset.name || ''
    if (!uid) return
    wx.navigateTo({
      url: '/pages/user/user?uid=' + uid + '&name=' + encodeURIComponent(name)
    })
  },

  noop() {}
})
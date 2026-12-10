const api = require('../../utils/api')
const { relativeTime } = require('../../utils/format')
const { avatarOf } = require('../../utils/avatar')

Page({
  data: {
    id: '',
    post: null,
    comments: [],
    draft: '',
    error: ''
  },

  onLoad(query) {
    this.setData({ id: query.id || '' })
    if (!api.ensureLogin() || !query.id) return
    this.load()
  },

  load() {
    api.request('feed.detail', { postId: this.data.id })
      .then(res => this.setData({ post: res.post || null }))
      .catch(err => this.setData({ error: err.message }))
    this.loadComments()
  },

  loadComments() {
    api.request('feed.comments', { postId: this.data.id, limit: 50 })
      .then(res => {
        const list = (res.comments || []).map(c => {
          const author = c.author || {}
          const name = author.nickName || '匿名'
          const av = avatarOf(author.avatarSeed || author.uid, name)
          return {
            id: c.id,
            text: c.text,
            authorName: name,
            avatarText: av.text,
            from: av.from,
            to: av.to,
            timeText: relativeTime(c.createdAt),
            replyToName: c.replyToName || ''
          }
        })
        this.setData({ comments: list.reverse() })
      })
      .catch(() => {})
  },

  onDraft(e) {
    this.setData({ draft: e.detail.value })
  },

  sendComment() {
    const text = (this.data.draft || '').trim()
    if (!text) return
    api.request('feed.comment', { postId: this.data.id, text: text })
      .then(() => {
        this.setData({ draft: '' })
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

  noop() {}
})

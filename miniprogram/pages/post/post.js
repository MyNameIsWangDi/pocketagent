const api = require('../../utils/api')
const { relativeTime } = require('../../utils/format')
const { avatarOf } = require('../../utils/avatar')

function decorate(c) {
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
    rootId: c.rootId || '',
    mine: !!c.mine,
    liked: !!c.liked,
    likeCount: c.likeCount || 0
  }
}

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

  // 楼中楼：rootId 指向的那条当父级，其余按顶层平铺
  loadComments() {
    return api.request('feed.comments', { postId: this.data.id, limit: 50 })
      .then(res => {
        const raw = (res.comments || []).map(decorate)
        const byId = {}
        raw.forEach(c => { byId[c.id] = c })
        const roots = []
        const children = {}
        raw.forEach(c => {
          if (c.rootId && c.rootId !== c.id && byId[c.rootId]) {
            if (!children[c.rootId]) children[c.rootId] = []
            children[c.rootId].push(c)
          } else {
            roots.push(c)
          }
        })
        const keep = this.expanded || (this.expanded = {})
        const list = roots.map(r => {
          const replies = children[r.id] || []
          const remembered = keep[r.id]
          return Object.assign({}, r, {
            replies: replies,
            replyCount: replies.length,
            expanded: replies.length > 0 &&
              (remembered === undefined ? replies.length <= 2 : remembered)
          })
        })
        this.setData({ comments: list })
      })
      .catch(() => {})
  },

  onDraft(e) {
    this.setData({ draft: e.detail.value })
  },

  startReply(e) {
    const { i, j } = e.currentTarget.dataset
    const index = Number(i)
    const root = this.data.comments[index]
    if (!root) return
    const item = j === undefined || j === '' ? root : (root.replies || [])[Number(j)]
    if (!item) return
    const patch = {
      replyTo: { id: item.id, name: item.authorName },
      draft: ''
    }
    if (!root.expanded && root.replyCount) {
      this.expanded = this.expanded || {}
      this.expanded[root.id] = true
      patch['comments[' + index + '].expanded'] = true
    }
    this.setData(patch)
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

  toggleExpand(e) {
    const i = Number(e.currentTarget.dataset.i)
    const root = this.data.comments[i]
    if (!root) return
    this.expanded = this.expanded || {}
    this.expanded[root.id] = !root.expanded
    this.setData({ ['comments[' + i + '].expanded']: !root.expanded })
  },

  likeComment(e) {
    const { i, j } = e.currentTarget.dataset
    const index = Number(i)
    const root = this.data.comments[index]
    if (!root) return
    const isReply = j !== undefined && j !== ''
    const item = isReply ? (root.replies || [])[Number(j)] : root
    if (!item) return
    const base = isReply ? 'comments[' + index + '].replies[' + Number(j) + ']' : 'comments[' + index + ']'
    api.request('feed.commentLike', { postId: this.data.id, commentId: item.id })
      .then(res => {
        const liked = typeof res.liked === 'boolean' ? res.liked : !item.liked
        const count = typeof res.likeCount === 'number' ? res.likeCount : Math.max(0, item.likeCount + (liked ? 1 : -1))
        this.setData({
          [base + '.liked']: liked,
          [base + '.likeCount']: count
        })
      })
      .catch(api.toastError)
  },

  deleteComment(e) {
    const { i, j } = e.currentTarget.dataset
    const index = Number(i)
    const root = this.data.comments[index]
    if (!root) return
    const isReply = j !== undefined && j !== ''
    const item = isReply ? (root.replies || [])[Number(j)] : root
    if (!item || !item.mine) return
    wx.showModal({
      title: '删除评论',
      content: '删掉这条评论？',
      confirmColor: '#F25C54',
      success: r => {
        if (!r.confirm) return
        api.request('feed.commentDelete', { postId: this.data.id, commentId: item.id })
          .then(() => {
            wx.showToast({ title: '已删除', icon: 'none' })
            this.load()
          })
          .catch(api.toastError)
      }
    })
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

  openTopic(e) {
    const tag = (e.detail || {}).tag
    if (!tag) return
    wx.navigateTo({ url: '/pages/topic/topic?tag=' + encodeURIComponent(tag) })
  },

  noop() {},

  onShareAppMessage() {
    const post = this.data.post || {}
    const raw = String(post.text || '').replace(/\s+/g, ' ').slice(0, 40)
    return {
      title: raw || 'PocketAgent · 校园动态',
      path: '/pages/post/post?id=' + this.data.id
    }
  }
})
const api = require('../../utils/api')
const { avatarOf } = require('../../utils/avatar')

Page({
  data: {
    uid: '',
    name: '',
    avatarText: '',
    from: '#00B87C',
    to: '#0E9F6E',
    avatarUrl: '',
    posts: [],
    loading: false,
    error: '',
    isMe: false
  },

  onLoad(query) {
    const uid = query.uid || ''
    const name = decodeURIComponent(query.name || '')
    const seed = decodeURIComponent(query.seed || uid)
    const av = avatarOf(seed, name || '同学')
    const me = api.cachedProfile() || {}
    this.setData({
      uid: uid,
      name: name,
      avatarText: av.text,
      from: av.from,
      to: av.to,
      isMe: !!uid && uid === me.uid
    })
    if (name) wx.setNavigationBarTitle({ title: name })
  },

  onShow() {
    if (!api.ensureLogin()) return
    this.load()
  },

  onPullDownRefresh() {
    this.load().then(() => wx.stopPullDownRefresh())
  },

  load() {
    if (!this.data.uid) {
      this.setData({ error: '缺少用户信息' })
      return Promise.resolve()
    }
    this.setData({ loading: true })
    return api.request('feed.userPosts', { uid: this.data.uid })
      .then(res => {
        const posts = res.posts || []
        const patch = { posts: posts, loading: false, error: '' }
        const author = (posts[0] && posts[0].author) || {}
        if (author.nickName) {
          const av = avatarOf(author.avatarSeed || this.data.uid, author.nickName)
          patch.name = author.nickName
          patch.avatarUrl = author.avatarUrl || ''
          if (!author.avatarUrl) {
            patch.avatarText = av.text
            patch.from = av.from
            patch.to = av.to
          }
          wx.setNavigationBarTitle({ title: author.nickName })
        }
        this.setData(patch)
      })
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
        this.setData({ posts: this.data.posts.map(p => p.id === id ? Object.assign({}, p, { liked }) : p) })
      })
      .catch(api.toastError)
  },

  openUser() {},

  startChat() {
    if (this.data.isMe) return
    api.request('chat.open', { peerUid: this.data.uid })
      .then(res => {
        if (!res.convId) return
        wx.navigateTo({ url: '/pages/chat/chat?id=' + res.convId + '&name=' + encodeURIComponent(this.data.name || '') })
      })
      .catch(api.toastError)
  }
})
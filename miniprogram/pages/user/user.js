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
    signature: '',
    campus: '',
    department: '',
    schoolName: '',
    badges: [],
    friend: false,
    friendState: '',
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
    this.loadProfile()
    this.loadPosts()
  },

  onPullDownRefresh() {
    Promise.all([this.loadProfile(), this.loadPosts()]).then(() => wx.stopPullDownRefresh())
  },

  loadProfile() {
    if (!this.data.uid) return Promise.resolve()
    return api.request('user.profile', { uid: this.data.uid })
      .then(res => {
        const p = res.profile || {}
        const av = avatarOf(p.avatarSeed || p.uid, p.nickName || '同学')
        const patch = {
          name: p.nickName || this.data.name,
          avatarUrl: p.avatarUrl || '',
          signature: p.signature || '',
          campus: p.campus || '',
          department: p.department || '',
          schoolName: p.schoolName || '',
          badges: p.badges || [],
          friend: !!res.friend
        }
        if (!p.avatarUrl) {
          patch.avatarText = av.text
          patch.from = av.from
          patch.to = av.to
        }
        this.setData(patch)
        if (p.nickName) wx.setNavigationBarTitle({ title: p.nickName })
      })
      .catch(err => this.setData({ error: err.message }))
  },

  loadPosts() {
    if (!this.data.uid) {
      this.setData({ error: '缺少用户信息' })
      return Promise.resolve()
    }
    this.setData({ loading: true })
    return api.request('feed.userPosts', { uid: this.data.uid })
      .then(res => this.setData({ posts: res.posts || [], loading: false, error: '' }))
      .catch(err => this.setData({ loading: false, error: err.message }))
  },

  addFriend() {
    if (this.data.friend || this.data.friendState === 'sent' || this.data.isMe) return
    api.request('friend.request', { toUid: this.data.uid, source: 'profile' })
      .then(() => {
        this.setData({ friendState: 'sent' })
        wx.showToast({ title: '申请已发出', icon: 'none' })
      })
      .catch(err => {
        const msg = (err && err.message) || ''
        if (msg.indexOf('已经是好友') >= 0) {
          this.setData({ friend: true })
        }
        api.toastError(err)
      })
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

  openTopic(e) {
    const tag = (e.detail || {}).tag
    if (!tag) return
    wx.navigateTo({ url: '/pages/topic/topic?tag=' + encodeURIComponent(tag) })
  },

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
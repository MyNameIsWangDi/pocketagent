const api = require('../../utils/api')
const { avatarOf } = require('../../utils/avatar')

Page({
  data: {
    convId: '',
    conv: null,
    members: [],
    owner: '',
    isOwner: false,
    me: {},
    loading: false,
    error: ''
  },

  onLoad(query) {
    this.setData({ convId: query.id || '' })
    if (!api.ensureLogin() || !query.id) return
    this.load()
  },

  onPullDownRefresh() {
    this.load().then(() => wx.stopPullDownRefresh())
  },

  load() {
    this.setData({ loading: true })
    const me = api.cachedProfile() || {}
    return api.request('chat.list')
      .then(res => {
        const conv = (res.conversations || []).find(c => c.id === this.data.convId) || null
        this.setData({
          conv: conv,
          isOwner: !!(conv && conv.owner && conv.owner === me.uid),
          me: me
        })
        if (conv && conv.name) wx.setNavigationBarTitle({ title: conv.name })
        return api.request('group.members', { convId: this.data.convId })
      })
      .then(res => {
        const owner = res.owner || ''
        const members = (res.members || []).map(p => {
          const name = p.nickName || '同学'
          const av = avatarOf(p.avatarSeed || p.uid, name)
          return Object.assign({}, p, {
            name: name,
            avatarText: av.text,
            from: av.from,
            to: av.to,
            avatarUrl: p.avatarUrl || '',
            isOwner: p.uid === owner
          })
        })
        this.setData({ members: members, owner: owner, loading: false, error: '' })
      })
      .catch(err => this.setData({ loading: false, error: err.message }))
  },

  copyCode() {
    wx.setClipboardData({
      data: this.data.convId,
      success: () => wx.showToast({ title: '群号已复制', icon: 'none' })
    })
  },

  openMember(e) {
    const d = e.currentTarget.dataset
    const me = this.data.me || {}
    if (!d.uid || d.uid === me.uid) return
    wx.navigateTo({
      url: '/pages/user/user?uid=' + d.uid +
        '&name=' + encodeURIComponent(d.name || '') +
        '&seed=' + encodeURIComponent(d.seed || '')
    })
  },

  openChat() {
    wx.navigateTo({
      url: '/pages/chat/chat?id=' + this.data.convId +
        '&name=' + encodeURIComponent((this.data.conv && this.data.conv.name) || '') +
        '&type=group'
    })
  },

  invite() {
    wx.showLoading({ title: '加载好友' })
    api.request('friend.list')
      .then(res => {
        wx.hideLoading()
        const friends = (res.friends || []).map(row => row.profile || {})
        const inGroup = {}
        this.data.members.forEach(m => { inGroup[m.uid] = true })
        const candidates = friends.filter(f => f.uid && !inGroup[f.uid] && f.uid !== (this.data.me || {}).uid)
        if (!candidates.length) {
          wx.showToast({ title: '没有可邀请的好友', icon: 'none' })
          return
        }
        wx.showActionSheet({
          itemList: candidates.slice(0, 20).map(f => f.nickName || f.uid),
          success: r => {
            const target = candidates[r.tapIndex]
            if (!target) return
            api.request('group.add', { convId: this.data.convId, memberUids: [target.uid] })
              .then(() => {
                wx.showToast({ title: '已邀请', icon: 'none' })
                this.load()
              })
              .catch(api.toastError)
          }
        })
      })
      .catch(err => {
        wx.hideLoading()
        api.toastError(err)
      })
  },

  leave() {
    const isOwner = this.data.isOwner
    wx.showModal({
      title: '退出群聊',
      content: isOwner ? '你是群主，退出后群主会转给最早加入的成员；如果只有你一个人，群会被解散。' : '退出后将不再接收该群消息',
      confirmColor: '#F25C54',
      success: r => {
        if (!r.confirm) return
        api.request('group.leave', { convId: this.data.convId })
          .then(() => {
            wx.showToast({ title: '已退出', icon: 'none' })
            setTimeout(() => wx.navigateBack(), 500)
          })
          .catch(api.toastError)
      }
    })
  }
})
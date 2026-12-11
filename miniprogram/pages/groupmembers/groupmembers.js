const api = require('../../utils/api')
const { avatarOf } = require('../../utils/avatar')

Page({
  data: {
    convId: '',
    convName: '',
    me: {},
    owner: '',
    isOwner: false,
    all: [],
    list: [],
    keyword: '',
    loading: false,
    error: ''
  },

  onLoad(query) {
    const convId = query.id || ''
    const name = decodeURIComponent(query.name || '')
    if (name) wx.setNavigationBarTitle({ title: name + ' · 成员' })
    this.setData({ convId: convId, convName: name })
    if (!api.ensureLogin() || !convId) return
    this.load()
  },

  onPullDownRefresh() {
    this.load().then(() => wx.stopPullDownRefresh())
  },

  load() {
    const me = api.cachedProfile() || {}
    this.setData({ me: me, loading: true })
    return api.request('group.members', { convId: this.data.convId })
      .then(res => {
        const owner = res.owner || ''
        const all = (res.members || [])
          .filter(m => m && m.uid)
          .map(m => {
            const name = m.remark || m.nickName || '同学'
            const av = avatarOf(m.avatarSeed || m.uid, name)
            return {
              uid: m.uid,
              name: name,
              nickName: m.nickName || '',
              signature: m.signature || '',
              department: m.department || '',
              campus: m.campus || '',
              grade: m.grade || '',
              avatarText: av.text,
              from: av.from,
              to: av.to,
              avatarUrl: m.avatarUrl || '',
              isOwner: m.uid === owner,
              isMe: m.uid === me.uid
            }
          })
        this.setData({
          all: all,
          owner: owner,
          isOwner: owner === me.uid,
          loading: false,
          error: ''
        })
        this.applyFilter()
      })
      .catch(err => this.setData({ loading: false, error: err.message }))
  },

  applyFilter() {
    const kw = (this.data.keyword || '').trim().toLowerCase()
    if (!kw) {
      this.setData({ list: this.data.all })
      return
    }
    const list = this.data.all.filter(m =>
      (m.name + m.nickName + m.department + m.campus + m.grade).toLowerCase().indexOf(kw) >= 0
    )
    this.setData({ list: list })
  },

  onKeyword(e) {
    this.setData({ keyword: e.detail.value })
    this.applyFilter()
  },

  clearKeyword() {
    this.setData({ keyword: '' })
    this.applyFilter()
  },

  openUser(e) {
    const d = e.currentTarget.dataset
    if (!d.uid || d.uid === this.data.me.uid) return
    wx.navigateTo({
      url: '/pages/user/user?uid=' + d.uid +
        '&name=' + encodeURIComponent(d.name || '') +
        '&seed=' + encodeURIComponent(d.uid)
    })
  },

  openChat(e) {
    const uid = e.currentTarget.dataset.uid
    if (!uid || uid === this.data.me.uid) return
    wx.showLoading({ title: '打开聊天' })
    api.request('chat.open', { peerUid: uid })
      .then(res => {
        wx.hideLoading()
        const peerName = ((res.peer || {}).nickName) || '聊天'
        wx.navigateTo({
          url: '/pages/chat/chat?id=' + res.convId +
            '&name=' + encodeURIComponent(peerName) +
            '&type=single'
        })
      })
      .catch(err => {
        wx.hideLoading()
        api.toastError(err)
      })
  },

  manageMember(e) {
    const d = e.currentTarget.dataset
    if (!this.data.isOwner || !d.uid || d.uid === this.data.owner || d.uid === this.data.me.uid) return
    wx.showActionSheet({
      itemList: ['设为群主', '移出群聊'],
      success: r => {
        if (r.tapIndex === 0) {
          wx.showModal({
            title: '转让群主',
            content: '转让后你将变成普通成员，且不能撤回',
            confirmColor: '#F25C54',
            success: m => {
              if (!m.confirm) return
              api.request('group.transfer', { convId: this.data.convId, uid: d.uid })
                .then(() => {
                  wx.showToast({ title: '已转让', icon: 'none' })
                  this.load()
                })
                .catch(api.toastError)
            }
          })
          return
        }
        wx.showModal({
          title: '移出群聊',
          content: '把 ' + (d.name || '该成员') + ' 移出群聊？',
          confirmColor: '#F25C54',
          success: m => {
            if (!m.confirm) return
            api.request('group.kick', { convId: this.data.convId, uid: d.uid })
              .then(() => {
                wx.showToast({ title: '已移出', icon: 'none' })
                this.load()
              })
              .catch(api.toastError)
          }
        })
      }
    })
  }
})
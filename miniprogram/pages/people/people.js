const api = require('../../utils/api')
const { avatarOf } = require('../../utils/avatar')
const { relativeTime } = require('../../utils/format')

function decorate(profile, extra) {
  const p = profile || {}
  const av = avatarOf(p.avatarSeed || p.uid, p.nickName || '同学')
  return Object.assign({
    uid: p.uid || '',
    nickName: p.nickName || '同学',
    signature: p.signature || '',
    campus: p.campus || '',
    department: p.department || '',
    schoolName: p.schoolName || '',
    avatarUrl: p.avatarUrl || '',
    avatarText: av.text,
    from: av.from,
    to: av.to
  }, extra || {})
}

Page({
  data: {
    tab: 'new',
    requests: [],
    sent: 0,
    keyword: '',
    results: [],
    searched: false,
    loading: false,
    busying: '',
    error: ''
  },

  onLoad() {
    if (!api.ensureLogin()) return
    this.loadRequests()
  },

  onPullDownRefresh() {
    this.loadRequests().then(() => wx.stopPullDownRefresh())
  },

  switchTab(e) {
    this.setData({ tab: e.currentTarget.dataset.tab })
  },

  loadRequests() {
    return api.request('friend.requests', { box: 'in' })
      .then(res => {
        const requests = (res.requests || []).map(r => decorate(r.profile, {
          id: r.id,
          note: r.note || '',
          timeText: relativeTime(r.createdAt)
        }))
        this.setData({ requests: requests, error: '' })
        return api.request('friend.requests', { box: 'out' })
      })
      .then(res => this.setData({ sent: (res.requests || []).length }))
      .catch(err => this.setData({ error: err.message }))
  },

  onKeyword(e) {
    this.setData({ keyword: e.detail.value })
  },

  search() {
    const keyword = (this.data.keyword || '').trim()
    if (!keyword) {
      this.setData({ results: [], searched: false })
      return
    }
    this.setData({ loading: true })
    api.request('user.search', { keyword: keyword })
      .then(res => {
        const results = (res.users || []).map(row => decorate(row.profile, {
          friend: !!row.friend,
          state: row.friend ? 'friend' : ''
        }))
        this.setData({ results: results, searched: true, loading: false, error: '' })
      })
      .catch(err => this.setData({ loading: false, error: err.message }))
  },

  addFriend(e) {
    const index = Number(e.currentTarget.dataset.index)
    const item = this.data.results[index]
    if (!item || item.state === 'sent' || item.friend) return
    this.setData({ busying: item.uid })
    api.request('friend.request', { toUid: item.uid, source: 'search' })
      .then(() => {
        this.setData({
          ['results[' + index + '].state']: 'sent',
          busying: '',
          sent: this.data.sent + 1
        })
        wx.showToast({ title: '申请已发出', icon: 'none' })
      })
      .catch(err => {
        this.setData({ busying: '' })
        api.toastError(err)
      })
  },

  accept(e) {
    const id = e.currentTarget.dataset.id
    this.setData({ busying: id })
    api.request('friend.accept', { requestId: id })
      .then(() => {
        this.setData({ busying: '' })
        wx.showToast({ title: '已添加', icon: 'none' })
        this.loadRequests()
      })
      .catch(err => {
        this.setData({ busying: '' })
        api.toastError(err)
      })
  },

  reject(e) {
    const id = e.currentTarget.dataset.id
    this.setData({ busying: id })
    api.request('friend.reject', { requestId: id })
      .then(() => {
        this.setData({ busying: '' })
        this.loadRequests()
      })
      .catch(err => {
        this.setData({ busying: '' })
        api.toastError(err)
      })
  },

  openUser(e) {
    const d = e.currentTarget.dataset
    if (!d.uid) return
    wx.navigateTo({
      url: '/pages/user/user?uid=' + d.uid +
        '&name=' + encodeURIComponent(d.name || '') +
        '&seed=' + encodeURIComponent(d.seed || '')
    })
  }
})
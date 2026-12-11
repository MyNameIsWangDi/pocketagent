const api = require('../../utils/api')
const { avatarOf } = require('../../utils/avatar')

const PRESETS = [
  { days: 7, label: '7 天' },
  { days: 30, label: '1 个月' },
  { days: 100, label: '100 天' },
  { days: 365, label: '1 年' },
  { days: 1095, label: '3 年' }
]

Page({
  data: {
    title: '',
    text: '',
    presets: PRESETS,
    days: 30,
    friends: [],
    toUid: '',
    submitting: false
  },

  onLoad() {
    if (!api.ensureLogin()) return
    this.loadFriends()
  },

  loadFriends() {
    api.request('friend.list')
      .then(res => {
        const list = (res.friends || []).map(f => {
          const p = f.profile || {}
          const av = avatarOf(p.avatarSeed || p.uid, p.nickName || '好友')
          return {
            uid: p.uid,
            name: p.nickName || '好友',
            avatarText: av.text,
            from: av.from,
            to: av.to
          }
        })
        this.setData({ friends: list.slice(0, 30) })
      })
      .catch(() => {})
  },

  onTitle(e) {
    this.setData({ title: e.detail.value })
  },

  onText(e) {
    this.setData({ text: e.detail.value })
  },

  pickDays(e) {
    this.setData({ days: Number(e.currentTarget.dataset.days) })
  },

  pickFriend(e) {
    const uid = e.currentTarget.dataset.uid || ''
    this.setData({ toUid: uid })
  },

  submit() {
    if (this.data.submitting) return
    const text = (this.data.text || '').trim()
    if (!text) {
      wx.showToast({ title: '写点想留给未来的话', icon: 'none' })
      return
    }
    this.setData({ submitting: true })
    api.request('capsule.create', {
      title: (this.data.title || '').trim(),
      text: text,
      days: this.data.days,
      toUid: this.data.toUid || ''
    })
      .then(() => {
        wx.showToast({ title: '已封存', icon: 'success' })
        setTimeout(() => wx.navigateBack(), 600)
      })
      .catch(err => {
        this.setData({ submitting: false })
        api.toastError(err)
      })
  }
})
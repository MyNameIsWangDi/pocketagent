const api = require('../../utils/api')
const { avatarOf } = require('../../utils/avatar')

Page({
  data: {
    name: '',
    friends: [],
    selected: {},
    count: 0,
    loading: false,
    saving: false,
    error: ''
  },

  onLoad() {
    if (!api.ensureLogin()) return
    this.load()
  },

  load() {
    this.setData({ loading: true })
    api.request('friend.list')
      .then(res => {
        const friends = (res.friends || []).map(row => {
          const p = row.profile || {}
          const name = p.remark || p.nickName || '同学'
          const av = avatarOf(p.avatarSeed || p.uid, name)
          return {
            uid: p.uid,
            name: name,
            signature: p.signature || p.department || '',
            avatarUrl: p.avatarUrl || '',
            avatarText: av.text,
            from: av.from,
            to: av.to
          }
        })
        this.setData({ friends: friends, loading: false, error: '' })
      })
      .catch(err => this.setData({ loading: false, error: err.message }))
  },

  onName(e) {
    this.setData({ name: e.detail.value })
  },

  toggle(e) {
    const uid = e.currentTarget.dataset.uid
    const selected = Object.assign({}, this.data.selected)
    if (selected[uid]) delete selected[uid]
    else selected[uid] = true
    this.setData({ selected: selected, count: Object.keys(selected).length })
  },

  create() {
    if (this.data.saving) return
    const name = (this.data.name || '').trim()
    if (!name) {
      wx.showToast({ title: '给群起个名字', icon: 'none' })
      return
    }
    const memberUids = Object.keys(this.data.selected)
    this.setData({ saving: true })
    api.request('group.create', { name: name, memberUids: memberUids })
      .then(res => {
        this.setData({ saving: false })
        wx.showToast({ title: '群建好了', icon: 'none' })
        wx.redirectTo({
          url: '/pages/group/group?id=' + res.convId
        })
      })
      .catch(err => {
        this.setData({ saving: false })
        api.toastError(err)
      })
  }
})
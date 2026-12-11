const api = require('../../utils/api')
const { relativeTime } = require('../../utils/format')
const { avatarOf } = require('../../utils/avatar')

Page({
  data: {
    items: [],
    loading: false,
    error: '',
    unread: 0
  },

  onShow() {
    if (!api.ensureLogin()) return
    this.load()
  },

  onPullDownRefresh() {
    this.load().then(() => wx.stopPullDownRefresh())
  },

  load() {
    this.setData({ loading: true })
    return api.request('notify.list')
      .then(res => {
        let unread = 0
        const items = (res.items || []).map(n => {
          const actor = n.actor || {}
          const name = actor.nickName || '有人'
          const av = avatarOf(actor.avatarSeed || actor.uid, name)
          if (!n.read) unread += 1
          return {
            id: n.id,
            type: n.type,
            postId: n.postId || '',
            text: n.text || '',
            preview: n.postPreview || '',
            read: !!n.read,
            timeText: relativeTime(n.createdAt),
            name: name,
            avatarText: av.text,
            from: av.from,
            to: av.to,
            avatarUrl: actor.avatarUrl || ''
          }
        })
        this.setData({ items: items, unread: unread, loading: false, error: '' })
      })
      .catch(err => this.setData({ loading: false, error: err.message }))
  },

  openItem(e) {
    const item = this.data.items[Number(e.currentTarget.dataset.index)]
    if (!item) return
    if (!item.read) {
      api.request('notify.read', { id: item.id }).then(() => this.load()).catch(() => {})
    }
    if (item.postId) {
      wx.navigateTo({ url: '/pages/post/post?id=' + item.postId })
    }
  },

  readAll() {
    if (!this.data.unread) return
    api.request('notify.read', {})
      .then(() => {
        wx.showToast({ title: '已全部读完', icon: 'none' })
        this.load()
      })
      .catch(api.toastError)
  }
})
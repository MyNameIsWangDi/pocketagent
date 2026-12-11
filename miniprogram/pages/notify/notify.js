const api = require('../../utils/api')
const { relativeTime } = require('../../utils/format')
const { avatarOf } = require('../../utils/avatar')

const FILTERS = [
  { key: 'all', label: '全部' },
  { key: 'comment', label: '评论' },
  { key: 'like', label: '点赞' },
  { key: 'mention', label: '提到我' }
]

Page({
  data: {
    items: [],
    all: [],
    filters: FILTERS,
    filter: 'all',
    loading: false,
    error: '',
    unread: 0,
    shownUnread: 0,
    counts: { all: 0, comment: 0, like: 0, mention: 0 }
  },

  onShow() {
    if (!api.ensureLogin()) return
    this.load()
  },

  onPullDownRefresh() {
    this.load().then(() => wx.stopPullDownRefresh())
  },

  load() {
    if (!this.data.all.length) this.setData({ loading: true })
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
        this.setData({ all: items, unread: unread, loading: false, error: '' })
        this.applyFilter()
      })
      .catch(err => this.setData({ loading: false, error: err.message }))
  },

  applyFilter() {
    const key = this.data.filter
    const all = this.data.all
    const list = key === 'all' ? all : all.filter(n => n.type === key)
    const counts = {
      all: all.length,
      comment: all.filter(n => n.type === 'comment').length,
      like: all.filter(n => n.type === 'like').length,
      mention: all.filter(n => n.type === 'mention').length
    }
    this.setData({
      items: list,
      counts: counts,
      shownUnread: list.filter(n => !n.read).length
    })
  },

  pickFilter(e) {
    const key = e.currentTarget.dataset.key
    if (key === this.data.filter) return
    this.setData({ filter: key })
    this.applyFilter()
  },

  openItem(e) {
    const item = this.data.items[Number(e.currentTarget.dataset.index)]
    if (!item) return
    if (!item.read) {
      api.request('notify.read', { id: item.id }).then(() => this.load()).catch(() => {})
    }
    if (item.postId) {
      wx.navigateTo({ url: '/pages/post/post?id=' + item.postId })
    } else if (item.type === 'mention') {
      wx.switchTab({ url: '/pages/messages/messages' })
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
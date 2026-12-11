const api = require('../../utils/api')
const { relativeTime } = require('../../utils/format')

Page({
  data: {
    convId: '',
    canManage: false,
    items: [],
    loading: false,
    error: ''
  },

  onLoad(query) {
    this.setData({
      convId: query.id || '',
      canManage: query.owner === '1'
    })
    if (!api.ensureLogin() || !query.id) return
    this.load()
  },

  onPullDownRefresh() {
    this.load().then(() => wx.stopPullDownRefresh())
  },

  load() {
    this.setData({ loading: true })
    return api.request('group.essence', { convId: this.data.convId, op: 'list' })
      .then(res => {
        const items = (res.items || []).map(it => Object.assign({}, it, {
          timeText: relativeTime(it.createdAt)
        }))
        this.setData({ items: items, loading: false, error: '' })
      })
      .catch(err => this.setData({ loading: false, error: err.message }))
  },

  copyItem(e) {
    const text = e.currentTarget.dataset.text || ''
    if (!text) return
    wx.setClipboardData({
      data: text,
      success: () => wx.showToast({ title: '已复制', icon: 'none' })
    })
  },

  removeItem(e) {
    if (!this.data.canManage) return
    const id = e.currentTarget.dataset.id
    wx.showModal({
      title: '移出群精华',
      content: '把这条内容从群精华里去掉？',
      success: r => {
        if (!r.confirm) return
        api.request('group.essence', {
          convId: this.data.convId,
          op: 'remove',
          messageId: id
        })
          .then(() => {
            wx.showToast({ title: '已移除', icon: 'none' })
            this.load()
          })
          .catch(api.toastError)
      }
    })
  }
})
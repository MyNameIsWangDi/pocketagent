const api = require('../../utils/api')
const { chatTime } = require('../../utils/format')

const DAY = 24 * 3600 * 1000

function fmtDate(ms) {
  if (!ms) return ''
  const d = new Date(ms)
  return d.getFullYear() + '/' + (d.getMonth() + 1) + '/' + d.getDate()
}

Page({
  data: {
    capsules: [],
    all: [],
    filter: 'all',
    filters: [
      { key: 'all', label: '全部' },
      { key: 'waiting', label: '等待中' },
      { key: 'ready', label: '可开启' },
      { key: 'opened', label: '已开启' }
    ],
    loading: false,
    error: '',
    emptyText: '还没有时光胶囊，写一封给未来的自己'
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
    return api.request('capsule.list')
      .then(res => {
        const now = Date.now()
        const list = (res.capsules || []).map(c => {
          const due = !!c.canOpen
          const leftDays = c.unlockAt ? Math.max(0, Math.ceil((c.unlockAt - now) / DAY)) : 0
          let status = 'waiting'
          if (c.opened) status = 'opened'
          else if (due) status = 'ready'
          return Object.assign({}, c, {
            due: due,
            opened: !!c.opened,
            status: status,
            unlockText: fmtDate(c.unlockAt),
            createdText: fmtDate(c.createdAt),
            leftText: due ? '可以开启了' : '还有 ' + leftDays + ' 天',
            whoText: c.toUid ? (c.mine ? '寄给 ' + (c.toName || '对方') : '来自 ' + (c.fromName || '对方')) : '寄给未来的自己',
            reveal: due || c.opened
          })
        })
        this.setData({ all: list, loading: false, error: '' })
        this.applyFilter()
      })
      .catch(err => this.setData({ loading: false, error: err.message }))
  },

  applyFilter() {
    const key = this.data.filter
    const all = this.data.all
    const list = key === 'all' ? all : all.filter(c => c.status === key)
    const texts = {
      all: '还没有时光胶囊，写一封给未来的自己',
      waiting: '没有还在等待开启的胶囊',
      ready: '暂时没有到期的胶囊',
      opened: '还没有开启过任何胶囊'
    }
    this.setData({ capsules: list, emptyText: texts[key] || '' })
  },

  pickFilter(e) {
    this.setData({ filter: e.currentTarget.dataset.key })
    this.applyFilter()
  },

  openCapsule(e) {
    const id = e.currentTarget.dataset.id
    const item = this.data.all.find(c => c.id === id)
    if (!item) return
    if (item.opened) {
      wx.showModal({
        title: item.title || '时光胶囊',
        content: item.text,
        showCancel: false,
        confirmText: '合上'
      })
      return
    }
    if (!item.due) {
      wx.showToast({ title: item.leftText, icon: 'none' })
      return
    }
    wx.showModal({
      title: '开启这封胶囊？',
      content: '开启后会立刻看到里面的内容',
      confirmText: '开启',
      success: r => {
        if (!r.confirm) return
        api.request('capsule.open', { capsuleId: id })
          .then(res => {
            wx.showModal({
              title: item.title || '时光胶囊',
              content: res.text || item.text,
              showCancel: false,
              confirmText: '收下'
            })
            this.load()
          })
          .catch(api.toastError)
      }
    })
  },

  goCreate() {
    wx.navigateTo({ url: '/pages/capsulecreate/capsulecreate' })
  }
})
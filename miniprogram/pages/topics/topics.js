const api = require('../../utils/api')

Page({
  data: {
    hot: [],
    followed: [],
    keyword: '',
    loading: false,
    error: ''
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
    return api.request('feed.hot', {})
      .then(res => {
        const hot = (res.tags || [])
          .filter(t => t && t.tag)
          .map((t, i) => ({
            tag: String(t.tag).replace(/^#/, ''),
            count: t.count || 0,
            rank: i + 1
          }))
        this.setData({ hot: hot })
        return api.request('feed.topics')
      })
      .then(res => {
        const list = (res && res.topics) || []
        this.setData({
          followed: list.map(t => String(t).replace(/^#/, '')),
          loading: false,
          error: ''
        })
      })
      .catch(err => this.setData({ loading: false, error: err.message }))
  },

  onKeyword(e) {
    this.setData({ keyword: e.detail.value })
  },

  searchTopic() {
    const tag = (this.data.keyword || '').trim().replace(/^#/, '')
    if (!tag) return
    wx.navigateTo({ url: '/pages/topic/topic?tag=' + encodeURIComponent(tag) })
  },

  openTopic(e) {
    const tag = e.currentTarget.dataset.tag
    if (!tag) return
    wx.navigateTo({ url: '/pages/topic/topic?tag=' + encodeURIComponent(tag) })
  },

  unfollow(e) {
    const tag = e.currentTarget.dataset.tag
    wx.showModal({
      title: '取消关注',
      content: '不再关注 #' + tag + '？',
      success: r => {
        if (!r.confirm) return
        api.request('feed.topicFollow', { tag: tag, follow: false })
          .then(() => {
            this.setData({ followed: this.data.followed.filter(t => t !== tag) })
            wx.showToast({ title: '已取消', icon: 'none' })
          })
          .catch(api.toastError)
      }
    })
  }
})
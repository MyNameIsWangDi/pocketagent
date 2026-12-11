const api = require('../../utils/api')
const { relativeTime } = require('../../utils/format')
const { avatarOf } = require('../../utils/avatar')

function yuan(cents) {
  if (!cents) return ''
  return (cents / 100).toFixed(cents % 100 === 0 ? 0 : 1)
}

Page({
  data: {
    id: '',
    dish: null,
    dist: [],
    reviews: [],
    myScore: 0,
    myText: '',
    myImages: [],
    submitting: false,
    loading: false,
    error: ''
  },

  onLoad(query) {
    this.setData({ id: query.id || '' })
    wx.setNavigationBarTitle({ title: decodeURIComponent(query.name || '菜品') })
    if (!api.ensureLogin() || !query.id) return
    this.load()
  },

  onPullDownRefresh() {
    this.load().then(() => wx.stopPullDownRefresh())
  },

  load() {
    this.setData({ loading: true })
    return api.request('dish.detail', { dishId: this.data.id })
      .then(res => {
        const dish = res.dish || {}
        const rawDist = res.distribution || {}
        const total = Object.keys(rawDist).reduce((sum, k) => sum + (rawDist[k] || 0), 0)
        const dist = [5, 4, 3, 2, 1].map(score => {
          const value = rawDist[score] || rawDist[String(score)] || 0
          return {
            score: score,
            value: value,
            percent: total ? Math.round((value / total) * 100) : 0
          }
        })
        const reviews = (res.reviews || []).map(r => {
          const author = r.author || {}
          const name = author.nickName || '同学'
          const av = avatarOf(author.avatarSeed || author.uid, name)
          return {
            id: r.id,
            score: r.score,
            stars: '★★★★★'.slice(0, r.score),
            text: r.text || '',
            images: r.images || [],
            timeText: relativeTime(r.createdAt),
            name: name,
            avatarUrl: author.avatarUrl || '',
            avatarText: av.text,
            from: av.from,
            to: av.to,
            uid: author.uid || '',
            mine: !!r.mine
          }
        })
        const mine = res.mine || {}
        this.setData({
          dish: Object.assign({}, dish, {
            priceText: yuan(dish.priceCents),
            ratingText: dish.ratingAvg ? dish.ratingAvg.toFixed(1) : '暂无',
            cover: (dish.images && dish.images[0]) || '',
            tagText: (dish.tags || []).join(' · ')
          }),
          dist: dist,
          reviews: reviews,
          myScore: mine.score || 0,
          myText: mine.text || '',
          myImages: mine.images || [],
          loading: false,
          error: ''
        })
      })
      .catch(err => this.setData({ loading: false, error: err.message }))
  },

  pickScore(e) {
    this.setData({ myScore: Number(e.currentTarget.dataset.score) })
  },

  onText(e) {
    this.setData({ myText: e.detail.value })
  },

  chooseImages() {
    const left = 9 - this.data.myImages.length
    if (left <= 0) {
      wx.showToast({ title: '最多 9 张', icon: 'none' })
      return
    }
    wx.chooseMedia({
      count: left,
      mediaType: ['image'],
      sizeType: ['compressed'],
      success: res => {
        const paths = res.tempFiles.map(f => f.tempFilePath)
        this.setData({ myImages: this.data.myImages.concat(paths) })
      }
    })
  },

  removeImage(e) {
    const index = Number(e.currentTarget.dataset.index)
    const list = this.data.myImages.slice()
    list.splice(index, 1)
    this.setData({ myImages: list })
  },

  previewImage(e) {
    const urls = e.currentTarget.dataset.urls || []
    const current = e.currentTarget.dataset.url
    if (!urls.length) return
    wx.previewImage({ current: current, urls: urls })
  },

  submit() {
    if (this.data.submitting) return
    if (!this.data.myScore) {
      wx.showToast({ title: '先点个星级', icon: 'none' })
      return
    }
    const images = this.data.myImages
    const pending = images.filter(p => p.indexOf('http') !== 0)
    this.setData({ submitting: true })
    wx.showLoading({ title: '提交中' })
    const uploads = pending.map(path => api.uploadFile(path, 'image', 'image/jpeg'))
    Promise.all(uploads)
      .then(ids => {
        const ready = images.filter(p => p.indexOf('http') === 0).concat(ids)
        return api.request('dish.review.submit', {
          dishId: this.data.id,
          score: this.data.myScore,
          text: (this.data.myText || '').trim(),
          images: ready
        })
      })
      .then(() => {
        wx.hideLoading()
        this.setData({ submitting: false })
        wx.showToast({ title: '评价已发布', icon: 'none' })
        this.load()
      })
      .catch(err => {
        wx.hideLoading()
        this.setData({ submitting: false })
        api.toastError(err)
      })
  },

  report() {
    wx.showActionSheet({
      itemList: ['菜品信息有误', '不是这个食堂的菜', '其他原因'],
      success: r => {
        const reasons = ['信息有误', '食堂不对', '其他']
        api.request('dish.report', { dishId: this.data.id, reason: reasons[r.tapIndex] || '其他' })
          .then(res => {
            wx.showToast({ title: res.hidden ? '已提交，菜品被暂时隐藏' : '已收到反馈', icon: 'none' })
          })
          .catch(api.toastError)
      }
    })
  },

  openUser(e) {
    const d = e.currentTarget.dataset
    if (!d.uid) return
    wx.navigateTo({ url: '/pages/user/user?uid=' + d.uid + '&name=' + encodeURIComponent(d.name || '') })
  }
})
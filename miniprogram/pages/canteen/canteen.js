const api = require('../../utils/api')
const { count } = require('../../utils/format')

function yuan(cents) {
  if (!cents) return ''
  return (cents / 100).toFixed(cents % 100 === 0 ? 0 : 1)
}

Page({
  data: {
    canteens: [],
    hot: [],
    schoolName: '',
    needSchool: false,
    keyword: '',
    schoolKeyword: '',
    schools: [],
    picking: false,
    loading: false,
    error: ''
  },

  onLoad() {
    if (!api.ensureLogin()) return
    this.load()
  },

  onShow() {
    if (this.loaded) this.load()
  },

  onPullDownRefresh() {
    this.load().then(() => wx.stopPullDownRefresh())
  },

  load() {
    this.setData({ loading: true })
    const payload = {}
    if (this.data.keyword) payload.keyword = this.data.keyword
    return api.request('canteen.list', payload)
      .then(res => {
        const canteens = (res.canteens || []).map(c => Object.assign({}, c, {
          initial: (c.name || '食').slice(0, 1),
          ratingText: c.ratingAvg ? c.ratingAvg.toFixed(1) : '暂无评分',
          ratingPeople: count(c.ratingCount)
        }))
        const hot = (res.hotDishes || []).map(d => Object.assign({}, d, {
          cover: (d.images && d.images[0]) || '',
          ratingText: d.ratingAvg ? d.ratingAvg.toFixed(1) : '新',
          priceText: yuan(d.priceCents)
        }))
        this.loaded = true
        this.setData({
          canteens: canteens,
          hot: hot,
          schoolName: res.schoolName || '',
          needSchool: !!res.needSchool,
          loading: false,
          error: ''
        })
      })
      .catch(err => this.setData({ loading: false, error: err.message }))
  },

  onKeyword(e) {
    this.setData({ keyword: e.detail.value })
  },

  onSchoolKeyword(e) {
    this.setData({ schoolKeyword: e.detail.value })
  },

  togglePicking() {
    const picking = !this.data.picking
    this.setData({ picking: picking })
    if (picking && !this.data.schools.length) this.searchSchools()
  },

  searchSchools() {
    api.request('school.list', { keyword: (this.data.schoolKeyword || '').trim(), limit: 40 })
      .then(res => this.setData({ schools: res.schools || [] }))
      .catch(api.toastError)
  },

  bindSchool(e) {
    const school = this.data.schools[Number(e.currentTarget.dataset.index)]
    if (!school) return
    api.request('school.bind', { schoolId: school.id })
      .then(res => {
        const app = getApp()
        if (res.profile) app.globalData.profile = res.profile
        wx.showToast({ title: '已绑定 ' + (school.shortName || school.name), icon: 'none' })
        this.setData({ picking: false, schools: [], schoolKeyword: '' })
        this.load()
      })
      .catch(api.toastError)
  },

  openCanteen(e) {
    const { id, name } = e.currentTarget.dataset
    wx.navigateTo({ url: '/pages/canteendetail/canteendetail?id=' + id + '&name=' + encodeURIComponent(name || '') })
  },

  openDish(e) {
    const { id, name } = e.currentTarget.dataset
    wx.navigateTo({ url: '/pages/dish/dish?id=' + id + '&name=' + encodeURIComponent(name || '') })
  },

  addCanteen() {
    wx.showModal({
      title: '添加食堂',
      editable: true,
      placeholderText: '食堂名称，例如「第三食堂」',
      success: r => {
        if (!r.confirm) return
        const name = (r.content || '').trim()
        if (!name) return
        wx.showModal({
          title: '有几层？',
          editable: true,
          placeholderText: '填数字，默认 1 层',
          success: r2 => {
            if (!r2.confirm) return
            const floors = parseInt(r2.content, 10) || 1
            api.request('canteen.create', { name: name, floors: floors })
              .then(res => {
                wx.showToast({ title: res.created ? '已添加' : '这个食堂已存在', icon: 'none' })
                this.load()
              })
              .catch(api.toastError)
          }
        })
      }
    })
  },

  goPublish() {
    wx.switchTab({ url: '/pages/index/index' })
  }
})
const api = require('../../utils/api')

Page({
  data: {
    canteenId: '',
    canteenName: '',
    floors: 1,
    floorOptions: [1],
    name: '',
    floor: 1,
    stall: '',
    price: '',
    tags: '',
    images: [],
    matches: [],
    saving: false
  },

  onLoad(query) {
    const floors = Number(query.floors) || 1
    const floorOptions = []
    for (let i = 1; i <= floors; i++) floorOptions.push(i)
    const floor = Math.min(Number(query.floor) || 1, floors)
    this.setData({
      canteenId: query.canteenId || '',
      canteenName: decodeURIComponent(query.canteenName || ''),
      floors: floors,
      floorOptions: floorOptions,
      floor: floor
    })
  },

  onName(e) {
    this.setData({ name: e.detail.value, matches: [] })
  },

  checkName() {
    const name = (this.data.name || '').trim()
    if (name.length < 2) return
    api.request('dish.lookup', { canteenId: this.data.canteenId, name: name })
      .then(res => {
        const matches = (res.matches || []).map(m => Object.assign({}, m, {
          ratingText: m.ratingAvg ? m.ratingAvg.toFixed(1) : '新'
        }))
        this.setData({ matches: matches })
      })
      .catch(() => {})
  },

  pickFloor(e) {
    this.setData({ floor: Number(e.currentTarget.dataset.floor) })
  },

  onStall(e) {
    this.setData({ stall: e.detail.value })
  },

  onPrice(e) {
    this.setData({ price: e.detail.value })
  },

  onTags(e) {
    this.setData({ tags: e.detail.value })
  },

  chooseImages() {
    const left = 3 - this.data.images.length
    if (left <= 0) return
    wx.chooseMedia({
      count: left,
      mediaType: ['image'],
      sizeType: ['compressed'],
      success: res => {
        this.setData({ images: this.data.images.concat(res.tempFiles.map(f => f.tempFilePath)) })
      }
    })
  },

  removeImage(e) {
    const index = Number(e.currentTarget.dataset.index)
    const images = this.data.images.slice()
    images.splice(index, 1)
    this.setData({ images: images })
  },

  openMatch(e) {
    const { id, name } = e.currentTarget.dataset
    wx.redirectTo({ url: '/pages/dish/dish?id=' + id + '&name=' + encodeURIComponent(name || '') })
  },

  submit() {
    if (this.data.saving) return
    const name = (this.data.name || '').trim()
    if (!name) {
      wx.showToast({ title: '请填写菜名', icon: 'none' })
      return
    }
    const priceYuan = parseFloat(this.data.price)
    const priceCents = isNaN(priceYuan) ? 0 : Math.round(priceYuan * 100)
    const tags = (this.data.tags || '')
      .split(/[,，、\s]+/)
      .map(t => t.trim())
      .filter(Boolean)
      .slice(0, 6)
    this.setData({ saving: true })
    wx.showLoading({ title: '保存中' })
    Promise.all(this.data.images.map(path => api.uploadFile(path, 'image', 'image/jpeg')))
      .then(ids => api.request('dish.create', {
        canteenId: this.data.canteenId,
        name: name,
        floor: this.data.floor,
        stall: (this.data.stall || '').trim(),
        priceCents: priceCents,
        tags: tags,
        images: ids
      }))
      .then(res => {
        wx.hideLoading()
        this.setData({ saving: false })
        const dish = res.dish || {}
        wx.showToast({ title: res.created ? '已添加' : '这道菜已存在，去评价', icon: 'none' })
        setTimeout(() => {
          wx.redirectTo({
            url: '/pages/dish/dish?id=' + dish.id + '&name=' + encodeURIComponent(dish.name || name)
          })
        }, 600)
      })
      .catch(err => {
        wx.hideLoading()
        this.setData({ saving: false })
        api.toastError(err)
      })
  }
})
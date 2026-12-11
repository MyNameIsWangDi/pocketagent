const api = require('../../utils/api')

const SORTS = [
  { key: 'recommend', label: '推荐' },
  { key: 'score', label: '评分' },
  { key: 'cheap', label: '便宜' },
  { key: 'new', label: '最新' }
]

function yuan(cents) {
  if (!cents) return ''
  return (cents / 100).toFixed(cents % 100 === 0 ? 0 : 1)
}

Page({
  data: {
    id: '',
    canteen: null,
    dishes: [],
    floor: 0,
    floors: [0],
    sort: 'recommend',
    sorts: SORTS,
    loading: false,
    error: ''
  },

  onLoad(query) {
    this.setData({ id: query.id || '' })
    wx.setNavigationBarTitle({ title: decodeURIComponent(query.name || '食堂') })
    if (!api.ensureLogin() || !query.id) return
    this.load()
  },

  onPullDownRefresh() {
    this.load().then(() => wx.stopPullDownRefresh())
  },

  load() {
    this.setData({ loading: true })
    const payload = { canteenId: this.data.id, sort: this.data.sort }
    if (this.data.floor) payload.floor = this.data.floor
    return api.request('canteen.detail', payload)
      .then(res => {
        const canteen = res.canteen || null
        const list = (res.dishes || []).map(d => Object.assign({}, d, {
          cover: (d.images && d.images[0]) || '',
          initial: (d.name || '菜').slice(0, 1),
          ratingText: d.ratingAvg ? d.ratingAvg.toFixed(1) : '新',
          priceText: yuan(d.priceCents),
          tagText: (d.tags || []).join(' · ')
        }))
        const floors = [0]
        const total = canteen ? canteen.floors : 1
        for (let i = 1; i <= total; i++) floors.push(i)
        this.setData({
          canteen: canteen ? Object.assign({}, canteen, { initial: (canteen.name || '食').slice(0, 1) }) : null,
          dishes: list,
          floors: floors,
          loading: false,
          error: ''
        })
      })
      .catch(err => this.setData({ loading: false, error: err.message }))
  },

  pickFloor(e) {
    const floor = Number(e.currentTarget.dataset.floor)
    if (floor === this.data.floor) return
    this.setData({ floor: floor })
    this.load()
  },

  pickSort(e) {
    const sort = e.currentTarget.dataset.sort
    if (sort === this.data.sort) return
    this.setData({ sort: sort })
    this.load()
  },

  openDish(e) {
    const { id, name } = e.currentTarget.dataset
    wx.navigateTo({ url: '/pages/dish/dish?id=' + id + '&name=' + encodeURIComponent(name || '') })
  },

  addDish() {
    const c = this.data.canteen || {}
    wx.navigateTo({
      url: '/pages/dishcreate/dishcreate?canteenId=' + this.data.id +
        '&canteenName=' + encodeURIComponent(c.name || '') +
        '&floors=' + (c.floors || 1) +
        '&floor=' + (this.data.floor || 1)
    })
  }
})
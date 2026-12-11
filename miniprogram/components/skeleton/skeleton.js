Component({
  properties: {
    kind: { type: String, value: 'list' },
    count: { type: Number, value: 4 },
    theme: { type: String, value: 'light' }
  },

  data: {
    items: [0, 1, 2, 3]
  },

  observers: {
    count: function (n) {
      const total = Math.max(1, Math.min(10, Number(n) || 4))
      const list = []
      for (let i = 0; i < total; i++) list.push(i)
      this.setData({ items: list })
    }
  }
})
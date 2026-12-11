const { API_BASE } = require('../config')

const TOKEN_KEY = 'pa_token'
const PROFILE_KEY = 'pa_profile'

function token() {
  return wx.getStorageSync(TOKEN_KEY) || ''
}

function saveSession(tk, profile) {
  if (tk) wx.setStorageSync(TOKEN_KEY, tk)
  if (profile) wx.setStorageSync(PROFILE_KEY, profile)
}

function clearSession() {
  wx.removeStorageSync(TOKEN_KEY)
  wx.removeStorageSync(PROFILE_KEY)
}

function cachedProfile() {
  return wx.getStorageSync(PROFILE_KEY) || null
}

function request(action, data, options) {
  const opt = options || {}
  return new Promise((resolve, reject) => {
    wx.request({
      url: API_BASE + '/social',
      method: 'POST',
      timeout: opt.timeout || 20000,
      header: { 'content-type': 'application/json' },
      data: Object.assign({}, data || {}, { action: action, token: token() }),
      success(res) {
        const body = res.data || {}
        if (res.statusCode === 401 || body.reason === 'NOT_LOGGED_IN') {
          clearSession()
          wx.reLaunch({ url: '/pages/login/login' })
          reject(new Error('登录已失效，请重新登录'))
          return
        }
        if (body.ok) {
          if (body.profile && action === 'auth.me') saveSession('', body.profile)
          resolve(body)
          return
        }
        reject(new Error(body.message || body.reason || '请求失败'))
      },
      fail(err) {
        reject(new Error('连不上服务器：' + ((err && err.errMsg) || '网络异常')))
      }
    })
  })
}

function ensureLogin() {
  if (!token()) {
    wx.reLaunch({ url: '/pages/login/login' })
    return false
  }
  return true
}

function toastError(err) {
  wx.showToast({ title: (err && err.message) || '操作失败', icon: 'none', duration: 2200 })
}

/** 上传本地文件，返回服务端 fileId（可直接用于 images 或聊天 imageUrl）。 */
function uploadFile(filePath, kind, mime, extOverride) {
  const size = (() => {
    try {
      return wx.getFileSystemManager().statSync(filePath).size || 0
    } catch (e) {
      return 0
    }
  })()
  let ext = (filePath.split('.').pop() || 'jpg').toLowerCase()
  if (extOverride) ext = String(extOverride).toLowerCase()
  return request('media.prepare', {
    kind: kind || 'image',
    ext: ext,
    mime: mime || 'image/jpeg',
    size: size
  }).then(res => {
    return new Promise((resolve, reject) => {
      wx.getFileSystemManager().readFile({
        filePath: filePath,
        success(read) {
          wx.request({
            url: res.uploadUrl,
            method: 'PUT',
            data: read.data,
            header: { 'content-type': mime || 'image/jpeg' },
            success(upload) {
              if (upload.statusCode >= 200 && upload.statusCode < 300) resolve(res.fileId)
              else reject(new Error('上传失败(' + upload.statusCode + ')'))
            },
            fail() { reject(new Error('上传中断')) }
          })
        },
        fail() { reject(new Error('读取文件失败')) }
      })
    })
  })
}

module.exports = {
  API_BASE,
  request,
  ensureLogin,
  saveSession,
  clearSession,
  token,
  cachedProfile,
  uploadFile,
  toastError
}

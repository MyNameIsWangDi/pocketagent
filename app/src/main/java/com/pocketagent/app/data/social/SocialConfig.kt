package com.pocketagent.app.data.social

/**
 * 社交后端地址。
 *
 * 腾讯云 CloudBase 环境 cloud1-d2gxwbzng4fbee140 里的 Event 云函数 social，
 * 通过 HTTP 网关路由 /social 暴露给 App（见 queryGateway listRoutes）。
 * 换环境时只改这一处。
 */
object SocialConfig {
    const val ENDPOINT: String =
        "https://cloud1-d2gxwbzng4fbee140-1528182947.ap-shanghai.app.tcloudbase.com/social"
}

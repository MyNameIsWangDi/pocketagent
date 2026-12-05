package com.pocketagent.app.data.social

/**
 * 社交后端地址。
 *
 * 腾讯云 CloudBase 环境 alternative-crawdad-d9bb1b35f17b（体验版）里的 Event 云函数 social，
 * 通过 HTTP 访问服务路径 /social 暴露给 App。
 * 换环境时只改这一处。
 */
object SocialConfig {
    const val ENDPOINT: String =
        "https://alternative-crawdad-d9bb1b35f17b.service.tcloudbase.com/social"
}

package com.pocketagent.app.data.connectors

import com.pocketagent.app.data.local.AppConnectorEntity

/**
 * 内置「连接应用」定义（开放平台 OAuth 版）。
 *
 * 抖音开放平台：
 *  - 授权页 https://open.douyin.com/platform/oauth/connect/
 *      ?client_key=…&response_type=code&scope=…&redirect_uri=…&state=…
 *  - 换 token POST https://open.douyin.com/oauth/access_token/
 *      client_key / client_secret / code / grant_type=authorization_code
 *  - 刷新   POST https://open.douyin.com/oauth/refresh_token/
 *      client_key / grant_type=refresh_token / refresh_token
 *  - 调 API  GET https://open.douyin.com{path}?open_id=…&access_token=…
 *
 * 注意：client_key / client_secret 需要用户在抖音开放平台创建应用后填写，
 * 回调地址必须与后台登记的完全一致。
 */
object BuiltInConnectors {

    const val KEY_DOUYIN = "douyin"

    /** 默认回调：用 App 自己的 deeplink scheme，抖音后台需登记同样的地址。 */
    const val DEFAULT_REDIRECT = "pocketagent://connector/oauth"

    val all: List<AppConnectorEntity> by lazy {
        listOf(
            AppConnectorEntity(
                key = KEY_DOUYIN,
                name = "抖音",
                emoji = "🎵",
                description = "抖音开放平台：授权后可读取账号信息、视频列表与数据（需在开放平台创建应用并填 client_key）",
                authType = "oauth",
                authorizeUrl = "https://open.douyin.com/platform/oauth/connect/",
                tokenUrl = "https://open.douyin.com/oauth/access_token/",
                refreshUrl = "https://open.douyin.com/oauth/refresh_token/",
                scopes = "user_info,video.list,data.external.user",
                redirectUri = DEFAULT_REDIRECT,
                apiBase = "https://open.douyin.com",
                actionsJson = DOUYIN_ACTIONS,
                builtIn = true,
                enabled = true
            )
        )
    }

    fun byKey(key: String): AppConnectorEntity? = all.firstOrNull { it.key == key }

    // ---------------------------------------------------------------- 抖音动作

    /**
     * 动作定义：method + path + 是否必须 open_id + 参数列表。
     * access_token 由客户端统一注入，不需要写在这里。
     */
    private val DOUYIN_ACTIONS = """
    [
      {
        "action": "user_info",
        "label": "读取我的账号信息",
        "desc": "昵称、头像、粉丝数、关注数等",
        "method": "GET",
        "path": "/oauth/userinfo/",
        "needOpenId": false,
        "params": []
      },
      {
        "action": "video_list",
        "label": "我的视频列表",
        "desc": "分页读取自己发布的视频（标题、点赞、评论、播放数）",
        "method": "GET",
        "path": "/api/douyin/v1/video/video_list/",
        "needOpenId": true,
        "params": ["cursor", "count"]
      },
      {
        "action": "video_data",
        "label": "单条视频数据",
        "desc": "指定 item_id 的视频统计数据",
        "method": "GET",
        "path": "/api/douyin/v1/video/video_data/",
        "needOpenId": true,
        "params": ["item_ids"]
      },
      {
        "action": "user_fans",
        "label": "粉丝数据",
        "desc": "粉丝总数与新增趋势",
        "method": "GET",
        "path": "/api/douyin/v1/user/fans_data/",
        "needOpenId": true,
        "params": []
      },
      {
        "action": "following_list",
        "label": "关注列表",
        "desc": "我关注的账号",
        "method": "GET",
        "path": "/api/douyin/v1/user/following/",
        "needOpenId": true,
        "params": ["cursor", "count"]
      },
      {
        "action": "raw_api",
        "label": "自定义 API 调用",
        "desc": "高级用法：直接传 path 与 query，自行调用开放平台任意 GET 接口",
        "method": "GET",
        "path": "",
        "needOpenId": false,
        "params": ["path", "query"]
      }
    ]
    """.trimIndent()
}

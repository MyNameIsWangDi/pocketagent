package com.pocketagent.app.data.social

import android.content.Context

/** 长期身份凭证：token + uid 存本地，重装/清数据才会重新注册。 */
class SocialSession(context: Context) {
    private val prefs = context.getSharedPreferences("pocket_social_session", Context.MODE_PRIVATE)

    var token: String?
        get() = prefs.getString(KEY_TOKEN, null)
        set(value) = prefs.edit().putString(KEY_TOKEN, value).apply()

    var uid: String
        get() = prefs.getString(KEY_UID, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_UID, value).apply()

    var selfNick: String
        get() = prefs.getString(KEY_NICK, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_NICK, value).apply()

    fun clear() = prefs.edit().clear().apply()

    private companion object {
        const val KEY_TOKEN = "token"
        const val KEY_UID = "uid"
        const val KEY_NICK = "nick"
    }
}

package com.pocketagent.app.data.social

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 未成年人模式：监护人可在设置里开启。
 * 开启后隐藏交易与竞价入口，并限制陌生人私聊（服务端已有隐私开关配合）。
 */
object MinorModeStore {
    private const val PREFS = "minor_mode"
    private const val KEY_ENABLED = "enabled"

    @Volatile
    private var state: MutableStateFlow<Boolean>? = null

    private fun stateFlow(context: Context): MutableStateFlow<Boolean> {
        state?.let { return it }
        synchronized(this) {
            state?.let { return it }
            val enabled = context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_ENABLED, false)
            return MutableStateFlow(enabled).also { state = it }
        }
    }

    fun flow(context: Context): StateFlow<Boolean> = stateFlow(context)

    fun isEnabled(context: Context): Boolean = stateFlow(context).value

    fun setEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
        stateFlow(context).value = enabled
    }
}
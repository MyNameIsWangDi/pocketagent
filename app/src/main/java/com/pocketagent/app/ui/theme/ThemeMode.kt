package com.pocketagent.app.ui.theme

import android.content.Context
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** 三种主题模式：跟随系统 / 浅色 / 深色。 */
enum class ThemeMode(val label: String, val storageKey: String) {
    SYSTEM("跟随系统", "system"),
    LIGHT("浅色", "light"),
    DARK("深色", "dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: SYSTEM
    }
}

object ThemePreference {
    private const val PREFS = "pocket_agent_prefs"
    private const val KEY_THEME_MODE = "theme_mode"

    fun load(context: Context): ThemeMode =
        ThemeMode.fromKey(
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_THEME_MODE, ThemeMode.SYSTEM.storageKey)
        )

    fun save(context: Context, mode: ThemeMode) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE, mode.storageKey)
            .apply()
    }
}

/**
 * 霜蓝「浅色」主题 token（取自 旅游攻略app FrostBlue）。
 */
object FrostLightPalette {
    val bg = Color(0xFFF3F4FC)
    val surface = Color(0xFFFFFFFF)
    val surface2 = Color(0xFFF7F8FD)
    val line = Color(0xFFE2E4F1)
    val ink = Color(0xFF1B1D2E)
    val inkSub = Color(0xFF6A6E8C)
    val inkFaint = Color(0xFF9CA0BA)
    val brand = Color(0xFF4A5FE0)
    val brandStrong = Color(0xFF3B4CC4)
    val brandMid = Color(0xFF5B6BE8)
    val brandSoft = Color(0xFFF4F5FE)
    val coral = Color(0xFFFF7A5C)
    val coralSoft = Color(0xFFFFEDE8)
    val success = Color(0xFF4FC08A)
    val danger = Color(0xFFD64545)
    val track = Color(0xFFE9EBF7)

    val pageBackground: Brush = Brush.verticalGradient(
        colors = listOf(Color(0xFFF3F4FC), Color(0xFFF7F8FD), Color(0xFFFBFCFF))
    )
    val accentGradient: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFF5B6BE8), Color(0xFF4A5FE0))
    )
    val coralGradient: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFFFF8F74), Color(0xFFFF6A4C))
    )
    val heroGradient: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFF33408F), Color(0xFF1E2557))
    )
}

/**
 * 深色「星潮」主题 token（取自 lvyou theme-aurora）：深夜蓝底 + 青蓝霓虹 + 樱花粉 CTA。
 */
object FrostDarkPalette {
    val bg = Color(0xFF070B1A)
    val surface = Color(0xFF121A34)
    val surface2 = Color(0xFF1E2A4C)
    val line = Color(0x2996BEFF)
    val ink = Color(0xFFF3F7FF)
    val inkSub = Color(0xFFA9B8E6)
    val inkFaint = Color(0xFF6D7EA8)
    val brand = Color(0xFF7CE7FF)
    val brandStrong = Color(0xFF4AA8FF)
    val brandMid = Color(0xFF6FC3FF)
    val brandSoft = Color(0x127CE7FF)
    val coral = Color(0xFFFF9BC8)
    val coralSoft = Color(0x24FF9BC8)
    val success = Color(0xFF5FE3B0)
    val danger = Color(0xFFFF7FA0)
    val track = Color(0x247CE7FF)

    val pageBackground: Brush = Brush.verticalGradient(
        colors = listOf(Color(0xFF070B1A), Color(0xFF0A1024), Color(0xFF0D142C))
    )
    val accentGradient: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFF7CE7FF), Color(0xFF4AA8FF))
    )
    val coralGradient: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFFFFB3D6), Color(0xFFFF9BC8))
    )
    val heroGradient: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFF101A38), Color(0xFF203460))
    )
}

package com.polatae.schedulewidget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color

data class WidgetThemeColors(
    val isDark: Boolean,
    val bgColor: Int,
    val titleColor: Int,
    val subTextColor: Int,
    val mutedTextColor: Int,
    val accentColor: Int,
    val badgeBgRes: Int,
    val badgeTextColor: Int
)

object ThemeHelper {
    private const val PREFS_NAME = "schedule_widget_theme_prefs"
    const val KEY_MODE = "theme_mode"       // "auto", "dark", "light"
    const val KEY_ACCENT = "accent_color"   // "gold", "blue", "purple", "green", "pink"
    const val KEY_OPACITY = "bg_opacity"    // "solid", "semi", "glass"

    fun savePrefs(context: Context, mode: String, accent: String, opacity: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_MODE, mode)
            .putString(KEY_ACCENT, accent)
            .putString(KEY_OPACITY, opacity)
            .apply()
    }

    fun getMode(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_MODE, "auto") ?: "auto"

    fun getAccent(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_ACCENT, "gold") ?: "gold"

    fun getOpacity(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_OPACITY, "solid") ?: "solid"

    fun resolveColors(context: Context): WidgetThemeColors {
        val mode = getMode(context)
        val accentKey = getAccent(context)
        val opacityKey = getOpacity(context)

        val systemNight = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val isDark = when (mode) {
            "dark" -> true
            "light" -> false
            else -> systemNight
        }

        val alphaHex = when (opacityKey) {
            "semi" -> "BF"   // ~75%
            "glass" -> "80"  // ~50%
            else -> "EB"     // ~92%
        }

        val bgHex = if (isDark) "#${alphaHex}1C1C1E" else "#${alphaHex}FFFFFF"
        val bgColor = Color.parseColor(bgHex)

        val accentColor = if (isDark) {
            when (accentKey) {
                "blue" -> Color.parseColor("#64A8FF")
                "purple" -> Color.parseColor("#C4B5FD")
                "green" -> Color.parseColor("#6EE7B7")
                "pink" -> Color.parseColor("#F9A8D4")
                else -> Color.parseColor("#F5D08A")
            }
        } else {
            when (accentKey) {
                "blue" -> Color.parseColor("#0066CC")
                "purple" -> Color.parseColor("#6D28D9")
                "green" -> Color.parseColor("#047857")
                "pink" -> Color.parseColor("#BE185D")
                else -> Color.parseColor("#B45309")
            }
        }

        return if (isDark) {
            WidgetThemeColors(
                isDark = true,
                bgColor = bgColor,
                titleColor = Color.parseColor("#FFFFFF"),
                subTextColor = Color.parseColor("#E5E5EA"),
                mutedTextColor = Color.parseColor("#D1D1D6"),
                accentColor = accentColor,
                badgeBgRes = R.drawable.bg_badge_rounded,
                badgeTextColor = Color.parseColor("#FFFFFF")
            )
        } else {
            WidgetThemeColors(
                isDark = false,
                bgColor = bgColor,
                titleColor = Color.parseColor("#1C1C1E"),
                subTextColor = Color.parseColor("#3A3A3C"),
                mutedTextColor = Color.parseColor("#636366"),
                accentColor = accentColor,
                badgeBgRes = R.drawable.bg_badge_rounded_light,
                badgeTextColor = Color.parseColor("#1C1C1E")
            )
        }
    }
}

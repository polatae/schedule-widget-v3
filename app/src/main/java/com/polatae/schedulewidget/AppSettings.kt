package com.polatae.schedulewidget

import android.content.Context
import android.graphics.Color
import java.util.Calendar

object AppSettings {
    private const val PREFS_NAME = "nowclass_app_settings"
    private const val KEY_LANG = "app_lang"
    private const val KEY_APP_ACCENT = "app_accent"
    private const val KEY_WIFI_ONLY_UPDATE = "wifi_only_update"
    private const val KEY_AUTO_UPDATE = "auto_update_enabled"

    fun getLanguage(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANG, "th") ?: "th"
    }

    fun setLanguage(context: Context, lang: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_LANG, lang).apply()
    }

    fun isEnglish(context: Context): Boolean = getLanguage(context) == "en"

    fun getAppAccent(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_APP_ACCENT, "blue") ?: "blue"
    }

    fun setAppAccent(context: Context, accent: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_APP_ACCENT, accent).apply()
    }

    fun resolveAppAccentColor(context: Context): Int {
        return when (getAppAccent(context)) {
            "gold" -> Color.parseColor("#D49B35")
            "purple" -> Color.parseColor("#8B5CF6")
            "green" -> Color.parseColor("#10B981")
            "pink" -> Color.parseColor("#EC4899")
            else -> Color.parseColor("#2B7DE9")
        }
    }

    fun isAutoUpdateEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_UPDATE, true)
    }

    fun setAutoUpdateEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AUTO_UPDATE, enabled).apply()
    }

    fun isWifiOnlyUpdate(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_WIFI_ONLY_UPDATE, true)
    }

    fun setWifiOnlyUpdate(context: Context, wifiOnly: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_WIFI_ONLY_UPDATE, wifiOnly).apply()
    }

    fun getDayName(dayOfWeek: Int, isEn: Boolean): String {
        return if (isEn) {
            when (dayOfWeek) {
                Calendar.SUNDAY -> "Sunday"
                Calendar.MONDAY -> "Monday"
                Calendar.TUESDAY -> "Tuesday"
                Calendar.WEDNESDAY -> "Wednesday"
                Calendar.THURSDAY -> "Thursday"
                Calendar.FRIDAY -> "Friday"
                Calendar.SATURDAY -> "Saturday"
                else -> ""
            }
        } else {
            when (dayOfWeek) {
                Calendar.SUNDAY -> "วันอาทิตย์"
                Calendar.MONDAY -> "วันจันทร์"
                Calendar.TUESDAY -> "วันอังคาร"
                Calendar.WEDNESDAY -> "วันพุธ"
                Calendar.THURSDAY -> "วันพฤหัสบดี"
                Calendar.FRIDAY -> "วันศุกร์"
                Calendar.SATURDAY -> "วันเสาร์"
                else -> ""
            }
        }
    }
}

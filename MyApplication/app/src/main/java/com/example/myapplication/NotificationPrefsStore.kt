package com.example.myapplication

import android.content.Context

class NotificationPrefsStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("class_alert_profile_prefs", Context.MODE_PRIVATE)

    fun load(): ProfileNotificationPrefs = ProfileNotificationPrefs(
        rainEnabled = prefs.getBoolean(KEY_RAIN, true),
        floodEnabled = prefs.getBoolean(KEY_FLOOD, true),
        hazeEnabled = prefs.getBoolean(KEY_HAZE, true),
        heatUvEnabled = prefs.getBoolean(KEY_HEAT_UV, true),
        closuresEnabled = prefs.getBoolean(KEY_CLOSURES, true),
        tenMinReminderEnabled = prefs.getBoolean(KEY_TEN_MIN, true)
    )

    fun save(settings: ProfileNotificationPrefs) {
        prefs.edit()
            .putBoolean(KEY_RAIN, settings.rainEnabled)
            .putBoolean(KEY_FLOOD, settings.floodEnabled)
            .putBoolean(KEY_HAZE, settings.hazeEnabled)
            .putBoolean(KEY_HEAT_UV, settings.heatUvEnabled)
            .putBoolean(KEY_CLOSURES, settings.closuresEnabled)
            .putBoolean(KEY_TEN_MIN, settings.tenMinReminderEnabled)
            .apply()
    }

    private companion object {
        const val KEY_RAIN = "rain"
        const val KEY_FLOOD = "flood"
        const val KEY_HAZE = "haze"
        const val KEY_HEAT_UV = "heat_uv"
        const val KEY_CLOSURES = "closures"
        const val KEY_TEN_MIN = "ten_min_reminder"
    }
}
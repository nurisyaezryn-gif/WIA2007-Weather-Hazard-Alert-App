package com.example.myapplication

import android.content.Context

class AlertDedupeStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("class_alert_sent_keys", Context.MODE_PRIVATE)

    fun getAll(): Set<String> =
        prefs.getStringSet(KEY_SET, emptySet())?.toSet() ?: emptySet()

    fun isDuplicate(key: String): Boolean =
        key.isNotBlank() && key in getAll()

    fun recordSent(key: String) {
        if (key.isBlank()) return
        val updated = getAll().toMutableSet().apply { add(key) }
        prefs.edit().putStringSet(KEY_SET, updated).apply()
    }

    fun clearClass(classId: String) {
        val remaining = getAll().filterNot { it.contains("|$classId|") }.toSet()
        prefs.edit().putStringSet(KEY_SET, remaining).apply()
    }

    fun clearAll() {
        prefs.edit().remove(KEY_SET).apply()
    }

    private companion object {
        const val KEY_SET = "sent_keys"
    }
}
package com.example.myapplication

import java.text.SimpleDateFormat
import java.util.Locale

enum class AlertHazardType(
    val wireKey: String,
    val label: String,
    val advice: String,
    val isUrgentCategory: Boolean
) {
    RAIN("rain", "Rain", "Bring an umbrella", false),
    FLOOD("flood", "Flood", "Avoid low-lying routes", true),
    HAZE("haze", "Haze", "Wear a mask", false),
    HEAT_UV("heat_uv", "Heat and UV", "Stay hydrated and use sun protection", false),
    CLOSURES("closures", "Closures", "Check alternate campus access", true);

    companion object {
        fun fromWireKey(raw: String): AlertHazardType? =
            entries.firstOrNull { it.wireKey.equals(raw.trim(), ignoreCase = true) }

        fun fromReport(category: HazardCategory): AlertHazardType? = when (category) {
            HazardCategory.FLOOD -> FLOOD
            HazardCategory.TREE, HazardCategory.DRAIN -> CLOSURES
            HazardCategory.OTHER -> null
        }
    }
}

data class ProfileNotificationPrefs(
    val rainEnabled: Boolean = true,
    val floodEnabled: Boolean = true,
    val hazeEnabled: Boolean = true,
    val heatUvEnabled: Boolean = true,
    val closuresEnabled: Boolean = true,
    val tenMinReminderEnabled: Boolean = true
) {
    fun isEnabled(type: AlertHazardType): Boolean = when (type) {
        AlertHazardType.RAIN -> rainEnabled
        AlertHazardType.FLOOD -> floodEnabled
        AlertHazardType.HAZE -> hazeEnabled
        AlertHazardType.HEAT_UV -> heatUvEnabled
        AlertHazardType.CLOSURES -> closuresEnabled
    }
}

data class ClassAlertInput(
    val classId: String,
    val courseTitle: String,
    val day: String,
    val startTime: String,
    val venue: String,
    val activeHazardKeys: List<String>,
    val isTenMinReminder: Boolean = false,
    val hazardId: String? = null
)

data class AlertDecision(
    val shouldSend: Boolean,
    val urgent: Boolean,
    val title: String,
    val message: String,
    val dedupeKey: String,
    val hazardId: String? = null
)

object NotificationEngine {

    fun evaluate(
        input: ClassAlertInput,
        prefs: ProfileNotificationPrefs,
        sentKeys: Set<String>
    ): AlertDecision {
        val timeLabel = formatForAlert(input.startTime)
        val enabledHazards = input.activeHazardKeys
            .mapNotNull { AlertHazardType.fromWireKey(it) }
            .filter { prefs.isEnabled(it) }
            .distinct()

        if (enabledHazards.isEmpty()) {
            if (!input.isTenMinReminder || !prefs.tenMinReminderEnabled) {
                return AlertDecision(
                    shouldSend = false,
                    urgent = false,
                    title = "",
                    message = "",
                    dedupeKey = ""
                )
            }
            val key = "rem|${input.classId}|${input.day}|$timeLabel"
            if (key in sentKeys) {
                return AlertDecision(
                    shouldSend = false,
                    urgent = false,
                    title = "",
                    message = "",
                    dedupeKey = key
                )
            }

            return AlertDecision(
                shouldSend = true,
                urgent = false,
                title = "Class in 10 minutes",
                message = "${input.courseTitle} starts at $timeLabel (${input.venue}).",
                dedupeKey = key
            )
        }

        val sortedKeys = enabledHazards.map { it.wireKey }.sorted().joinToString("+")
        val key = "haz|${input.classId}|${input.day}|$timeLabel|$sortedKeys"
        if (key in sentKeys) {
            return AlertDecision(
                shouldSend = false,
                urgent = false,
                title = "",
                message = "",
                dedupeKey = key,
                hazardId = input.hazardId
            )
        }

        val urgent = enabledHazards.any { it.isUrgentCategory }
        val names = joinNaturally(enabledHazards.map { it.label })
        val adviceList = enabledHazards.map { it.advice }.distinct()
        val advice = if (adviceList.size <= 2) {
            joinNaturally(adviceList)
        } else {
            adviceList.joinToString(". ")
        }

        return AlertDecision(
            shouldSend = true,
            urgent = urgent,
            title = if (urgent) "Urgent Campus Alert" else "Class Weather Alert",
            message = "$names at $timeLabel. $advice.",
            dedupeKey = key,
            hazardId = input.hazardId
        )
    }

    private fun formatForAlert(raw: String): String {
        val trimmed = raw.trim()
        for (pattern in listOf("hh:mm a", "h:mm a", "HH:mm", "H:mm")) {
            try {
                val parsed = SimpleDateFormat(pattern, Locale.US)
                    .apply { isLenient = false }
                    .parse(trimmed) ?: continue
                return SimpleDateFormat("HH:mm", Locale.US).format(parsed)
            } catch (_: Exception) {
            }
        }
        return trimmed
    }

    private fun joinNaturally(items: List<String>): String = when (items.size) {
        0 -> ""
        1 -> items.first()
        2 -> "${items[0]} and ${items[1].lowercase(Locale.US)}"
        else -> items.dropLast(1).joinToString(", ") + ", and " + items.last().lowercase(Locale.US)
    }
}
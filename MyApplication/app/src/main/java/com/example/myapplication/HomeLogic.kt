package com.example.myapplication

// Home page logic (khal). Pure Kotlin, no Android imports, so it can be
// unit-tested on the computer (app/src/test/.../HomeLogicTest.kt).
//
// - Air Quality: DOE Malaysia station data (via WAQI), shown on the US AQI scale,
//   NOT Malaysia's official API scale:
//   0-50 Good, 51-100 Moderate, 101-200 Unhealthy for sensitive groups,
//   151-200 Unhealthy, 201-300 Very unhealthy, >300 Hazardous (US EPA)
const val AQI_UNHEALTHY = 101
const val AQI_VERY_UNHEALTHY = 201
const val UV_VERY_HIGH = 8
const val HEAVY_RAIN_MM_PER_HOUR = 10.0
const val RAIN_LIKELY_PERCENT = 60

/** Weather hazards (different from HazardCategory, which is user reports). */
enum class WeatherHazard { FLOOD, HAZE, HEAVY_RAIN, RAIN, HIGH_UV }

/** Higher ordinal = more serious. */
enum class Severity { SAFE, CAUTION, WARNING, DANGER }

/** Weather at UM at one moment (now, or forecast for a time). */
data class Conditions(
    val temperatureC: Int,
    val summary: String = "",          // e.g. "Partly cloudy"
    val rainChancePercent: Int,        // 0-100
    val rainMmPerHour: Double,
    val aqi: Int,        // US AQI
    val uvIndex: Int,
    val floodWarningActive: Boolean ,   // MET warning or student flood report
    val warningText: String? = null,
    val aqiSource: String? = null
)

/** Forecast that starts at [startMinute] (minutes after midnight). */
data class HourlyForecast(val startMinute: Int, val conditions: Conditions)

data class HazardAlert(
    val type: WeatherHazard,
    val severity: Severity,
    val headline: String,
    val advice: String
)

/**
 * Campus status set by admin. isOpen == null means admin has not posted
 * anything yet: do NOT show it as "open", or the app could say "open"
 * during a flood.
 */
data class CampusStatus(val isOpen: Boolean?, val message: String)

/** One class, with its times converted to minutes after midnight. */
data class ClassSlot(
    val id: String,
    val title: String,
    val venue: String,
    val startMinute: Int,
    val endMinute: Int,
    val day: String = ""               // "Mon".."Sun", same names as the Timetable module
)

/** One row in the Alerts list. isNow = happening already, not a forecast. */
data class TodayAlert(val alert: HazardAlert, val atMinute: Int, val isNow: Boolean)

/** ALL active hazards, most serious first (haze and rain can happen together). */
fun assessAll(c: Conditions): List<HazardAlert> {
    val out = mutableListOf<HazardAlert>()
    if (c.floodWarningActive) {
        out += HazardAlert(WeatherHazard.FLOOD, Severity.DANGER,
            "Flood warning active", "Do not travel. Check UM announcements first.")
    }
    if (c.aqi >= AQI_VERY_UNHEALTHY) {
        out += HazardAlert(WeatherHazard.HAZE, Severity.DANGER,
            "Haze is very unhealthy", "Wear an N95 mask and stay indoors if you can.")
    } else if (c.aqi >= AQI_UNHEALTHY) {
        out += HazardAlert(WeatherHazard.HAZE, Severity.WARNING,
            "Haze is unhealthy", "Wear a mask for outdoor walks.")
    }
    if (c.rainMmPerHour >= HEAVY_RAIN_MM_PER_HOUR) {
        out += HazardAlert(WeatherHazard.HEAVY_RAIN, Severity.WARNING,
            "Heavy rain expected", "Leave early and take a covered route or the campus bus.")
    } else if (c.rainChancePercent >= RAIN_LIKELY_PERCENT) {
        out += HazardAlert(WeatherHazard.RAIN, Severity.CAUTION,
            "Rain expected", "Bring an umbrella or choose a covered route.")
    }
    if (c.uvIndex >= UV_VERY_HIGH) {
        out += HazardAlert(WeatherHazard.HIGH_UV, Severity.CAUTION,
            "UV is very high", "Use shaded paths and bring water.")
    }
    return out
}

/** The class that has not ended yet and starts first, or null. */
fun nextClass(today: List<ClassSlot>, nowMinute: Int): ClassSlot? =
    today.filter { it.endMinute > nowMinute }.minByOrNull { it.startMinute }

/** Day names in week order, as the Timetable module stores them. */
val WEEK_DAYS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

/** The next class to show on Home. daysAhead 0 = today, 1 = tomorrow, ... */
data class UpcomingClass(val slot: ClassSlot, val daysAhead: Int)

/**
 * Next class in the whole week, not only today, so Home is not empty on a
 * Friday evening or a weekend. Uses [ClassSlot.day].
 */
fun upcomingClass(all: List<ClassSlot>, today: String, nowMinute: Int): UpcomingClass? {
    val todayIndex = WEEK_DAYS.indexOf(today)
    if (todayIndex < 0) return null
    for (ahead in 0..6) {
        val day = WEEK_DAYS[(todayIndex + ahead) % 7]
        val slots = all.filter { it.day == day }
        val pick = if (ahead == 0) nextClass(slots, nowMinute) else slots.minByOrNull { it.startMinute }
        if (pick != null) return UpcomingClass(pick, ahead)
    }
    return null
}

/** "" for today, "Tomorrow · " or "Mon · " for later days. */
fun dayPrefix(u: UpcomingClass): String = when (u.daysAhead) {
    0 -> ""
    1 -> "Tomorrow · "
    else -> "${u.slot.day} · "
}

/** Forecast in effect at [minute]: the latest entry that started before it. */
fun forecastAt(forecast: List<HourlyForecast>, minute: Int): Conditions? =
    forecast.filter { it.startMinute <= minute }.maxByOrNull { it.startMinute }?.conditions

/**
 * Alerts for today: hazards now, plus hazards when each upcoming class starts.
 * Each hazard type appears once (the earliest), sorted by time.
 */
fun todaysAlerts(
    current: Conditions,
    today: List<ClassSlot>,
    forecast: List<HourlyForecast>,
    nowMinute: Int
): List<TodayAlert> {
    val candidates = mutableListOf<TodayAlert>()
    assessAll(current).forEach { candidates += TodayAlert(it, nowMinute, isNow = true) }
    today.filter { it.startMinute > nowMinute }.forEach { slot ->
        val atStart = forecastAt(forecast, slot.startMinute) ?: return@forEach
        assessAll(atStart).forEach { candidates += TodayAlert(it, slot.startMinute, isNow = false) }
    }
    val seen = mutableSetOf<WeatherHazard>()
    return candidates.sortedBy { it.atMinute }.filter { seen.add(it.alert.type) }
}

// ---- Converting the Timetable module's text into numbers ----

/** "08:00 AM" / "2:00 PM" / "14:00" -> minutes after midnight, or null if unreadable. */
fun parseClockMinutes(text: String): Int? {
    val m = Regex("""^\s*(\d{1,2}):(\d{2})\s*([AaPp][Mm])?\s*$""").find(text) ?: return null
    var hour = m.groupValues[1].toInt()
    val minute = m.groupValues[2].toInt()
    val ampm = m.groupValues[3].uppercase()
    if (minute > 59) return null
    if (ampm.isEmpty()) {
        if (hour > 23) return null
    } else {
        if (hour !in 1..12) return null
        if (ampm == "AM" && hour == 12) hour = 0
        if (ampm == "PM" && hour != 12) hour += 12
    }
    return hour * 60 + minute
}

/** "WIX1002 Data Structures" -> "Data Structures" (design shows the name only). */
fun stripCourseCode(nameAndCode: String): String =
    nameAndCode.replace(Regex("""^[A-Z]{3,4}\d{4}\s+"""), "").ifBlank { nameAndCode }

/** 600 -> "10:00 AM". */
fun formatMinutes(minute: Int): String {
    val h24 = minute / 60
    val h12 = if (h24 % 12 == 0) 12 else h24 % 12
    val suffix = if (h24 < 12) "AM" else "PM"
    return "%d:%02d %s".format(h12, minute % 60, suffix)
}

/** "10:00–11:00 AM", writing AM/PM once when both are the same. */
fun timeRange(start: Int, end: Int): String {
    val s = formatMinutes(start)
    val e = formatMinutes(end)
    return if ((start < 720) == (end < 720)) "${s.dropLast(3)}–$e" else "$s–$e"
}

// ---- Short labels for the condition tiles ----

fun uvLabel(uv: Int): String = when {
    uv >= 11 -> "Extreme"
    uv >= 8 -> "Very high"
    uv >= 6 -> "High"
    uv >= 3 -> "Moderate"
    else -> "Low"
}

fun hazeCaption(aqi: Int): String = when {
    aqi > 300 -> "Hazardous: stay indoors"
    aqi >= AQI_VERY_UNHEALTHY -> "Very unhealthy air"
    aqi > 150 -> "Unhealthy: wear a mask"
    aqi >= AQI_UNHEALTHY -> "Unhealthy for sensitive groups"
    aqi > 50 -> "Moderate air quality"
    else -> "Good air quality"
}

fun uvCaption(uv: Int): String = if (uv >= 6) "Sun protection advised" else "Low risk"

fun rainLabel(c: Conditions): String = when {
    c.rainMmPerHour >= HEAVY_RAIN_MM_PER_HOUR -> "Heavy rain"
    c.rainMmPerHour > 0 -> "Light rain"
    c.rainChancePercent >= RAIN_LIKELY_PERCENT -> "Rain likely"
    else -> "No rain"
}

// ---- Live community reports (from the Map module's Firestore reports) ----

/** What Home needs from one Hazard report (see Hazard.kt). */
data class CommunityReport(
    val id: String,
    val title: String,         // e.g. "Flooded road"
    val location: String,      // e.g. "Near UM Library"
    val createdAtMillis: Long,
    val isActive: Boolean,
    val confirmCount: Int
)

const val REPORT_MAX_AGE_HOURS = 6

/**
 * Reports worth showing on Home: still active and recent, newest first, at
 * most [limit]. Old reports are hidden because nobody may have cleared them.
 */
fun recentReports(
    reports: List<CommunityReport>,
    nowMillis: Long,
    maxAgeHours: Int = REPORT_MAX_AGE_HOURS,
    limit: Int = 3
): List<CommunityReport> {
    val oldest = nowMillis - maxAgeHours * 60L * 60L * 1000L
    return reports
        .filter { it.isActive && it.createdAtMillis in oldest..nowMillis }
        .sortedByDescending { it.createdAtMillis }
        .take(limit)
}

/** 5 -> "5 min ago", 130 -> "2 h ago". */
fun minutesAgoLabel(createdAtMillis: Long, nowMillis: Long): String {
    val minutes = ((nowMillis - createdAtMillis) / 60_000L).coerceAtLeast(0)
    return if (minutes < 60) "$minutes min ago" else "${minutes / 60} h ago"
}

// ---- Friendly tip banner (cloud mascot in the Figma) ----

/** Which face the cloud makes. */
enum class TipMood { HAPPY, CAREFUL, WORRIED }

data class DailyTip(val mood: TipMood, val title: String, val body: String)

/** One short tip for the most important thing right now (worst first). */
fun dailyTip(c: Conditions): DailyTip = when {
    c.floodWarningActive -> DailyTip(TipMood.WORRIED,
        "Flood warning on campus", "Stay where you are and check UM announcements.")
    c.aqi >= AQI_VERY_UNHEALTHY -> DailyTip(TipMood.WORRIED,
        "The haze is very bad today", "Wear an N95 mask and stay indoors if you can.")
    c.aqi >= AQI_UNHEALTHY -> DailyTip(TipMood.CAREFUL,
        "The air is hazy today", "Bring a mask for walks between classes.")
    c.rainMmPerHour >= HEAVY_RAIN_MM_PER_HOUR -> DailyTip(TipMood.CAREFUL,
        "Heavy rain on campus", "Leave early and take a covered route.")
    c.rainChancePercent >= RAIN_LIKELY_PERCENT -> DailyTip(TipMood.CAREFUL,
        "Rain is likely today", "Pack an umbrella before you head out.")
    c.uvIndex >= UV_VERY_HIGH -> DailyTip(TipMood.CAREFUL,
        "The sun is very strong today", "Use shaded paths and bring water.")
    c.aqi > 50 -> DailyTip(TipMood.HAPPY,
        "The air is okay today", "If you have asthma, keep a mask with you.")
    else -> DailyTip(TipMood.HAPPY,
        "The air is fresh and clean today!", "Feel free to leave your mask behind!")
}

/** Text of the green/red/grey campus banner. */
fun campusBannerText(status: CampusStatus): String = when (status.isOpen) {
    true -> "Universiti Malaya is open today"
    false -> "Universiti Malaya is closed today"
    null -> "No campus update yet"
}

fun greeting(name: String?, nowMinute: Int): String = when{
    !name.isNullOrBlank() -> "Hello, $name!"
    nowMinute < 12 * 60 -> "Good morning!"
    nowMinute < 18 * 60 -> "Good afternoon!"
    else -> "Good evening!"
}

fun clock24(minute: Int):
        String = "%02d:%02d".format(minute / 60, minute % 60)
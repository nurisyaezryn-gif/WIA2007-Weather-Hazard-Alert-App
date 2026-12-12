package com.example.myapplication
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

// Live data for the Homne page. Only WAQI needs a (free) token.
// Weather: Open-Meteo (model data for UM, not a campus station)
// Air: WAQI = DOE Malaysia station, US AQI scale; fallback Open-Meteo model
// Warnings: MET Malaysia via data.gov.my

// UM main campus, same point the MAP module uses (Hazard.kt) */
private const val LAT = UM_CENTRE_LAT
private const val LNG = UM_CENTRE_LNG

val WEATHER_URL =
    "https://api.open-meteo.com/v1/forecast?latitude=$LAT&longitude=$LNG" +
            "&current=temperature_2m,weather_code,precipitation" +
            "&hourly=temperature_2m,weather_code,precipitation_probability,precipitation,uv_index" +
            "&timezone=Asia%2FKuala_Lumpur&forecast_days=1"

val AIR_URL = "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$LAT&longitude=$LNG" +
        "&current=us_aqi&timezone=Asia%2FKuala_Lumpur"

fun waqiUrl(token: String) = "https://api.waqi.info/feed/geo:$LAT;$LNG/?token=$token"

const val WARNING_URL = "https://api.data.gov.my/weather/warning"

/** A MET warning must mention one of these to matter for UM (KL / PJ border). */
val UM_WARNING_AREAS = listOf("Kuala Lumpur", "Selangor", "Petaling")

/** Air quality reading and where it came from (shown on the Haze tile). */
data class AirReading(val aqi: Int, val source: String)

/** One official MET Malaysia warning. */
data class MetWarning(val title: String, val text: String, val validTo: String)

/** Everything Home needs from the internet, plus when it was fetched. */
data class HomeLive(
    val current: Conditions,
    val forecast: List<HourlyForecast>,
    val warnings: List<MetWarning>,
    val air: AirReading,
    val fetchedAtMillis: Long
)

/** Download a URL as text. Call it from Dispatchers.IO, never the main thread. */
fun fetchText(url: String, timeoutMs: Int = 10_000): String {
    val conn = URL(url).openConnection() as HttpURLConnection
    try {
        conn.connectTimeout = timeoutMs
        conn.readTimeout = timeoutMs
        conn.setRequestProperty("Accept", "application/json")
        val code = conn.responseCode
        if (code !in 200..299) throw java.io.IOException("HTTP $code from ${URL(url).host}")
        return conn.inputStream.bufferedReader().use { it.readText() }
    } finally {
        conn.disconnect()
    }
}

/** "2026-12-12T14:00" -> 840 (minutes after midnight). */
fun isoMinuteOfDay(iso: String): Int? {
    val t = iso.substringAfter('T', "")
    if (t.length < 5) return null
    val h = t.substring(0, 2).toIntOrNull() ?: return null
    val m = t.substring(3, 5).toIntOrNull() ?: return null
    return h * 60 + m
}

/** WMO weather code (Open-Meteo) -> short English text for the Weather tile. */
fun weatherCodeText(code: Int): String = when (code) {
    0 -> "Clear sky"
    1 -> "Mainly clear"
    2 -> "Partly cloudy"
    3 -> "Overcast"
    45, 48 -> "Fog"
    51, 53, 55, 56, 57 -> "Drizzle"
    61, 63, 66, 80, 81 -> "Rain"
    65, 67, 82 -> "Heavy rain"
    95 -> "Thunderstorm"
    96, 99 -> "Thunderstorm, hail"
    else -> "Cloudy"
}

/**
 * Open-Meteo forecast JSON -> (conditions now, hourly forecast for today).
 * [aqi] comes from the air-quality call; flood/warning fields are filled later.
 */
fun parseWeather(json: String, aqi: Int): Pair<Conditions, List<HourlyForecast>> {
    val root = JSONObject(json)
    val hourly = root.getJSONObject("hourly")
    val times = hourly.getJSONArray("time")
    val temps = hourly.getJSONArray("temperature_2m")
    val codes = hourly.getJSONArray("weather_code")
    val probs = hourly.getJSONArray("precipitation_probability")
    val rain = hourly.getJSONArray("precipitation")
    val uv = hourly.getJSONArray("uv_index")

    val forecast = (0 until times.length()).mapNotNull { i ->
        val minute = isoMinuteOfDay(times.getString(i)) ?: return@mapNotNull null
        HourlyForecast(
            minute,
            Conditions(
                temperatureC = temps.optDouble(i, 0.0).let { Math.round(it).toInt() },
                summary = weatherCodeText(codes.optInt(i, -1)),
                rainChancePercent = probs.optInt(i, 0),
                rainMmPerHour = rain.optDouble(i, 0.0),
                aqi = aqi,
                uvIndex = uv.optDouble(i, 0.0).let { Math.round(it).toInt() },
                floodWarningActive = false
            )
        )
    }

    val cur = root.getJSONObject("current")
    val nowMinute = isoMinuteOfDay(cur.getString("time")) ?: 0
    // UV and rain chance are hourly only: take the hour we are in now.
    val thisHour = forecastAt(forecast, nowMinute)
    val current = Conditions(
        temperatureC = Math.round(cur.optDouble("temperature_2m", 0.0)).toInt(),
        summary = weatherCodeText(cur.optInt("weather_code", -1)),
        rainChancePercent = thisHour?.rainChancePercent ?: 0,
        rainMmPerHour = cur.optDouble("precipitation", 0.0),
        aqi = aqi,
        uvIndex = thisHour?.uvIndex ?: 0,
        floodWarningActive = false
    )
    return current to forecast
}

/** Open-Meteo air-quality JSON -> US AQI now. */
fun parseAqi(json: String): Int =
    JSONObject(json).getJSONObject("current").optDouble("us_aqi", 0.0).let { Math.round(it).toInt() }

/** Open-Meteo air-quality JSON -> reading (model data). */
fun parseOpenMeteoAir(json: String): AirReading = AirReading(parseAqi(json), "Open-Meteo model")

/** "+08:00" -> 28800 seconds. */
fun tzOffsetSeconds(tz: String): Int {
    val m = Regex("""^([+-])(\d{2}):(\d{2})$""").find(tz.trim()) ?: return 0
    val sec = m.groupValues[2].toInt() * 3600 + m.groupValues[3].toInt() * 60
    return if (m.groupValues[1] == "-") -sec else sec
}

/**
 * WAQI geo feed JSON -> nearest station reading, or null when the token is
 * wrong, the station has no number ("-") or the reading is older than
 * [maxAgeHours] (then the app falls back to Open-Meteo).
 * WAQI's time.v is LOCAL time written as if it were UTC (checked with real
 * data on 12 Dec 2026), so the time zone offset is subtracted.
 */
fun parseWaqi(json: String, nowMillis: Long, maxAgeHours: Int = 3): AirReading? {
    val root = JSONObject(json)
    if (root.optString("status") != "ok") return null
    val data = root.optJSONObject("data") ?: return null
    val aqi = data.opt("aqi").toString().toIntOrNull() ?: return null
    val time = data.optJSONObject("time")
    if (time != null && time.has("v")) {
        val realSeconds = time.optLong("v") - tzOffsetSeconds(time.optString("tz"))
        if (nowMillis - realSeconds * 1000 > maxAgeHours * 3_600_000L) return null
    }
    val station = data.optJSONObject("city")?.optString("name").orEmpty()
        .substringBefore(',').ifBlank { "nearest station" }
    return AirReading(aqi, "$station station")
}

/**
 * MET Malaysia does not issue flood warnings (JPS does). Of its warnings, only
 * "Continuous Rain" ones are about flooding; thunderstorms are a separate alert.
 */
fun isFloodRelated(w: MetWarning): Boolean {
    val t = w.title.lowercase()
    return "continuous rain" in t || "flood" in t
}
/**
 * data.gov.my warning JSON -> warnings still valid at [nowIso] that matter
 * on land at UM. Checked against the real feed (12 Dec 2026):
 * - "No Advisory" entries have valid_to = null: skipped.
 * - Sea warnings ("Rough Seas", "waters of Selangor"): skipped, they are for boats.
 * - The rest must mention Kuala Lumpur, Selangor or Petaling.
 */

fun parseWarnings(json: String, nowIso: String): List<MetWarning> {
    val arr = JSONArray(json)
    val now = nowIso.take(16)
    return (0 until arr.length()).mapNotNull { i ->
        val w = arr.getJSONObject(i)
        val title = w.optJSONObject("warning_issue")?.optString("title_en").orEmpty()
            .ifBlank { w.optString("heading_en") }
        val text = w.optString("text_en")
        if (w.isNull("valid_to")) return@mapNotNull null
        val validTo = w.optString("valid_to").replace(' ', 'T').take(16)
        val isAdvisoryOnly = title.contains("No Advisory", ignoreCase = true)
        val isSeaWarning = title.contains("Sea", ignoreCase = true) ||
                text.startsWith("SECTION A: FOR MALAYSIAN WATERS", ignoreCase = true)
        val stillValid = validTo.length == 16 && validTo >= now
        val coversUm = UM_WARNING_AREAS.any { text.contains(it, ignoreCase = true) }
        if (stillValid && coversUm && !isAdvisoryOnly && !isSeaWarning) MetWarning(title, text, validTo) else null
    }
}
package com.example.myapplication

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Runs in the background before a class, even when the app is closed.
 * - HAZARD job (30 min before): fetches the weather, air quality and MET warnings for UM
 *   (Home module's code), works out the hazards at class time with the Home module's
 *   thresholds (assessAll), and hands them to the notification engine.
 * - REMINDER job (10 min before): sends the "Class in 10 minutes" reminder.
 * The engine (ClassAlertNotifier / NotificationEngine) applies the Profile switches,
 * blocks repeats and shows the notification.
 */
class ClassAlertWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val d = inputData
        val classId = d.getString(KEY_CLASS_ID) ?: return Result.failure()
        val startMinute = d.getInt(KEY_START_MINUTE, -1)
        val isReminder = d.getString(KEY_KIND) == KIND_REMINDER

        val hazardKeys: List<String> = when {
            isReminder -> emptyList()
            // Test jobs from the Notification tests screen carry their own hazards
            d.getStringArray(KEY_TEST_HAZARDS) != null -> d.getStringArray(KEY_TEST_HAZARDS)!!.toList()
            else -> {
                val keys = withContext(Dispatchers.IO) {
                    runCatching { hazardKeysAt(startMinute) }
                        .onFailure { Log.w(TAG, "Could not get weather for class $classId", it) }
                        .getOrNull()
                }
                // No internet or a server error: try again later (WorkManager backs off)
                keys ?: return if (runAttemptCount < 2) Result.retry() else Result.success()
            }
        }

        val input = ClassAlertInput(
            classId = classId,
            courseTitle = d.getString(KEY_TITLE).orEmpty(),
            // The date (not just "Mon") so next week's class can be alerted again
            day = d.getString(KEY_DATE).orEmpty(),
            startTime = d.getString(KEY_START_TIME).orEmpty(),
            venue = d.getString(KEY_VENUE).orEmpty(),
            activeHazardKeys = hazardKeys,
            isTenMinReminder = isReminder
        )
        val sent = ClassAlertNotifier.dispatchIfAllowed(applicationContext, input)
        Log.d(TAG, "Class $classId ${if (isReminder) "reminder" else "hazard check"}: hazards=$hazardKeys sent=$sent")
        return Result.success()
    }

    /** Hazards at the class start, as the engine's keys: rain, flood, haze, heat_uv. */
    private fun hazardKeysAt(startMinute: Int): List<String> {
        val now = System.currentTimeMillis()

        // Air quality: DOE station via WAQI if a token is set, else the Open-Meteo model
        val token = BuildConfig.WAQI_TOKEN
        val stationAir = if (token.isBlank()) null
        else runCatching { parseWaqi(fetchText(waqiUrl(token)), now) }.getOrNull()
        val air = stationAir ?: parseOpenMeteoAir(fetchText(AIR_URL))

        // Weather now and hourly forecast for today
        val (current, forecast) = parseWeather(fetchText(WEATHER_URL), air.aqi)
        val atClass = forecastAt(forecast, startMinute) ?: current

        // MET Malaysia warnings that point to flooding (continuous rain) around UM
        val nowIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).format(Date(now))
        val floodWarning = runCatching { parseWarnings(fetchText(WARNING_URL), nowIso) }
            .getOrDefault(emptyList())
            .any { isFloodRelated(it) }

        val conditions = atClass.copy(aqi = air.aqi, floodWarningActive = floodWarning)
        return assessAll(conditions).map {
            when (it.type) {
                WeatherHazard.FLOOD -> "flood"
                WeatherHazard.HAZE -> "haze"
                WeatherHazard.HEAVY_RAIN, WeatherHazard.RAIN -> "rain"
                WeatherHazard.HIGH_UV -> "heat_uv"
            }
        }.distinct()
    }

    companion object {
        const val TAG = "ClassAlertWorker"
        const val KEY_CLASS_ID = "classId"
        const val KEY_TITLE = "title"
        const val KEY_VENUE = "venue"
        const val KEY_START_TIME = "startTime"
        const val KEY_START_MINUTE = "startMinute"
        const val KEY_DATE = "date"
        const val KEY_KIND = "kind"
        const val KEY_TEST_HAZARDS = "testHazards"
        const val KIND_HAZARD = "hazard"
        const val KIND_REMINDER = "reminder"
    }
}

package com.example.myapplication

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.compareTo

/** What the Home screen shows for the live part. */
data class HomeLiveState(
    val data: HomeLive? = null,        // last good data (may be from the cache)
    val isLoading: Boolean = false,
    val error: String? = null          // last refresh failed (data may still be shown)
)

/** Download again when the data is older than this (checked while Home is open). */
private const val REFRESH_EVERY_MS = 15 * 60_000L

/** Data older than this is shown with an "Offline · last updated" note. */
const val STALE_AFTER_MS = 60 * 60_000L

/**
 * Loads the live Home data and keeps the last good copy on the phone, so Home
 * still shows something (marked as old) when there is no internet.
 */
class HomeViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("home_live_cache", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(HomeLiveState(data = loadCache()))
    val state: StateFlow<HomeLiveState> = _state.asStateFlow()

    /** HomeTab calls this every minute; it only downloads when the data is old. */
    fun refreshIfOld() {
        val data = _state.value.data
        if (data == null || System.currentTimeMillis() - data.fetchedAtMillis > REFRESH_EVERY_MS) refresh()
    }

    /** Also called by the "Try again" button. */
    fun refresh() {
        if (_state.value.isLoading) return
        _state.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            try {
                val now = System.currentTimeMillis()
                val raw = withContext(Dispatchers.IO) {
                    // The calls run at the same time.
                    val weather = async { fetchText(WEATHER_URL) }
                    val station = async { fetchStationAir(now) }
                    // Warnings are extra: if data.gov.my is down, still show the weather.
                    val warnings = async { runCatching { fetchText(WARNING_URL) }.getOrNull() }
                    // No usable station reading -> model data from Open-Meteo instead.
                    val air = station.await() ?: parseOpenMeteoAir(fetchText(AIR_URL))
                    Triple(weather.await(), air, warnings.await())
                }
                val live = buildLive(raw.first, raw.second, raw.third, now)
                saveCache(raw.first, raw.second, raw.third, now)
                _state.value = HomeLiveState(data = live)
            } catch (e: Exception) {
                // Keep the old data on screen, only report the problem.
                _state.update {
                    it.copy(isLoading = false, error = "Can't reach the weather service. Check your internet.")
                }
            }
        }
    }

    /** Nearest DOE station via WAQI, or null (no token, error, or old reading). */
    private fun fetchStationAir(now: Long): AirReading? {
        val token = BuildConfig.WAQI_TOKEN
        if (token.isBlank()) return null
        return runCatching { parseWaqi(fetchText(waqiUrl(token)), now) }.getOrNull()
    }

    private fun buildLive(weatherJson: String, air: AirReading, warningJson: String?, fetchedAt: Long): HomeLive {
        val (current, forecast) = parseWeather(weatherJson, air.aqi)
        val warnings = warningJson?.let { runCatching { parseWarnings(it, nowIso()) }.getOrNull() }.orEmpty()
        return HomeLive(current.copy(aqiSource = air.source), forecast, warnings, air, fetchedAt)
    }

    // ---- Small cache: the last good download, only on this phone ----

    private fun saveCache(weather: String, air: AirReading, warnings: String?, time: Long) {
        prefs.edit()
            .putString("weather", weather)
            .putInt("aqi", air.aqi)
            .putString("aqiSource", air.source)
            .putString("warnings", warnings)
            .putLong("time", time)
            .apply()
    }

    private fun loadCache(): HomeLive? {
        val weather = prefs.getString("weather", null) ?: return null
        if (!prefs.contains("aqi")) return null
        val air = AirReading(prefs.getInt("aqi", 0), prefs.getString("aqiSource", null) ?: "")
        val time = prefs.getLong("time", 0L)
        // Yesterday's forecast is useless for today's alerts.
        if (!isSameDay(time, System.currentTimeMillis())) return null
        return runCatching { buildLive(weather, air, prefs.getString("warnings", null), time) }.getOrNull()
    }
}

/** Now as "2026-12-12T14:05" in phone time (used to drop expired warnings). */
private fun nowIso(): String {
    val c = Calendar.getInstance()
    return "%04d-%02d-%02dT%02d:%02d".format(
        c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH),
        c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE)
    )
}

private fun isSameDay(a: Long, b: Long): Boolean {
    val ca = Calendar.getInstance().apply { timeInMillis = a }
    val cb = Calendar.getInstance().apply { timeInMillis = b }
    return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) &&
            ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
}
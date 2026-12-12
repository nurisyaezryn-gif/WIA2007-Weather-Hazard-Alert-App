package com.example.myapplication

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import java.util.Calendar

/** Minutes after midnight right now. */
private fun minuteOfDayNow(): Int {
    val c = Calendar.getInstance()
    return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
}

/** "Mon".."Sun", the same day names the Timetable module stores. */
private fun todayAbbrev(): String = when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
    Calendar.MONDAY -> "Mon"
    Calendar.TUESDAY -> "Tue"
    Calendar.WEDNESDAY -> "Wed"
    Calendar.THURSDAY -> "Thu"
    Calendar.FRIDAY -> "Fri"
    Calendar.SATURDAY -> "Sat"
    else -> "Sun"
}

/** Millis -> minutes after midnight (phone time). */
private fun minuteOf(millis: Long): Int {
    val c = Calendar.getInstance().apply { timeInMillis = millis }
    return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
}

/** Timetable ClassItem -> ClassSlot. Skips classes whose times can't be read. */
fun toClassSlots(classes: List<ClassItem>): List<ClassSlot> =
    classes.mapNotNull { item ->
        val start = parseClockMinutes(item.startTime) ?: return@mapNotNull null
        val end = parseClockMinutes(item.endTime) ?: return@mapNotNull null
        ClassSlot(item.id, stripCourseCode(item.courseNameAndCode), item.venue, start, end, item.day)
    }

/**
 * Home tab content. The bottom bar is the team's AppBottomBar in MainActivity,
 * so Home only asks MainActivity to switch tab.
 */
@Composable
fun HomeTab(
    classList: List<ClassItem>,
    onOpenSchedule: () -> Unit,
    onOpenMap: () -> Unit
) {
    var nowMinute by remember { mutableIntStateOf(minuteOfDayNow()) }
    var today by remember { mutableStateOf(todayAbbrev()) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Live weather, air quality and MET warnings (HomeViewModel.kt)
    val homeViewModel: HomeViewModel = viewModel()
    val live by homeViewModel.state.collectAsState()

    // Same HazardViewModel as the Map tab, so Home shows the live Firestore reports.
    val hazardViewModel: HazardViewModel = viewModel()
    val hazards by hazardViewModel.hazards.collectAsState()
    val reports = recentReports(hazards.map { it.toCommunityReport() }, nowMillis)

    // Every minute: move the clock on, and download again if the data is old.
    LaunchedEffect(Unit) {
        while (true) {
            homeViewModel.refreshIfOld()
            delay(60_000)
            nowMinute = minuteOfDayNow()
            today = todayAbbrev()
            nowMillis = System.currentTimeMillis()
        }
    }

    // Flood tile: MET "Continuous Rain" warning for KL/Selangor, or a student flood report.
    // Other MET warnings (e.g. thunderstorms) are shown as alerts, not as a flood.
    val data = live.data
    val warnings = data?.warnings.orEmpty()
    val floodReport = reports.firstOrNull { it.title == HazardCategory.FLOOD.label }
    val floodWarning = warnings.firstOrNull { isFloodRelated(it) }
    val current = data?.current?.copy(
        floodWarningActive = floodWarning != null || floodReport != null,
        warningText = floodWarning?.title ?: floodReport?.let { "Flood reported: ${it.location}" }
    )

    val context = LocalContext.current
    HomeScreen(
        greetingText = greeting(name = null, nowMinute = nowMinute), // name: needs the Profile/login module
        campusStatus = CampusStatus(isOpen = null, message = ""),    // needs the admin module
        current = current,
        liveLabel = liveLabel(live, nowMillis),
        isLoading = live.isLoading && data == null,
        onRetry = if (live.error != null) homeViewModel::refresh else null,
        weekClasses = toClassSlots(classList),
        today = today,
        forecast = data?.forecast.orEmpty(),
        nowMinute = nowMinute,
        officialWarnings = warnings,
        communityReports = reports,
        nowMillis = nowMillis,
        onNextClassClick = onOpenSchedule,
        onReportClick = onOpenMap,
        // Placeholder until the route planner (another teammate) exists.
        onPlanRoute = { slot ->
            Toast.makeText(context, "Route to ${slot.venue}: coming soon", Toast.LENGTH_SHORT).show()
        }
    )
}

/** Small grey line under "Conditions on campus": source + how fresh it is. */
private fun liveLabel(live: HomeLiveState, nowMillis: Long): String {
    val data = live.data
    return when {
        data == null && live.isLoading -> "Loading live readings…"
        data == null -> live.error ?: "No data yet"
        nowMillis - data.fetchedAtMillis > STALE_AFTER_MS ->
            "Offline · last updated ${clock24(minuteOf(data.fetchedAtMillis))}"
        else -> "Open-Meteo · updated ${clock24(minuteOf(data.fetchedAtMillis))}"
    }
}

/** Map module's Hazard -> the small CommunityReport that Home needs. */
private fun Hazard.toCommunityReport() = CommunityReport(
    id = id,
    title = category.label,
    location = locationLabel,
    createdAtMillis = createdAt,
    isActive = status == HazardStatus.ACTIVE,
    confirmCount = confirmCount
)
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
 *
 * @param classList the same list the Schedule tab edits (shared in MainAppContainer)
 * @param onOpenSchedule switch to the Schedule tab (tap on "Next class")
 * @param onOpenMap switch to the Map tab (tap on a community report)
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

    // Same HazardViewModel as the Map tab (both are scoped to the activity),
    // so Home shows the live Firestore reports without a second connection.
    val hazardViewModel: HazardViewModel = viewModel()
    val hazards by hazardViewModel.hazards.collectAsState()
    val reports = recentReports(hazards.map { it.toCommunityReport() }, nowMillis)

    // Refresh the clock every minute so "Next class" moves on by itself.
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            nowMinute = minuteOfDayNow()
            today = todayAbbrev()
            nowMillis = System.currentTimeMillis()
        }
    }

    val context = LocalContext.current
    HomeScreen(
        studentName = DEMO_STUDENT_NAME,
        campusStatus = demoCampusStatus,
        current = demoCurrentConditions,
        weekClasses = toClassSlots(classList),
        today = today,
        forecast = demoForecast,
        nowMinute = nowMinute,
        isDemo = true,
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

/** Map module's Hazard -> the small CommunityReport that Home needs. */
private fun Hazard.toCommunityReport() = CommunityReport(
    id = id,
    title = category.label,
    location = locationLabel,
    createdAtMillis = createdAt,
    isActive = status == HazardStatus.ACTIVE,
    confirmCount = confirmCount
)

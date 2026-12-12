package com.example.myapplication

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.ui.theme.HomeAlertBg
import com.example.myapplication.ui.theme.HomeCard
import com.example.myapplication.ui.theme.HomeCardBorder
import com.example.myapplication.ui.theme.HomeDangerBg
import com.example.myapplication.ui.theme.HomeDangerText
import com.example.myapplication.ui.theme.HomeFloodTile
import com.example.myapplication.ui.theme.HomeHazeTile
import com.example.myapplication.ui.theme.HomeInk
import com.example.myapplication.ui.theme.HomeMuted
import com.example.myapplication.ui.theme.HomeOpenBg
import com.example.myapplication.ui.theme.HomeOpenText
import com.example.myapplication.ui.theme.HomePageBg
import com.example.myapplication.ui.theme.HomePurple
import com.example.myapplication.ui.theme.HomeTextSecondary
import com.example.myapplication.ui.theme.HomeTextTip
import com.example.myapplication.ui.theme.HomeTipBg
import com.example.myapplication.ui.theme.HomeUnknownBg
import com.example.myapplication.ui.theme.HomeUvTile
import com.example.myapplication.ui.theme.HomeWeatherTile
import com.example.myapplication.ui.theme.MyApplicationTheme

// Home page (khal), following the Figma "Home Page" frame.
// Icons are in res/drawable (ic_*_homepage.xml), like the team's other icons.
// The bottom bar is NOT here: MainActivity shows the team's AppBottomBar.
// All colours are in ui/theme/HomeColors.kt.

/** Background + main text colour for one condition tile. */
private data class TilePalette(val bg: Color, val fg: Color)

private val WeatherTile = TilePalette(HomeWeatherTile, HomeInk)
private val HazeTile = TilePalette(HomeHazeTile, HomeInk)
private val UvTile = TilePalette(HomeUvTile, HomeInk)
private val FloodTile = TilePalette(HomeFloodTile, HomeInk)
// Used when a reading is dangerous, so it does not look as calm as the others.
private val DangerTile = TilePalette(HomeDangerBg, HomeDangerText)

@Composable
fun HomeScreen(
    greetingText: String,
    campusStatus: CampusStatus,
    /** Live conditions now, or null while loading / when there is no data. */
    current: Conditions?,
    /** Grey line under the card title: source and time of the data. */
    liveLabel: String,
    isLoading: Boolean,
    /** Shown as "Try again" when the last download failed. */
    onRetry: (() -> Unit)?,
    /** All classes of the week (Home picks the next one itself). */
    weekClasses: List<ClassSlot>,
    today: String,
    forecast: List<HourlyForecast>,
    nowMinute: Int,
    /** MET Malaysia warnings for KL/Selangor that are not about floods. */
    officialWarnings: List<MetWarning>,
    /** Live student reports from the Map module (already filtered). */
    communityReports: List<CommunityReport>,
    nowMillis: Long,
    onNextClassClick: () -> Unit,
    onReportClick: () -> Unit,
    /** Route planner belongs to another teammate; Home only passes the class. */
    onPlanRoute: (ClassSlot) -> Unit,
    modifier: Modifier = Modifier
) {
    val next = upcomingClass(weekClasses, today, nowMinute)
    val classesToday = weekClasses.filter { it.day == today }
    val alerts = current?.let { todaysAlerts(it, classesToday, forecast, nowMinute) }

    // Content scrolls; "Plan my route" stays pinned at the bottom (as in Figma),
    // just above the team's bottom bar.
    Column(modifier.fillMaxSize().background(HomePageBg)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            HomeHeader(greetingText)
            Spacer(Modifier.height(10.dp))
            // Hidden until the admin module posts a status: never guess "open".
            if (campusStatus.isOpen != null) {
                CampusStatusBanner(campusStatus)
                Spacer(Modifier.height(16.dp))
            } else {
                Spacer(Modifier.height(6.dp))
            }
            ConditionsCard(current, liveLabel, isLoading, onRetry)
            Spacer(Modifier.height(16.dp))
            if (current != null) {
                TipBanner(dailyTip(current))
                Spacer(Modifier.height(16.dp))
            }
            NextClassCard(next, onClick = onNextClassClick)
            Spacer(Modifier.height(20.dp))
            Text("Alerts", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = HomeInk)
            Spacer(Modifier.height(10.dp))
            // Official MET warnings first: they matter more than the forecast.
            officialWarnings.forEach { w ->
                AlertCard(
                    title = w.title,
                    body = w.text,
                    footer = "MET Malaysia · until ${w.validTo.takeLast(5)}",
                    danger = true
                )
                Spacer(Modifier.height(10.dp))
            }
            AlertsList(alerts)
            // Not in the Figma: live reports from the Map tab.
            communityReports.forEach { r ->
                AlertCard(
                    title = "${r.title} · ${r.location}",
                    body = "Reported by a student ${minutesAgoLabel(r.createdAtMillis, nowMillis)}" +
                            if (r.confirmCount > 0) " · ${r.confirmCount} confirmed" else "",
                    footer = "Tap to see it on the map",
                    danger = false,
                    onClick = onReportClick
                )
                Spacer(Modifier.height(10.dp))
            }
        }
        Button(
            onClick = { next?.let { onPlanRoute(it.slot) } },
            enabled = next != null, // no class this week = nothing to route to
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = HomeInk, contentColor = HomeCard),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .height(58.dp)
        ) {
            Text("Plan my route", fontSize = 17.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(10.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
        }
    }
}

// 1. Location row + greeting
@Composable
private fun HomeHeader(greetingText: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Outlined.LocationOn, null, tint = HomePurple, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            "Universiti Malaya", color = HomePurple, fontWeight = FontWeight.Medium,
            fontSize = 14.sp, modifier = Modifier.weight(1f)
        )
    }
    Spacer(Modifier.height(8.dp))
    Text(greetingText, fontSize = 34.sp, fontWeight = FontWeight.Bold, color = HomeInk)
}

// 2. Thin campus status banner
@Composable
private fun CampusStatusBanner(status: CampusStatus) {
    val (bg, fg) = when (status.isOpen) {
        true -> HomeOpenBg to HomeOpenText
        false -> HomeDangerBg to HomeDangerText
        null -> HomeUnknownBg to HomeMuted
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(fg))
        Spacer(Modifier.width(10.dp))
        Text(campusBannerText(status), color = fg, fontSize = 15.sp)
    }
}

/** White card with a thin grey border (used several times). */
@Composable
private fun OutlinedCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(HomeCard)
            .border(1.dp, HomeCardBorder, RoundedCornerShape(20.dp))
            .padding(20.dp)
    ) { content() }
}

// 3. "Conditions on campus" with four coloured tiles
@Composable
private fun ConditionsCard(
    c: Conditions?,
    liveLabel: String,
    isLoading: Boolean,
    onRetry: (() -> Unit)?
) {
    OutlinedCard {
        Column {
            Text("Conditions on campus", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = HomeInk)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(liveLabel, fontSize = 13.sp, color = HomeMuted, modifier = Modifier.weight(1f))
                if (onRetry != null) {
                    Text(
                        "Try again", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = HomePurple,
                        modifier = Modifier.clip(CircleShape).clickable { onRetry() }.padding(6.dp)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            if (c == null) {
                // No data yet: grey tiles instead of made-up numbers
                LoadingTiles(isLoading)
                return@Column
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ConditionTile(
                    WeatherTile, "Weather", R.drawable.ic_cloud_homepage,
                    "${c.temperatureC}°C", c.summary.ifBlank { rainLabel(c) }
                )
                ConditionTile(
                    if (c.aqi >= AQI_UNHEALTHY) DangerTile else HazeTile,
                    "Haze", R.drawable.ic_haze_homepage,
                    "${c.aqi} AQI",
                    hazeCaption(c.aqi)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ConditionTile(
                    if (c.uvIndex >= UV_VERY_HIGH) DangerTile else UvTile,
                    "UV index", R.drawable.ic_sun_homepage,
                    // "8 · Very high" does not fit, so the label moves to the caption
                    "${c.uvIndex}", uvLabel(c.uvIndex)
                )
                ConditionTile(
                    if (c.floodWarningActive) DangerTile else FloodTile,
                    "Flood status", R.drawable.ic_flood_homepage,
                    if (c.floodWarningActive) "Warning" else "No alert",
                    if (c.floodWarningActive) c.warningText ?: "Stay alert" else "No warning"
                )
            }
            // Required by WAQI terms when station data is shown. AQI is the US scale.
            Spacer(Modifier.height(10.dp))
            Text(
                if (c.aqiSource?.endsWith("station") == true)
                    "Air: WAQI · DOE Malaysia · ${c.aqiSource}"
                else "Air: CAMS model via Open-Meteo",
                fontSize = 11.sp, color = HomeMuted, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Four empty tiles while loading (or when offline with no saved data). */
@Composable
private fun LoadingTiles(isLoading: Boolean) {
    val v = if (isLoading) "…" else "—"
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ConditionTile(WeatherTile, "Weather", R.drawable.ic_cloud_homepage, v, "")
        ConditionTile(HazeTile, "Haze", R.drawable.ic_haze_homepage, v, "")
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ConditionTile(UvTile, "UV index", R.drawable.ic_sun_homepage, v, "")
        ConditionTile(FloodTile, "Flood status", R.drawable.ic_flood_homepage, v, "")
    }
}
@Composable
private fun RowScope.ConditionTile(
    palette: TilePalette,
    label: String,
    @DrawableRes icon: Int,
    value: String,
    caption: String
) {
    Column(
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .weight(1f)
            .height(85.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(palette.bg)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        // Figma: icon first, then the label, both dark
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, fontSize = 12.sp, lineHeight = 16.sp, color = HomeInk)
        }
        Text(
            value, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, color = palette.fg,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        // 11sp is the smallest size that stays readable. One line only:
        // the full warning text is in the Alerts list below.
        Text(
            caption, fontSize = 11.sp, lineHeight = 13.sp, color = HomeMuted,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

// 4. Light blue tip banner with the cloud mascot
@Composable
private fun TipBanner(tip: DailyTip) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(HomeTipBg)
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        CloudMascot(tip.mood)
        Spacer(Modifier.width(16.dp))
        Column {
            Text(tip.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = HomeInk)
            Text(tip.body, fontSize = 15.sp, color = HomeTextTip)
        }
    }
}

/**
 * Cloud mascot from khal's Figma (ic_happycloud_homepage, ic_sadcloud_homepage).
 * Figma has two faces, so any warning (CAREFUL or WORRIED) uses the sad cloud.
 */
@Composable
private fun CloudMascot(mood: TipMood) {
    val res = if (mood == TipMood.HAPPY) R.drawable.ic_happycloud_homepage else R.drawable.ic_sadcloud_homepage
    Image(painterResource(res), contentDescription = null, modifier = Modifier.size(width = 52.dp, height = 47.dp))
}

// 5. Next class (tap to open the Schedule tab)
@Composable
private fun NextClassCard(next: UpcomingClass?, onClick: () -> Unit) {
    OutlinedCard(Modifier.clickable { onClick() }) {
        Column {
            Text("Next class", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = HomeInk)
            Spacer(Modifier.height(8.dp))
            if (next == null) {
                Text("No classes yet. Tap to add your timetable.", fontSize = 16.sp, color = HomeInk)
            } else {
                Text(next.slot.title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = HomePurple)
                Spacer(Modifier.height(8.dp))
                Text(
                    "${dayPrefix(next)}${timeRange(next.slot.startMinute, next.slot.endMinute)} · ${next.slot.venue}",
                    fontSize = 16.sp, color = HomeTextSecondary
                )
            }
        }
    }
}

// 6. Alerts: one lavender card per alert (red if dangerous)
@Composable
private fun AlertsList(alerts: List<TodayAlert>?) {
    if (alerts == null) {
        // No live data: don't claim "safe"
        AlertCard("Weather alerts unavailable", "We couldn't load today's forecast yet.", null, danger = false)
        Spacer(Modifier.height(10.dp))
        return
    }
    if (alerts.isEmpty()) {
        AlertCard("No weather alerts today", "Conditions look safe for now.", null, danger = false)
        Spacer(Modifier.height(10.dp))
        return
    }
    alerts.forEach { a ->
        val title = if (a.isNow) "${a.alert.headline} now"
        else "${a.alert.headline} at ${formatMinutes(a.atMinute)}"
        AlertCard(
            title, a.alert.advice,
            footer = "Forecast: Open-Meteo",
            danger = a.alert.severity == Severity.DANGER
        )
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun AlertCard(
    title: String,
    body: String,
    footer: String?,
    danger: Boolean,
    onClick: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .background(if (danger) DangerTile.bg else HomeAlertBg)
            .border(1.dp, HomeCardBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(
            title, fontSize = 19.sp, fontWeight = FontWeight.Medium,
            color = if (danger) DangerTile.fg else HomePurple
        )
        Spacer(Modifier.height(6.dp))
        Text(body, fontSize = 14.sp, color = HomeTextSecondary, maxLines = 4, overflow = TextOverflow.Ellipsis)
        if (footer != null) {
            Spacer(Modifier.height(6.dp))
            Text(footer, fontSize = 13.sp, color = HomeMuted)
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 1000)
@Composable
fun HomeScreenPreview() {
    MyApplicationTheme(darkTheme = false) {
        HomeScreen(
            greetingText = "Good morning!",
            campusStatus = CampusStatus(isOpen = true, message = ""),
            current = previewConditions,
            liveLabel = "Open-Meteo · updated 09:15",
            isLoading = false,
            onRetry = null,
            weekClasses = listOf(ClassSlot("1", "Data Structures", "Lecture Hall 2", 600, 660, "Mon")),
            today = "Mon",
            forecast = listOf(HourlyForecast(10 * 60, previewConditions.copy(rainChancePercent = 80))),
            nowMinute = 9 * 60 + 20,
            officialWarnings = emptyList(),
            communityReports = emptyList(),
            nowMillis = 0L,
            onNextClassClick = {},
            onReportClick = {},
            onPlanRoute = {}
        )
    }
}

/** Only for the Android Studio preview above, never shown in the app. */
private val previewConditions = Conditions(
    temperatureC = 30, summary = "Partly cloudy", rainChancePercent = 30,
    rainMmPerHour = 0.0, aqi = 32, uvIndex = 6, floodWarningActive = false
)

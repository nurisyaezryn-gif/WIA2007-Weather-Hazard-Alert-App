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
import com.example.myapplication.ui.theme.HomePurpleSoft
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
    studentName: String,
    campusStatus: CampusStatus,
    current: Conditions,
    /** All classes of the week (Home picks the next one itself). */
    weekClasses: List<ClassSlot>,
    today: String,
    forecast: List<HourlyForecast>,
    nowMinute: Int,
    isDemo: Boolean,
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
    val alerts = todaysAlerts(current, classesToday, forecast, nowMinute)

    // Content scrolls; "Plan my route" stays pinned at the bottom (as in Figma),
    // just above the team's bottom bar.
    Column(modifier.fillMaxSize().background(HomePageBg)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            HomeHeader(studentName, isDemo)
            Spacer(Modifier.height(10.dp))
            CampusStatusBanner(campusStatus)
            Spacer(Modifier.height(16.dp))
            ConditionsCard(current, isDemo)
            Spacer(Modifier.height(16.dp))
            TipBanner(dailyTip(current))
            Spacer(Modifier.height(16.dp))
            NextClassCard(next, isDemo, onClick = onNextClassClick)
            Spacer(Modifier.height(20.dp))
            Text("Alerts", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = HomeInk)
            Spacer(Modifier.height(10.dp))
            AlertsList(alerts, isDemo)
            // Not in the Figma: live reports from the Map tab. Real data, so no "demo" label.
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

// 1. Location row + DEMO badge + greeting
@Composable
private fun HomeHeader(name: String, isDemo: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Outlined.LocationOn, null, tint = HomePurple, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            "Universiti Malaya", color = HomePurple, fontWeight = FontWeight.Medium,
            fontSize = 14.sp, modifier = Modifier.weight(1f)
        )
        // Honest label: readings are not live yet.
        if (isDemo) {
            Text(
                "DEMO", color = HomePurple, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(HomePurpleSoft)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    Text("Hello, $name!", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = HomeInk)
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
private fun ConditionsCard(c: Conditions, isDemo: Boolean) {
    OutlinedCard {
        Column {
            Text("Conditions on campus", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = HomeInk)
            Spacer(Modifier.height(4.dp))
            Text(if (isDemo) "Demo readings · not live" else "Live readings", fontSize = 13.sp, color = HomeMuted)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ConditionTile(
                    WeatherTile, "Weather", R.drawable.ic_cloud_homepage,
                    "${c.temperatureC}°C", c.summary.ifBlank { rainLabel(c) }
                )
                ConditionTile(
                    if (c.airPollutantIndex >= API_UNHEALTHY) DangerTile else HazeTile,
                    "Haze", R.drawable.ic_haze_homepage,
                    "${c.airPollutantIndex} API", hazeCaption(c.airPollutantIndex)
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ConditionTile(
                    if (c.uvIndex >= UV_VERY_HIGH) DangerTile else UvTile,
                    "UV index", R.drawable.ic_sun_homepage,
                    "${c.uvIndex} · ${uvLabel(c.uvIndex)}", uvCaption(c.uvIndex)
                )
                ConditionTile(
                    if (c.floodWarningActive) DangerTile else FloodTile,
                    "Flood status", R.drawable.ic_flood_homepage,
                    if (c.floodWarningActive) "Warning" else "No alert",
                    if (c.floodWarningActive) "Avoid travelling to campus" else "No flooding reported"
                )
            }
        }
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
            .height(132.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(palette.bg)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // Figma: icon first, then the label, both dark
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, fontSize = 14.sp, color = HomeInk)
        }
        Text(
            value, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = palette.fg,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Text(caption, fontSize = 13.sp, color = HomeMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
private fun NextClassCard(next: UpcomingClass?, isDemo: Boolean, onClick: () -> Unit) {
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
            if (isDemo) {
                Spacer(Modifier.height(10.dp))
                Text("Sample timetable", fontSize = 13.sp, color = HomeMuted)
            }
        }
    }
}

// 6. Alerts: one lavender card per alert (red if dangerous)
@Composable
private fun AlertsList(alerts: List<TodayAlert>, isDemo: Boolean) {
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
            footer = if (isDemo) "Demo forecast · not live" else null,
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
        Text(body, fontSize = 14.sp, color = HomeTextSecondary)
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
            studentName = DEMO_STUDENT_NAME,
            campusStatus = demoCampusStatus,
            current = demoCurrentConditions,
            weekClasses = listOf(ClassSlot("1", "Data Structures", "Lecture Hall 2", 600, 660, "Mon")),
            today = "Mon",
            forecast = demoForecast,
            nowMinute = 9 * 60 + 20,
            isDemo = true,
            communityReports = emptyList(),
            nowMillis = 0L,
            onNextClassClick = {},
            onReportClick = {},
            onPlanRoute = {}
        )
    }
}

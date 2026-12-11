package com.example.myapplication

// DEMO data for the Home page. Replace later with: weather API (e.g. MET
// Malaysia / OpenWeather), haze from APIMS, flood from JPS, campus status from
// Firestore (admin module). Values below are made up.

const val DEMO_STUDENT_NAME = "Ezryn"

val demoCampusStatus = CampusStatus(isOpen = true, message = "Classes are running as scheduled")

val demoCurrentConditions = Conditions(
    temperatureC = 30, summary = "Partly cloudy", rainChancePercent = 30,
    rainMmPerHour = 0.0, airPollutantIndex = 32, uvIndex = 6, floodWarningActive = false
)

/** Today's forecast by hour (minutes after midnight). */
val demoForecast = listOf(
    HourlyForecast(8 * 60, demoCurrentConditions),
    HourlyForecast(10 * 60, demoCurrentConditions.copy(rainChancePercent = 80, summary = "Rain")),
    HourlyForecast(12 * 60, demoCurrentConditions.copy(uvIndex = 9, summary = "Sunny")),
    HourlyForecast(16 * 60, demoCurrentConditions.copy(rainChancePercent = 40))
)

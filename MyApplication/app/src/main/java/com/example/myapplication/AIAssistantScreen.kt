package com.example.myapplication

import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.ScrollView

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.widget.doOnTextChanged
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.remember

import kotlinx.coroutines.launch

@Composable
fun AIAssistantScreen() {

    val scope = rememberCoroutineScope()
    val geminiService = GeminiChatService()
    val weatherService = WeatherService()
    val airQualityService = AirQualityService()
    val floodService = FloodService()
    val campusGeocodingService = CampusGeocodingService()
    fun extractDestination(query: String): String? {
        val patterns = listOf(
            "how do i get to",
            "how do i go to",
            "how to get to",
            "directions to",
            "route to",
            "navigate to",
            "take me to",
            "go to"
        )

        val lowerQuery = query.lowercase()

        for (pattern in patterns) {
            val index = lowerQuery.indexOf(pattern)

            if (index != -1) {
                return query.substring(index + pattern.length)
                    .trim()
                    .trimEnd('?', '.', '!')
                    .takeIf { it.isNotBlank() }
            }
        }

        return null
    }
    val locationService = LocationService(
        androidx.compose.ui.platform.LocalContext.current
    )
    val locationPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->

            val fineGranted =
                permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true

            val coarseGranted =
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true

            if (fineGranted || coarseGranted) {

                locationService.getCurrentLocation { location ->

                    if (location != null) {

                        android.util.Log.d(
                            "GPS_LOCATION",
                            "Latitude: ${location.latitude}, " +
                                    "Longitude: ${location.longitude}"
                        )

                    } else {

                        android.util.Log.e(
                            "GPS_LOCATION",
                            "Unable to retrieve current location"
                        )
                    }
                }

            } else {

                android.util.Log.e(
                    "GPS_LOCATION",
                    "Location permission denied"
                )
            }
        }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->

            val view = LayoutInflater.from(context)
                .inflate(R.layout.fragment_first, null, false)

            val etQuery = view.findViewById<EditText>(R.id.et_query)
            val btnMic = view.findViewById<FrameLayout>(R.id.btn_mic)
            val ivMicOrSend = view.findViewById<ImageView>(R.id.iv_mic_or_send)
            val chatContainer = view.findViewById<LinearLayout>(R.id.chat_container)
            val responseLayout = view.findViewById<LinearLayout>(R.id.layout_ai_response)
            val responseTitle = view.findViewById<TextView>(R.id.tv_response_title)
            val scrollContent = view.findViewById<ScrollView>(R.id.scroll_content)

            fun addMessage(message: String, isUser: Boolean) {

                responseLayout.visibility = View.VISIBLE

                val messageView = TextView(context).apply {
                    text = message
                    textSize = 14f
                    setTextColor(Color.parseColor("#29252F"))
                    setPadding(40, 32, 40, 32)

                    background = GradientDrawable().apply {
                        cornerRadius = 24f
                        setColor(
                            if (isUser) Color.parseColor("#EAE1F7")
                            else Color.WHITE
                        )
                    }
                }

                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    gravity = if (isUser) Gravity.END else Gravity.START
                    bottomMargin = 24
                }

                chatContainer.addView(messageView, params)

                scrollContent.post {
                    scrollContent.fullScroll(View.FOCUS_DOWN)
                }
            }

            fun submitQuery(query: String) {

                if (query.isBlank() || !btnMic.isEnabled) return
                val routeKeywords = listOf(
                    "route",
                    "directions",
                    "direction",
                    "how do i get to",
                    "how to get to",
                    "navigate",
                    "walking route",
                    "driving route"
                )

                val isRouteQuestion = routeKeywords.any {
                    query.contains(it, ignoreCase = true)
                }

                if (isRouteQuestion) {
                    locationPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }

                addMessage(query, true)

                etQuery.text.clear()
                btnMic.isEnabled = false

                responseTitle.text = "Campus AI Assistant"

                scope.launch{
                    if (isRouteQuestion) {
                        val destinationName = extractDestination(query)

                        if (destinationName == null) {
                            addMessage(
                                "Please specify your destination within Universiti Malaya. For example: How do I get to FCSIT?",
                                false
                            )
                            btnMic.isEnabled = true
                            return@launch
                        }

                        val destination =
                            campusGeocodingService.searchDestination(destinationName)

                        if (destination != null) {
                            locationService.getCurrentLocation { location ->

                                if (location != null) {

                                    scope.launch {

                                        val routeService = CampusRouteService()

                                        val walkingRoute = routeService.getRoute(
                                            location.latitude,
                                            location.longitude,
                                            destination.latitude,
                                            destination.longitude,
                                            "foot-walking"
                                        )

                                        val drivingRoute = routeService.getRoute(
                                            location.latitude,
                                            location.longitude,
                                            destination.latitude,
                                            destination.longitude,
                                            "driving-car"
                                        )
                                        val routeMessage = buildString {

                                            append("Directions to ${destination.name}\n\n")

                                            // Walking route
                                            if (walkingRoute != null) {
                                                append("WALKING ROUTE\n")
                                                append("Distance: ${walkingRoute.distanceMeters.toInt()} metres\n")
                                                append("Estimated time: ${walkingRoute.durationSeconds.toInt() / 60} minutes\n\n")

                                                append("Directions:\n")

                                                walkingRoute.instructions.forEachIndexed { index, instruction ->
                                                    append("${index + 1}. $instruction\n")
                                                }

                                                append("\n")
                                            } else {
                                                append("Walking route could not be calculated.\n\n")
                                            }

                                            // Driving route
                                            if (drivingRoute != null) {
                                                append("DRIVING ROUTE\n")
                                                append("Distance: ${drivingRoute.distanceMeters.toInt()} metres\n")
                                                append("Estimated time: ${drivingRoute.durationSeconds.toInt() / 60} minutes\n\n")

                                                append("Directions:\n")

                                                drivingRoute.instructions.forEachIndexed { index, instruction ->
                                                    append("${index + 1}. $instruction\n")
                                                }

                                            } else {
                                                append("Driving route is unavailable.\n")
                                            }

                                            append("\nThese are estimated routes. Please check actual road conditions before travelling.")
                                        }

                                        addMessage(routeMessage, false)


                                    }

                                } else {
                                    android.util.Log.e(
                                        "CAMPUS_ROUTE_TEST",
                                        "GPS location unavailable"
                                    )
                                }
                            }

                        } else {
                            android.util.Log.e(
                                "CAMPUS_ROUTE_TEST",
                                "FCSIT destination not found"
                            )
                        }
                    }
                    // Test JPS flood data
                    val floodData = floodService.getFloodData()

                    if (floodData.isNotEmpty()) {

                        for (station in floodData) {
                            android.util.Log.d(
                                "FLOOD_TEST",
                                "Station: ${station.stationName}, " +
                                        "Code: ${station.stationCode}, " +
                                        "Water Level: ${station.waterLevel} m, " +
                                        "Normal: ${station.normalLevel} m, " +
                                        "Alert: ${station.alertLevel} m, " +
                                        "Warning: ${station.warningLevel} m, " +
                                        "Danger: ${station.dangerLevel} m, " +
                                        "Status: ${station.status}, " +
                                        "Updated: ${station.lastUpdated}"
                            )
                        }

                    } else {
                        android.util.Log.e(
                            "FLOOD_TEST",
                            "No flood station data retrieved"
                        )
                    }


                    // Test weather API
                    val weather = weatherService.getWeather()

                    if (weather != null) {
                        android.util.Log.d(
                            "WEATHER_TEST",
                            "Temperature: ${weather.temperature}°C, " +
                                    "Humidity: ${weather.humidity}%, " +
                                    "Rain probability: ${weather.rainProbability}%, " +
                                    "Condition: ${weather.description}"
                        )
                    } else {
                        android.util.Log.e(
                            "WEATHER_TEST",
                            "Weather data could not be retrieved"
                        )
                    }

                    // Keep existing Gemini response
                    val forecasts = weatherService.getHourlyForecast()
                    val haze = airQualityService.getPetalingJayaAirQuality()

                    if (haze != null) {
                        android.util.Log.d(
                            "AIR_QUALITY_TEST",
                            "Station: ${haze.stationName}, " +
                                    "API: ${haze.api}, " +
                                    "Class: ${haze.classification}, " +
                                    "Updated: ${haze.recordTime}"
                        )
                    } else {
                        android.util.Log.e(
                            "AIR_QUALITY_TEST",
                            "Could not retrieve APIMS data"
                        )
                    }

                    val reply = geminiService.sendMessage(
                        query,
                        weather,
                        forecasts,
                        haze,
                        floodData
                    )

                    addMessage(reply, false)

                    btnMic.isEnabled = true
                }
            }

            // Dry route recommendation
            view.findViewById<View>(R.id.card_dry_route)
                .setOnClickListener {
                    submitQuery("Find a dry route around Universiti Malaya")
                }

            // Flood risk recommendation
            view.findViewById<View>(R.id.card_flood_risks)
                .setOnClickListener {
                    submitQuery("How can I avoid flood risks around campus?")
                }

            // Best departure time recommendation
            view.findViewById<View>(R.id.card_best_time)
                .setOnClickListener {
                    submitQuery("What is the best time to leave?")
                }

            // Send button
            btnMic.setOnClickListener {
                submitQuery(etQuery.text.toString().trim())
            }

            // Keyboard send action
            etQuery.setOnEditorActionListener { _, actionId, _ ->

                if (actionId == EditorInfo.IME_ACTION_SEND) {
                    submitQuery(etQuery.text.toString().trim())
                    true
                } else {
                    false
                }
            }

            // Change microphone icon to send icon
            etQuery.doOnTextChanged { text, _, _, _ ->

                ivMicOrSend.setImageResource(
                    if (text.isNullOrBlank()) R.drawable.ic_mic
                    else R.drawable.ic_send
                )
            }

            view
        }
    )
}


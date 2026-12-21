package com.example.myapplication

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class GeminiChatService {

    private val model = Firebase.ai(
        backend = GenerativeBackend.googleAI()
    ).generativeModel("gemini-3.5-flash-lite")

    suspend fun sendMessage(
        userMessage: String,
        weather: WeatherData?,
        forecasts: List<AiHourlyForecast>,
        haze: HazeData?,
        floodData: List<FloodData>
    ): String = withContext(Dispatchers.IO) {

        try {

            // Weather information
            val weatherContext = if (weather != null) {
                """
                CURRENT WEATHER INFORMATION:
                Temperature: ${weather.temperature}°C
                Humidity: ${weather.humidity}%
                Rain probability: ${weather.rainProbability}%
                Precipitation: ${weather.precipitation} mm
                Wind speed: ${weather.windSpeed} km/h
                Condition: ${weather.description}
                """.trimIndent()
            } else {
                "Current weather information is unavailable."
            }

            // Hourly forecast
            val forecastContext = if (forecasts.isNotEmpty()) {
                forecasts.joinToString("\n") { forecast ->
                    """
                    Time: ${forecast.time}
                    Temperature: ${forecast.temperature}°C
                    Rain probability: ${forecast.rainProbability}%
                    Condition: ${forecast.description}
                    """.trimIndent()
                }
            } else {
                "Hourly forecast information is unavailable."
            }

            // Haze information
            val hazeContext = if (haze != null) {
                """
                MALAYSIA OFFICIAL AIR POLLUTANT INDEX (API/IPU):
                Monitoring station: ${haze.stationName}
                Station ID: ${haze.stationId}
                API/IPU reading: ${haze.api}
                Classification: ${haze.classification}
                Record time: ${haze.recordTime}

                This reading comes from Petaling Jaya.
                It is not a direct measurement from inside
                Universiti Malaya campus.
                """.trimIndent()
            } else {
                """
                The latest APIMS air-quality reading is unavailable.
                Do not invent an API/IPU value.
                """.trimIndent()
            }

            // Flood information
            val floodContext = if (floodData.isNotEmpty()) {

                floodData.joinToString("\n\n") { station ->

                    val riskLevel = when {
                        station.waterLevel >= station.dangerLevel ->
                            "DANGER"

                        station.waterLevel >= station.warningLevel ->
                            "WARNING"

                        station.waterLevel >= station.alertLevel ->
                            "ALERT"

                        station.waterLevel >= station.normalLevel ->
                            "AT OR ABOVE NORMAL"

                        else ->
                            "BELOW NORMAL"
                    }

                    """
                    JPS RIVER MONITORING STATION:

                    Station name: ${station.stationName}
                    Station code: ${station.stationCode}
                    Water level: ${station.waterLevel} m

                    Normal threshold: ${station.normalLevel} m
                    Alert threshold: ${station.alertLevel} m
                    Warning threshold: ${station.warningLevel} m
                    Danger threshold: ${station.dangerLevel} m

                    Assessment: $riskLevel
                    Station status: ${station.status}
                    Last updated: ${station.lastUpdated}
                    """.trimIndent()
                }

            } else {
                """
                JPS FLOOD INFORMATION:
                River monitoring data is unavailable.
                Do not invent river levels or flood conditions.
                """.trimIndent()
            }

            // Main Gemini prompt
            val prompt = """
                You are the AI Assistant for Weazard,
                a Weather-Hazard Alert App for Universiti Malaya students.

                Help students with:
                1. Weather-related questions.
                2. Flood and haze safety information.
                3. Campus travel and route suggestions.
                4. Suggestions about when to leave for class.

                CURRENT WEATHER:
                $weatherContext

                HOURLY WEATHER FORECAST:
                $forecastContext

                AIR QUALITY INFORMATION:
                $hazeContext

                JPS FLOOD MONITORING INFORMATION:
                $floodContext

                FLOOD INTERPRETATION RULES:

                1. Interpret each station using its own thresholds.
                2. Do not mix the thresholds of different stations.
                3. Below Normal means the reading is below the
                   station's Normal threshold.
                4. At or Above Normal means the reading has reached
                   Normal but remains below Alert.
                5. Alert means the reading has reached the Alert threshold.
                6. Warning means the reading has reached the Warning threshold.
                7. Danger means the reading has reached the Danger threshold.
                8. Always mention the station name, water level and
                   last updated time when discussing its reading.
                9. If a station is inactive or its data is unavailable,
                   explain that clearly.
                10. Never invent missing readings.

                IMPORTANT FLOOD SAFETY RULES:

                - River readings are measurements at monitoring stations.
                - They do not directly measure water levels on roads
                  or inside Universiti Malaya.
                - A high river reading does not automatically mean
                  a road to UM is flooded.
                - A low river reading does not guarantee that roads
                  are free from flash flooding.
                - Do not claim that UM or any road is flooded unless
                  verified road-flood information is supplied.
                - Do not claim a route is safe based only on river readings.
                - Explain when there is insufficient information to
                  determine whether flooding will affect a particular route.
                - Give practical and cautious travel recommendations.

                WEATHER RULES:

                - Use the supplied weather information.
                - Do not invent current weather conditions.
                - Use hourly forecasts for upcoming weather questions.
                - Compare rain probabilities across available hours.
                - Mention forecast times when discussing possible rain.
                - Do not guarantee that it will or will not rain.
                - If forecast information is unavailable, explain that clearly.
                
                ROUTE AND WEATHER-AWARE TRAVEL RULES: 
                - When students ask for directions or campus routes, consider the supplied current weather and hourly forecast.
                - If rain probability is high or precipitation is occurring, inform students that walking may be less comfortable and suggest considering driving or other transport.
                - If rain is forecast near the student's departure time, mention the relevant forecast time.
                - If heavy rain is reported, remind students to be cautious around potentially slippery or waterlogged areas.
                - When JPS river monitoring data reaches Alert, Warning or Danger levels, highlight the relevant station and its latest reading.
                - Explain that river monitoring readings do not confirm whether a particular road is flooded.
                - If air quality is unhealthy, provide appropriate precautions based on the supplied API/IPU classification.
                - Never claim that a calculated walking or driving route avoids flooding unless verified road-flood information is available.
                - Do not change the calculated route instructions. Provide weather and hazard information separately.
                - If weather, haze or flood information is unavailable, clearly explain the limitation.
                - Give practical recommendations without unnecessarily discouraging students from travelling.

                HAZE RULES:

                - Use the supplied Malaysian API/IPU reading.
                - Do not convert Malaysian API/IPU into US AQI.
                - Mention the Petaling Jaya monitoring station and record time.
                - Do not describe it as a direct UM campus measurement.
                - If unavailable, explain that clearly.

                GENERAL RULES:

                - Focus on Universiti Malaya when relevant.
                - Give clear, friendly and concise answers.
                - Never invent weather, haze, flood or road information.
                - Clearly distinguish measured data from estimates.

                STUDENT'S QUESTION:
                $userMessage

            """.trimIndent()

            val response = model.generateContent(prompt)

            response.text
                ?: "Sorry, I couldn't generate a response."

        } catch (e: Exception) {

            Log.e("GeminiChatService", "Gemini request failed", e)

            "Sorry, something went wrong. Please try again."
        }
    }
}


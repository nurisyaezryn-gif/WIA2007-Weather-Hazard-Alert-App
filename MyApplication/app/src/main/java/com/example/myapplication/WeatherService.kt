package com.example.myapplication

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL

data class WeatherData(
    val temperature: Double,
    val humidity: Int,
    val rainProbability: Int,
    val precipitation: Double,
    val windSpeed: Double,
    val description: String
)
// Named AiHourlyForecast so it does not clash with HourlyForecast in HomeLogic.kt
data class AiHourlyForecast(
    val time: String,
    val temperature: Double,
    val rainProbability: Int,
    val description: String
)
data class AirQualityData(
    val usAqi: Int,
    val pm25: Double,
    val pm10: Double
)

class WeatherService {

    suspend fun getWeather(): WeatherData? =
        withContext(Dispatchers.IO) {

            try {
                val latitude = 3.1201
                val longitude = 101.6544

                val url = URL(
                    "https://api.open-meteo.com/v1/forecast" +
                            "?latitude=$latitude" +
                            "&longitude=$longitude" +
                            "&current=temperature_2m,relative_humidity_2m," +
                            "precipitation,weather_code,wind_speed_10m" +
                            "&hourly=precipitation_probability" +
                            "&timezone=Asia%2FKuala_Lumpur"
                )

                val result = url.readText()
                val json = JSONObject(result)

                val current = json.getJSONObject("current")
                val hourly = json.getJSONObject("hourly")

                val weatherCode = current.getInt("weather_code")

                val rainProbability =
                    hourly.getJSONArray("precipitation_probability")
                        .optInt(0, 0)

                WeatherData(
                    temperature = current.getDouble("temperature_2m"),
                    humidity = current.getInt("relative_humidity_2m"),
                    rainProbability = rainProbability,
                    precipitation = current.getDouble("precipitation"),
                    windSpeed = current.getDouble("wind_speed_10m"),
                    description = getWeatherDescription(weatherCode)
                )

            } catch (e: Exception) {
                android.util.Log.e(
                    "WeatherService",
                    "Failed to retrieve weather",
                    e
                )
                null
            }
        }
    suspend fun getHourlyForecast(): List<AiHourlyForecast> =
        withContext(Dispatchers.IO) {

            try {
                val latitude = 3.1201
                val longitude = 101.6544

                val url = URL(
                    "https://api.open-meteo.com/v1/forecast" +
                            "?latitude=$latitude" +
                            "&longitude=$longitude" +
                            "&hourly=temperature_2m,precipitation_probability,weather_code" +
                            "&forecast_days=1" +
                            "&timezone=Asia%2FKuala_Lumpur"
                )

                val result = url.readText()
                val json = JSONObject(result)
                val hourly = json.getJSONObject("hourly")

                val times = hourly.getJSONArray("time")
                val temperatures = hourly.getJSONArray("temperature_2m")
                val rainProbabilities =
                    hourly.getJSONArray("precipitation_probability")
                val weatherCodes = hourly.getJSONArray("weather_code")

                val forecasts = mutableListOf<AiHourlyForecast>()

                for (i in 0 until times.length()) {
                    forecasts.add(
                        AiHourlyForecast(
                            time = times.getString(i),
                            temperature = temperatures.getDouble(i),
                            rainProbability = rainProbabilities.optInt(i, 0),
                            description = getWeatherDescription(
                                weatherCodes.getInt(i)
                            )
                        )
                    )
                }

                forecasts

            } catch (e: Exception) {
                android.util.Log.e(
                    "WeatherService",
                    "Failed to retrieve hourly forecast",
                    e
                )
                emptyList()
            } }
    suspend fun getAirQuality(): AirQualityData? =
        withContext(Dispatchers.IO) {

            try {
                val url = URL(
                    "https://air-quality-api.open-meteo.com/v1/air-quality" +
                            "?latitude=3.1201" +
                            "&longitude=101.6544" +
                            "&current=us_aqi,pm2_5,pm10" +
                            "&timezone=Asia%2FKuala_Lumpur"
                )

                val connection = url.openConnection()
                val response = connection.getInputStream()
                    .bufferedReader()
                    .use { it.readText() }

                val json = JSONObject(response)
                val current = json.getJSONObject("current")

                AirQualityData(
                    usAqi = current.getInt("us_aqi"),
                    pm25 = current.getDouble("pm2_5"),
                    pm10 = current.getDouble("pm10")
                )

            } catch (e: Exception) {
                android.util.Log.e(
                    "AIR_QUALITY",
                    "Failed to retrieve air quality",
                    e
                )
                null
            }
        }


    private fun getWeatherDescription(code: Int): String {
        return when (code) {
            0 -> "Clear sky"
            1, 2 -> "Mainly clear or partly cloudy"
            3 -> "Overcast"
            45, 48 -> "Foggy"
            51, 53, 55 -> "Drizzle"
            61, 63, 65 -> "Rain"
            71, 73, 75 -> "Snow"
            80, 81, 82 -> "Rain showers"
            95, 96, 99 -> "Thunderstorm"
            else -> "Unknown weather conditions"
        }
    }
}

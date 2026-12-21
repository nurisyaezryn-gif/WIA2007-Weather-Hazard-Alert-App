package com.example.myapplication

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class CampusRouteResult(
    val travelMode: String,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val instructions: List<String>
)

class CampusRouteService {

    suspend fun getRoute(
        startLatitude: Double,
        startLongitude: Double,
        destinationLatitude: Double,
        destinationLongitude: Double,
        travelMode: String
    ): CampusRouteResult? = withContext(Dispatchers.IO) {

        var connection: HttpURLConnection? = null

        try {
            val apiKey = BuildConfig.OPENROUTESERVICE_KEY

            if (apiKey.isBlank()) {
                Log.e("CAMPUS_ROUTE", "OpenRouteService API key is missing")
                return@withContext null
            }

            val url = URL(
                "https://api.heigit.org/openrouteservice/v2/directions/$travelMode/json"
            )

            connection = url.openConnection() as HttpURLConnection

            connection.requestMethod = "POST"
            connection.setRequestProperty("Authorization", apiKey)
            connection.setRequestProperty("Content-Type", "application/json")
            connection.doOutput = true
            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            val coordinates = JSONArray().apply {
                put(
                    JSONArray().put(startLongitude).put(startLatitude)
                )
                put(
                    JSONArray().put(destinationLongitude).put(destinationLatitude)
                )
            }

            val requestBody = JSONObject().apply {
                put("coordinates", coordinates)
                put("instructions", true)
            }

            connection.outputStream.use { output ->
                output.write(requestBody.toString().toByteArray())
            }

            val responseCode = connection.responseCode

            if (responseCode != HttpURLConnection.HTTP_OK) {
                val errorBody = connection.errorStream
                    ?.bufferedReader()
                    ?.use { it.readText() }

                Log.e(
                    "CAMPUS_ROUTE",
                    "HTTP Error: $responseCode, Response: $errorBody"
                )

                return@withContext null
            }

            val response = connection.inputStream
                .bufferedReader()
                .use { it.readText() }

            val json = JSONObject(response)

            if (!json.has("routes")) {
                Log.e("CAMPUS_ROUTE", "Unexpected API response: $response")
                return@withContext null
            }

            val routes = json.getJSONArray("routes")

            if (routes.length() == 0) {
                Log.e("CAMPUS_ROUTE", "No routes returned")
                return@withContext null
            }

            val route = routes.getJSONObject(0)
            val summary = route.getJSONObject("summary")
            val instructions = mutableListOf<String>()
            val segments = route.getJSONArray("segments")

            for (i in 0 until segments.length()) {
                val steps = segments.getJSONObject(i)
                    .getJSONArray("steps")

                for (j in 0 until steps.length()) {
                    val step = steps.getJSONObject(j)
                    instructions.add(step.getString("instruction"))
                }
            }

            CampusRouteResult(
                travelMode = travelMode,
                distanceMeters = summary.getDouble("distance"),
                durationSeconds = summary.getDouble("duration"),
                instructions = instructions
            )

        } catch (e: Exception) {
            Log.e("CAMPUS_ROUTE", "Failed to calculate route", e)
            null

        } finally {
            connection?.disconnect()
        }
    }
}

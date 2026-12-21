package com.example.myapplication

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class GeocodedDestination(
    val name: String,
    val latitude: Double,
    val longitude: Double
)

class CampusGeocodingService {

    suspend fun searchDestination(destination: String): GeocodedDestination? =
        withContext(Dispatchers.IO) {

            var connection: HttpURLConnection? = null

            try {
                // Special case for FCSIT
                if (
                    destination.equals("FCSIT", ignoreCase = true) ||
                    destination.equals("FSKTM", ignoreCase = true) ||
                    destination.contains(
                        "Faculty of Computer Science",
                        ignoreCase = true
                    )
                ) {
                    Log.e("FCSIT_TEST", "FCSIT coordinates: Latitude = 3.128053, Longitude = 101.650464")
                    return@withContext GeocodedDestination(
                        name = "Faculty of Computer Science and Information Technology",
                        latitude = 3.128053,
                        longitude = 101.650464
                    )
                }

                // Get Geoapify API key
                val apiKey = BuildConfig.GEOAPIFY_KEY

                if (apiKey.isBlank()) {
                    Log.e("CAMPUS_GEOCODING", "Geoapify API key is missing")
                    return@withContext null
                }

                // Prepare search text
                val searchText = URLEncoder.encode(
                    "$destination, Universiti Malaya, Kuala Lumpur, Malaysia",
                    "UTF-8"
                )

                // Geoapify search URL, restricted to the UM campus area
                val url = URL(
                    "https://api.geoapify.com/v1/geocode/search" +
                            "?text=$searchText" +
                            "&filter=rect:101.645,3.105,101.675,3.135" +
                            "&limit=5" +
                            "&apiKey=$apiKey"
                )

                connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                connection.connectTimeout = 30000
                connection.readTimeout = 30000

                val responseCode = connection.responseCode

                if (responseCode != HttpURLConnection.HTTP_OK) {
                    val errorBody = connection.errorStream
                        ?.bufferedReader()
                        ?.use { it.readText() }

                    Log.e(
                        "CAMPUS_GEOCODING",
                        "Geoapify HTTP Error: $responseCode, $errorBody"
                    )

                    return@withContext null
                }

                // Read Geoapify response
                val response = connection.inputStream
                    .bufferedReader()
                    .use { it.readText() }

                val json = JSONObject(response)

                Log.e("CAMPUS_GEOCODING", "Geoapify response: $response")

                if (!json.has("features")) {
                    Log.e("CAMPUS_GEOCODING", "No features found in Geoapify response")
                    return@withContext null
                }

                val results = json.getJSONArray("features")

                if (results.length() == 0) {
                    Log.e("CAMPUS_GEOCODING", "No destinations found")
                    return@withContext null
                }

                for (i in 0 until results.length()) {

                    val result = results.getJSONObject(i)
                    val properties = result.getJSONObject("properties")

                    val latitude = properties.getDouble("lat")
                    val longitude = properties.getDouble("lon")

                    if (
                        latitude in 3.105..3.135 &&
                        longitude in 101.645..101.675
                    ) {
                        val destinationResult = GeocodedDestination(
                            name = properties.optString("formatted", destination),
                            latitude = latitude,
                            longitude = longitude
                        )

                        Log.d(
                            "CAMPUS_GEOCODING",
                            "Found destination: $destinationResult"
                        )

                        return@withContext destinationResult

                    } }

                Log.e(
                    "CAMPUS_GEOCODING",
                    "No matching destination found inside UM campus area"
                )

                null

            } catch (e: Exception) {
                Log.e(
                    "CAMPUS_GEOCODING",
                    "Geoapify search failed",
                    e
                )

                null

            } finally {
                connection?.disconnect()
            }
        }
}


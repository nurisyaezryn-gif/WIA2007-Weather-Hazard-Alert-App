package com.example.myapplication

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class HazeData(
    val stationName: String,
    val stationId: String,
    val api: Int,
    val classification: String,
    val recordTime: String
)

class AirQualityService {

    suspend fun getPetalingJayaAirQuality(): HazeData? =
        withContext(Dispatchers.IO) {

            var connection: HttpURLConnection? = null

            try {
                val url = URL(
                    "https://eqms.doe.gov.my/api3/publicportalapims/mapcaqm" +
                            "?_ts=${System.currentTimeMillis()}"
                )

                connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                connection.connectTimeout = 15000
                connection.readTimeout = 15000

                val responseCode = connection.responseCode

                if (responseCode != HttpURLConnection.HTTP_OK) {
                    Log.e("AIR_QUALITY", "HTTP Error: $responseCode")
                    return@withContext null
                }

                val response = connection.inputStream
                    .bufferedReader()
                    .use { it.readText() }

                val jsonObject = JSONObject(response)
                val dataArray = jsonObject.getJSONArray("data")

                for (i in 0 until dataArray.length()) {

                    val station = dataArray.getJSONObject(i)

                    if (station.optString("STATION_ID") == "CA19B") {

                        if (station.optInt("STATION_STATUS") != 1) {
                            Log.e("AIR_QUALITY", "Station is inactive")
                            return@withContext null
                        }

                        return@withContext HazeData(
                            stationName = station.optString("STATION_LOCATION"),
                            stationId = station.optString("STATION_ID"),
                            api = station.optInt("API"),
                            classification = station.optString("CLASS"),
                            recordTime = station.optString("RECORD_DT")
                        )
                    }
                }

                Log.e("AIR_QUALITY", "Petaling Jaya station not found")
                null

            } catch (e: Exception) {
                Log.e("AIR_QUALITY", "Failed to retrieve API data", e)
                null

            } finally {
                connection?.disconnect()
            }
        }
}

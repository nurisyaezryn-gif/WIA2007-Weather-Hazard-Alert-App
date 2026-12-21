package com.example.myapplication

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup

data class FloodData(
    val stationName: String,
    val stationCode: String,
    val waterLevel: Double,
    val normalLevel: Double,
    val alertLevel: Double,
    val warningLevel: Double,
    val dangerLevel: Double,
    val status: String,
    val lastUpdated: String
)

class FloodService {

    companion object {
        private const val TAG = "FLOOD_SERVICE"

        private const val KL_URL =
            "https://publicinfobanjir.water.gov.my/aras-air-data-cognos/" +
                    "?state=WLH&district=ALL&station=ALL&lang=en"

        private const val SELANGOR_URL =
            "https://publicinfobanjir.water.gov.my/aras-air-data-cognos/" +
                    "?state=SEL&district=ALL&station=ALL&lang=en"
    }

    suspend fun getFloodData(): List<FloodData> =
        withContext(Dispatchers.IO) {

            val results = mutableListOf<FloodData>()

            // Retrieve Sungai Klang station
            try {
                val klData = fetchStation(
                    KL_URL,
                    "WPKL1004"
                )

                if (klData != null) {
                    results.add(klData)
                }

            } catch (e: Exception) {
                Log.e(TAG, "Failed to retrieve Kuala Lumpur data", e)
            }

            // Retrieve Sungai Penchala station
            try {
                val selangorData = fetchStation(
                    SELANGOR_URL,
                    "BPTL0002"
                )

                if (selangorData != null) {
                    results.add(selangorData)
                }

            } catch (e: Exception) {
                Log.e(TAG, "Failed to retrieve Selangor data", e)
            }

            results
        }

    private fun fetchStation(
        pageUrl: String,
        targetStationCode: String
    ): FloodData? {

        val document = Jsoup.connect(pageUrl)
            .userAgent(
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
                        "AppleWebKit/537.36 Chrome/120.0.0.0 Safari/537.36"
            )
            .timeout(20000)
            .get()


        val rows = document.select("tr.item")

        for (row in rows) {

            val cells = row.select("td")

            fun getCellValue(label: String): String {
                return cells.firstOrNull {
                    it.attr("data-th").trim() == label
                }?.text()?.trim() ?: ""
            }

            val stationCode = getCellValue("Station Code")

            if (stationCode != targetStationCode) {
                continue
            }

            val stationName = getCellValue("Station Name")
            val waterLevel = getCellValue(
                "River Level (m) - raw"
            ).toDoubleOrNull()

            val normalLevel = getCellValue("Normal").toDoubleOrNull()
            val alertLevel = getCellValue("Alert").toDoubleOrNull()
            val warningLevel = getCellValue("Warning").toDoubleOrNull()
            val dangerLevel = getCellValue("Danger").toDoubleOrNull()

            val status = getCellValue("Status")
            val lastUpdated = getCellValue("Last Update")

            if (
                waterLevel == null ||
                normalLevel == null ||
                alertLevel == null ||
                warningLevel == null ||
                dangerLevel == null
            ) {
                Log.e(TAG, "Invalid reading for $targetStationCode")
                return null
            }

            if (status != "ON") {
                Log.e(TAG, "Station $targetStationCode is inactive")
                return null
            }

            Log.d(
                TAG,
                "$stationName: $waterLevel m, updated $lastUpdated"
            )

            return FloodData(
                stationName = stationName,
                stationCode = stationCode,
                waterLevel = waterLevel,
                normalLevel = normalLevel,
                alertLevel = alertLevel,
                warningLevel = warningLevel,
                dangerLevel = dangerLevel,
                status = status,
                lastUpdated = lastUpdated
            )
        }

        Log.e(TAG, "Station $targetStationCode not found")

        return null
    }
}

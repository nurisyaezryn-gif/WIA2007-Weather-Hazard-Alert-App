package com.example.myapplication

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource

class LocationService(private val context: Context) {

    private val fusedLocationClient =
        LocationServices.getFusedLocationProviderClient(context)

    fun getCurrentLocation(
        onResult: (Location?) -> Unit
    ) {
        val finePermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        )

        val coarsePermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        if (
            finePermission != PackageManager.PERMISSION_GRANTED &&
            coarsePermission != PackageManager.PERMISSION_GRANTED
        ) {
            onResult(null)
            return
        }

        val cancellationTokenSource = CancellationTokenSource()

        try {
            fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                cancellationTokenSource.token
            ).addOnSuccessListener { location ->
                if (location != null) {
                    Log.d(
                        "GPS_LOCATION",
                        "Latitude: ${location.latitude}, Longitude: ${location.longitude}"
                    )
                } else {
                    Log.e("GPS_LOCATION", "Location unavailable")
                }

                onResult(location)
            }.addOnFailureListener { exception ->
                Log.e(
                    "GPS_LOCATION",
                    "Failed to get location",
                    exception
                )
                onResult(null)
            }
        } catch (e: SecurityException) {
            Log.e("GPS_LOCATION", "Location permission error", e)
            onResult(null)
        }
    }
}

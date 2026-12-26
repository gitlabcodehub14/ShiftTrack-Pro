package com.example.service

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import com.example.permissions.RuntimePermissionHelper
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.*

data class GeofenceResult(
    val userLat: Double,
    val userLng: Double,
    val siteLat: Double,
    val siteLng: Double,
    val distanceMeters: Float,
    val radiusMeters: Float,
    val isInside: Boolean
) {
    val discrepancyMeters: Float
        get() = if (isInside) 0f else (distanceMeters - radiusMeters)
}

data class LiveLocationFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val provider: String,
    val timestampMs: Long
)

object GeofenceService {
    /**
     * Calculates distance in meters using Android Location API with manual Haversine fallback.
     */
    fun calculateDistance(
        userLat: Double,
        userLng: Double,
        targetLat: Double,
        targetLng: Double,
        allowedRadiusMeters: Float
    ): GeofenceResult {
        val results = FloatArray(1)
        try {
            Location.distanceBetween(userLat, userLng, targetLat, targetLng, results)
        } catch (e: Exception) {
            // Fallback manual Haversine calculation
            val earthRadius = 6371000.0 // meters
            val dLat = Math.toRadians(targetLat - userLat)
            val dLng = Math.toRadians(targetLng - userLng)
            val a = sin(dLat / 2).pow(2) +
                    cos(Math.toRadians(userLat)) * cos(Math.toRadians(targetLat)) *
                    sin(dLng / 2).pow(2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            results[0] = (earthRadius * c).toFloat()
        }

        val dist = results[0]
        val isInside = dist <= allowedRadiusMeters

        return GeofenceResult(
            userLat = userLat,
            userLng = userLng,
            siteLat = targetLat,
            siteLng = targetLng,
            distanceMeters = dist,
            radiusMeters = allowedRadiusMeters,
            isInside = isInside
        )
    }

    /**
     * Fetches a foreground GPS fix via FusedLocationProviderClient with LocationManager fallback.
     * Requires foreground ACCESS_FINE_LOCATION or ACCESS_COARSE_LOCATION granted via RuntimePermissionHelper.
     */
    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentDeviceLocation(context: Context): Result<LiveLocationFix> = withContext(Dispatchers.IO) {
        if (!RuntimePermissionHelper.hasLocationPermission(context)) {
            return@withContext Result.failure(
                SecurityException("Foreground location permission is required for live geofence auditing.")
            )
        }
        if (!RuntimePermissionHelper.isLocationServicesEnabled(context)) {
            return@withContext Result.failure(
                IllegalStateException("Device Location Services (GPS) are turned off.")
            )
        }

        // 1. Try Play Services FusedLocationProviderClient (active high-accuracy fix)
        val fusedLoc: Location? = withTimeoutOrNull(6500L) {
            try {
                val client = LocationServices.getFusedLocationProviderClient(context)
                val cts = CancellationTokenSource()
                val priority = if (RuntimePermissionHelper.hasPreciseLocationPermission(context)) {
                    Priority.PRIORITY_HIGH_ACCURACY
                } else {
                    Priority.PRIORITY_BALANCED_POWER_ACCURACY
                }
                val current = suspendCancellableCoroutine<Location?> { cont ->
                    cont.invokeOnCancellation { cts.cancel() }
                    client.getCurrentLocation(priority, cts.token)
                        .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
                        .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                }
                current ?: suspendCancellableCoroutine<Location?> { cont ->
                    client.lastLocation
                        .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
                        .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                }
            } catch (_: Exception) {
                null
            }
        }

        if (fusedLoc != null) {
            return@withContext Result.success(
                LiveLocationFix(
                    latitude = fusedLoc.latitude,
                    longitude = fusedLoc.longitude,
                    accuracyMeters = fusedLoc.accuracy,
                    provider = fusedLoc.provider ?: "FusedGPS",
                    timestampMs = System.currentTimeMillis()
                )
            )
        }

        // 2. Fallback to Android platform LocationManager providers
        try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val providers = listOfNotNull(
                if (RuntimePermissionHelper.hasPreciseLocationPermission(context)) LocationManager.GPS_PROVIDER else null,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            )
            var best: Location? = null
            for (provider in providers) {
                val candidate = try {
                    lm?.getLastKnownLocation(provider)
                } catch (_: Exception) {
                    null
                }
                if (candidate != null && (best == null || candidate.accuracy < best.accuracy)) {
                    best = candidate
                }
            }
            if (best != null) {
                return@withContext Result.success(
                    LiveLocationFix(
                        latitude = best.latitude,
                        longitude = best.longitude,
                        accuracyMeters = best.accuracy,
                        provider = best.provider ?: "PlatformGPS",
                        timestampMs = System.currentTimeMillis()
                    )
                )
            }
        } catch (_: Exception) {
        }

        Result.failure(
            IllegalStateException("No recent GPS fix available on device. Move outdoors or toggle Simulator Mode for testing.")
        )
    }
}

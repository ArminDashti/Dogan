package com.dogan

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.Looper
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

/** Tracks GPS location and speed via Fused Location Provider. */
class LocationTracker(context: Context) {
    private val fusedClient = LocationServices.getFusedLocationProviderClient(context)
    private var callback: LocationCallback? = null
    private var activeIntervalMs = -1L
    private var activePriority = -1
    private var activeMinDistanceM = -1f

    @Volatile
    var lastLocation: Location? = null
        private set

    @SuppressLint("MissingPermission")
    fun start(
        intervalMs: Long,
        priority: Int = Priority.PRIORITY_BALANCED_POWER_ACCURACY,
        minDistanceMeters: Float = BatteryPolicy.COPILOT_MIN_GPS_DISTANCE_M,
    ) {
        // Settings observers fire on every change; never restart an
        // identical request (each restart re-acquires the radio/GNSS).
        if (callback != null && intervalMs == activeIntervalMs &&
            priority == activePriority && minDistanceMeters == activeMinDistanceM
        ) {
            return
        }
        stop()
        val builder = LocationRequest.Builder(priority, intervalMs)
            .setMinUpdateIntervalMillis(intervalMs)
            // Allow the OS to batch deliveries instead of waking us per fix.
            .setMaxUpdateDelayMillis(intervalMs * BatteryPolicy.MAX_UPDATE_DELAY_FACTOR)
        if (minDistanceMeters > 0f) {
            builder.setMinUpdateDistanceMeters(minDistanceMeters)
        }
        val request = builder.build()
        callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                lastLocation = result.lastLocation ?: result.locations.lastOrNull()
            }
        }
        activeIntervalMs = intervalMs
        activePriority = priority
        activeMinDistanceM = minDistanceMeters
        fusedClient.requestLocationUpdates(request, callback!!, Looper.getMainLooper())
        AppLogger.info("Location", "GPS tracking started (${intervalMs}ms, priority=$priority, minDist=${minDistanceMeters}m)")
    }

    fun stop() {
        callback?.let { fusedClient.removeLocationUpdates(it) }
        callback = null
        activeIntervalMs = -1L
        activePriority = -1
        activeMinDistanceM = -1f
    }

    fun gpsSignalQuality(): String {
        val loc = lastLocation ?: return "poor"
        val accuracy = loc.accuracy
        return when {
            accuracy <= 5f -> "excellent"
            accuracy <= 15f -> "good"
            accuracy <= 50f -> "fair"
            else -> "poor"
        }
    }

    fun speedKmh(): Float {
        val loc = lastLocation ?: return 0f
        return (loc.speed * 3.6f).coerceAtLeast(0f)
    }
}

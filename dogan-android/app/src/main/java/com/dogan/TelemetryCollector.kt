package com.dogan

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.time.Instant

/** Collects a fresh telemetry snapshot on demand (when the server asks). */
class TelemetryCollector(
    private val context: Context,
    private val locationTracker: LocationTracker,
    private val ambientLightSensor: AmbientLightSensor,
    private val audioCapture: AudioCapture,
    private val vehicleMotionDetector: VehicleMotionDetector,
    private val deviceId: String,
    private val resourceMonitor: DeviceResourceMonitor,
) {
    fun collectSnapshot(
        rearFrameFile: File?,
        frontFrameFile: File?,
        serverLatencyMs: Long,
        includeFrames: Boolean,
        settings: AppSettings,
    ): JSONObject {
        val loc = locationTracker.lastLocation
        val cachedGps = JSONObject()
        if (loc != null) {
            cachedGps.put("latitude", loc.latitude)
            cachedGps.put("longitude", loc.longitude)
        } else {
            cachedGps.put("latitude", 0.0)
            cachedGps.put("longitude", 0.0)
        }

        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))

        return JSONObject()
            .put("device_id", deviceId)
            .put("device_name", DeviceIdentity.resolveDeviceName(context))
            .put("recorded_at", Instant.now().toString())
            .put("gps_location", cachedGps)
            .put("gps_signal_quality", locationTracker.gpsSignalQuality())
            .put("speed_kmh", locationTracker.speedKmh().toDouble())
            .put("network_signal_strength_dbm", NetworkInfoCollector.getSignalStrengthDbm(context))
            .put("network_type", NetworkInfoCollector.getNetworkType(context))
            .put("cabin_noise_rms", audioCapture.telemetryRms)
            .put("jolt", vehicleMotionDetector.telemetryJoltMps2.toDouble())
            .put(
                "battery_temperature_celsius",
                (batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)?.div(10f) ?: 0f).toDouble(),
            )
            .put("battery_percentage", bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY))
            .put(
                "rear_camera_frame_base64",
                if (includeFrames) encodeFile(rearFrameFile, settings.sendingImageQuality) else "",
            )
            .put(
                "front_camera_frame_base64",
                if (includeFrames) encodeFile(frontFrameFile, settings.sendingImageQuality) else "",
            )
            .put("ambient_light_lux", ambientLightSensor.lux.toDouble())
            .put("server_latency_ms", serverLatencyMs)
            .put("device_ip_address", NetworkInfoCollector.getLocalIpAddress())
            .put("cpu_usage_percent", resourceMonitor.cpuUsagePercent())
            .put("ram_usage_percent", resourceMonitor.ramUsagePercent())
    }

    private fun encodeFile(file: File?, quality: ImageQuality): String {
        if (file == null || !file.exists()) return ""
        val bytes = FrameUploadEncoder.prepareUploadBytes(file, quality)
        if (bytes.isEmpty()) return ""
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
}

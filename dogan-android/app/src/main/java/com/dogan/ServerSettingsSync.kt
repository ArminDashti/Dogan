package com.dogan

import android.content.Context
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject

/**
 * One-shot fetch of server settings, merged into local storage.
 * Called by CaptureService on each server-ask poll cycle — there is no
 * settings-sync interval setting anymore.
 */
object ServerSettingsSync {

    fun syncOnce(context: Context, sharedClient: DoganApiClient? = null) {
        val appContext = context.applicationContext
        val settingsStore = SettingsStore(appContext)
        val local = runBlocking { settingsStore.settingsFlow.first() }
        SessionCredentials.updateFrom(local)
        if (!isValidBaseUrl(local.serverBaseUrl)) return

        // Reuse the caller's pooled OkHttp client when given, so each cycle
        // does not pay a fresh TLS handshake to the server.
        val apiClient = sharedClient ?: DoganApiClient(
            deviceId = DeviceIdentity.resolveDeviceId(appContext),
            deviceName = DeviceIdentity.resolveDeviceName(appContext),
        )
        val remote = apiClient.fetchSettings(local.serverBaseUrl) ?: return
        val merged = mergeSettings(local, remote)
        if (merged != local) {
            runBlocking { settingsStore.save(merged) }
            AppLogger.info("SettingsSync", "Applied server settings")
        }
    }

    private fun mergeSettings(local: AppSettings, remote: JSONObject): AppSettings {
        var updated = local

        if (remote.has("api_endpoint")) {
            updated = updated.copy(apiEndpoint = remote.getString("api_endpoint"))
        }
        if (remote.has("api_port")) {
            updated = updated.copy(apiPort = remote.getInt("api_port"))
        }
        if (remote.has("active_camera")) {
            updated = updated.copy(activeCamera = CameraFacing.fromStoredValue(remote.getString("active_camera")))
        }
        if (remote.has("telemetry_retention_hours")) {
            updated = updated.copy(
                telemetryRetentionHours = SettingsStore.normalizeRetentionHours(remote.getInt("telemetry_retention_hours")),
            )
        }
        if (remote.has("jolt_sensitivity")) {
            updated = updated.copy(joltSensitivity = SensitivityLevel.fromStoredValue(remote.getString("jolt_sensitivity")))
        }
        if (remote.has("sound_sensitivity")) {
            updated = updated.copy(soundSensitivity = SensitivityLevel.fromStoredValue(remote.getString("sound_sensitivity")))
        }
        if (remote.has("custom_jolt_scale")) {
            updated = updated.copy(
                customJoltScale = SettingsStore.normalizeCustomJoltScale(
                    remote.getDouble("custom_jolt_scale").toFloat(),
                ),
            )
        }
        if (remote.has("custom_sound_threshold")) {
            updated = updated.copy(
                customSoundThreshold = SettingsStore.normalizeCustomSoundThreshold(
                    remote.getDouble("custom_sound_threshold"),
                ),
            )
        }
        if (remote.has("log_retention_days")) {
            updated = updated.copy(
                logRetentionDays = SettingsStore.normalizeLogRetentionDays(remote.getInt("log_retention_days")),
            )
        }
        if (remote.has("sound_monitoring_enabled")) {
            updated = updated.copy(soundMonitoringEnabled = remote.getBoolean("sound_monitoring_enabled"))
        }
        if (remote.has("motion_sampling_rate")) {
            updated = updated.copy(
                motionSamplingRate = MotionSamplingRate.fromStoredValue(remote.getString("motion_sampling_rate")),
            )
        }
        if (remote.has("ambient_light_enabled")) {
            updated = updated.copy(ambientLightEnabled = remote.getBoolean("ambient_light_enabled"))
        }
        if (remote.has("watcher_gps_accuracy")) {
            updated = updated.copy(
                watcherGpsAccuracy = GpsAccuracy.fromStoredValue(
                    remote.getString("watcher_gps_accuracy"),
                    GpsAccuracy.BALANCED,
                ),
            )
        }

        return updated
    }

    private fun isValidBaseUrl(baseUrl: String): Boolean {
        val trimmed = baseUrl.trim()
        return trimmed.startsWith("http://") || trimmed.startsWith("https://")
    }
}

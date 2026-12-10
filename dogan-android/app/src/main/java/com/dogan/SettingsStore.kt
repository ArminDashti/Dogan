package com.dogan

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("dogan_settings")

/** Snapshot of all user-configurable Dogan settings. No interval settings: the phone
 *  sends telemetry/images only when the server asks (pending actions). */
data class AppSettings(
    val apiEndpoint: String,
    val apiPort: Int,
    val username: String,
    val password: String,
    val activeCamera: CameraFacing,
    val operatingMode: OperatingMode,
    val sendingImageQuality: ImageQuality,
    val alertVolume: AlertVolume,
    val alertDuration: AlertDuration,
    val telemetryRetentionHours: Int,
    val joltSensitivity: SensitivityLevel,
    val soundSensitivity: SensitivityLevel,
    val customJoltScale: Float,
    val customSoundThreshold: Double,
    val logRetentionDays: Int,
    val soundMonitoringEnabled: Boolean,
    val motionSamplingRate: MotionSamplingRate,
    val ambientLightEnabled: Boolean,
    val watcherGpsAccuracy: GpsAccuracy,
    val copilotGpsAccuracy: GpsAccuracy,
    val copilotHoldWakeLock: Boolean,
    val copilotAlertVolume: AlertVolume,
    val copilotAlertsEnabled: Boolean,
    val copilotDistanceControlEnabled: Boolean,
) {
    val serverBaseUrl: String get() = EndpointUrlBuilder.buildApiBaseUrl(apiEndpoint, apiPort)

    fun gpsAccuracyForMode(mode: OperatingMode): GpsAccuracy = when (mode) {
        OperatingMode.WATCHER, OperatingMode.OFF -> watcherGpsAccuracy
        OperatingMode.COPILOT -> copilotGpsAccuracy
    }
}

/** Persists and exposes Dogan settings via DataStore preferences. */
class SettingsStore(private val context: Context) {
    private val legacyUrlKey = stringPreferencesKey("server_url")
    private val apiEndpointKey = stringPreferencesKey("api_endpoint")
    private val apiPortKey = intPreferencesKey("api_port")
    private val usernameKey = stringPreferencesKey("username")
    private val passwordKey = stringPreferencesKey("password")
    private val cameraKey = stringPreferencesKey("active_camera")
    private val operatingModeKey = stringPreferencesKey("operating_mode")
    private val sendingQualityKey = stringPreferencesKey("sending_image_quality")
    private val alertVolumeKey = stringPreferencesKey("alert_volume")
    private val alertDurationKey = stringPreferencesKey("alert_duration")
    private val telemetryRetentionHoursKey = intPreferencesKey("telemetry_retention_hours")
    private val joltSensitivityKey = stringPreferencesKey("jolt_sensitivity")
    private val soundSensitivityKey = stringPreferencesKey("sound_sensitivity")
    private val customJoltScaleKey = floatPreferencesKey("custom_jolt_scale")
    private val customSoundThresholdKey = floatPreferencesKey("custom_sound_threshold")
    private val logRetentionDaysKey = intPreferencesKey("log_retention_days")
    private val soundMonitoringEnabledKey = booleanPreferencesKey("sound_monitoring_enabled")
    private val motionSamplingRateKey = stringPreferencesKey("motion_sampling_rate")
    private val ambientLightEnabledKey = booleanPreferencesKey("ambient_light_enabled")
    private val watcherGpsAccuracyKey = stringPreferencesKey("watcher_gps_accuracy")
    private val copilotGpsAccuracyKey = stringPreferencesKey("copilot_gps_accuracy")
    private val copilotHoldWakeLockKey = booleanPreferencesKey("copilot_hold_wake_lock")
    private val copilotAlertVolumeKey = stringPreferencesKey("copilot_alert_volume")
    private val copilotAlertsEnabledKey = booleanPreferencesKey("copilot_alerts_enabled")
    private val copilotDistanceControlKey = booleanPreferencesKey("copilot_distance_control_enabled")

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { pref ->
        val legacyUrl = pref[legacyUrlKey]

        val apiEndpoint = pref[apiEndpointKey]
            ?: legacyUrl?.let { EndpointUrlBuilder.defaultEndpointFromLegacyUrl(it) }
            ?: DEFAULT_API_ENDPOINT
        val apiPort = pref[apiPortKey]
            ?: legacyUrl?.let { EndpointUrlBuilder.defaultPortFromLegacyUrl(it) }
            ?: DEFAULT_API_PORT

        AppSettings(
            apiEndpoint = apiEndpoint,
            apiPort = apiPort,
            username = normalizeFleetUsername(pref[usernameKey]),
            password = normalizeFleetPassword(pref[usernameKey], pref[passwordKey]),
            activeCamera = CameraFacing.fromStoredValue(pref[cameraKey]),
            operatingMode = OperatingMode.fromStoredValue(pref[operatingModeKey]),
            sendingImageQuality = ImageQuality.fromStoredValue(pref[sendingQualityKey]),
            alertVolume = AlertVolume.fromStoredValue(pref[alertVolumeKey]),
            alertDuration = AlertDuration.fromStoredValue(pref[alertDurationKey]),
            telemetryRetentionHours = normalizeRetentionHours(
                pref[telemetryRetentionHoursKey] ?: DEFAULT_TELEMETRY_RETENTION_HOURS,
            ),
            joltSensitivity = SensitivityLevel.fromStoredValue(pref[joltSensitivityKey]),
            soundSensitivity = SensitivityLevel.fromStoredValue(pref[soundSensitivityKey]),
            customJoltScale = normalizeCustomJoltScale(
                pref[customJoltScaleKey] ?: DEFAULT_CUSTOM_JOLT_SCALE,
            ),
            customSoundThreshold = normalizeCustomSoundThreshold(
                (pref[customSoundThresholdKey] ?: DEFAULT_CUSTOM_SOUND_THRESHOLD.toFloat()).toDouble(),
            ),
            logRetentionDays = normalizeLogRetentionDays(pref[logRetentionDaysKey] ?: DEFAULT_LOG_RETENTION_DAYS),
            soundMonitoringEnabled = pref[soundMonitoringEnabledKey] ?: true,
            motionSamplingRate = MotionSamplingRate.fromStoredValue(pref[motionSamplingRateKey]),
            ambientLightEnabled = pref[ambientLightEnabledKey] ?: true,
            watcherGpsAccuracy = GpsAccuracy.fromStoredValue(
                pref[watcherGpsAccuracyKey],
                GpsAccuracy.BALANCED,
            ),
            copilotGpsAccuracy = GpsAccuracy.fromStoredValue(
                pref[copilotGpsAccuracyKey],
                GpsAccuracy.HIGH,
            ),
            copilotHoldWakeLock = pref[copilotHoldWakeLockKey] ?: true,
            copilotAlertVolume = AlertVolume.fromStoredValue(pref[copilotAlertVolumeKey]),
            copilotAlertsEnabled = pref[copilotAlertsEnabledKey] ?: false,
            copilotDistanceControlEnabled = pref[copilotDistanceControlKey] ?: false,
        )
    }

    suspend fun save(settings: AppSettings) {
        context.dataStore.edit { pref ->
            pref[apiEndpointKey] = settings.apiEndpoint.trim()
            pref[apiPortKey] = settings.apiPort
            pref[usernameKey] = settings.username.trim()
            pref[passwordKey] = settings.password
            pref[legacyUrlKey] = settings.serverBaseUrl
            pref[cameraKey] = settings.activeCamera.toStoredValue()
            pref[operatingModeKey] = settings.operatingMode.toStoredValue()
            // Drop stored interval settings from the pre-server-ask architecture.
            for (removed in REMOVED_INTERVAL_KEYS) {
                pref.remove(stringPreferencesKey(removed))
            }
            pref[sendingQualityKey] = settings.sendingImageQuality.toStoredValue()
            pref[alertVolumeKey] = settings.alertVolume.toStoredValue()
            pref[alertDurationKey] = settings.alertDuration.toStoredValue()
            pref[telemetryRetentionHoursKey] = settings.telemetryRetentionHours
            pref[joltSensitivityKey] = settings.joltSensitivity.toStoredValue()
            pref[soundSensitivityKey] = settings.soundSensitivity.toStoredValue()
            pref[customJoltScaleKey] = settings.customJoltScale
            pref[customSoundThresholdKey] = settings.customSoundThreshold.toFloat()
            pref[logRetentionDaysKey] = settings.logRetentionDays
            pref[soundMonitoringEnabledKey] = settings.soundMonitoringEnabled
            pref[motionSamplingRateKey] = settings.motionSamplingRate.toStoredValue()
            pref[ambientLightEnabledKey] = settings.ambientLightEnabled
            pref[watcherGpsAccuracyKey] = settings.watcherGpsAccuracy.toStoredValue()
            pref[copilotGpsAccuracyKey] = settings.copilotGpsAccuracy.toStoredValue()
            pref[copilotHoldWakeLockKey] = settings.copilotHoldWakeLock
            pref[copilotAlertVolumeKey] = settings.copilotAlertVolume.toStoredValue()
            pref[copilotAlertsEnabledKey] = settings.copilotAlertsEnabled
            pref[copilotDistanceControlKey] = settings.copilotDistanceControlEnabled
        }
    }

    suspend fun updateActiveCamera(camera: CameraFacing) {
        context.dataStore.edit { pref ->
            pref[cameraKey] = camera.toStoredValue()
        }
    }

    suspend fun updateOperatingMode(mode: OperatingMode) {
        context.dataStore.edit { pref ->
            pref[operatingModeKey] = mode.toStoredValue()
        }
    }

    private fun normalizeFleetUsername(stored: String?): String {
        val raw = stored?.trim().orEmpty()
        return when (raw) {
            "", "admin", "armin" -> DEFAULT_USERNAME
            else -> raw
        }
    }

    private fun normalizeFleetPassword(storedUsername: String?, storedPassword: String?): String {
        val user = storedUsername?.trim().orEmpty()
        val pass = storedPassword.orEmpty()
        return when {
            user == "admin" && (pass.isBlank() || pass == "admin") -> DEFAULT_PASSWORD
            user == "armin" && (pass.isBlank() || pass == "dogan123") -> DEFAULT_PASSWORD
            pass.isBlank() -> DEFAULT_PASSWORD
            else -> pass
        }
    }

    companion object {
        const val DEFAULT_USERNAME = "dogan"
        const val DEFAULT_PASSWORD = "Kp7#mQv2\$nLx9wRd4!bT"
        const val DEFAULT_API_ENDPOINT = "dogan-api.xaigrok.ir"
        const val DEFAULT_API_PORT = 443
        const val DEFAULT_CUSTOM_JOLT_SCALE = 1.0f
        const val DEFAULT_CUSTOM_SOUND_THRESHOLD = 2500.0
        const val DEFAULT_TELEMETRY_RETENTION_HOURS = 72
        const val DEFAULT_LOG_RETENTION_DAYS = 7

        // Interval keys stored by older builds; purged on every save.
        val REMOVED_INTERVAL_KEYS = listOf(
            "capture_interval_ms",
            "telemetry_interval_sec",
            "telemetry_interval_ms",
            "upload_interval_sec",
            "screen_on_interval_min",
            "screen_on_interval_sec",
            "settings_sync_interval_sec",
            "gps_interval_sec",
            "battery_interval_sec",
            "temperature_interval_sec",
            "noise_interval_sec",
            "jolt_interval_sec",
            "network_type_interval_sec",
            "sim1_signal_interval_sec",
            "sim2_signal_interval_sec",
            "latency_interval_sec",
            "watcher_image_upload_policy",
            "copilot_image_upload_policy",
        )

        fun normalizeRetentionHours(hours: Int): Int =
            hours.coerceIn(1, 720)

        fun normalizeLogRetentionDays(days: Int): Int =
            days.coerceIn(1, 365)

        fun normalizeCustomJoltScale(scale: Float): Float =
            scale.coerceIn(0.1f, 5.0f)

        fun normalizeCustomSoundThreshold(threshold: Double): Double =
            threshold.coerceIn(100.0, 20_000.0)
    }
}

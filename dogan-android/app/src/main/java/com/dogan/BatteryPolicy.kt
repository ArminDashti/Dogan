package com.dogan

/**
 * Central battery budget for the always-on foreground service.
 *
 * Cadence contract (product spec):
 *  - Images are sent every [DEFAULT_IMAGE_INTERVAL_MS] (16 s).
 *  - All other params (telemetry snapshot + every sensor reading) are
 *    reported every [DEFAULT_PARAM_INTERVAL_SEC] (128 s).
 * These are enforced as *floors*, not just defaults, so a stale stored or
 * server-pushed value cannot quietly turn the phone back into a 1 Hz poller.
 *
 * Rules of thumb applied everywhere else:
 *  - The CPU must not wake for "reporting" cadences: sensors may sample in
 *    hardware, but snapshots, uploads and polls are batched into few,
 *    well-separated radio windows (a mobile radio tail costs more than the
 *    bytes sent, so one batch per interval beats many small requests).
 *  - Storage churn (purges, segment rotation, log appends) is throttled to
 *    at most hourly and only happens when there is actually work to do.
 */
object BatteryPolicy {
    /** Image cadence: one still every 16 s by default. */
    const val DEFAULT_IMAGE_INTERVAL_MS = 16_000L
    const val MIN_IMAGE_INTERVAL_MS = 16_000L

    /** Param cadence: telemetry snapshot and all sensor readings every 128 s. */
    const val DEFAULT_PARAM_INTERVAL_SEC = 128
    const val MIN_PARAM_INTERVAL_SEC = 128
    const val MAX_PARAM_INTERVAL_SEC = 600

    /** Pending-upload batch cadence (matches the image cadence). */
    const val MIN_UPLOAD_INTERVAL_SEC = 16
    const val DEFAULT_UPLOAD_INTERVAL_SEC = 16
    const val MAX_UPLOAD_INTERVAL_SEC = 300

    /** Server settings poll bounds (seconds). */
    const val MIN_SETTINGS_SYNC_INTERVAL_SEC = 30
    const val DEFAULT_SETTINGS_SYNC_INTERVAL_SEC = 60

    /** Per-sensor *reporting* intervals; sampling inside the hardware is unaffected. */
    const val MIN_SENSOR_INTERVAL_SEC = MIN_PARAM_INTERVAL_SEC
    const val DEFAULT_GPS_INTERVAL_SEC = DEFAULT_PARAM_INTERVAL_SEC
    const val DEFAULT_BATTERY_INTERVAL_SEC = DEFAULT_PARAM_INTERVAL_SEC
    const val DEFAULT_TEMPERATURE_INTERVAL_SEC = DEFAULT_PARAM_INTERVAL_SEC
    const val DEFAULT_NOISE_INTERVAL_SEC = DEFAULT_PARAM_INTERVAL_SEC
    const val DEFAULT_JOLT_INTERVAL_SEC = DEFAULT_PARAM_INTERVAL_SEC
    const val DEFAULT_NETWORK_TYPE_INTERVAL_SEC = DEFAULT_PARAM_INTERVAL_SEC
    const val DEFAULT_SIM1_SIGNAL_INTERVAL_SEC = DEFAULT_PARAM_INTERVAL_SEC
    const val DEFAULT_SIM2_SIGNAL_INTERVAL_SEC = DEFAULT_PARAM_INTERVAL_SEC
    const val DEFAULT_LATENCY_INTERVAL_SEC = DEFAULT_PARAM_INTERVAL_SEC

    /** Server round-trips that used to ride every telemetry cycle. */
    const val MIN_LATENCY_PING_INTERVAL_MS = 30_000L
    const val MIN_PENDING_ACTIONS_INTERVAL_MS = 30_000L

    /** Housekeeping that scans storage — at most once an hour. */
    const val PURGE_INTERVAL_MS = 3_600_000L

    /** Diagnostic audio uploads: infrequent batches, few segments per batch. */
    const val DIAGNOSTIC_UPLOAD_INTERVAL_MS = 300_000L
    const val DIAGNOSTIC_UPLOAD_BATCH = 5

    /** Exponential backoff ceiling for failed upload batches. */
    const val MAX_UPLOAD_BACKOFF_MS = 300_000L

    /** Keep-alive (optional screen pulse) checks when the feature is off. */
    const val IDLE_KEEPALIVE_CHECK_MS = 300_000L

    /** Main loop tick cap: spike-triggered images wait at most this long. */
    const val MAX_LOOP_TICK_MS = 16_000L

    /** GPS: ignore sub-25 m jitter while parked (Watchman). */
    const val WATCHMAN_MIN_GPS_DISTANCE_M = 25f
    const val COPILOT_MIN_GPS_DISTANCE_M = 0f

    /** Fused-location batching window multiplier applied to the request interval. */
    const val MAX_UPDATE_DELAY_FACTOR = 4L

    fun normalizeTelemetryIntervalSec(seconds: Int): Int =
        seconds.coerceIn(MIN_PARAM_INTERVAL_SEC, MAX_PARAM_INTERVAL_SEC)

    fun normalizeImageIntervalMs(intervalMs: Long): Long =
        intervalMs.coerceAtLeast(MIN_IMAGE_INTERVAL_MS)

    fun normalizeUploadIntervalSec(seconds: Int): Int =
        seconds.coerceAtLeast(MIN_UPLOAD_INTERVAL_SEC)

    fun normalizeSettingsSyncIntervalSec(seconds: Int): Int =
        seconds.coerceAtLeast(MIN_SETTINGS_SYNC_INTERVAL_SEC)

    fun normalizeSensorIntervalSec(seconds: Int): Int =
        seconds.coerceAtLeast(MIN_SENSOR_INTERVAL_SEC)

    /** `base * 2^attempt`, capped — used when the server/network is unreachable. */
    fun backoffMs(baseMs: Long, attempt: Int): Long {
        val shift = attempt.coerceIn(0, 6)
        val scaled = baseMs * (1L shl shift)
        return minOf(scaled, MAX_UPLOAD_BACKOFF_MS)
    }
}

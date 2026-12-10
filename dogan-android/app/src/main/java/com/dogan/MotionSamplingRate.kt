package com.dogan

import android.hardware.SensorManager

/**
 * Accelerometer / linear-acceleration sampling rate for bump detection.
 *
 * Rates are explicit periods (not the `SENSOR_DELAY_*` presets) paired with a
 * hardware-FIFO batching window: the sensor hub buffers samples and wakes the
 * AP in batches, so the CPU can sleep between deliveries. A larger window
 * trades a few seconds of alert latency for a large battery saving.
 */
enum class MotionSamplingRate(
    val displayName: String,
    val samplingPeriodUs: Int,
    val maxReportLatencyUs: Int,
) {
    HIGH("High", 50_000, 1_000_000),
    NORMAL("Normal", 200_000, 2_000_000),
    LOW("Low", 500_000, 5_000_000);

    fun toStoredValue(): String = name.lowercase()

    fun toSensorDelay(): Int = when (this) {
        HIGH -> SensorManager.SENSOR_DELAY_GAME
        NORMAL -> SensorManager.SENSOR_DELAY_NORMAL
        LOW -> SensorManager.SENSOR_DELAY_UI
    }

    companion object {
        val all = entries.toList()

        fun fromStoredValue(value: String?): MotionSamplingRate =
            entries.firstOrNull {
                it.name.equals(value, ignoreCase = true) || it.toStoredValue() == value?.lowercase()
            } ?: NORMAL
    }
}

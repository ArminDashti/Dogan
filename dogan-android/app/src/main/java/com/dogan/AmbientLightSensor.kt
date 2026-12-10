package com.dogan

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/** Reads ambient light level in lux from the device light sensor. */
class AmbientLightSensor(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val lightSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)

    @Volatile
    var lux: Float = -1f
        private set

    @Volatile
    private var started = false

    fun start() {
        if (started) return
        started = true
        // Batched delivery: lux only feeds periodic telemetry, so the AP
        // does not need a wakeup for every light change.
        lightSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL, BATCH_US)
        }
    }

    fun stop() {
        if (!started) return
        started = false
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_LIGHT) {
            lux = event.values.firstOrNull() ?: -1f
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private companion object {
        const val BATCH_US = 10_000_000
    }
}

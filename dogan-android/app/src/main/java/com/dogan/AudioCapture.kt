package com.dogan

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import kotlin.math.sqrt

/** Samples microphone amplitude and feeds cabin noise archive. */
class AudioCapture(
    private val context: Context,
    private val onSpike: ((Double) -> Unit)? = null,
    private val cabinNoiseArchive: CabinNoiseArchive? = null,
) {
    private var audioRecord: AudioRecord? = null
    @Volatile private var running = false
    private var thread: Thread? = null

    fun hasRecordPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    @Volatile
    var currentRms: Double = 0.0
        private set

    @Volatile
    var telemetryRms: Double = 0.0
        private set

    @Volatile
    var soundSensitivity: SensitivityLevel = SensitivityLevel.MEDIUM

    @Volatile
    var customSoundThreshold: Double = SettingsStore.DEFAULT_CUSTOM_SOUND_THRESHOLD

    fun start() {
        if (running) return
        val sampleRate = CabinNoiseArchive.SAMPLE_RATE
        val bufferSize = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (bufferSize == AudioRecord.ERROR_BAD_VALUE || bufferSize == AudioRecord.ERROR) {
            AppLogger.error("Audio", "Microphone buffer size unavailable (telemetry noise will stay 0)")
            return
        }

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            // Bigger buffers = fewer thread wakeups per second of audio.
            bufferSize * AUDIO_BUFFER_FACTOR,
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            AppLogger.error(
                "Audio",
                "AudioRecord not initialized (missing RECORD_AUDIO or mic in use); cabin_noise_rms will stay 0",
            )
            recorder.release()
            return
        }

        audioRecord = recorder
        running = true
        recorder.startRecording()
        cabinNoiseArchive?.startNewSegment()
        AppLogger.info("Audio", "Sound monitoring started")

        thread = Thread {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
            val buffer = ShortArray(bufferSize * AUDIO_BUFFER_FACTOR)
            var lastSpikeAt = 0L
            var archiveUntilMs = 0L
            while (running) {
                val read = recorder.read(buffer, 0, buffer.size)
                if (read > 0) {
                    val rms = computeRms(buffer, read)
                    currentRms = rms
                    telemetryRms = if (telemetryRms <= 0.0) {
                        rms
                    } else {
                        telemetryRms * TELEMETRY_RMS_SMOOTHING + rms * (1.0 - TELEMETRY_RMS_SMOOTHING)
                    }
                    val threshold = loudThreshold()
                    val now = System.currentTimeMillis()
                    // Duty-cycled archival: flash writes only near/above the
                    // alert threshold (plus a short tail after a spike). A
                    // silent cabin writes nothing, in a parked car the norm.
                    if (rms > threshold * ARCHIVE_RMS_FRACTION || now < archiveUntilMs) {
                        cabinNoiseArchive?.writePcmSamples(buffer, read, rms)
                    }
                    if (rms > threshold) {
                        archiveUntilMs = now + ARCHIVE_POST_ROLL_MS
                    }
                    if (rms > threshold && now - lastSpikeAt > 5_000L) {
                        lastSpikeAt = now
                        onSpike?.invoke(rms)
                        AppLogger.info("Audio", "Sound level spike detected (rms=%.2f)".format(rms))
                    }
                }
            }
        }.also { it.start() }
    }

    fun stop() {
        running = false
        thread?.interrupt()
        thread = null
        cabinNoiseArchive?.stop()
        audioRecord?.run {
            try {
                stop()
            } catch (_: Exception) {
            }
            release()
        }
        audioRecord = null
        currentRms = 0.0
        telemetryRms = 0.0
        AppLogger.info("Audio", "Sound monitoring stopped")
    }

    private fun computeRms(buffer: ShortArray, length: Int): Double {
        var sum = 0.0
        for (i in 0 until length) {
            val sample = buffer[i].toDouble()
            sum += sample * sample
        }
        return sqrt(sum / length)
    }

    private fun loudThreshold(): Double = when (soundSensitivity) {
        SensitivityLevel.LOW -> 4000.0
        SensitivityLevel.MEDIUM -> 2500.0
        SensitivityLevel.HIGH -> 1500.0
        SensitivityLevel.CUSTOM -> customSoundThreshold
    }

    companion object {
        private const val DEFAULT_LOUD_THRESHOLD = 2500.0
        private const val TELEMETRY_RMS_SMOOTHING = 0.85
        private const val AUDIO_BUFFER_FACTOR = 4
        private const val ARCHIVE_RMS_FRACTION = 0.4
        private const val ARCHIVE_POST_ROLL_MS = 10_000L
    }
}

package com.dogan

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

/** Foreground service orchestrating modes, capture, telemetry and alerts. */
class CaptureService : Service(), LifecycleOwner {
    companion object {
        const val ACTION_START = "start"
        const val ACTION_STOP = "stop"
        const val ACTION_MODE_ACTIVATED = "mode_activated"

        private const val CHANNEL = "dogan_capture_channel"
        private const val MOTION_CHANNEL = "dogan_motion_channel"
        private const val NOTIF_ID = 81
        private const val WORK_WAKE_LOCK_MS = 30_000L
        private const val ERROR_RETRY_DELAY_MS = 30_000L
        private const val MIN_LOOP_DELAY_MS = 1_000L
        private const val WATCHDOG_INTERVAL_MS = 15_000L
        private const val WATCHDOG_GRACE_MS = 30_000L
        private const val HEARTBEAT_LOG_INTERVAL_MS = 300_000L
        private const val CAPTURE_LATCH_TIMEOUT_SEC = 15L
    }

    private val lifecycleRegistry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry

    private val settingsStore by lazy { SettingsStore(this) }
    private val deviceId by lazy { DeviceIdentity.resolveDeviceId(this) }
    private val apiClient by lazy { DoganApiClient(deviceId = deviceId) }
    private val io = Executors.newSingleThreadExecutor()
    private val captureCallbackExecutor = Executors.newSingleThreadExecutor()

    private val telemetryDatabase by lazy { TelemetryDatabase(this) }
    private val cabinNoiseArchive by lazy { CabinNoiseArchive(this) }
    private val locationTracker by lazy { LocationTracker(this) }
    private val ambientLightSensor by lazy { AmbientLightSensor(this) }
    private val soundDownloadManager by lazy { SoundDownloadManager(this, apiClient) }
    private val alertManager by lazy { AlertManager(this, soundDownloadManager) }
    private val watcherEngine by lazy { WatcherEngine(alertManager) }
    private val modeController by lazy { ModeController(watcherEngine) }
    private val telemetryUploader by lazy { TelemetryUploader(apiClient, telemetryDatabase) }
    private val resourceMonitor by lazy { DeviceResourceMonitor(this) }

    private lateinit var audioCapture: AudioCapture
    private lateinit var telemetryCollector: TelemetryCollector

    @Volatile
    private var running = false
    private var wakeLock: PowerManager.WakeLock? = null

    private val loopLock = Any()
    private var loopScope: CoroutineScope? = null
    private var telemetryJob: Job? = null
    private var uploadJob: Job? = null
    private var diagnosticUploadJob: Job? = null
    private var keepAliveJob: Job? = null
    private var watchdogJob: Job? = null

    @Volatile
    private var lastTelemetryCycleAt = 0L

    @Volatile
    private var lastHeartbeatLogAt = 0L

    private val loopExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable is CancellationException) return@CoroutineExceptionHandler
        AppLogger.error(
            "Capture",
            "Loop crashed: ${throwable.javaClass.simpleName}: ${throwable.message}",
        )
    }

    @Volatile private var cachedSettings: AppSettings? = null
    @Volatile private var lastAppliedSettings: AppSettings? = null
    private var settingsObserverJob: Job? = null
    @Volatile private var lastMotionTriggeredCaptureAt = 0L
    @Volatile private var lastScreenWakeAt = 0L
    @Volatile private var lastLatencySampleAt = 0L
    @Volatile private var lastDisconnectedLogAt = 0L
    @Volatile private var holdWakeLockIndefinitely = false

    // Cadence state (BatteryPolicy: images 16 s, params 128 s).
    @Volatile private var lastParamAt = 0L
    @Volatile private var lastImageAt = 0L
    @Volatile private var lastPurgeAt = 0L
    @Volatile private var lastPendingCheckAt = 0L
    @Volatile private var cachedPendingActionIds: List<Long> = emptyList()
    @Volatile private var pendingCaptureRequested = false

    private lateinit var sensorManager: SensorManager
    private val vehicleMotionDetector = VehicleMotionDetector { peakMps2 ->
        onVehicleBumpDetected(peakMps2)
    }

    override fun onCreate() {
        super.onCreate()
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        audioCapture = AudioCapture(
            this,
            onSpike = { rms ->
                // Evidence still: next loop tick (≤16 s) captures one frame
                // even under the On-demand image policy.
                pendingCaptureRequested = true
                cachedSettings?.let { modeController.onSoundSpike(rms, it) }
            },
            cabinNoiseArchive = cabinNoiseArchive,
        )
        telemetryCollector = TelemetryCollector(
            this,
            locationTracker,
            ambientLightSensor,
            audioCapture,
            vehicleMotionDetector,
            deviceId,
            resourceMonitor,
        )
        AppLogger.init(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopCapture()
            ACTION_MODE_ACTIVATED -> {
                if (running) {
                    refreshForModeActivation()
                } else {
                    startCapture()
                }
                ensureLoops()
            }
            else -> {
                if (running) {
                    refreshForModeActivation()
                } else {
                    startCapture()
                }
                ensureLoops()
            }
        }
        return START_STICKY
    }

    private fun startCapture() {
        if (running) {
            ensureLoops()
            return
        }
        running = true
        createChannels()
        startForeground(NOTIF_ID, buildNotification())
        lifecycleRegistry.currentState = Lifecycle.State.STARTED

        cachedSettings = runBlocking { settingsStore.settingsFlow.first() }
        ensureLoops()
        val settings = cachedSettings ?: run {
            AppLogger.error("Capture", "Settings unavailable; telemetry loops still supervised")
            return
        }
        SessionCredentials.updateFrom(settings)
        AppLogger.activeModeSection = LogSection.forOperatingMode(settings.operatingMode)
        configureWakeLockForMode(settings)
        ensureServerConnected(settings)

        downloadSounds(settings)
        vehicleMotionDetector.register(sensorManager, settings.motionSamplingRate)
        startLocationTracking(settings)
        applyAmbientLightSafely(settings)
        applySoundMonitoringSafely(settings)

        if (ServerConnectionManager.isConnected()) {
            ServerSettingsSync.start(this)
        }

        applySensitivity(settings)
        logModeActivated(settings.operatingMode)
    }

    private fun refreshForModeActivation() {
        cachedSettings = runBlocking { settingsStore.settingsFlow.first() }
        ensureLoops()
        val settings = cachedSettings ?: return
        SessionCredentials.updateFrom(settings)
        AppLogger.activeModeSection = LogSection.forOperatingMode(settings.operatingMode)
        configureWakeLockForMode(settings)
        ensureServerConnected(settings)
        vehicleMotionDetector.register(sensorManager, settings.motionSamplingRate)
        startLocationTracking(settings)
        applyAmbientLightSafely(settings)
        applySoundMonitoringSafely(settings)
        applySensitivity(settings)
        logModeActivated(settings.operatingMode)
        startForeground(NOTIF_ID, buildNotification())
        if (ServerConnectionManager.isConnected() && isValidBaseUrl(settings.serverBaseUrl)) {
            ServerSettingsSync.start(this)
        }
    }

    private fun startLocationTracking(settings: AppSettings) {
        locationTracker.start(
            settings.gpsIntervalSec * 1000L,
            settings.gpsAccuracyForMode(settings.operatingMode).toPriority(),
            if (settings.operatingMode == OperatingMode.WATCHER) {
                BatteryPolicy.WATCHMAN_MIN_GPS_DISTANCE_M
            } else {
                BatteryPolicy.COPILOT_MIN_GPS_DISTANCE_M
            },
        )
    }

    private fun applyAmbientLight(settings: AppSettings) {
        if (settings.ambientLightEnabled) {
            ambientLightSensor.start()
        } else {
            ambientLightSensor.stop()
        }
    }

    private fun applyAmbientLightSafely(settings: AppSettings) {
        try {
            applyAmbientLight(settings)
        } catch (failure: Throwable) {
            AppLogger.warn(
                "Capture",
                "Ambient light update failed: ${failure.javaClass.simpleName}: ${failure.message}",
            )
        }
    }

    private fun applySoundMonitoring(settings: AppSettings) {
        if (shouldSampleNoiseTelemetry(settings)) {
            audioCapture.start()
        } else {
            audioCapture.stop()
        }
    }

    private fun applySoundMonitoringSafely(settings: AppSettings) {
        try {
            applySoundMonitoring(settings)
        } catch (failure: Throwable) {
            AppLogger.warn(
                "Capture",
                "Sound monitoring update failed: ${failure.javaClass.simpleName}: ${failure.message}",
            )
        }
    }

    private fun shouldSampleNoiseTelemetry(settings: AppSettings): Boolean {
        if (!audioCapture.hasRecordPermission()) return false
        if (settings.soundMonitoringEnabled) return true
        return settings.operatingMode == OperatingMode.WATCHER && settings.noiseIntervalSec > 0
    }

    private fun applySensitivity(settings: AppSettings) {
        vehicleMotionDetector.joltSensitivity = settings.joltSensitivity
        vehicleMotionDetector.customJoltScale = settings.customJoltScale
        audioCapture.soundSensitivity = settings.soundSensitivity
        audioCapture.customSoundThreshold = settings.customSoundThreshold
    }

    private fun logModeActivated(mode: OperatingMode) {
        when (mode) {
            OperatingMode.WATCHER ->
                AppLogger.info(LogSection.WATCHMAN, "Watchman", "Watchman activated")
            OperatingMode.COPILOT ->
                AppLogger.info("Capture", "Copilot activated")
            OperatingMode.OFF ->
                AppLogger.info("Capture", "Monitoring stopped")
        }
    }

    private fun stopCapture() {
        running = false
        synchronized(loopLock) {
            loopScope?.cancel()
            loopScope = null
            telemetryJob = null
            uploadJob = null
            diagnosticUploadJob = null
            keepAliveJob = null
            watchdogJob = null
            settingsObserverJob = null
        }
        lastAppliedSettings = null
        AppLogger.flush()
        AppLogger.activeModeSection = null
        DoganCamera.clear()
        vehicleMotionDetector.unregister(sensorManager)
        locationTracker.stop()
        ambientLightSensor.stop()
        audioCapture.stop()
        alertManager.release()
        wakeLock?.release()
        wakeLock = null
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        AppLogger.info("Capture", "Monitoring stopped")
    }

    private fun downloadSounds(settings: AppSettings) {
        io.execute {
            if (ServerConnectionManager.isConnected()) {
                soundDownloadManager.fetchAndDownloadAll(settings.serverBaseUrl)
            }
        }
    }

    private fun ensureLoopScope(): CoroutineScope {
        synchronized(loopLock) {
            loopScope?.let { return it }
            val created = CoroutineScope(
                SupervisorJob() + Dispatchers.IO + loopExceptionHandler,
            )
            loopScope = created
            return created
        }
    }

    /**
     * Single settings collector: loops read [cachedSettings] instead of
     * re-collecting DataStore (disk parse) every cycle, and sensor/wake-lock
     * application happens only when a value actually changed.
     */
    private fun ensureSettingsObserver(scope: CoroutineScope) {
        synchronized(loopLock) {
            if (settingsObserverJob?.isActive == true) return
            settingsObserverJob = scope.launch {
                settingsStore.settingsFlow.collect { settings ->
                    cachedSettings = settings
                    SessionCredentials.updateFrom(settings)
                    AppLogger.activeModeSection = LogSection.forOperatingMode(settings.operatingMode)
                    if (settings != lastAppliedSettings) {
                        val previous = lastAppliedSettings
                        lastAppliedSettings = settings
                        applySensitivity(settings)
                        configureWakeLockForMode(settings)
                        if (previous?.motionSamplingRate != settings.motionSamplingRate) {
                            vehicleMotionDetector.register(sensorManager, settings.motionSamplingRate)
                        }
                        startLocationTracking(settings)
                        applyAmbientLightSafely(settings)
                        applySoundMonitoringSafely(settings)
                    }
                }
            }
        }
    }

    private fun ensureLoops() {
        if (!running) return
        val scope = ensureLoopScope()
        ensureSettingsObserver(scope)
        synchronized(loopLock) {
            if (telemetryJob?.isActive != true) telemetryJob = scope.launch { runTelemetryLoop() }
            if (uploadJob?.isActive != true) uploadJob = scope.launch { runUploadLoop() }
            if (diagnosticUploadJob?.isActive != true) {
                diagnosticUploadJob = scope.launch { runDiagnosticUploadLoop() }
            }
            if (keepAliveJob?.isActive != true) keepAliveJob = scope.launch { runKeepAliveLoop() }
            if (watchdogJob?.isActive != true) watchdogJob = scope.launch { runWatchdog() }
        }
    }

    /** Image cadence is enabled by the Auto policy for the active mode. */
    private fun autoImageEnabled(settings: AppSettings): Boolean =
        settings.imageUploadPolicyForMode(settings.operatingMode) == ImageUploadPolicy.AUTO

    private fun paramIntervalMs(settings: AppSettings): Long =
        BatteryPolicy.normalizeTelemetryIntervalSec(settings.telemetryIntervalSec) * 1000L

    private fun imageIntervalMs(settings: AppSettings): Long =
        SettingsStore.normalizeIntervalMs(settings.captureIntervalMs)

    /** How long the watchdog tolerates a stalled loop (one loop tick). */
    private fun expectedTickMs(settings: AppSettings): Long {
        val paramMs = paramIntervalMs(settings)
        val imageMs = if (autoImageEnabled(settings)) imageIntervalMs(settings) else paramMs
        return minOf(paramMs, imageMs).coerceAtLeast(MIN_LOOP_DELAY_MS)
    }

    private suspend fun runTelemetryLoop() {
        while (running) {
            lastTelemetryCycleAt = System.currentTimeMillis()
            var sleepMs = BatteryPolicy.MAX_LOOP_TICK_MS
            try {
                val settings = cachedSettings
                    ?: runBlocking { settingsStore.settingsFlow.first() }.also { cachedSettings = it }
                val now = System.currentTimeMillis()
                val connected = ServerConnectionManager.isConnected() &&
                    isValidBaseUrl(settings.serverBaseUrl)

                // Pending server actions: at most once per 30 s, never per tick.
                if (connected && now - lastPendingCheckAt >= BatteryPolicy.MIN_PENDING_ACTIONS_INTERVAL_MS) {
                    lastPendingCheckAt = now
                    cachedPendingActionIds = pendingCaptureActionIds(settings)
                }

                val paramDue = lastParamAt == 0L || now - lastParamAt >= paramIntervalMs(settings)
                val forceImage = pendingCaptureRequested || cachedPendingActionIds.isNotEmpty()
                val autoDue = autoImageEnabled(settings) &&
                    (lastImageAt == 0L || now - lastImageAt >= imageIntervalMs(settings))
                val imageDue = autoDue || forceImage

                if (connected && (paramDue || imageDue)) {
                    collectTelemetryCycle(settings, paramDue = paramDue, imageDue = imageDue)
                    if (paramDue) lastParamAt = System.currentTimeMillis()
                    if (imageDue) lastImageAt = System.currentTimeMillis()
                    // Storage scans are hourly, batched with real work —
                    // previously they ran (with a full log re-read) every 1 s.
                    if (now - lastPurgeAt >= BatteryPolicy.PURGE_INTERVAL_MS) {
                        lastPurgeAt = now
                        telemetryDatabase.purgeOlderThan(settings.telemetryRetentionHours)
                        AppLogger.purgeOlderThan(this@CaptureService, settings.logRetentionDays)
                    }
                } else if (!connected && settings.operatingMode != OperatingMode.OFF &&
                    now - lastDisconnectedLogAt >= 300_000L
                ) {
                    lastDisconnectedLogAt = now
                    val reason = if (!isValidBaseUrl(settings.serverBaseUrl)) {
                        "invalid API URL ${settings.serverBaseUrl}"
                    } else {
                        "not connected — open Connectivity and Connect"
                    }
                    AppLogger.warn("Telemetry", "Skipping capture/upload: $reason")
                }

                val heartbeatNow = System.currentTimeMillis()
                if (heartbeatNow - lastHeartbeatLogAt >= HEARTBEAT_LOG_INTERVAL_MS) {
                    lastHeartbeatLogAt = heartbeatNow
                    AppLogger.info(
                        "Telemetry",
                        "Cycle heartbeat mode=${settings.operatingMode.name} tick=${sleepMs}ms",
                    )
                }

                // Sleep until the next due cadence, capped so spike/pending
                // images are picked up within one image interval.
                val untilParam = if (lastParamAt == 0L) 0L else paramIntervalMs(settings) - (now - lastParamAt)
                val untilImage = if (!autoImageEnabled(settings)) Long.MAX_VALUE else {
                    if (lastImageAt == 0L) 0L else imageIntervalMs(settings) - (now - lastImageAt)
                }
                sleepMs = minOf(untilParam, untilImage, BatteryPolicy.MAX_LOOP_TICK_MS)
                    .coerceIn(MIN_LOOP_DELAY_MS, BatteryPolicy.MAX_LOOP_TICK_MS)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (outOfMemory: OutOfMemoryError) {
                AppLogger.warn("Telemetry", "Cycle out of memory: ${outOfMemory.message}")
                sleepMs = ERROR_RETRY_DELAY_MS
            } catch (failure: Throwable) {
                AppLogger.error(
                    "Telemetry",
                    "Cycle failed: ${failure.javaClass.simpleName}: ${failure.message}",
                )
                sleepMs = ERROR_RETRY_DELAY_MS
            }
            delay(sleepMs.coerceAtLeast(MIN_LOOP_DELAY_MS))
        }
    }

    private fun collectTelemetryCycle(settings: AppSettings, paramDue: Boolean, imageDue: Boolean) {
        try {
            collectAndEnqueueTelemetry(settings, dropFrames = false, paramDue = paramDue, imageDue = imageDue)
        } catch (outOfMemory: OutOfMemoryError) {
            AppLogger.warn(
                "Telemetry",
                "Out of memory while embedding frames; retrying snapshot without frames",
            )
            collectAndEnqueueTelemetry(settings, dropFrames = true, paramDue = paramDue, imageDue = imageDue)
        }
    }

    private fun collectAndEnqueueTelemetry(
        settings: AppSettings,
        dropFrames: Boolean,
        paramDue: Boolean,
        imageDue: Boolean,
    ) {
        // Image-only OOM retry has nothing to enqueue without frames.
        if (dropFrames && !paramDue) return
        withTimedWakeLock {
            val pendingActionIds = cachedPendingActionIds
            val takeStill = !dropFrames && imageDue

            var rearFile: File? = null
            var frontFile: File? = null
            try {
                if (takeStill) {
                    val latch = java.util.concurrent.CountDownLatch(
                        when (settings.activeCamera) {
                            CameraFacing.BOTH -> 2
                            else -> 1
                        },
                    )
                    when (settings.activeCamera) {
                        CameraFacing.FRONT -> {
                            DoganCamera.captureFromFacing(
                                this, this, CameraFacing.FRONT, settings.sendingImageQuality.jpegQuality,
                                { file ->
                                    frontFile = file
                                    latch.countDown()
                                },
                                captureCallbackExecutor,
                            )
                        }
                        CameraFacing.REAR -> {
                            DoganCamera.captureFromFacing(
                                this, this, CameraFacing.REAR, settings.sendingImageQuality.jpegQuality,
                                { file ->
                                    rearFile = file
                                    latch.countDown()
                                },
                                captureCallbackExecutor,
                            )
                        }
                        CameraFacing.BOTH -> {
                            DoganCamera.captureFromFacing(
                                this, this, CameraFacing.REAR, settings.sendingImageQuality.jpegQuality,
                                { file ->
                                    rearFile = file
                                    latch.countDown()
                                },
                                captureCallbackExecutor,
                            )
                            DoganCamera.captureFromFacing(
                                this, this, CameraFacing.FRONT, settings.sendingImageQuality.jpegQuality,
                                { file ->
                                    frontFile = file
                                    latch.countDown()
                                },
                                captureCallbackExecutor,
                            )
                        }
                    }
                    latch.await(CAPTURE_LATCH_TIMEOUT_SEC, java.util.concurrent.TimeUnit.SECONDS)
                    if (takeStill && rearFile == null && frontFile == null) {
                        AppLogger.warn(
                            "Capture",
                            "Still capture requested but no JPEG (${settings.activeCamera}, policy=${settings.imageUploadPolicyForMode(settings.operatingMode)})",
                        )
                    }
                }

                val now = System.currentTimeMillis()
                // Latency ping rides the 128 s param cadence only.
                val latencyIntervalMs = maxOf(
                    settings.latencyIntervalSec * 1000L,
                    BatteryPolicy.MIN_LATENCY_PING_INTERVAL_MS,
                )
                val latency = if (paramDue && (lastLatencySampleAt == 0L ||
                    now - lastLatencySampleAt >= latencyIntervalMs)
                ) {
                    lastLatencySampleAt = now
                    apiClient.pingHealthWithLatency(settings.serverBaseUrl)?.latencyMs ?: -1L
                } else {
                    -1L
                }

                val embedFrames = takeStill && (rearFile != null || frontFile != null)
                val payload = if (paramDue) {
                    telemetryCollector.collectSnapshot(
                        rearFile,
                        frontFile,
                        latency,
                        embedFrames,
                        settings,
                    )
                } else {
                    telemetryCollector.collectImageSnapshot(
                        rearFile,
                        frontFile,
                        settings.sendingImageQuality,
                    )
                }
                val rearLen = payload.optString("rear_camera_frame_base64").length
                val frontLen = payload.optString("front_camera_frame_base64").length
                if (embedFrames) {
                    AppLogger.info(
                        "Capture",
                        "Enqueue ${if (paramDue) "telemetry" else "image"} with frames rear=${rearLen}b front=${frontLen}b",
                    )
                }
                telemetryDatabase.enqueue(payload)
                if (embedFrames) {
                    pendingCaptureRequested = false
                    if (pendingActionIds.isNotEmpty()) {
                        acknowledgePendingActions(settings.serverBaseUrl, pendingActionIds)
                        cachedPendingActionIds = emptyList()
                    }
                }
            } finally {
                rearFile?.delete()
                frontFile?.delete()
            }
        }
    }

    private fun pendingCaptureActionIds(settings: AppSettings): List<Long> {
        val actions = apiClient.fetchPendingActions(settings.serverBaseUrl) ?: return emptyList()
        val actionIds = ArrayList<Long>(actions.length())
        for (index in 0 until actions.length()) {
            val action = actions.optJSONObject(index) ?: continue
            val actionId = action.optLong("id", 0L)
            if (actionId > 0L) {
                actionIds.add(actionId)
            }
        }
        return actionIds
    }

    private fun telemetryHasAttachedFrames(payload: JSONObject): Boolean {
        return payload.optString("rear_camera_frame_base64").isNotBlank() ||
            payload.optString("front_camera_frame_base64").isNotBlank()
    }

    private fun acknowledgePendingActions(baseUrl: String, actionIds: List<Long>) {
        for (actionId in actionIds) {
            if (!apiClient.acknowledgeAction(baseUrl, actionId)) {
                AppLogger.warn("Actions", "Failed to acknowledge action $actionId")
            }
        }
    }

    private suspend fun runUploadLoop() {
        var failures = 0
        while (running) {
            var sleepMs = BatteryPolicy.DEFAULT_UPLOAD_INTERVAL_SEC * 1000L
            try {
                val settings = cachedSettings ?: runBlocking { settingsStore.settingsFlow.first() }
                val baseMs = BatteryPolicy.normalizeUploadIntervalSec(settings.uploadIntervalSec) * 1000L
                sleepMs = BatteryPolicy.backoffMs(baseMs, failures)
                if (ServerConnectionManager.isConnected() && isValidBaseUrl(settings.serverBaseUrl)) {
                    withTimedWakeLock {
                        val stats = telemetryUploader.uploadPending(settings.serverBaseUrl)
                        if (stats.failed > 0) {
                            failures++
                        } else {
                            failures = 0
                        }
                        if (stats.uploaded > 0 || stats.failed > 0) {
                            AppLogger.info(
                                "Telemetry",
                                "Upload batch ok=${stats.uploaded} failed=${stats.failed} remaining=${stats.remaining}",
                            )
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                failures++
                AppLogger.warn(
                    "Telemetry",
                    "Upload loop failed: ${failure.javaClass.simpleName}: ${failure.message}",
                )
                sleepMs = BatteryPolicy.backoffMs(ERROR_RETRY_DELAY_MS, failures)
            }
            delay(sleepMs.coerceAtLeast(MIN_LOOP_DELAY_MS))
        }
    }

    private suspend fun runDiagnosticUploadLoop() {
        while (running) {
            var sleepMs = BatteryPolicy.DIAGNOSTIC_UPLOAD_INTERVAL_MS
            try {
                val settings = cachedSettings
                if (settings != null && ServerConnectionManager.isConnected()) {
                    withTimedWakeLock {
                        // Few segments per batch, stop at first failure: a
                        // dead server must not burn the wake window.
                        for (segment in cabinNoiseArchive.getPendingUploads()) {
                            if (!segment.file.exists()) continue
                            val metadata = JSONObject()
                                .put("segment_id", segment.id)
                                .put("start_ms", segment.startMs)
                                .put("end_ms", segment.endMs)
                                .put("rms_peak", segment.rmsPeak)
                                .put("linked_alert_id", segment.linkedAlertId)
                                .put("mode", segment.mode)
                                .put("device_id", deviceId)
                            val uploaded = apiClient.submitDiagnosticAudio(
                                settings.serverBaseUrl,
                                segment.file,
                                metadata,
                            )
                            if (uploaded) {
                                cabinNoiseArchive.markUploaded(segment.id)
                            } else {
                                break
                            }
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                AppLogger.warn(
                    "Diagnostics",
                    "Audio upload loop failed: ${failure.javaClass.simpleName}: ${failure.message}",
                )
                sleepMs = ERROR_RETRY_DELAY_MS
            }
            delay(sleepMs.coerceAtLeast(MIN_LOOP_DELAY_MS))
        }
    }

    private suspend fun runKeepAliveLoop() {
        while (running) {
            var sleepMs = BatteryPolicy.IDLE_KEEPALIVE_CHECK_MS
            try {
                val settings = cachedSettings
                    ?: runBlocking { settingsStore.settingsFlow.first() }.also { cachedSettings = it }
                if (settings.screenOnIntervalMin > 0) {
                    maybeWakeScreen(settings)
                    sleepMs = (settings.screenOnIntervalMin * 60_000L / 2)
                        .coerceIn(30_000L, BatteryPolicy.IDLE_KEEPALIVE_CHECK_MS)
                }
                // Feature off (the default): sleep 5 min between checks
                // instead of waking every 30 s to do nothing.
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                AppLogger.warn(
                    "KeepAlive",
                    "Keep-alive loop failed: ${failure.javaClass.simpleName}: ${failure.message}",
                )
                sleepMs = BatteryPolicy.IDLE_KEEPALIVE_CHECK_MS
            }
            delay(sleepMs.coerceAtLeast(MIN_LOOP_DELAY_MS))
        }
    }

    private suspend fun runWatchdog() {
        while (running) {
            delay(WATCHDOG_INTERVAL_MS)
            if (!running) return
            val settings = cachedSettings ?: continue
            val interval = expectedTickMs(settings)
            val stalledFor = System.currentTimeMillis() - lastTelemetryCycleAt
            if (stalledFor <= interval * 3 + WATCHDOG_GRACE_MS) continue
            AppLogger.warn(
                "Telemetry",
                "Watchdog: no telemetry cycle for ${stalledFor}ms; restarting loop",
            )
            synchronized(loopLock) {
                telemetryJob?.cancel()
                telemetryJob = ensureLoopScope().launch { runTelemetryLoop() }
            }
        }
    }

    private fun maybeWakeScreen(settings: AppSettings) {
        if (settings.screenOnIntervalMin <= 0) return
        val now = System.currentTimeMillis()
        val intervalMs = settings.screenOnIntervalMin * 60_000L
        if (now - lastScreenWakeAt < intervalMs) return
        lastScreenWakeAt = now
        ScreenWakeHelper.wakeScreen(this)
        AppLogger.info("KeepAlive", "Screen wake pulse (${settings.screenOnIntervalMin} min interval)")
    }

    private fun isValidBaseUrl(baseUrl: String): Boolean {
        val trimmed = baseUrl.trim()
        return trimmed.startsWith("http://") || trimmed.startsWith("https://")
    }

    private fun ensureServerConnected(settings: AppSettings) {
        if (ServerConnectionManager.isConnected()) return
        if (settings.operatingMode == OperatingMode.OFF) return
        if (!isValidBaseUrl(settings.serverBaseUrl)) {
            AppLogger.warn("Server", "Cannot auto-connect: bad API URL ${settings.serverBaseUrl}")
            return
        }
        if (settings.username.isBlank() || settings.password.isBlank()) {
            AppLogger.warn("Server", "Cannot auto-connect: missing credentials")
            return
        }
        val connected = ServerConnectionManager.connect(applicationContext, settings)
        if (connected) {
            AppLogger.info("Server", "Auto-connected for ${settings.operatingMode.displayName}")
            ServerSettingsSync.start(this)
        } else {
            AppLogger.error("Server", "Auto-connect failed: ${ServerConnectionManager.lastError}")
        }
    }

    private fun onVehicleBumpDetected(peakAccelerationMps2: Float) {
        io.execute {
            val now = System.currentTimeMillis()
            if (now - lastMotionTriggeredCaptureAt < VehicleMotionDetector.COOLDOWN_MS) return@execute
            lastMotionTriggeredCaptureAt = now
            // Evidence still on the next tick, even under On-demand policy.
            pendingCaptureRequested = true
            val settings = cachedSettings ?: return@execute
            modeController.onBump(settings, peakAccelerationMps2)
        }
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Dogan Capture", NotificationManager.IMPORTANCE_LOW),
            )
            nm.createNotificationChannel(
                NotificationChannel(MOTION_CHANNEL, "Motion Alerts", NotificationManager.IMPORTANCE_HIGH),
            )
            nm.createNotificationChannel(
                NotificationChannel("dogan_alerts", "Dogan Alerts", NotificationManager.IMPORTANCE_HIGH),
            )
        }
    }

    private fun buildNotification(): Notification {
        val settings = cachedSettings
        val modeLabel = settings?.operatingMode?.displayName ?: ""
        val contentText = modeLabel.ifBlank { getString(R.string.dogan_running) }
        return NotificationCompat.Builder(this, CHANNEL)
            .setContentTitle(getString(R.string.dogan_running))
            .setContentText(contentText)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setOngoing(true)
            .build()
    }

    private fun configureWakeLockForMode(settings: AppSettings) {
        holdWakeLockIndefinitely =
            settings.operatingMode == OperatingMode.COPILOT && settings.copilotHoldWakeLock
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        if (wakeLock == null) {
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Dogan::Capture").apply {
                setReferenceCounted(false)
            }
        }
        val lock = wakeLock ?: return
        if (holdWakeLockIndefinitely) {
            if (!lock.isHeld) {
                lock.acquire()
            }
        } else if (lock.isHeld) {
            lock.release()
        }
    }

    private fun withTimedWakeLock(timeoutMs: Long = WORK_WAKE_LOCK_MS, block: () -> Unit) {
        val lock = wakeLock
        if (lock == null || holdWakeLockIndefinitely) {
            block()
            return
        }
        val alreadyHeld = lock.isHeld
        if (!alreadyHeld) {
            lock.acquire(timeoutMs)
        }
        try {
            block()
        } finally {
            if (!alreadyHeld && lock.isHeld) {
                lock.release()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

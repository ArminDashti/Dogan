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
        // Internal transport cadences only — no interval settings. The server holds
        // the ask long-poll for this long; the server clamps to its own maximum.
        private const val SERVER_ASK_WAIT_SEC = 20
        // Per-cycle bounds so legacy backlogs cannot starve ask handling.
        private const val MAX_BACKLOG_ROWS_PER_CYCLE = 10
        private const val MAX_DIAGNOSTIC_SEGMENTS_PER_CYCLE = 5
        private const val LOCATION_UPDATE_INTERVAL_MS = 5_000L
        private const val ERROR_RETRY_DELAY_MS = 5_000L
        private const val WATCHDOG_INTERVAL_MS = 15_000L
        // Exceeds the worst legitimate ask-cycle stall (long-poll + camera + upload).
        private const val SERVER_POLL_STALL_TIMEOUT_MS = 180_000L
        private const val CAPTURE_LATCH_TIMEOUT_SEC = 15L
    }

    private val lifecycleRegistry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry

    private val settingsStore by lazy { SettingsStore(this) }
    private val deviceId by lazy { DeviceIdentity.resolveDeviceId(this) }
    private val apiClient by lazy {
        DoganApiClient(deviceId = deviceId, deviceName = DeviceIdentity.resolveDeviceName(this))
    }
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
    private var serverAskJob: Job? = null
    private var watchdogJob: Job? = null

    @Volatile
    private var lastServerAskCycleAt = 0L

    private val loopExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable is CancellationException) return@CoroutineExceptionHandler
        AppLogger.error(
            "Capture",
            "Loop crashed: ${throwable.javaClass.simpleName}: ${throwable.message}",
        )
    }

    @Volatile private var cachedSettings: AppSettings? = null
    @Volatile private var lastMotionTriggeredCaptureAt = 0L
    @Volatile private var lastDisconnectedLogAt = 0L
    @Volatile private var holdWakeLockIndefinitely = false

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
    }

    private fun startLocationTracking(settings: AppSettings) {
        locationTracker.start(
            LOCATION_UPDATE_INTERVAL_MS,
            settings.gpsAccuracyForMode(settings.operatingMode).toPriority(),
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
        return settings.operatingMode == OperatingMode.WATCHER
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
            serverAskJob = null
            watchdogJob = null
        }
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

    private fun ensureLoops() {
        if (!running) return
        val scope = ensureLoopScope()
        synchronized(loopLock) {
            if (serverAskJob?.isActive != true) serverAskJob = scope.launch { runServerAskLoop() }
            if (watchdogJob?.isActive != true) watchdogJob = scope.launch { runWatchdog() }
        }
    }

    /**
     * Server-driven send loop: long-polls pending actions and only collects/uploads
     * telemetry or images when the server asks. No interval settings gate sending.
     */
    private suspend fun runServerAskLoop() {
        while (running) {
            // Stamp at cycle start too: a long (but legitimate) cycle must not trip
            // the watchdog into cancelling and restarting it mid-flight.
            lastServerAskCycleAt = System.currentTimeMillis()
            try {
                val settings = runBlocking { settingsStore.settingsFlow.first() }
                cachedSettings = settings
                SessionCredentials.updateFrom(settings)
                AppLogger.activeModeSection = LogSection.forOperatingMode(settings.operatingMode)
                applySensitivity(settings)
                configureWakeLockForMode(settings)
                applyAmbientLightSafely(settings)
                applySoundMonitoringSafely(settings)

                if (ServerConnectionManager.isConnected() && isValidBaseUrl(settings.serverBaseUrl)) {
                    ServerSettingsSync.syncOnce(applicationContext)
                    val asks = fetchServerAsks(settings.serverBaseUrl)
                    if (!asks.isNullOrEmpty()) {
                        handleServerAsks(settings, asks)
                    }
                    drainBacklog(settings)
                    flushDiagnosticUploads(settings)
                    telemetryDatabase.purgeOlderThan(settings.telemetryRetentionHours)
                    AppLogger.purgeOlderThan(this@CaptureService, settings.logRetentionDays)
                } else if (settings.operatingMode != OperatingMode.OFF) {
                    val now = System.currentTimeMillis()
                    if (now - lastDisconnectedLogAt >= 60_000L) {
                        lastDisconnectedLogAt = now
                        val reason = if (!isValidBaseUrl(settings.serverBaseUrl)) {
                            "invalid API URL ${settings.serverBaseUrl}"
                        } else {
                            "not connected - open Connectivity and Connect"
                        }
                        AppLogger.warn("Telemetry", "Waiting for server asks: $reason")
                    }
                    delay(ERROR_RETRY_DELAY_MS)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (outOfMemory: OutOfMemoryError) {
                AppLogger.warn("Telemetry", "Ask cycle out of memory: ${outOfMemory.message}")
                delay(ERROR_RETRY_DELAY_MS)
            } catch (failure: Throwable) {
                AppLogger.error(
                    "Telemetry",
                    "Ask cycle failed: ${failure.javaClass.simpleName}: ${failure.message}",
                )
                delay(ERROR_RETRY_DELAY_MS)
            }
            lastServerAskCycleAt = System.currentTimeMillis()
        }
    }

    /** Uploads a bounded slice of the legacy queue so it drains without starving asks. */
    private fun drainBacklog(settings: AppSettings) {
        var stats: TelemetryUploader.UploadStats? = null
        withTimedWakeLock {
            stats = telemetryUploader.uploadPending(
                settings.serverBaseUrl,
                MAX_BACKLOG_ROWS_PER_CYCLE,
            )
        }
        val result = stats ?: return
        if (result.uploaded > 0 || result.failed > 0) {
            AppLogger.info(
                "Telemetry",
                "Backlog upload ok=${result.uploaded} failed=${result.failed} remaining=${result.remaining}",
            )
        }
    }

    /**
     * Collects for the asks and sends the row directly (ahead of any legacy
     * backlog); on failure the row is queued for a later backlog drain. Acks
     * the asks this capture satisfied (image asks only with frames attached).
     */
    private fun handleServerAsks(settings: AppSettings, asks: List<Pair<Long, Boolean>>) {
        val includeFrames = asks.any { it.second }
        val payload = collectWithFallback(settings, includeFrames)
        if (payload == null) {
            AppLogger.warn(
                "Actions",
                "Server ask(s) ${asks.map { it.first }} produced no telemetry; left pending",
            )
            return
        }
        val framesAttached = telemetryHasAttachedFrames(payload)
        val sentDirectly = apiClient.submitTelemetry(settings.serverBaseUrl, payload)
        if (sentDirectly) {
            AppLogger.info("Actions", "Ask telemetry uploaded (frames=$framesAttached)")
        } else {
            telemetryDatabase.enqueue(payload)
            AppLogger.warn("Telemetry", "Direct ask upload failed; queued for backlog upload")
        }
        val satisfied = asks.filter { (_, wantsFrames) -> !wantsFrames || framesAttached }
        acknowledgePendingActions(settings.serverBaseUrl, satisfied.map { it.first })
    }

    private fun collectWithFallback(settings: AppSettings, includeFrames: Boolean): JSONObject? {
        return try {
            collectPayload(settings, includeFrames)
        } catch (outOfMemory: OutOfMemoryError) {
            if (!includeFrames) throw outOfMemory
            AppLogger.warn(
                "Telemetry",
                "Out of memory while embedding frames; retrying snapshot without frames",
            )
            collectPayload(settings, includeFrames = false)
        }
    }

    private fun collectPayload(settings: AppSettings, includeFrames: Boolean): JSONObject? {
        var payload: JSONObject? = null
        withTimedWakeLock {
            var takeStill = includeFrames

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
                            "Still capture requested but no JPEG (${settings.activeCamera})",
                        )
                    }
                }

                val latency = apiClient.pingHealthWithLatency(settings.serverBaseUrl)?.latencyMs ?: -1L

                val embedFrames = takeStill && (rearFile != null || frontFile != null)
                val snapshot = telemetryCollector.collectSnapshot(
                    rearFile,
                    frontFile,
                    latency,
                    embedFrames,
                    settings,
                )
                val rearLen = snapshot.optString("rear_camera_frame_base64").length
                val frontLen = snapshot.optString("front_camera_frame_base64").length
                if (embedFrames) {
                    AppLogger.info(
                        "Capture",
                        "Collected telemetry with frames rear=${rearLen}b front=${frontLen}b",
                    )
                }
                payload = snapshot
            } finally {
                rearFile?.delete()
                frontFile?.delete()
            }
        }
        return payload
    }

    /**
     * Long-polls the server for pending asks. Returns null on transport/auth
     * failure (after a backoff delay); an empty list means the server asked
     * nothing during the wait.
     */
    private suspend fun fetchServerAsks(baseUrl: String): List<Pair<Long, Boolean>>? {
        val actions = apiClient.fetchPendingActions(baseUrl, SERVER_ASK_WAIT_SEC)
        if (actions == null) {
            AppLogger.warn("Actions", "Pending-ask poll failed (no response); backing off")
            delay(ERROR_RETRY_DELAY_MS)
            return null
        }
        AppLogger.info("Actions", "Pending-ask poll returned ${actions.length()} ask(s)")
        val asks = ArrayList<Pair<Long, Boolean>>()
        for (index in 0 until actions.length()) {
            val action = actions.optJSONObject(index) ?: continue
            val actionId = action.optLong("id", 0L)
            if (actionId > 0L) {
                asks.add(actionId to actionIncludesFrames(action.optString("action_type")))
            }
        }
        if (asks.isNotEmpty()) {
            AppLogger.info(
                "Actions",
                "Server asked ${asks.size} action(s), frames=${asks.any { it.second }}",
            )
        }
        return asks
    }

    private fun actionIncludesFrames(actionType: String): Boolean = when (actionType.lowercase()) {
        // Data-only asks; "capture" and any legacy/unknown ask carry an image.
        "telemetry", "send_telemetry", "data", "send_data" -> false
        else -> true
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

    /** Bounded pass over queued cabin-noise segments; called once per ask cycle. */
    private fun flushDiagnosticUploads(settings: AppSettings) {
        try {
            for (segment in cabinNoiseArchive.getPendingUploads().take(MAX_DIAGNOSTIC_SEGMENTS_PER_CYCLE)) {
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
                if (uploaded) cabinNoiseArchive.markUploaded(segment.id)
            }
        } catch (failure: Throwable) {
            AppLogger.warn(
                "Diagnostics",
                "Audio upload failed: ${failure.javaClass.simpleName}: ${failure.message}",
            )
        }
    }


    private suspend fun runWatchdog() {
        while (running) {
            delay(WATCHDOG_INTERVAL_MS)
            if (!running) return
            if (lastServerAskCycleAt == 0L) continue
            val stalledFor = System.currentTimeMillis() - lastServerAskCycleAt
            if (stalledFor <= SERVER_POLL_STALL_TIMEOUT_MS) continue
            AppLogger.warn(
                "Telemetry",
                "Watchdog: no server-ask cycle for ${stalledFor}ms; restarting loop",
            )
            synchronized(loopLock) {
                serverAskJob?.cancel()
                serverAskJob = ensureLoopScope().launch { runServerAskLoop() }
            }
        }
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
        // connect() does blocking network IO; callers run on the main thread.
        io.execute {
            val connected = ServerConnectionManager.connect(applicationContext, settings)
            if (connected) {
                AppLogger.info("Server", "Auto-connected for ${settings.operatingMode.displayName}")
            } else {
                AppLogger.error("Server", "Auto-connect failed: ${ServerConnectionManager.lastError}")
            }
        }
    }

    private fun onVehicleBumpDetected(peakAccelerationMps2: Float) {
        io.execute {
            val now = System.currentTimeMillis()
            if (now - lastMotionTriggeredCaptureAt < VehicleMotionDetector.COOLDOWN_MS) return@execute
            lastMotionTriggeredCaptureAt = now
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

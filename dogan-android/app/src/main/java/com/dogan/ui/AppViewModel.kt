package com.dogan.ui

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dogan.AppLogger
import com.dogan.AppSettings
import com.dogan.CaptureService
import com.dogan.ConnectionStatus
import com.dogan.ConnectivityTester
import com.dogan.DeviceIdentity
import com.dogan.DoganApiClient
import com.dogan.EndpointUrlBuilder
import com.dogan.LogEntry
import com.dogan.OperatingMode
import com.dogan.PingLatencyCache
import com.dogan.ServerConnectionManager
import com.dogan.SessionCredentials
import com.dogan.SettingsPublisher
import com.dogan.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** State and actions shared by every Compose screen. */
class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val store = SettingsStore(app)

    private val _settings = MutableStateFlow<AppSettings?>(null)
    val settings: StateFlow<AppSettings?> = _settings.asStateFlow()

    val connection: StateFlow<ConnectionStatus> = ServerConnectionManager.status
    val pingMs: StateFlow<Long> = PingLatencyCache.latencyMs
    val logs: StateFlow<List<LogEntry>> = AppLogger.entries

    val deviceId: String = DeviceIdentity.resolveDeviceId(app)

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    private val _diagRunning = MutableStateFlow(false)
    val diagRunning: StateFlow<Boolean> = _diagRunning.asStateFlow()

    private val _diagResults = MutableStateFlow<List<ConnectivityTester.TestResult>>(emptyList())
    val diagResults: StateFlow<List<ConnectivityTester.TestResult>> = _diagResults.asStateFlow()

    init {
        AppLogger.init(app)
        viewModelScope.launch {
            store.settingsFlow.collect { updated ->
                val previous = _settings.value
                val modeChanged = previous != null && previous.operatingMode != updated.operatingMode
                _settings.value = updated
                if (modeChanged) {
                    applyMode(updated.operatingMode)
                }
            }
        }
        viewModelScope.launch {
            connection.collect { status ->
                if (status == ConnectionStatus.CONNECTED) {
                    val current = _settings.value
                    if (current != null && current.operatingMode != OperatingMode.OFF) {
                        startMonitoring()
                    }
                }
            }
        }
    }

    fun setMode(mode: OperatingMode) {
        viewModelScope.launch {
            SettingsPublisher.saveOperatingMode(app, mode)
            applyMode(mode)
        }
    }

    private fun applyMode(mode: OperatingMode) {
        val current = _settings.value
        if (current != null) {
            _settings.value = current.copy(operatingMode = mode)
        }
        if (mode == OperatingMode.OFF) {
            stopMonitoring()
        } else {
            startMonitoring()
        }
    }

    private fun startMonitoring() {
        ContextCompat.startForegroundService(
            app,
            Intent(app, CaptureService::class.java).setAction(CaptureService.ACTION_MODE_ACTIVATED),
        )
    }

    private fun stopMonitoring() {
        app.startService(
            Intent(app, CaptureService::class.java).setAction(CaptureService.ACTION_STOP),
        )
    }

    fun save(mutate: (AppSettings) -> AppSettings, changedKeys: Map<String, Any?> = emptyMap()) {
        viewModelScope.launch {
            SettingsPublisher.saveAndPush(app, mutate, changedKeys)
        }
    }

    fun connect() {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val current = _settings.value ?: store.settingsFlow.first()
            val connected = withContext(Dispatchers.IO) {
                ServerConnectionManager.connect(app, current)
            }
            _notice.value = if (connected) {
                "Connected to ${EndpointUrlBuilder.parseHostFromUrl(current.serverBaseUrl)}"
            } else {
                ServerConnectionManager.lastError ?: "Could not connect to server"
            }
            _busy.value = false
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            ServerConnectionManager.disconnect()
            _notice.value = "Disconnected"
        }
    }

    fun refreshPing() {
        val current = _settings.value ?: return
        if (ServerConnectionManager.isConnected()) {
            ServerConnectionManager.refreshPing(app, current)
        }
    }

    fun runDiagnostics(scope: DiagScope) = runTests { tester, baseUrl ->
        when (scope) {
            DiagScope.INTERNET -> listOf(tester.testInternet())
            DiagScope.SERVER_API -> listOf(tester.testServerApi(baseUrl))
            DiagScope.ALL -> tester.runAll(baseUrl)
        }
    }

    private fun runTests(
        block: suspend (ConnectivityTester, String) -> List<ConnectivityTester.TestResult>,
    ) {
        if (_diagRunning.value) return
        viewModelScope.launch {
            _diagRunning.value = true
            _diagResults.value = emptyList()
            try {
                val current = _settings.value ?: store.settingsFlow.first()
                SessionCredentials.updateFrom(current)
                val tester = ConnectivityTester(
                    DoganApiClient(
                        deviceId = deviceId,
                        deviceName = DeviceIdentity.resolveDeviceName(app),
                    ),
                )
                val results = withContext(Dispatchers.IO) {
                    block(tester, current.serverBaseUrl)
                }
                _diagResults.value = results
                results.forEach {
                    AppLogger.info(
                        "Diagnostics",
                        "${it.name}: ${if (it.passed) "PASS" else "FAIL"} — ${it.detail}",
                    )
                }
            } finally {
                _diagRunning.value = false
            }
        }
    }

    fun clearLogs() {
        AppLogger.clear()
    }

    fun consumeNotice() {
        _notice.value = null
    }

    enum class DiagScope { INTERNET, SERVER_API, ALL }
}

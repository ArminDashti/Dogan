package com.dogan.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dogan.OperatingMode
import com.dogan.ui.theme.DoganColors

private const val ROUTE_DASHBOARD = "dashboard"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_LOGS = "logs"
private const val ROUTE_DIAGNOSTICS = "diagnostics"

@Composable
fun DoganApp(vm: AppViewModel) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val connection by vm.connection.collectAsStateWithLifecycle()
    val pingMs by vm.pingMs.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()
    val diagRunning by vm.diagRunning.collectAsStateWithLifecycle()
    val diagResults by vm.diagResults.collectAsStateWithLifecycle()

    var route by rememberSaveable { mutableStateOf(ROUTE_DASHBOARD) }
    var section by rememberSaveable { mutableStateOf(SettingsSection.CONNECTIVITY.name) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(notice) {
        val message = notice
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            vm.consumeNotice()
        }
    }

    val requiredPermissions = remember {
        buildList {
            add(Manifest.permission.CAMERA)
            add(Manifest.permission.RECORD_AUDIO)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun hasPermissions(): Boolean = requiredPermissions.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    var permissionsGranted by remember { mutableStateOf(hasPermissions()) }
    var pendingMode by remember { mutableStateOf<OperatingMode?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { _ ->
        permissionsGranted = hasPermissions()
        if (permissionsGranted) {
            pendingMode?.let(vm::setMode)
        } else {
            Toast.makeText(context, "Camera, microphone and location are required.", Toast.LENGTH_LONG)
                .show()
        }
        pendingMode = null
    }

    LaunchedEffect(Unit) {
        if (!permissionsGranted) {
            permissionLauncher.launch(requiredPermissions.toTypedArray())
        }
    }

    LaunchedEffect(route) {
        if (route == ROUTE_DASHBOARD) vm.refreshPing()
    }

    fun selectMode(mode: OperatingMode) {
        if (mode != OperatingMode.OFF && !permissionsGranted) {
            pendingMode = mode
            permissionLauncher.launch(requiredPermissions.toTypedArray())
        } else {
            vm.setMode(mode)
        }
    }

    BackHandler(enabled = route != ROUTE_DASHBOARD) {
        route = ROUTE_DASHBOARD
    }

    Scaffold(
        containerColor = DoganColors.Bg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Box(
            Modifier
                .fillMaxSize()
                .background(DoganColors.Bg)
                .padding(innerPadding),
        ) {
            when (route) {
                ROUTE_DASHBOARD -> DashboardScreen(
                    settings = settings,
                    connection = connection,
                    pingMs = pingMs,
                    logs = logs,
                    deviceId = vm.deviceId,
                    onSelectMode = ::selectMode,
                    onOpenSettings = { target ->
                        section = target.name
                        route = ROUTE_SETTINGS
                    },
                    onOpenLogs = { route = ROUTE_LOGS },
                    onOpenDiagnostics = { route = ROUTE_DIAGNOSTICS },
                )
                ROUTE_SETTINGS -> SettingsScreen(
                    section = SettingsSection.valueOf(section),
                    settings = settings,
                    connection = connection,
                    pingMs = pingMs,
                    busy = busy,
                    onSectionChange = { section = it.name },
                    onBack = { route = ROUTE_DASHBOARD },
                    onConnect = vm::connect,
                    onDisconnect = vm::disconnect,
                    onOpenDiagnostics = { route = ROUTE_DIAGNOSTICS },
                    onSave = { mutate, keys -> vm.save(mutate, keys) },
                )
                ROUTE_LOGS -> LogsScreen(
                    logs = logs,
                    onClear = vm::clearLogs,
                    onBack = { route = ROUTE_DASHBOARD },
                )
                ROUTE_DIAGNOSTICS -> DiagnosticsScreen(
                    running = diagRunning,
                    results = diagResults,
                    onRunAll = { vm.runDiagnostics(AppViewModel.DiagScope.ALL) },
                    onRunInternet = { vm.runDiagnostics(AppViewModel.DiagScope.INTERNET) },
                    onRunServer = { vm.runDiagnostics(AppViewModel.DiagScope.SERVER_API) },
                    onBack = { route = ROUTE_DASHBOARD },
                )
            }
        }
    }
}

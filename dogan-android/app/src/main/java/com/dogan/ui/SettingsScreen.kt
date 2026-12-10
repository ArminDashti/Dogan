package com.dogan.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dogan.AlertDuration
import com.dogan.AppSettings
import com.dogan.ConnectionStatus
import com.dogan.EndpointUrlBuilder
import com.dogan.GpsAccuracy
import com.dogan.MotionSamplingRate
import com.dogan.SensitivityLevel
import com.dogan.SettingsStore
import com.dogan.ui.components.DebouncedNumberField
import com.dogan.ui.components.DebouncedTextField
import com.dogan.ui.components.DropdownRow
import com.dogan.ui.components.Eyebrow
import com.dogan.ui.components.KeyValue
import com.dogan.ui.components.Panel
import com.dogan.ui.components.ScreenHeader
import com.dogan.ui.components.SectionLabel
import com.dogan.ui.components.StatusPill
import com.dogan.ui.components.SwitchRow
import com.dogan.ui.components.Tone
import com.dogan.ui.theme.DoganColors
import com.dogan.ui.theme.MonoStyle

enum class SettingsSection(val label: String) {
    CONNECTIVITY("Connectivity"),
    WATCHMAN("Watchman"),
    COPILOT("Copilot"),
    GENERAL("General"),
}

@Composable
fun SettingsScreen(
    section: SettingsSection,
    settings: AppSettings?,
    connection: ConnectionStatus,
    pingMs: Long,
    busy: Boolean,
    onSectionChange: (SettingsSection) -> Unit,
    onBack: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onSave: ((AppSettings) -> AppSettings, Map<String, Any?>) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(DoganColors.Bg),
    ) {
        ScreenHeader(title = "Settings", subtitle = "Edge unit configuration", onBack = onBack)
        SectionTabs(section, onSectionChange)
        if (settings == null) {
            return@Column
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            when (section) {
                SettingsSection.CONNECTIVITY -> ConnectivitySection(
                    settings = settings,
                    connection = connection,
                    pingMs = pingMs,
                    busy = busy,
                    onConnect = onConnect,
                    onDisconnect = onDisconnect,
                    onOpenDiagnostics = onOpenDiagnostics,
                    onSave = onSave,
                )
                SettingsSection.WATCHMAN -> WatchmanSection(settings, onSave)
                SettingsSection.COPILOT -> CopilotSection(settings, onSave)
                SettingsSection.GENERAL -> GeneralSection(settings, onSave)
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SectionTabs(selected: SettingsSection, onChange: (SettingsSection) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SettingsSection.entries.forEach { entry ->
            val active = entry == selected
            Text(
                text = entry.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    letterSpacing = 0.6.sp,
                ),
                color = if (active) DoganColors.OnAccent else DoganColors.Muted,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (active) DoganColors.Accent else DoganColors.Raised)
                    .clickable { onChange(entry) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun ConnectivitySection(
    settings: AppSettings,
    connection: ConnectionStatus,
    pingMs: Long,
    busy: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onSave: ((AppSettings) -> AppSettings, Map<String, Any?>) -> Unit,
) {
    val connected = connection == ConnectionStatus.CONNECTED
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Link", Modifier.weight(1f))
            StatusPill(
                text = when (connection) {
                    ConnectionStatus.CONNECTED -> "Online"
                    ConnectionStatus.CONNECTING -> "Linking"
                    ConnectionStatus.FAILED -> "Fault"
                    ConnectionStatus.DISCONNECTED -> "Offline"
                },
                tone = when (connection) {
                    ConnectionStatus.CONNECTED -> Tone.Live
                    ConnectionStatus.CONNECTING -> Tone.Signal
                    ConnectionStatus.FAILED -> Tone.Danger
                    ConnectionStatus.DISCONNECTED -> Tone.Muted
                },
            )
        }
        Spacer(Modifier.height(12.dp))
        Eyebrow("API ENDPOINT")
        Text(
            text = settings.serverBaseUrl,
            style = MonoStyle.copy(fontSize = 14.sp),
            color = DoganColors.Text,
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            KeyValue("Host", EndpointUrlBuilder.parseHostFromUrl(settings.serverBaseUrl))
            KeyValue("Ping", if (pingMs >= 0) "$pingMs ms" else "—")
            KeyValue("Port", settings.apiPort.toString())
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { if (connected) onDisconnect() else onConnect() },
            enabled = !busy,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(6.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (connected) DoganColors.Danger else DoganColors.Accent,
                contentColor = if (connected) Color.White else DoganColors.OnAccent,
                disabledContainerColor = DoganColors.RaisedHigh,
                disabledContentColor = DoganColors.Faint,
            ),
        ) {
            Text(
                text = when {
                    busy -> "Connecting…"
                    connected -> "Disconnect"
                    else -> "Connect"
                },
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Run a link check",
            style = MonoStyle.copy(fontSize = 11.sp),
            color = DoganColors.Accent,
            modifier = Modifier
                .align(Alignment.End)
                .clickable(onClick = onOpenDiagnostics)
                .padding(4.dp),
        )
    }

    Spacer(Modifier.height(18.dp))
    SectionLabel("Credentials", Modifier.padding(bottom = 8.dp))
    DebouncedTextField(
        label = "Username",
        value = settings.username,
        onCommit = { text ->
            onSave({ it.copy(username = text) }, emptyMap())
        },
    )
    Spacer(Modifier.height(10.dp))
    DebouncedTextField(
        label = "Password",
        value = settings.password,
        password = true,
        onCommit = { text ->
            onSave({ it.copy(password = text) }, emptyMap())
        },
    )
    Spacer(Modifier.height(18.dp))
    HorizontalDivider(color = DoganColors.BorderSoft)
    Spacer(Modifier.height(14.dp))
    Text(
        text = "Credentials stay on this device and are used for every API request.",
        style = MaterialTheme.typography.bodySmall,
        color = DoganColors.Faint,
    )
}

@Composable
private fun WatchmanSection(
    settings: AppSettings,
    onSave: ((AppSettings) -> AppSettings, Map<String, Any?>) -> Unit,
) {
    SectionLabel("Detection", Modifier.padding(bottom = 6.dp))
    Panel {
        SwitchRow(
            title = "Sound monitoring",
            description = "Sample the cabin microphone for noise events.",
            checked = settings.soundMonitoringEnabled,
            onCheckedChange = { checked ->
                onSave(
                    { it.copy(soundMonitoringEnabled = checked) },
                    mapOf("sound_monitoring_enabled" to checked),
                )
            },
        )
        Spacer(Modifier.height(8.dp))
        DropdownRow(
            label = "Sound sensitivity",
            value = settings.soundSensitivity.displayName,
            options = SensitivityLevel.all.map { it.displayName },
            onSelect = { index ->
                val level = SensitivityLevel.all.getOrElse(index) { SensitivityLevel.MEDIUM }
                onSave(
                    { it.copy(soundSensitivity = level) },
                    mapOf("sound_sensitivity" to level.toStoredValue()),
                )
            },
        )
        if (settings.soundSensitivity == SensitivityLevel.CUSTOM) {
            Spacer(Modifier.height(8.dp))
            DebouncedNumberField(
                label = "Custom sound threshold (RMS)",
                value = settings.customSoundThreshold.toInt(),
                onCommit = { value ->
                    val normalized = SettingsStore.normalizeCustomSoundThreshold(value.toDouble())
                    onSave(
                        { it.copy(customSoundThreshold = normalized) },
                        mapOf("custom_sound_threshold" to normalized),
                    )
                },
            )
        }
        Spacer(Modifier.height(8.dp))
        DropdownRow(
            label = "Jolt sensitivity",
            value = settings.joltSensitivity.displayName,
            options = SensitivityLevel.all.map { it.displayName },
            onSelect = { index ->
                val level = SensitivityLevel.all.getOrElse(index) { SensitivityLevel.MEDIUM }
                onSave(
                    { it.copy(joltSensitivity = level) },
                    mapOf("jolt_sensitivity" to level.toStoredValue()),
                )
            },
        )
        if (settings.joltSensitivity == SensitivityLevel.CUSTOM) {
            Spacer(Modifier.height(8.dp))
            DebouncedTextField(
                label = "Custom jolt scale",
                value = settings.customJoltScale.toString(),
                keyboardType = KeyboardType.Decimal,
                onCommit = { text ->
                    val value = SettingsStore.normalizeCustomJoltScale(
                        text.toFloatOrNull() ?: SettingsStore.DEFAULT_CUSTOM_JOLT_SCALE,
                    )
                    onSave(
                        { it.copy(customJoltScale = value) },
                        mapOf("custom_jolt_scale" to value),
                    )
                },
            )
        }
        Spacer(Modifier.height(8.dp))
        DropdownRow(
            label = "Motion sampling rate",
            value = settings.motionSamplingRate.displayName,
            options = MotionSamplingRate.all.map { it.displayName },
            onSelect = { index ->
                val rate = MotionSamplingRate.all.getOrElse(index) { MotionSamplingRate.HIGH }
                onSave(
                    { it.copy(motionSamplingRate = rate) },
                    mapOf("motion_sampling_rate" to rate.toStoredValue()),
                )
            },
        )
    }

    Spacer(Modifier.height(18.dp))
    SectionLabel("Position", Modifier.padding(bottom = 8.dp))
    DropdownRow(
        label = "Watchman GPS accuracy",
        value = settings.watcherGpsAccuracy.displayName,
        options = GpsAccuracy.all.map { it.displayName },
        onSelect = { index ->
            val accuracy = GpsAccuracy.all.getOrElse(index) { GpsAccuracy.BALANCED }
            onSave(
                { it.copy(watcherGpsAccuracy = accuracy) },
                mapOf("watcher_gps_accuracy" to accuracy.toStoredValue()),
            )
        },
    )
}

@Composable
private fun CopilotSection(
    settings: AppSettings,
    onSave: ((AppSettings) -> AppSettings, Map<String, Any?>) -> Unit,
) {
    SectionLabel("Assist", Modifier.padding(bottom = 6.dp))
    Panel {
        SwitchRow(
            title = "Copilot alert",
            description = "Signal driver attention events with sound.",
            checked = settings.copilotAlertsEnabled,
            onCheckedChange = { checked ->
                onSave({ it.copy(copilotAlertsEnabled = checked) }, emptyMap())
            },
        )
        Spacer(Modifier.height(8.dp))
        SwitchRow(
            title = "Distance control",
            description = "Estimate following distance while moving.",
            checked = settings.copilotDistanceControlEnabled,
            onCheckedChange = { checked ->
                onSave({ it.copy(copilotDistanceControlEnabled = checked) }, emptyMap())
            },
        )
        Spacer(Modifier.height(8.dp))
        SwitchRow(
            title = "Keep CPU awake",
            description = "Hold a partial wake lock while Copilot is armed. Off by default — it is the single biggest battery drain.",
            checked = settings.copilotHoldWakeLock,
            onCheckedChange = { checked ->
                onSave({ it.copy(copilotHoldWakeLock = checked) }, emptyMap())
            },
        )
    }

    Spacer(Modifier.height(18.dp))
    SectionLabel("Behaviour", Modifier.padding(bottom = 8.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DropdownRow(
            label = "Copilot GPS accuracy",
            value = settings.copilotGpsAccuracy.displayName,
            options = GpsAccuracy.all.map { it.displayName },
            onSelect = { index ->
                val accuracy = GpsAccuracy.all.getOrElse(index) { GpsAccuracy.HIGH }
                onSave({ it.copy(copilotGpsAccuracy = accuracy) }, emptyMap())
            },
        )
        DropdownRow(
            label = "Alert duration",
            value = settings.alertDuration.displayName,
            options = AlertDuration.all.map { it.displayName },
            onSelect = { index ->
                val duration = AlertDuration.all.getOrElse(index) { AlertDuration.THREE }
                onSave({ it.copy(alertDuration = duration) }, emptyMap())
            },
        )
    }
}

@Composable
private fun GeneralSection(
    settings: AppSettings,
    onSave: ((AppSettings) -> AppSettings, Map<String, Any?>) -> Unit,
) {
    Panel {
        SectionLabel("Runtime")
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Monitoring runs in a foreground service while Copilot or Watchman is armed. Selecting OFF stops it.",
            style = MaterialTheme.typography.bodySmall,
            color = DoganColors.Muted,
        )
    }

    Spacer(Modifier.height(18.dp))
    SectionLabel("Intervals", Modifier.padding(bottom = 8.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DebouncedNumberField(
            label = "Send telemetry every",
            value = settings.telemetryIntervalSec,
            suffix = "sec",
            onCommit = { value ->
                val normalized = SettingsStore.normalizeTelemetryIntervalSec(value)
                onSave(
                    { it.copy(telemetryIntervalSec = normalized) },
                    mapOf("telemetry_interval_sec" to normalized),
                )
            },
        )
        DebouncedNumberField(
            label = "Upload pending telemetry every",
            value = settings.uploadIntervalSec,
            suffix = "sec",
            onCommit = { value ->
                val normalized = SettingsStore.normalizeUploadIntervalSec(value)
                onSave(
                    { it.copy(uploadIntervalSec = normalized) },
                    mapOf("upload_interval_sec" to normalized),
                )
            },
        )
        DebouncedNumberField(
            label = "Settings sync interval",
            value = settings.settingsSyncIntervalSec,
            suffix = "sec",
            onCommit = { value ->
                val normalized = SettingsStore.normalizeSettingsSyncIntervalSec(value)
                onSave(
                    { it.copy(settingsSyncIntervalSec = normalized) },
                    mapOf("settings_sync_interval_sec" to normalized),
                )
            },
        )
        DebouncedNumberField(
            label = "Keep-alive wake every (0 = off)",
            value = settings.screenOnIntervalMin,
            suffix = "min",
            onCommit = { value ->
                val normalized = SettingsStore.normalizeScreenOnIntervalMin(value)
                onSave(
                    { it.copy(screenOnIntervalMin = normalized) },
                    mapOf("screen_on_interval_min" to normalized),
                )
            },
        )
    }

    Spacer(Modifier.height(18.dp))
    SectionLabel("Sensors", Modifier.padding(bottom = 6.dp))
    Panel {
        SwitchRow(
            title = "Ambient light sensor",
            description = "Report ambient light in telemetry.",
            checked = settings.ambientLightEnabled,
            onCheckedChange = { checked ->
                onSave(
                    { it.copy(ambientLightEnabled = checked) },
                    mapOf("ambient_light_enabled" to checked),
                )
            },
        )
    }
}

package com.dogan.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dogan.AppSettings
import com.dogan.ConnectionStatus
import com.dogan.LogEntry
import com.dogan.OperatingMode
import com.dogan.ui.components.ActionTile
import com.dogan.ui.components.Eyebrow
import com.dogan.ui.components.KeyValue
import com.dogan.ui.components.ModeCard
import com.dogan.ui.components.Panel
import com.dogan.ui.components.SectionLabel
import com.dogan.ui.components.StatusPill
import com.dogan.ui.components.Tone
import com.dogan.ui.theme.Bricolage
import com.dogan.ui.theme.DoganColors
import com.dogan.ui.theme.MonoStyle

@Composable
fun DashboardScreen(
    settings: AppSettings?,
    connection: ConnectionStatus,
    pingMs: Long,
    logs: List<LogEntry>,
    deviceId: String,
    onSelectMode: (OperatingMode) -> Unit,
    onOpenSettings: (SettingsSection) -> Unit,
    onOpenLogs: () -> Unit,
    onOpenDiagnostics: () -> Unit,
) {
    val mode = settings?.operatingMode ?: OperatingMode.OFF
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(DoganColors.Bg),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 12.dp,
            bottom = 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Dogan",
                        style = MaterialTheme.typography.displayLarge,
                        color = DoganColors.Text,
                    )
                    Eyebrow("EDGE UNIT · ${deviceId.take(10).uppercase()}")
                }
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
        }

        item { Spacer(Modifier.height(6.dp)) }

        item {
            Panel {
                SectionLabel("System state")
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = when (mode) {
                                OperatingMode.WATCHER -> "Watchman armed"
                                OperatingMode.COPILOT -> "Copilot armed"
                                OperatingMode.OFF -> "Standby"
                            },
                            style = MaterialTheme.typography.headlineLarge,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = when (mode) {
                                OperatingMode.WATCHER -> "Motion, jolt and sound sentry is watching."
                                OperatingMode.COPILOT -> "Drive context, alerts and distance assist are live."
                                OperatingMode.OFF -> "Arm a bay, then leave the phone."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = DoganColors.Muted,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    val dot = when (mode) {
                        OperatingMode.OFF -> DoganColors.Faint
                        OperatingMode.WATCHER -> DoganColors.Live
                        OperatingMode.COPILOT -> DoganColors.Accent
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        androidx.compose.foundation.layout.Box(
                            Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(dot),
                        )
                        Spacer(Modifier.height(6.dp))
                        Eyebrow(if (mode == OperatingMode.OFF) "OFF" else "LIVE", dot)
                    }
                }
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = DoganColors.BorderSoft)
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    KeyValue(
                        "Link",
                        when (connection) {
                            ConnectionStatus.CONNECTED -> "Connected"
                            ConnectionStatus.CONNECTING -> "Connecting"
                            ConnectionStatus.FAILED -> "Failed"
                            ConnectionStatus.DISCONNECTED -> "Offline"
                        },
                        when (connection) {
                            ConnectionStatus.CONNECTED -> DoganColors.Live
                            ConnectionStatus.CONNECTING -> DoganColors.Signal
                            ConnectionStatus.FAILED -> DoganColors.Danger
                            ConnectionStatus.DISCONNECTED -> DoganColors.Muted
                        },
                    )
                    KeyValue(
                        "Ping",
                        if (pingMs >= 0) "$pingMs ms" else "—",
                    )
                    KeyValue("Mode", if (mode == OperatingMode.OFF) "OFF" else mode.displayName.uppercase())
                }
            }
        }

        item {
            SectionLabel("Bays", Modifier.padding(top = 14.dp))
        }

        item {
            ModeCard(
                title = "Watchman",
                description = "Stationary sentry for jolt, noise and motion events.",
                icon = Icons.Rounded.Shield,
                selected = mode == OperatingMode.WATCHER,
                armed = mode == OperatingMode.WATCHER,
                onClick = {
                    onSelectMode(if (mode == OperatingMode.WATCHER) OperatingMode.OFF else OperatingMode.WATCHER)
                },
            )
        }

        item {
            ModeCard(
                title = "Copilot",
                description = "In-vehicle companion with alert and distance control.",
                icon = Icons.Rounded.Navigation,
                selected = mode == OperatingMode.COPILOT,
                armed = mode == OperatingMode.COPILOT,
                onClick = {
                    onSelectMode(if (mode == OperatingMode.COPILOT) OperatingMode.OFF else OperatingMode.COPILOT)
                },
                trailing = {
                    IconButton(onClick = { onOpenSettings(SettingsSection.COPILOT) }) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = "Copilot settings",
                            tint = DoganColors.Muted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionLabel("Recent activity", Modifier.weight(1f))
                Text(
                    text = "VIEW LOGS",
                    style = MonoStyle.copy(fontSize = 10.sp, letterSpacing = 1.sp),
                    color = DoganColors.Accent,
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp))
                        .background(DoganColors.AccentSoft)
                        .clickable(onClick = onOpenLogs)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        val recent = logs.takeLast(4)
        if (recent.isEmpty()) {
            item {
                Panel {
                    Text(
                        "No activity yet. Arm a bay to begin.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = DoganColors.Faint,
                    )
                }
            }
        } else {
            items(recent) { entry ->
                ActivityLine(entry)
            }
        }

        item {
            SectionLabel("Service", Modifier.padding(top = 14.dp))
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionTile("Settings", Icons.Rounded.Settings, Modifier.weight(1f)) {
                    onOpenSettings(SettingsSection.CONNECTIVITY)
                }
                ActionTile("Logs", Icons.AutoMirrored.Rounded.ReceiptLong, Modifier.weight(1f), onClick = onOpenLogs)
                ActionTile("Test", Icons.Rounded.NetworkCheck, Modifier.weight(1f), onClick = onOpenDiagnostics)
            }
        }

        item {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Dogan ${com.dogan.BuildConfig.VERSION_NAME}",
                    style = MonoStyle.copy(fontSize = 10.sp),
                    color = DoganColors.Faint,
                )
                Text(
                    deviceId,
                    style = MonoStyle.copy(fontSize = 10.sp),
                    color = DoganColors.Faint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                )
            }
        }
    }
}

@Composable
private fun ActivityLine(entry: LogEntry) {
    val color = when {
        entry.displayLine.contains(" E/") -> DoganColors.Danger
        entry.displayLine.contains(" W/") -> DoganColors.Signal
        else -> DoganColors.Muted
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
            .background(DoganColors.Raised)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = entry.displayLine,
            style = MonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Normal),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

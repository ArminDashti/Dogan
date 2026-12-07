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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dogan.ConnectivityTester
import com.dogan.ui.components.Panel
import com.dogan.ui.components.ScreenHeader
import com.dogan.ui.components.SectionLabel
import com.dogan.ui.components.StatusPill
import com.dogan.ui.components.Tone
import com.dogan.ui.theme.DoganColors
import com.dogan.ui.theme.MonoStyle

@Composable
fun DiagnosticsScreen(
    running: Boolean,
    results: List<ConnectivityTester.TestResult>,
    onRunAll: () -> Unit,
    onRunInternet: () -> Unit,
    onRunServer: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(DoganColors.Bg),
    ) {
        ScreenHeader(title = "Diagnostics", subtitle = "Link verification", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Text(
                text = "Verify this unit can reach the public internet and the Dogan API before arming a bay.",
                style = MaterialTheme.typography.bodyMedium,
                color = DoganColors.Muted,
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onRunAll,
                enabled = !running,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DoganColors.Accent,
                    contentColor = DoganColors.OnAccent,
                    disabledContainerColor = DoganColors.RaisedHigh,
                    disabledContentColor = DoganColors.Faint,
                ),
            ) {
                Text(
                    text = if (running) "Running tests…" else "Run all tests",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Spacer(Modifier.height(20.dp))
            SectionLabel("Checks", Modifier.padding(bottom = 8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TestCard(
                    title = "Internet",
                    description = "ICMP and HTTP reachability",
                    result = results.firstOrNull { it.name == "Internet" },
                    icon = Icons.Rounded.Public,
                    running = running,
                    onRun = onRunInternet,
                )
                TestCard(
                    title = "Server API",
                    description = "Health check and authentication",
                    result = results.firstOrNull { it.name == "Server API" },
                    icon = Icons.Rounded.Dns,
                    running = running,
                    onRun = onRunServer,
                )
            }
            if (results.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                val passed = results.count { it.passed }
                StatusPill(
                    text = "$passed / ${results.size} checks passed",
                    tone = if (passed == results.size) Tone.Live else Tone.Signal,
                )
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun TestCard(
    title: String,
    description: String,
    result: ConnectivityTester.TestResult?,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    running: Boolean,
    onRun: () -> Unit,
) {
    Panel(accent = result?.let { if (it.passed) DoganColors.Live.copy(alpha = 0.4f) else DoganColors.Danger.copy(alpha = 0.4f) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = DoganColors.Accent,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(description, style = MaterialTheme.typography.bodySmall, color = DoganColors.Faint)
            }
            if (result != null) {
                StatusPill(
                    text = if (result.passed) "Pass" else "Fail",
                    tone = if (result.passed) Tone.Live else Tone.Danger,
                )
            } else {
                Text(
                    text = "RUN",
                    style = MonoStyle.copy(fontSize = 10.sp, letterSpacing = 1.sp),
                    color = DoganColors.Accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(DoganColors.AccentSoft)
                        .clickable(enabled = !running, onClick = onRun)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
        if (result != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "${result.detail} · ${if (result.latencyMs >= 0) "${result.latencyMs} ms" else "—"}",
                style = MonoStyle.copy(fontSize = 10.sp),
                color = DoganColors.Muted,
            )
        }
    }
}

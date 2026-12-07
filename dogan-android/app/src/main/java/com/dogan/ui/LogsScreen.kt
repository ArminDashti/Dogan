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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dogan.LogEntry
import com.dogan.LogSection
import com.dogan.ui.components.ScreenHeader
import com.dogan.ui.theme.DoganColors
import com.dogan.ui.theme.MonoStyle

@Composable
fun LogsScreen(
    logs: List<LogEntry>,
    onClear: () -> Unit,
    onBack: () -> Unit,
) {
    var filter by remember { mutableStateOf<LogSection?>(null) }
    val filtered = remember(logs, filter) {
        if (filter == null) logs else logs.filter { it.section == filter }
    }
    val listState = rememberLazyListState()

    LaunchedEffect(filtered.size) {
        if (filtered.isNotEmpty()) {
            listState.scrollToItem(filtered.lastIndex)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(DoganColors.Bg),
    ) {
        ScreenHeader(
            title = "Logs",
            subtitle = "${filtered.size} entries",
            onBack = onBack,
        ) {
            Text(
                text = "CLEAR",
                style = MonoStyle.copy(fontSize = 10.sp, letterSpacing = 1.sp),
                color = DoganColors.Danger,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(DoganColors.DangerBg)
                    .clickable(onClick = onClear)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip("All", filter == null) { filter = null }
            LogSection.entries.forEach { section ->
                FilterChip(section.name.lowercase().replaceFirstChar(Char::uppercase), filter == section) {
                    filter = section
                }
            }
        }

        HorizontalDivider(color = DoganColors.BorderSoft)

        if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
            ) {
                Text(
                    text = "No log entries yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = DoganColors.Faint,
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 12.dp,
                    bottom = 24.dp,
                ),
            ) {
                items(filtered) { entry ->
                    LogLine(entry)
                    Spacer(Modifier.height(2.dp))
                }
            }
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.6.sp),
        color = if (selected) DoganColors.OnAccent else DoganColors.Muted,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(if (selected) DoganColors.Accent else DoganColors.Raised)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

@Composable
private fun LogLine(entry: LogEntry) {
    val color = when {
        entry.displayLine.contains(" E/") -> DoganColors.Danger
        entry.displayLine.contains(" W/") -> DoganColors.Signal
        else -> DoganColors.Muted
    }
    Text(
        text = entry.displayLine,
        style = MonoStyle.copy(fontSize = 10.sp),
        color = color,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(DoganColors.Surface)
            .padding(horizontal = 10.dp, vertical = 7.dp),
    )
}

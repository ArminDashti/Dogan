package com.dogan.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dogan.ui.theme.Bricolage
import com.dogan.ui.theme.DoganColors
import com.dogan.ui.theme.MonoStyle
import kotlinx.coroutines.delay

enum class Tone { Live, Signal, Danger, Muted, Accent }

fun toneColor(tone: Tone): Color = when (tone) {
    Tone.Live -> DoganColors.Live
    Tone.Signal -> DoganColors.Signal
    Tone.Danger -> DoganColors.Danger
    Tone.Muted -> DoganColors.Muted
    Tone.Accent -> DoganColors.Accent
}

fun toneWash(tone: Tone): Color = when (tone) {
    Tone.Live -> DoganColors.LiveSoft
    Tone.Signal -> DoganColors.SignalSoft
    Tone.Danger -> DoganColors.DangerBg
    Tone.Muted -> Color(0x14F0F0F0)
    Tone.Accent -> DoganColors.AccentSoft
}

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    accent: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(DoganColors.Raised)
            .border(1.dp, accent ?: DoganColors.Border, RoundedCornerShape(8.dp))
            .padding(16.dp),
        content = content,
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        style = MaterialTheme.typography.labelSmall,
        color = DoganColors.Faint,
        letterSpacing = 1.6.sp,
    )
}

@Composable
fun StatusPill(text: String, tone: Tone, modifier: Modifier = Modifier) {
    val color = toneColor(tone)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(toneWash(tone))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text.uppercase(),
            style = MonoStyle.copy(fontSize = 10.sp, letterSpacing = 0.9.sp),
            color = color,
        )
    }
}

@Composable
fun KeyValue(label: String, value: String, valueColor: Color = DoganColors.Text) {
    Column {
        SectionLabel(label)
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = MonoStyle.copy(fontSize = 15.sp),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (onBack != null) 4.dp else 20.dp, end = 12.dp, top = 6.dp)
            .defaultMinSize(minHeight = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = DoganColors.Text,
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle.uppercase(),
                    style = MonoStyle.copy(fontSize = 10.sp, letterSpacing = 1.1.sp),
                    color = DoganColors.Faint,
                )
            }
        }
        actions()
    }
}

@Composable
fun ModeCard(
    title: String,
    description: String,
    icon: ImageVector,
    selected: Boolean,
    armed: Boolean,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) DoganColors.AccentSoft else DoganColors.Raised)
            .border(
                width = 1.dp,
                color = if (selected) DoganColors.Accent else DoganColors.Border,
                shape = RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (selected) DoganColors.Accent.copy(alpha = 0.16f) else DoganColors.Surface)
                .border(
                    1.dp,
                    if (selected) DoganColors.Accent.copy(alpha = 0.4f) else DoganColors.Border,
                    RoundedCornerShape(7.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) DoganColors.Accent else DoganColors.Muted,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = if (selected) DoganColors.Text else DoganColors.Text,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (armed) "ARMED" else "IDLE",
                    style = MonoStyle.copy(fontSize = 9.sp, letterSpacing = 0.8.sp),
                    color = if (armed) DoganColors.Accent else DoganColors.Faint,
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = DoganColors.Muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        trailing()    }
}

@Composable
fun ActionTile(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(DoganColors.Raised)
            .border(1.dp, DoganColors.Border, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) DoganColors.Accent else DoganColors.Faint,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                letterSpacing = 1.2.sp,
                fontFamily = Bricolage,
            ),
            color = if (enabled) DoganColors.Muted else DoganColors.Faint,
        )
    }
}

@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    description: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = DoganColors.Text)
            if (description != null) {
                Spacer(Modifier.height(2.dp))
                Text(description, style = MaterialTheme.typography.bodySmall, color = DoganColors.Faint)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(0xFF34C759),
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = DoganColors.Muted,
                uncheckedTrackColor = DoganColors.SwitchOff,
                uncheckedBorderColor = DoganColors.Border,
            ),
        )
    }
}

@Composable
fun DropdownRow(
    label: String,
    value: String,
    options: List<String>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(DoganColors.Surface)
                .border(1.dp, DoganColors.Border, RoundedCornerShape(6.dp))
                .clickable { expanded = true }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodySmall, color = DoganColors.Faint)
                Spacer(Modifier.height(2.dp))
                Text(value, style = MaterialTheme.typography.bodyLarge, color = DoganColors.Text)
            }
            Icon(
                Icons.Rounded.ArrowDropDown,
                contentDescription = null,
                tint = DoganColors.Muted,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(DoganColors.RaisedHigh)
                .border(1.dp, DoganColors.Border, RoundedCornerShape(8.dp)),
        ) {
            options.forEachIndexed { index, option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            option,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (option == value) DoganColors.Accent else DoganColors.Text,
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(index)
                    },
                )
            }
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = DoganColors.Text,
    unfocusedTextColor = DoganColors.Text,
    focusedContainerColor = DoganColors.Surface,
    unfocusedContainerColor = DoganColors.Surface,
    focusedBorderColor = DoganColors.Accent,
    unfocusedBorderColor = DoganColors.Border,
    focusedLabelColor = DoganColors.Accent,
    unfocusedLabelColor = DoganColors.Faint,
    cursorColor = DoganColors.Accent,
)

@Composable
fun DebouncedTextField(
    label: String,
    value: String,
    onCommit: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    suffix: String? = null,
) {
    var text by remember(value) { mutableStateOf(value) }
    LaunchedEffect(text) {
        if (text != value) {
            delay(450)
            onCommit(text)
        }
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        textStyle = MonoStyle.copy(fontSize = 14.sp),
        colors = fieldColors(),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        suffix = suffix?.let { { Text(it, style = MonoStyle, color = DoganColors.Faint) } },
    )
}

@Composable
fun DebouncedNumberField(
    label: String,
    value: Int,
    onCommit: (Int) -> Unit,
    suffix: String? = null,
) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    LaunchedEffect(text) {
        val parsed = text.toIntOrNull()
        if (parsed != null && parsed != value) {
            delay(450)
            onCommit(parsed)
        }
    }
    OutlinedTextField(
        value = text,
        onValueChange = { input -> text = input.filter(Char::isDigit) },
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        textStyle = MonoStyle.copy(fontSize = 14.sp),
        colors = fieldColors(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        suffix = suffix?.let { { Text(it, style = MonoStyle, color = DoganColors.Faint) } },
    )
}

@Composable
fun Eyebrow(text: String, color: Color = DoganColors.Faint) {
    Text(
        text = text,
        style = MonoStyle.copy(fontSize = 10.sp, letterSpacing = 1.2.sp),
        color = color,
        fontWeight = FontWeight.Medium,
    )
}

package com.dogan.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dogan.R

/** Cursor Dark tokens shared with the Dogan web console. */
object DoganColors {
    val Bg = Color(0xFF181818)
    val Surface = Color(0xFF141414)
    val Raised = Color(0xFF1C1C1C)
    val RaisedHigh = Color(0xFF232323)
    val Border = Color(0xFF2E2E2E)
    val BorderSoft = Color(0xFF252525)
    val Text = Color(0xFFF0F0F0)
    val Muted = Color(0xB3F0F0F0)
    val Faint = Color(0x66F0F0F0)
    val Accent = Color(0xFF81A1C1)
    val OnAccent = Color(0xFF191C22)
    val AccentSoft = Color(0x2681A1C1)
    val Signal = Color(0xFFC9780E)
    val SignalSoft = Color(0x26C9780E)
    val Live = Color(0xFF3FA266)
    val LiveSoft = Color(0x263FA266)
    val Danger = Color(0xFFE34671)
    val DangerBg = Color(0xFF3A1524)
    val SwitchOff = Color(0xFF39393D)
}

val Bricolage = FontFamily(
    Font(R.font.bricolage_grotesque_regular, FontWeight.Normal),
    Font(R.font.bricolage_grotesque_semibold, FontWeight.SemiBold),
    Font(R.font.bricolage_grotesque_bold, FontWeight.Bold),
)

val PlexMono = FontFamily(
    Font(R.font.ibm_plex_mono_medium, FontWeight.Medium),
)

val MonoStyle = TextStyle(
    fontFamily = PlexMono,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    letterSpacing = 0.2.sp,
)

private val DoganTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = Bricolage,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.8).sp,
        color = DoganColors.Text,
    ),
    headlineLarge = TextStyle(
        fontFamily = Bricolage,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.4).sp,
        color = DoganColors.Text,
    ),
    headlineMedium = TextStyle(
        fontFamily = Bricolage,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        color = DoganColors.Text,
    ),
    titleLarge = TextStyle(
        fontFamily = Bricolage,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        color = DoganColors.Text,
    ),
    titleMedium = TextStyle(
        fontFamily = Bricolage,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        color = DoganColors.Text,
    ),
    bodyLarge = TextStyle(
        fontFamily = Bricolage,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = DoganColors.Text,
    ),
    bodyMedium = TextStyle(
        fontFamily = Bricolage,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = DoganColors.Muted,
    ),
    bodySmall = TextStyle(
        fontFamily = Bricolage,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        color = DoganColors.Muted,
    ),
    labelLarge = TextStyle(
        fontFamily = Bricolage,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        letterSpacing = 0.2.sp,
        color = DoganColors.Text,
    ),
    labelSmall = TextStyle(
        fontFamily = Bricolage,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        letterSpacing = 1.4.sp,
        color = DoganColors.Muted,
    ),
)

private val DoganShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(14.dp),
)

private val DoganColorScheme = darkColorScheme(
    primary = DoganColors.Accent,
    onPrimary = DoganColors.OnAccent,
    primaryContainer = DoganColors.AccentSoft,
    onPrimaryContainer = DoganColors.Accent,
    secondary = DoganColors.Signal,
    onSecondary = Color(0xFF1A1206),
    secondaryContainer = DoganColors.SignalSoft,
    onSecondaryContainer = DoganColors.Signal,
    tertiary = DoganColors.Live,
    onTertiary = Color(0xFF07160D),
    tertiaryContainer = DoganColors.LiveSoft,
    onTertiaryContainer = DoganColors.Live,
    background = DoganColors.Bg,
    onBackground = DoganColors.Text,
    surface = DoganColors.Surface,
    onSurface = DoganColors.Text,
    surfaceVariant = DoganColors.Raised,
    onSurfaceVariant = DoganColors.Muted,
    surfaceContainerLowest = DoganColors.Surface,
    surfaceContainerLow = DoganColors.Bg,
    surfaceContainer = DoganColors.Raised,
    surfaceContainerHigh = DoganColors.RaisedHigh,
    surfaceContainerHighest = DoganColors.RaisedHigh,
    outline = DoganColors.Border,
    outlineVariant = DoganColors.BorderSoft,
    error = DoganColors.Danger,
    onError = Color(0xFF2A0A13),
    errorContainer = DoganColors.DangerBg,
    onErrorContainer = DoganColors.Danger,
    scrim = Color(0xCC000000),
    inverseSurface = DoganColors.Text,
    inverseOnSurface = DoganColors.Bg,
)

@Composable
fun DoganTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DoganColorScheme,
        typography = DoganTypography,
        shapes = DoganShapes,
        content = content,
    )
}

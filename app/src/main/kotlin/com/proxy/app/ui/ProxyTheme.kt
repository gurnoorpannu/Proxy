package com.proxy.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Pine is Proxy at work. Marigold, the tertiary container, only ever means that it is the user's turn. */
private val Pine = Color(0xFF0A4A40)
private val Marigold = Color(0xFFFFB52E)
private val Ink = Color(0xFF10211D)

private val light = lightColorScheme(
    primary = Color(0xFF0B5C4F),
    onPrimary = Color.White,
    primaryContainer = Pine,
    onPrimaryContainer = Color.White,
    tertiaryContainer = Marigold,
    onTertiaryContainer = Ink,
    background = Color(0xFFF0F4F2),
    onBackground = Ink,
    surface = Color(0xFFF0F4F2),
    onSurface = Ink,
    onSurfaceVariant = Color(0xFF50625C),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFE3EAE7),
    surfaceContainerHighest = Color.White,
    outlineVariant = Color(0xFFD6DFDB),
    error = Color(0xFFBA2D22),
    onError = Color.White,
)

private val dark = darkColorScheme(
    primary = Color(0xFF86D5C3),
    onPrimary = Color(0xFF00382F),
    primaryContainer = Color(0xFF14705F),
    onPrimaryContainer = Color.White,
    tertiaryContainer = Marigold,
    onTertiaryContainer = Ink,
    background = Color(0xFF0B1412),
    onBackground = Color(0xFFE9F0ED),
    surface = Color(0xFF0B1412),
    onSurface = Color(0xFFE9F0ED),
    onSurfaceVariant = Color(0xFF9FB1AA),
    surfaceContainer = Color(0xFF14211E),
    surfaceContainerHigh = Color(0xFF20312C),
    surfaceContainerHighest = Color(0xFF3A4F48),
    outlineVariant = Color(0xFF2A3B36),
    error = Color(0xFFFF8A7A),
    onError = Color(0xFF4A0A04),
)

/** End call and recording look the same in both themes. White on this red is easy to read. */
val EndRed = Color(0xFFC5372B)

/** No letter spacing: it would open gaps in the line that joins Hindi, Punjabi and Bengali letters. */
private fun style(size: Int, line: Int, weight: FontWeight) =
    TextStyle(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = 0.sp)

private val type = Typography(
    displayMedium = style(46, 56, FontWeight.Bold),
    headlineLarge = style(32, 42, FontWeight.Bold),
    headlineMedium = style(28, 38, FontWeight.Bold),
    headlineSmall = style(23, 32, FontWeight.SemiBold),
    titleLarge = style(20, 28, FontWeight.SemiBold),
    titleMedium = style(17, 25, FontWeight.SemiBold),
    bodyLarge = style(17, 26, FontWeight.Normal),
    bodyMedium = style(15, 23, FontWeight.Normal),
    labelLarge = style(15, 21, FontWeight.Medium),
    labelMedium = style(13, 18, FontWeight.Medium),
)

private val shapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
)

@Composable
fun ProxyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) dark else light,
        typography = type,
        shapes = shapes,
        content = content,
    )
}

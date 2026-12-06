package com.connectcompanion.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Change these to rebrand for another conference.
private val Accent = Color(0xFFF2A33A)
private val Navy = Color(0xFF0D1420)

private val DarkColors = darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF2A1700),
    primaryContainer = Color(0xFF4A3110),
    onPrimaryContainer = Color(0xFFFFDDB3),
    secondary = Color(0xFF8FB8F0),
    onSecondary = Color(0xFF00264D),
    secondaryContainer = Color(0xFF1C3352),
    onSecondaryContainer = Color(0xFFD3E4FF),
    tertiary = Color(0xFF8ED5B4),
    onTertiary = Color(0xFF00382A),
    tertiaryContainer = Color(0xFF13402F),
    onTertiaryContainer = Color(0xFFB8F1D4),
    background = Navy,
    onBackground = Color(0xFFE6E9EF),
    surface = Navy,
    onSurface = Color(0xFFE6E9EF),
    surfaceVariant = Color(0xFF222B3A),
    onSurfaceVariant = Color(0xFFA3ACBC),
    surfaceContainerLowest = Color(0xFF090E17),
    surfaceContainerLow = Color(0xFF121A27),
    surfaceContainer = Color(0xFF16202F),
    surfaceContainerHigh = Color(0xFF1C2637),
    surfaceContainerHighest = Color(0xFF243043),
    outline = Color(0xFF465166),
    outlineVariant = Color(0xFF2A3445),
    error = Color(0xFFFFB4AB),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFFA35F00),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDDB3),
    onPrimaryContainer = Color(0xFF2A1700),
    secondary = Color(0xFF2E5C99),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3E4FF),
    onSecondaryContainer = Color(0xFF001C3A),
    tertiary = Color(0xFF1E6B50),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFB8F1D4),
    onTertiaryContainer = Color(0xFF002116),
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF151A22),
    surface = Color(0xFFF7F8FA),
    onSurface = Color(0xFF151A22),
    surfaceVariant = Color(0xFFE3E7EE),
    onSurfaceVariant = Color(0xFF4F5868),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF1F3F7),
    surfaceContainer = Color(0xFFEBEEF3),
    surfaceContainerHigh = Color(0xFFE5E9EF),
    surfaceContainerHighest = Color(0xFFDFE3EA),
    outline = Color(0xFFA9B1BF),
    outlineVariant = Color(0xFFD5DAE2),
)

/** A stable color per track so the same track always looks the same. */
fun trackColor(id: String, dark: Boolean): Color {
    val palette = if (dark) listOf(
        Color(0xFFF2A33A), Color(0xFF8FB8F0), Color(0xFF8ED5B4), Color(0xFFE79AC0), Color(0xFFC6B3F5),
        Color(0xFFF0C674), Color(0xFF7FD3E0), Color(0xFFF29C8F),
    ) else listOf(
        Color(0xFFA35F00), Color(0xFF2E5C99), Color(0xFF1E6B50), Color(0xFFA23D73), Color(0xFF5E47A8),
        Color(0xFF7A5A00), Color(0xFF00687A), Color(0xFFA6402F),
    )
    return palette[(id.hashCode() and 0x7fffffff) % palette.size]
}

@Composable
fun ConnectTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val base = Typography()
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = base.copy(
            titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp),
        ),
        content = content,
    )
}

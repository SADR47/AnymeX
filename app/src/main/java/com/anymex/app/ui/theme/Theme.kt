package com.anymex.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.anymex.app.data.ThemeMode

private val Accent = Color(0xFF5B5BD6)
private val AccentLight = Color(0xFFB8B8FF)

private val LightColors = lightColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE2E0FF),
    onPrimaryContainer = Color(0xFF14105E),
    secondaryContainer = Color(0xFFE6E4F2),
    onSecondaryContainer = Color(0xFF1C1B26),
    background = Color(0xFFFBFAFF),
    onBackground = Color(0xFF1B1B21),
    surface = Color(0xFFFBFAFF),
    onSurface = Color(0xFF1B1B21),
    surfaceVariant = Color(0xFFE4E1EC),
    onSurfaceVariant = Color(0xFF47464F),
    surfaceContainer = Color(0xFFF0EEF6),
    outline = Color(0xFF777680),
)

private val DarkColors = darkColorScheme(
    primary = AccentLight,
    onPrimary = Color(0xFF221C8A),
    primaryContainer = Color(0xFF3A36A8),
    onPrimaryContainer = Color(0xFFE2E0FF),
    secondaryContainer = Color(0xFF34333F),
    onSecondaryContainer = Color(0xFFE6E4F2),
    background = Color(0xFF121318),
    onBackground = Color(0xFFE4E1E9),
    surface = Color(0xFF121318),
    onSurface = Color(0xFFE4E1E9),
    surfaceVariant = Color(0xFF47464F),
    onSurfaceVariant = Color(0xFFC8C5D0),
    surfaceContainer = Color(0xFF1E1F25),
    outline = Color(0xFF918F9A),
)

private val AmoledColors = DarkColors.copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainer = Color(0xFF0E0E10),
    surfaceContainerLow = Color(0xFF080809),
    surfaceContainerHigh = Color(0xFF141416),
    surfaceContainerLowest = Color.Black,
)

@Composable
fun AnymeXTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val colors = when (mode) {
        ThemeMode.Light -> LightColors
        ThemeMode.Dark -> DarkColors
        ThemeMode.Amoled -> AmoledColors
        ThemeMode.System -> if (isSystemInDarkTheme()) DarkColors else LightColors
    }
    MaterialTheme(colorScheme = colors, typography = Typography(), content = content)
}

fun ThemeMode.isDark(systemDark: Boolean): Boolean = when (this) {
    ThemeMode.Light -> false
    ThemeMode.Dark, ThemeMode.Amoled -> true
    ThemeMode.System -> systemDark
}

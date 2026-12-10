package com.anymex.app.ui.theme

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
import com.anymex.app.data.ThemeMode

private val Accent = Color(0xFF4F4CC4)
private val AccentLight = Color(0xFF8F8FFF)

private val LightColors = lightColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    primaryContainer = Accent,
    onPrimaryContainer = Color.White,
    secondaryContainer = Color(0xFFE6E4F2),
    onSecondaryContainer = Color(0xFF1C1B26),
    background = Color.White,
    onBackground = Color(0xFF16161A),
    surface = Color.White,
    onSurface = Color(0xFF16161A),
    surfaceVariant = Color(0xFFE4E2EC),
    onSurfaceVariant = Color(0xFF6A6878),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F6FB),
    surfaceContainer = Color(0xFFF2F1F7),
    surfaceContainerHigh = Color(0xFFECEBF2),
    surfaceContainerHighest = Color(0xFFE6E5EE),
    outline = Color(0xFF9A98A6),
    outlineVariant = Color(0xFFE6E4EE),
    inverseSurface = Color(0xFF2A2A32),
    inverseOnSurface = Color.White,
    inversePrimary = Color(0xFFB8B8FF),
    error = Color(0xFFC62828),
)

/** Pure black everywhere; slightly lifted greys only for header bands, sheets and dialogs. */
private val AmoledColors = darkColorScheme(
    primary = AccentLight,
    onPrimary = Color(0xFF16135A),
    primaryContainer = Accent,
    onPrimaryContainer = Color.White,
    secondaryContainer = Color(0xFF26262C),
    onSecondaryContainer = Color(0xFFE8E6EE),
    background = Color.Black,
    onBackground = Color(0xFFE8E6EE),
    surface = Color.Black,
    onSurface = Color(0xFFE8E6EE),
    surfaceVariant = Color(0xFF26262C),
    onSurfaceVariant = Color(0xFF8A8A92),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF08080A),
    surfaceContainer = Color(0xFF0D0D10),
    surfaceContainerHigh = Color(0xFF16161A),
    surfaceContainerHighest = Color(0xFF1E1E24),
    surfaceBright = Color(0xFF1E1E24),
    surfaceDim = Color.Black,
    outline = Color(0xFF55555E),
    outlineVariant = Color(0xFF1C1C20),
    inverseSurface = Color(0xFF1C1C22),
    inverseOnSurface = Color(0xFFE8E6EE),
    inversePrimary = AccentLight,
    error = Color(0xFFEF6B6B),
    scrim = Color.Black,
)

/** One type scale for the whole app. */
private val AppTypography = Typography().run {
    copy(
        titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium),
        titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
        bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
        labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
        labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    )
}

@Composable
fun AnymeXTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val colors = when (mode) {
        ThemeMode.Light -> LightColors
        ThemeMode.Amoled -> AmoledColors
        ThemeMode.System -> if (isSystemInDarkTheme()) AmoledColors else LightColors
    }
    MaterialTheme(colorScheme = colors, typography = AppTypography, content = content)
}

fun ThemeMode.isDark(systemDark: Boolean): Boolean = when (this) {
    ThemeMode.Light -> false
    ThemeMode.Amoled -> true
    ThemeMode.System -> systemDark
}

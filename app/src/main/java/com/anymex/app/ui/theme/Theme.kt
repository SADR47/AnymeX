package com.anymex.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.anymex.app.R
import com.anymex.app.data.ThemeMode

/** Quiet glass, no accent colour: selected things glow soft white (dark) or ink (light); cover art gives the colour. */
private val Glow = Color(0xFFE9E9EE)
private val Ink = Color(0xFF1B1B1F)

private val DarkColors = darkColorScheme(
    primary = Glow,
    onPrimary = Color(0xFF111114),
    primaryContainer = Color(0xFF2C2C31),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFCBCBD2),
    onSecondary = Color(0xFF0F0F12),
    secondaryContainer = Color(0xFF26262B),
    onSecondaryContainer = Color(0xFFF2F3F7),
    tertiary = Color(0xFF9A9AA3),
    onTertiary = Color(0xFF111114),
    background = Color(0xFF0F0F12),
    onBackground = Color(0xFFF2F3F7),
    surface = Color(0xFF0F0F12),
    onSurface = Color(0xFFF2F3F7),
    surfaceVariant = Color(0xFF27272C),
    onSurfaceVariant = Color(0xFFA3A3AD),
    surfaceContainerLowest = Color(0xFF0A0A0C),
    surfaceContainerLow = Color(0xFF131316),
    surfaceContainer = Color(0xFF17171B),
    surfaceContainerHigh = Color(0xFF1D1D21),
    surfaceContainerHighest = Color(0xFF26262B),
    surfaceBright = Color(0xFF2B2B30),
    surfaceDim = Color(0xFF0F0F12),
    outline = Color(0xFF63636C),
    outlineVariant = Color(0xFF25252A),
    inverseSurface = Color(0xFFF2F3F7),
    inverseOnSurface = Color(0xFF0F0F12),
    inversePrimary = Ink,
    error = Color(0xFFFF7A85),
    scrim = Color.Black,
)

/** Same look on true black for OLED screens. */
private val AmoledColors = DarkColors.copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF09090A),
    surfaceContainer = Color(0xFF0F0F11),
    surfaceContainerHigh = Color(0xFF161619),
    surfaceContainerHighest = Color(0xFF1F1F23),
    outlineVariant = Color(0xFF1B1B1F),
)

private val LightColors = lightColorScheme(
    primary = Ink,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4E4E9),
    onPrimaryContainer = Color(0xFF111114),
    secondary = Color(0xFF4C4C55),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE9E9F1),
    onSecondaryContainer = Color(0xFF12131A),
    tertiary = Color(0xFF6E6E78),
    onTertiary = Color.White,
    background = Color(0xFFF5F5F9),
    onBackground = Color(0xFF12131A),
    surface = Color(0xFFF5F5F9),
    onSurface = Color(0xFF12131A),
    surfaceVariant = Color(0xFFE3E4EC),
    onSurfaceVariant = Color(0xFF62626B),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFAFD),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFEEEEF4),
    surfaceContainerHighest = Color(0xFFE5E5EE),
    outline = Color(0xFFA6A6AF),
    outlineVariant = Color(0xFFE1E2EA),
    inverseSurface = Color(0xFF12131A),
    inverseOnSurface = Color.White,
    inversePrimary = Glow,
    error = Color(0xFFD23B4A),
)

@OptIn(ExperimentalTextApi::class)
private fun inter(w: Int) = Font(R.font.inter, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

private val Inter = FontFamily(inter(400), inter(500), inter(600), inter(700))

private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Inter, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

/** Bigger, readable type scale, all in Inter. */
private val AppTypography = Typography(
    displayLarge = style(40, 46, FontWeight.Bold),
    displayMedium = style(34, 40, FontWeight.Bold),
    displaySmall = style(30, 36, FontWeight.Bold),
    headlineLarge = style(30, 36, FontWeight.Bold),
    headlineMedium = style(26, 32, FontWeight.Bold),
    headlineSmall = style(24, 30, FontWeight.SemiBold),
    titleLarge = style(22, 28, FontWeight.SemiBold),
    titleMedium = style(16, 22, FontWeight.SemiBold),
    titleSmall = style(17, 22, FontWeight.SemiBold),
    bodyLarge = style(16, 24),
    bodyMedium = style(15, 22),
    bodySmall = style(13, 18),
    labelLarge = style(15, 20, FontWeight.Medium),
    labelMedium = style(13, 18, FontWeight.Medium),
    labelSmall = style(12, 16, FontWeight.Medium),
)

@Composable
fun AnymeXTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val colors = when (mode) {
        ThemeMode.Light -> LightColors
        ThemeMode.Dark -> AmoledColors
    }
    MaterialTheme(colorScheme = colors, typography = AppTypography, content = content)
}

fun ThemeMode.isDark(@Suppress("UNUSED_PARAMETER") systemDark: Boolean = false): Boolean = this == ThemeMode.Dark

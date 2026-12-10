package com.anymex.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import com.anymex.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.anymex.app.data.ThemeMode

private val Ink = Color(0xFF0B0B0B)
private val Mute = Color(0xFF8A8A8A)

/** Mono, light: white, black and greys only. Cover art is the only colour. */
private val LightColors = lightColorScheme(
    primary = Ink,
    onPrimary = Color.White,
    primaryContainer = Ink,
    onPrimaryContainer = Color.White,
    secondary = Ink,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0F0F0),
    onSecondaryContainer = Ink,
    tertiary = Ink,
    background = Color.White,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEDEDED),
    onSurfaceVariant = Color(0xFF6B6B6B),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF3F3F3),
    surfaceContainerHighest = Color(0xFFEBEBEB),
    outline = Color(0xFFB5B5B5),
    outlineVariant = Color(0xFFEDEDED),
    inverseSurface = Ink,
    inverseOnSurface = Color.White,
    inversePrimary = Color.White,
    error = Color(0xFFC62828),
)

/** Mono AMOLED: pure black, white text, grey details. Cover art is the only colour. */
private val AmoledColors = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    primaryContainer = Color.White,
    onPrimaryContainer = Color.Black,
    secondary = Color.White,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF161616),
    onSecondaryContainer = Color.White,
    tertiary = Color.White,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color.Black,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1E1E1E),
    onSurfaceVariant = Mute,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color.Black,
    surfaceContainer = Color.Black,
    surfaceContainerHigh = Color(0xFF121212),
    surfaceContainerHighest = Color(0xFF1A1A1A),
    surfaceBright = Color(0xFF1A1A1A),
    surfaceDim = Color.Black,
    outline = Color(0xFF4A4A4A),
    outlineVariant = Color(0xFF161616),
    inverseSurface = Color.White,
    inverseOnSurface = Color.Black,
    inversePrimary = Color.Black,
    error = Color(0xFFEF6B6B),
    scrim = Color.Black,
)

@OptIn(ExperimentalTextApi::class)
private fun inter(w: Int) = Font(R.font.inter, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

private val Inter = FontFamily(inter(400), inter(500), inter(600), inter(700))

private fun TextStyle.inter() = copy(fontFamily = Inter)

/** One type scale for the whole app, all in Inter. */
private val AppTypography = Typography().run {
    copy(
        headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold),
        titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
        titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
        bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
        bodySmall = TextStyle(fontSize = 14.sp, lineHeight = 19.sp),
        labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
        labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    )
}.run {
    Typography(
        displayLarge = displayLarge.inter(), displayMedium = displayMedium.inter(), displaySmall = displaySmall.inter(),
        headlineLarge = headlineLarge.inter(), headlineMedium = headlineMedium.inter(), headlineSmall = headlineSmall.inter(),
        titleLarge = titleLarge.inter(), titleMedium = titleMedium.inter(), titleSmall = titleSmall.inter(),
        bodyLarge = bodyLarge.inter(), bodyMedium = bodyMedium.inter(), bodySmall = bodySmall.inter(),
        labelLarge = labelLarge.inter(), labelMedium = labelMedium.inter(), labelSmall = labelSmall.inter(),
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

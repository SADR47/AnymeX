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

/** Quiet glass: tinted night base, one violet accent, cover art for the rest of the colour. */
private val Violet = Color(0xFF8B7CFF)
private val VioletDeep = Color(0xFF6A5AE0)

private val DarkColors = darkColorScheme(
    primary = Violet,
    onPrimary = Color(0xFF120F2E),
    primaryContainer = Color(0xFF2A2552),
    onPrimaryContainer = Color(0xFFDAD4FF),
    secondary = Color(0xFFC9CBD6),
    onSecondary = Color(0xFF0E1016),
    secondaryContainer = Color(0xFF232836),
    onSecondaryContainer = Color(0xFFF2F3F7),
    tertiary = Color(0xFFFF9B7A),
    onTertiary = Color(0xFF2E120A),
    background = Color(0xFF0E1016),
    onBackground = Color(0xFFF2F3F7),
    surface = Color(0xFF0E1016),
    onSurface = Color(0xFFF2F3F7),
    surfaceVariant = Color(0xFF262B38),
    onSurfaceVariant = Color(0xFF9EA3B6),
    surfaceContainerLowest = Color(0xFF0A0C11),
    surfaceContainerLow = Color(0xFF12141B),
    surfaceContainer = Color(0xFF161922),
    surfaceContainerHigh = Color(0xFF1C2029),
    surfaceContainerHighest = Color(0xFF252A36),
    surfaceBright = Color(0xFF2A2F3C),
    surfaceDim = Color(0xFF0E1016),
    outline = Color(0xFF5A6075),
    outlineVariant = Color(0xFF242837),
    inverseSurface = Color(0xFFF2F3F7),
    inverseOnSurface = Color(0xFF0E1016),
    inversePrimary = VioletDeep,
    error = Color(0xFFFF7A85),
    scrim = Color.Black,
)

/** Same look on true black for OLED screens. */
private val AmoledColors = DarkColors.copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF08090C),
    surfaceContainer = Color(0xFF0E1015),
    surfaceContainerHigh = Color(0xFF15171E),
    surfaceContainerHighest = Color(0xFF1E212A),
    outlineVariant = Color(0xFF1A1D27),
)

private val LightColors = lightColorScheme(
    primary = VioletDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7E3FF),
    onPrimaryContainer = Color(0xFF231B66),
    secondary = Color(0xFF4A4F61),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE9E9F1),
    onSecondaryContainer = Color(0xFF12131A),
    tertiary = Color(0xFFD9653F),
    onTertiary = Color.White,
    background = Color(0xFFF5F5F9),
    onBackground = Color(0xFF12131A),
    surface = Color(0xFFF5F5F9),
    onSurface = Color(0xFF12131A),
    surfaceVariant = Color(0xFFE3E4EC),
    onSurfaceVariant = Color(0xFF5E6375),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFAFD),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFEEEEF4),
    surfaceContainerHighest = Color(0xFFE5E5EE),
    outline = Color(0xFFA3A7B7),
    outlineVariant = Color(0xFFE1E2EA),
    inverseSurface = Color(0xFF12131A),
    inverseOnSurface = Color.White,
    inversePrimary = Violet,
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
        ThemeMode.Amoled -> AmoledColors
        ThemeMode.System -> if (isSystemInDarkTheme()) DarkColors else LightColors
    }
    MaterialTheme(colorScheme = colors, typography = AppTypography, content = content)
}

fun ThemeMode.isDark(systemDark: Boolean): Boolean = when (this) {
    ThemeMode.Light -> false
    ThemeMode.Amoled -> true
    ThemeMode.System -> systemDark
}

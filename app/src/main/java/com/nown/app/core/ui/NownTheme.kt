// Palette constants are design tokens named like Compose colors (NownPalette.Orange),
// not SCREAMING_SNAKE_CASE; callers and the native overlay use these names.
@file:Suppress("ktlint:standard:property-naming")

package com.nown.app.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Shared color constants for Compose and native accessibility-overlay UI. */
object NownPalette {
    const val Orange: Long = 0xFFAA543A
    const val WarmAmber: Long = 0xFF8E6248
    const val Background: Long = 0xFFF7F4ED
    const val Surface: Long = 0xFFFFFDF9
    const val SurfaceHigh: Long = 0xFFEFEAE0
    const val Border: Long = 0xFFE4DDD1
    const val Muted: Long = 0xFF706B63
    const val Success: Long = 0xFF345E52
    const val Ink: Long = 0xFF1F2925
    const val SuccessContainer: Long = 0xFFE3EDE4
    const val WarningContainer: Long = 0xFFF2E5D9
    const val WarningSurface: Long = 0xFFFFF3E0

    /** Translucent white chips that let the paper background show through (28 % / 58 %). */
    const val ChipContainer: Long = 0x47FFFFFF
    const val ChipSelectedContainer: Long = 0x94FFFFFF
}

// A quiet, tactile palette: warm paper, soft ink, clay and sage.
val NownOrange = Color(NownPalette.Orange)
val NownWarmAmber = Color(NownPalette.WarmAmber)
val NownBackground = Color(NownPalette.Background)
val NownSurface = Color(NownPalette.Surface)
val NownSurfaceHigh = Color(NownPalette.SurfaceHigh)
val NownBorder = Color(NownPalette.Border)
val NownMuted = Color(NownPalette.Muted)
val NownSuccess = Color(NownPalette.Success)
val NownInk = Color(NownPalette.Ink)
val NownSuccessContainer = Color(NownPalette.SuccessContainer)
val NownWarningContainer = Color(NownPalette.WarningContainer)
val NownWarningSurface = Color(NownPalette.WarningSurface)
val NownChipContainer = Color(NownPalette.ChipContainer)
val NownChipSelectedContainer = Color(NownPalette.ChipSelectedContainer)

// Set every role a Material component can use: an unset one falls back to Material's
// lilac default. NownThemeTest checks this.
private val NownLightColors = lightColorScheme(
    primary = NownOrange,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF2DFD6),
    onPrimaryContainer = NownInk,
    secondary = NownSuccess,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCEAE0),
    onSecondaryContainer = NownInk,
    tertiary = NownWarmAmber,
    onTertiary = Color.White,
    tertiaryContainer = NownWarningContainer,
    onTertiaryContainer = NownInk,
    background = NownBackground,
    onBackground = NownInk,
    surface = NownSurface,
    onSurface = NownInk,
    surfaceVariant = NownSurfaceHigh,
    onSurfaceVariant = NownMuted,
    // Dialogs, menus and sheets look like cards. Muted and orange text stays readable
    // (WCAG AA) on all of these, which it would not on NownSurfaceHigh.
    surfaceContainerLowest = NownSurface,
    surfaceContainerLow = NownSurface,
    surfaceContainer = NownSurface,
    surfaceContainerHigh = NownSurface,
    surfaceContainerHighest = NownBackground,
    surfaceBright = NownSurface,
    surfaceDim = NownSurfaceHigh,
    inverseSurface = NownInk,
    inverseOnSurface = NownBackground,
    inversePrimary = NownWarningContainer,
    outline = NownBorder,
    outlineVariant = NownBorder,
    error = Color(0xFFA54136),
    onError = Color.White,
    errorContainer = NownWarningContainer,
    onErrorContainer = NownInk,
)

private val NownTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 52.sp,
        lineHeight = 57.sp,
        fontWeight = FontWeight.Normal,
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 42.sp,
        lineHeight = 48.sp,
        fontWeight = FontWeight.Normal,
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 36.sp,
        lineHeight = 41.sp,
        fontWeight = FontWeight.Normal,
    ),
    headlineLarge = TextStyle(fontFamily = FontFamily.Serif, fontSize = 34.sp, lineHeight = 39.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontSize = 30.sp, lineHeight = 35.sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.Serif, fontSize = 27.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.Serif, fontSize = 25.sp, lineHeight = 30.sp),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun NownTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NownLightColors,
        typography = NownTypography,
        content = content,
    )
}

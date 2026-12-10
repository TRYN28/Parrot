package com.parrot.browser.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ParrotColors(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val surfaceHighest: Color,
    val primary: Color,
    val onPrimary: Color,
    val primarySoft: Color,
    val secondary: Color,
    val secondarySoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val textPrimary: Color,
    val textSecondary: Color
)

val ParrotLightColors = ParrotColors(
    isDark = false,
    bg = Color(0xFFF7F6F3),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFEDEBE7),
    surfaceHighest = Color(0xFFE2DFDA),
    primary = Color(0xFFC43E37),
    onPrimary = Color(0xFFFAF9F7),
    primarySoft = Color(0xFFF3E0DE),
    secondary = Color(0xFF4F6D7A),
    secondarySoft = Color(0xFFDDE6EA),
    danger = Color(0xFFB54A43),
    dangerSoft = Color(0xFFF4E1DF),
    warning = Color(0xFFB5843D),
    warningSoft = Color(0xFFF5EBD8),
    textPrimary = Color(0xFF232524),
    textSecondary = Color(0xFF616462)
)

val ParrotDarkColors = ParrotColors(
    isDark = true,
    bg = Color(0xFF171819),
    surface = Color(0xFF212325),
    surfaceMuted = Color(0xFF2A2D30),
    surfaceHighest = Color(0xFF34383B),
    primary = Color(0xFFD96B64),
    onPrimary = Color(0xFF1A1515),
    primarySoft = Color(0xFF3A2524),
    secondary = Color(0xFF7E9CA8),
    secondarySoft = Color(0xFF263338),
    danger = Color(0xFFD4746E),
    dangerSoft = Color(0xFF3B2423),
    warning = Color(0xFFC9A063),
    warningSoft = Color(0xFF383022),
    textPrimary = Color(0xFFE6E8E7),
    textSecondary = Color(0xFF9EA2A0)
)

val LocalParrotColors = staticCompositionLocalOf { ParrotLightColors }

@Composable
fun ParrotTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) ParrotDarkColors else ParrotLightColors
    CompositionLocalProvider(LocalParrotColors provides palette) {
        content()
    }
}

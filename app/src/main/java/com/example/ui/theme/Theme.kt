package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val KinoraLightColorScheme = lightColorScheme(
    primary = WarmCoral,
    onPrimary = Color.White,
    primaryContainer = SoftPeach,
    onPrimaryContainer = DeepNavy,
    secondary = DeepNavy,
    onSecondary = Color.White,
    secondaryContainer = WarmCream,
    onSecondaryContainer = DeepNavy,
    tertiary = SoftGreen,
    onTertiary = Color.White,
    tertiaryContainer = SoftGreenTint,
    onTertiaryContainer = Color(0xFF154530),
    background = SoftWhite,
    onBackground = DeepNavy,
    surface = CardWhite,
    onSurface = DeepNavy,
    surfaceVariant = WarmCream,
    onSurfaceVariant = DeepNavyMuted,
    outline = SubtleBorder,
    outlineVariant = Color(0xFFE0D9D0),
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

private val KinoraDarkColorScheme = darkColorScheme(
    primary = WarmCoralLight,
    onPrimary = Color(0xFF3E1306),
    primaryContainer = DarkPeachContainer,
    onPrimaryContainer = SoftPeach,
    secondary = Color(0xFF9FB4D6),
    onSecondary = DarkBackground,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkTextPrimary,
    tertiary = Color(0xFF6CD1A2),
    onTertiary = Color(0xFF0A3321),
    tertiaryContainer = DarkGreenContainer,
    onTertiaryContainer = SoftGreenTint,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder,
    outlineVariant = DarkBorder,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

val KinoraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun KinoraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) KinoraDarkColorScheme else KinoraLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = KinoraTypography,
        shapes = KinoraShapes,
        content = content
    )
}

object KinoraAdaptiveTints {
    @Composable
    fun peachContainer(): Color =
        if (MaterialTheme.colorScheme.background == DarkBackground) DarkPeachContainer else SoftPeach

    @Composable
    fun apricotContainer(): Color =
        if (MaterialTheme.colorScheme.background == DarkBackground) DarkApricotContainer else SoftApricotTint

    @Composable
    fun greenContainer(): Color =
        if (MaterialTheme.colorScheme.background == DarkBackground) DarkGreenContainer else SoftGreenTint

    @Composable
    fun lavenderContainer(): Color =
        if (MaterialTheme.colorScheme.background == DarkBackground) DarkLavenderContainer else SoftLavenderTint

    @Composable
    fun amberContainer(): Color =
        if (MaterialTheme.colorScheme.background == DarkBackground) DarkAmberContainer else SoftAmberTint

    @Composable
    fun roseContainer(): Color =
        if (MaterialTheme.colorScheme.background == DarkBackground) DarkRoseContainer else SoftRoseTint

    @Composable
    fun blushSearchContainer(): Color =
        if (MaterialTheme.colorScheme.background == DarkBackground) DarkBlushSearch else BlushSearchFill

    @Composable
    fun blushHighlightContainer(): Color =
        if (MaterialTheme.colorScheme.background == DarkBackground) DarkBlushHighlight else BlushRowHighlight
}

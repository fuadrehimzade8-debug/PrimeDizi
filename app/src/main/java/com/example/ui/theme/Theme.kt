package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class NightModeStyle(val key: String) {
    NAVY_CINEMA("navy_cinema"),
    AMOLED_BLACK("amoled_black"),
    LIGHT("light");

    companion object {
        fun fromKey(raw: String?): NightModeStyle =
            entries.firstOrNull { it.key == raw } ?: NAVY_CINEMA
    }
}

private val NavyCinemaColorScheme = darkColorScheme(
    primary = PrimeBlue,
    onPrimary = Color.White,
    primaryContainer = PrimeBlueContainer,
    onPrimaryContainer = PrimeTextPrimary,
    secondary = PrimeBlueBright,
    onSecondary = PrimeObsidian,
    secondaryContainer = PrimeNavyElevated,
    onSecondaryContainer = PrimeTextPrimary,
    tertiary = PrimeGold,
    onTertiary = PrimeObsidian,
    background = PrimeDeepNavy,
    onBackground = PrimeTextPrimary,
    surface = PrimeNavySurface,
    onSurface = PrimeTextPrimary,
    surfaceVariant = PrimeNavyCard,
    onSurfaceVariant = PrimeTextSecondary,
    surfaceContainerLowest = PrimeObsidian,
    surfaceContainerLow = PrimeDeepNavy,
    surfaceContainer = PrimeNavySurface,
    surfaceContainerHigh = PrimeNavyCard,
    surfaceContainerHighest = PrimeNavyElevated,
    outline = PrimeOutline,
    error = PrimeLiveRed,
    onError = Color.White
)

private val AmoledBlackColorScheme = NavyCinemaColorScheme.copy(
    background = Color.Black,
    surface = Color(0xFF060912),
    surfaceVariant = Color(0xFF0E1629),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF060912),
    surfaceContainer = Color(0xFF0A1020),
    surfaceContainerHigh = Color(0xFF101930),
    surfaceContainerHighest = Color(0xFF172442)
)

private val PrimeLightColorScheme = lightColorScheme(
    primary = PrimeBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD7E9FF),
    onPrimaryContainer = PrimeObsidian,
    secondary = PrimeBlueMuted,
    onSecondary = Color.White,
    secondaryContainer = LightElevated,
    onSecondaryContainer = LightTextPrimary,
    tertiary = PrimeGold,
    onTertiary = PrimeObsidian,
    background = LightSurface,
    onBackground = LightTextPrimary,
    surface = LightCard,
    onSurface = LightTextPrimary,
    surfaceVariant = LightElevated,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    error = PrimeLiveRed,
    onError = Color.White
)

private val PrimeShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PrimeDiziTheme(
    nightModeStyle: NightModeStyle = NightModeStyle.NAVY_CINEMA,
    content: @Composable () -> Unit
) {
    val colorScheme = when (nightModeStyle) {
        NightModeStyle.NAVY_CINEMA -> NavyCinemaColorScheme
        NightModeStyle.AMOLED_BLACK -> AmoledBlackColorScheme
        NightModeStyle.LIGHT -> PrimeLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = PrimeShapes,
        content = content
    )
}

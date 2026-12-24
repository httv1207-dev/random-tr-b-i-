package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class ExtendedColors(
    val spotlight: Color,
    val spotlightContainer: Color,
    val onSpotlightContainer: Color,
    val coralSpark: Color,
    val viewfinderBg: Color,
    val viewfinderSurface: Color,
    val viewfinderGlass: Color,
    val viewfinderScrim: Color,
    val passGreen: Color,
    val passGreenContainer: Color,
    val reviewAmber: Color,
    val reviewAmberContainer: Color,
    val absentSlate: Color,
    val absentSlateContainer: Color
)

private val LightExtendedColors = ExtendedColors(
    spotlight = MarigoldBright,
    spotlightContainer = MarigoldContainer,
    onSpotlightContainer = OnMarigoldContainer,
    coralSpark = CoralSpark,
    viewfinderBg = ViewfinderDark,
    viewfinderSurface = ViewfinderSurface,
    viewfinderGlass = ViewfinderGlass,
    viewfinderScrim = ViewfinderScrim,
    passGreen = PassGreen,
    passGreenContainer = PassGreenContainer,
    reviewAmber = ReviewAmber,
    reviewAmberContainer = ReviewAmberContainer,
    absentSlate = AbsentSlate,
    absentSlateContainer = AbsentSlateContainer
)

private val DarkExtendedColors = ExtendedColors(
    spotlight = MarigoldBright,
    spotlightContainer = Color(0xFF473000),
    onSpotlightContainer = Color(0xFFFFE4A3),
    coralSpark = CoralSpark,
    viewfinderBg = ViewfinderDark,
    viewfinderSurface = ViewfinderSurface,
    viewfinderGlass = ViewfinderGlass,
    viewfinderScrim = ViewfinderScrim,
    passGreen = Color(0xFF4ADE80),
    passGreenContainer = Color(0xFF0E3B20),
    reviewAmber = Color(0xFFFBBF24),
    reviewAmberContainer = Color(0xFF422C00),
    absentSlate = Color(0xFF94A3B8),
    absentSlateContainer = Color(0xFF1E293B)
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = ChalkEmerald,
    onPrimary = Color.White,
    primaryContainer = ChalkEmeraldContainer,
    onPrimaryContainer = OnChalkEmeraldContainer,
    secondary = MarigoldGold,
    onSecondary = Color(0xFF2E1A00),
    secondaryContainer = MarigoldContainer,
    onSecondaryContainer = OnMarigoldContainer,
    tertiary = CoralSpark,
    onTertiary = Color.White,
    tertiaryContainer = CoralContainer,
    onTertiaryContainer = OnCoralContainer,
    background = WarmIvory,
    onBackground = InkDark,
    surface = WarmPaper,
    onSurface = InkDark,
    surfaceVariant = WarmSand,
    onSurfaceVariant = InkMuted,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF52C7A4),
    onPrimary = Color(0xFF04291E),
    primaryContainer = Color(0xFF0E4F3D),
    onPrimaryContainer = Color(0xFFCFF3E6),
    secondary = MarigoldBright,
    onSecondary = Color(0xFF2E1A00),
    secondaryContainer = Color(0xFF503500),
    onSecondaryContainer = Color(0xFFFFE8AD),
    tertiary = Color(0xFFFF8BA7),
    onTertiary = Color(0xFF4B0418),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = Color(0xFF263832)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

object AppTheme {
    val extended: ExtendedColors
        @Composable get() = LocalExtendedColors.current
}

@Composable
fun TraBaiAiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

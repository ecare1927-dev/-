package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val GoldenChocolateColorScheme = lightColorScheme(
    primary = ChocolatePrimary,
    onPrimary = Color.White,
    primaryContainer = ChampagnePrimaryContainer,
    onPrimaryContainer = OnChampagnePrimaryContainer,
    secondary = BurnishedGoldSecondary,
    onSecondary = Color.White,
    secondaryContainer = HoneyGoldContainer,
    onSecondaryContainer = OnHoneyGoldContainer,
    tertiary = CaramelTertiary,
    onTertiary = Color.White,
    tertiaryContainer = CaramelContainer,
    onTertiaryContainer = OnCaramelContainer,
    background = IvoryGoldBackground,
    onBackground = EspressoOnSurface,
    surface = PearlCreamSurface,
    onSurface = EspressoOnSurface,
    surfaceVariant = WarmCreamContainer,
    onSurfaceVariant = CocoaOnSurfaceVariant,
    surfaceContainerLowest = PearlCreamSurface,
    surfaceContainerLow = WarmCreamLow,
    surfaceContainer = WarmCreamContainer,
    surfaceContainerHigh = WarmCreamHigh,
    surfaceContainerHighest = WarmCreamHighest,
    outline = SandGoldOutline,
    outlineVariant = ChampagneOutlineVariant,
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorRedContainer,
    onErrorContainer = Color(0xFF4F1810)
)

val CoralShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun CoralBeautyTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = GoldenChocolateColorScheme,
        typography = CoralTypography,
        shapes = CoralShapes,
        content = content
    )
}

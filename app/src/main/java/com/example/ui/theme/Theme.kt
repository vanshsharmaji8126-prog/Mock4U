package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val Mock4ULightColorScheme = lightColorScheme(
    primary = VioletDeep,
    onPrimary = BrandWhite,
    primaryContainer = BrandPanelSoft,
    onPrimaryContainer = VioletDeep,
    secondary = VioletBright,
    onSecondary = BrandWhite,
    secondaryContainer = BrandPanelSoft,
    onSecondaryContainer = VioletAccent,
    tertiary = StatusGreen,
    onTertiary = BrandWhite,
    tertiaryContainer = StatusGreenSoft,
    onTertiaryContainer = StatusGreen,
    background = BrandWhite,
    onBackground = BrandText,
    surface = BrandPanel,
    onSurface = BrandText,
    surfaceVariant = BrandPanelSoft,
    onSurfaceVariant = BrandMuted,
    surfaceContainerLowest = BrandWhite,
    surfaceContainerLow = BrandPanel,
    surfaceContainer = BrandPanel,
    surfaceContainerHigh = BrandPanelSoft,
    surfaceContainerHighest = BrandBorder,
    outline = BrandBorder,
    outlineVariant = BrandBorder,
    error = StatusRed,
    onError = BrandWhite,
    errorContainer = StatusRedSoft,
    onErrorContainer = StatusRed
)

val Mock4UShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun Mock4UTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = Mock4ULightColorScheme,
        typography = Mock4UTypography,
        shapes = Mock4UShapes,
        content = content
    )
}

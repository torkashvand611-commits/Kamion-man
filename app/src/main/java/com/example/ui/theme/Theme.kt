package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MyTruckLightColorScheme = lightColorScheme(
    primary = PrimaryOrange,
    onPrimary = TextPrimaryWhite,
    primaryContainer = BrandNavy,
    onPrimaryContainer = TextPrimaryWhite,
    secondary = BrandNavy,
    onSecondary = TextPrimaryWhite,
    secondaryContainer = LightSubCardSurface,
    onSecondaryContainer = LightTextPrimary,
    tertiary = PrimaryOrange,
    onTertiary = TextPrimaryWhite,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightCardSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSubCardSurface,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorderSubtle,
    outlineVariant = LightBorderSubtle.copy(alpha = 0.7f),
    error = StatusOverdueRed,
    onError = TextPrimaryWhite
)

private val MyTruckDarkColorScheme = darkColorScheme(
    primary = PrimaryOrange,
    onPrimary = TextPrimaryWhite,
    primaryContainer = CardNavy,
    onPrimaryContainer = TextPrimaryWhite,
    secondary = CardNavy,
    onSecondary = TextPrimaryWhite,
    secondaryContainer = CardDarkNavy,
    onSecondaryContainer = TextSecondaryGray,
    tertiary = PrimaryOrange,
    onTertiary = TextPrimaryWhite,
    background = BackgroundMatteBlack,
    onBackground = TextPrimaryWhite,
    surface = CardNavy,
    onSurface = TextPrimaryWhite,
    surfaceVariant = CardDarkNavy,
    onSurfaceVariant = TextSecondaryGray,
    outline = CardBorderSubtle,
    outlineVariant = CardBorderSubtle.copy(alpha = 0.6f),
    error = StatusOverdueRed,
    onError = TextPrimaryWhite
)

val MyTruckShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MyTruckTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) MyTruckDarkColorScheme else MyTruckLightColorScheme,
        typography = MyTruckTypography,
        shapes = MyTruckShapes,
        content = content
    )
}

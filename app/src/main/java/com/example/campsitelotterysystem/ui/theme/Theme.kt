package com.example.campsitelotterysystem.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * App theme matching the Figma storyboard: orange headers and buttons on a cream background.
 *
 * The storyboard only has a light look, so dark mode and Android 12 "dynamic colour" are off.
 * Dynamic colour was what made the app purple/blue on newer phones, because it replaces the
 * brand colours with colours from the phone's wallpaper.
 */
private val AppColorScheme = lightColorScheme(
    primary = BrandOrange,
    onPrimary = Color.White,
    primaryContainer = BrandOrangeLight,
    onPrimaryContainer = Charcoal,
    secondary = Charcoal,
    onSecondary = Color.White,
    secondaryContainer = BrandOrangeLight,
    onSecondaryContainer = Charcoal,
    tertiary = SuccessGreen,
    onTertiary = Color.White,
    background = CreamBackground,
    onBackground = Charcoal,
    surface = CardSurface,
    onSurface = Charcoal,
    surfaceVariant = FieldSurface,
    onSurfaceVariant = MutedText,
    surfaceContainer = CardSurface,
    surfaceContainerLow = CardSurface,
    surfaceContainerHigh = CardSurface,
    surfaceContainerHighest = FieldSurface,
    outline = CardBorder,
    outlineVariant = CardBorder,
    error = Color(0xFFD9534F),
    onError = Color.White
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun CampsiteLotterySystemTheme(
    // Both kept so existing callers still compile; they no longer change the colours.
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = false,
    @Suppress("UNUSED_PARAMETER") dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AppColorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}

package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = ShambaGreen600,
    onPrimary = Color.White,
    primaryContainer = ShambaGreen900,
    onPrimaryContainer = ShambaGreen100,
    secondary = HarvestGold,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF78350F),
    onSecondaryContainer = HarvestGoldLight,
    background = ShambaCanvasDark,
    onBackground = Color(0xFFE6ECE8),
    surface = ShambaSurfaceDark,
    onSurface = Color(0xFFE6ECE8),
    surfaceVariant = ShambaSurfaceVariantDark,
    onSurfaceVariant = Color(0xFFA7B5AD),
    error = StatusError
)

private val LightColorScheme = lightColorScheme(
    primary = ShambaGreen800,
    onPrimary = Color.White,
    primaryContainer = ShambaGreen100,
    onPrimaryContainer = ShambaGreen900,
    secondary = HarvestGold,
    onSecondary = Color.White,
    secondaryContainer = HarvestGoldLight,
    onSecondaryContainer = Color(0xFF78350F),
    background = ShambaCanvasLight,
    onBackground = Color(0xFF1A221D),
    surface = ShambaSurfaceLight,
    onSurface = Color(0xFF1A221D),
    surfaceVariant = ShambaSurfaceVariantLight,
    onSurfaceVariant = Color(0xFF536159),
    error = StatusError
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

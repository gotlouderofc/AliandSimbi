package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = MossGreen,
    secondary = ClassicSage,
    tertiary = Color(0xFF333129),
    background = DeepCharcoalOak,
    surface = Color(0xFF2A2822),
    onBackground = Color(0xFFEBE6DD),
    onSurface = Color(0xFFEBE6DD),
    surfaceVariant = Color(0xFF23221C),
    onSurfaceVariant = MossGreen,
    outline = Color(0xFF3F3D35)
)

private val LightColorScheme = lightColorScheme(
    primary = ClassicSage,
    secondary = MossGreen,
    tertiary = FlaxenSandToolbar,
    background = OrganicCream,
    surface = Color.White,
    onBackground = DeepCharcoalOak,
    onSurface = DeepCharcoalOak,
    surfaceVariant = OrganicSand,
    onSurfaceVariant = ClassicSage,
    outline = EarthLinen
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = false, // Use Light Mode (sandstone warm cream) by default for Natural Tones
    dynamicColor: Boolean = false, // Keep our intentional Natural Tones color branding intact
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

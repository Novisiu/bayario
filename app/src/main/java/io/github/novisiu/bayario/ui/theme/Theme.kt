package io.github.novisiu.bayario.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

private val LightScheme = lightColorScheme(
    primary = LightPalette.Water,
    onPrimary = Color.White,
    primaryContainer = LightPalette.WaterContainer,
    onPrimaryContainer = LightPalette.OnWaterContainer,
    inversePrimary = DarkPalette.Water,
    secondary = Color(0xFF40607D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4E9ED),
    onSecondaryContainer = LightPalette.Text,
    background = LightPalette.Background,
    onBackground = LightPalette.Text,
    surface = LightPalette.Surface,
    onSurface = LightPalette.Text,
    surfaceVariant = LightPalette.Container,
    onSurfaceVariant = LightPalette.TextSecondary,
    surfaceTint = LightPalette.Water,
    inverseSurface = Color(0xFF1F2A34),
    inverseOnSurface = DarkPalette.Text,
    outline = LightPalette.Outline,
    outlineVariant = LightPalette.Border,
    error = Color(0xFFB3261E),
    onError = Color.White,
    surfaceBright = LightPalette.Surface,
    surfaceDim = Color(0xFFDCE3EA),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F9FB),
    surfaceContainer = Color(0xFFEEF2F6),
    surfaceContainerHigh = Color(0xFFE8EDF2),
    surfaceContainerHighest = Color(0xFFE1E7ED),
)

private val DarkScheme = darkColorScheme(
    primary = DarkPalette.Water,
    onPrimary = Color(0xFF00344A),
    primaryContainer = DarkPalette.WaterContainer,
    onPrimaryContainer = DarkPalette.OnWaterContainer,
    inversePrimary = LightPalette.Water,
    secondary = Color(0xFFA3BEDA),
    onSecondary = Color(0xFF14202B),
    secondaryContainer = Color(0xFF303A45),
    onSecondaryContainer = DarkPalette.Text,
    background = DarkPalette.Background,
    onBackground = DarkPalette.Text,
    surface = DarkPalette.Surface,
    onSurface = DarkPalette.Text,
    surfaceVariant = DarkPalette.Container,
    onSurfaceVariant = DarkPalette.TextSecondary,
    surfaceTint = DarkPalette.Water,
    inverseSurface = DarkPalette.Text,
    inverseOnSurface = Color(0xFF1F2A34),
    outline = DarkPalette.Outline,
    outlineVariant = DarkPalette.Border,
    error = Color(0xFFFF8A80),
    onError = Color(0xFF14202B),
    surfaceBright = Color(0xFF2A3440),
    surfaceDim = DarkPalette.Background,
    surfaceContainerLowest = Color(0xFF0A0D11),
    surfaceContainerLow = Color(0xFF141A20),
    surfaceContainer = Color(0xFF1A2129),
    surfaceContainerHigh = DarkPalette.Container,
    surfaceContainerHighest = Color(0xFF2A3440),
)

/**
 * Bayario theme: "Noche de riego" in light and dark. Follows the system by default.
 * No dynamic colour on purpose: the group and status colours must keep their contrast.
 */
@Composable
fun BayarioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalBayarioColors provides if (darkTheme) DarkBayarioColors else LightBayarioColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkScheme else LightScheme,
            typography = BayarioTypography,
            content = content,
        )
    }
}

/** Access point for the extra colours: `BayarioTheme.colors.accent("h44")`. */
object BayarioTheme {
    val colors: BayarioColors
        @Composable
        @ReadOnlyComposable
        get() = LocalBayarioColors.current
}

package it.example.navigator.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = DeepNight,
    primaryContainer = NightSurfaceHigh,
    onPrimaryContainer = ElectricCyan,
    secondary = ElectricCyan,
    onSecondary = DeepNight,
    secondaryContainer = NightSurfaceHigh,
    onSecondaryContainer = ElectricCyan,
    tertiary = NeonMagenta,
    onTertiary = PureWhite,
    error = NeonMagenta,
    onError = PureWhite,
    background = DeepNight,
    onBackground = IceWhite,
    surface = NightSurface,
    onSurface = IceWhite,
    surfaceVariant = NightSurfaceHigh,
    onSurfaceVariant = MutedText,
    outline = NightOutline,
    outlineVariant = NightOutline,
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF00727A),
    tertiary = NeonMagenta,
)

/**
 * La modalità scura è quella principale. La chiara è alternativa e va scelta
 * esplicitamente (in futuro dalle impostazioni, via DataStore).
 */
@Composable
fun NavigoTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}

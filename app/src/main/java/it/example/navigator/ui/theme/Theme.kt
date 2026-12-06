package it.example.navigator.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColors = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = White,
    secondary = Cyan,
    onSecondary = DeepBlack,
    tertiary = Violet,
    onTertiary = White,
    background = DeepBlack,
    onBackground = White,
    surface = Anthracite,
    onSurface = White,
    surfaceVariant = AnthraciteHigh,
    onSurfaceVariant = MutedText,
)

private val LightColors = lightColorScheme(
    primary = ElectricBlue,
    secondary = Cyan,
    tertiary = Violet,
)

/**
 * La modalità scura è quella principale. La chiara è alternativa e va scelta
 * esplicitamente (in futuro dalle impostazioni, via DataStore).
 */
@Composable
fun NavigatorTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}

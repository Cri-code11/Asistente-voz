package cl.yiyo0o.appmicasa.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val EsquemaPanel = darkColorScheme(
    primary = Color(0xFF7CC4FF),
    onPrimary = Color(0xFF00324F),
    primaryContainer = Color(0xFF1E3A5F),
    onPrimaryContainer = Color(0xFFD0E6FF),
    secondary = Color(0xFFFFB86B),
    background = Color(0xFF101418),
    onBackground = Color(0xFFE2E6EB),
    surface = Color(0xFF181D22),
    onSurface = Color(0xFFE2E6EB),
    surfaceVariant = Color(0xFF242A31),
    onSurfaceVariant = Color(0xFFB8C0C9),
    error = Color(0xFFFFB4AB),
)

/** Tema oscuro fijo: la app queda encendida como panel de control. */
@Composable
fun AppMiCasaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EsquemaPanel,
        typography = Typography,
        content = content,
    )
}

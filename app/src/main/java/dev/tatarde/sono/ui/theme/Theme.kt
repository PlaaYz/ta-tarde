package dev.tatarde.sono.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Night = Color(0xFF0E1020)
val Surface1 = Color(0xFF171A30)
val Surface2 = Color(0xFF20243F)
val Lilac = Color(0xFFB7AFFF)
val Moon = Color(0xFFE8E4FF)
val Muted = Color(0xFF9A9CB8)
val Good = Color(0xFF8FD6B4)
val Bad = Color(0xFFF2A0A0)

private val scheme = darkColorScheme(
    primary = Lilac,
    onPrimary = Night,
    secondary = Good,
    background = Night,
    onBackground = Moon,
    surface = Surface1,
    onSurface = Moon,
    surfaceVariant = Surface2,
    onSurfaceVariant = Muted,
    surfaceContainer = Surface1,
    surfaceContainerHigh = Surface2,
    surfaceContainerHighest = Surface2,
    outline = Color(0xFF3A3E62),
    error = Bad,
)

@Composable
fun SonoTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = scheme, content = content)

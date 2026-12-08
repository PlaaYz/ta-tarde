package dev.tatarde.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Night = Color(0xFF0E1020)
val Surface1 = Color(0xFF171A30)
val Surface2 = Color(0xFF20243F)
val Muted = Color(0xFF9A9CB8)
val Good = Color(0xFF8FD6B4)
val Bad = Color(0xFFF2A0A0)
val Warm = Color(0xFFFFC27A)

/** Shared dark theme; each app passes its own accent. */
@Composable
fun AppTheme(accent: Color, content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = accent,
        onPrimary = Night,
        secondary = Good,
        background = Night,
        onBackground = Color(0xFFEDEBFA),
        surface = Surface1,
        onSurface = Color(0xFFEDEBFA),
        surfaceVariant = Surface2,
        onSurfaceVariant = Muted,
        surfaceContainer = Surface1,
        surfaceContainerHigh = Surface2,
        surfaceContainerHighest = Surface2,
        outline = Color(0xFF3A3E62),
        error = Bad,
    ),
    content = content,
)

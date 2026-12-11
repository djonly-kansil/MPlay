package com.mplay.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Accent = Color(0xFFFFD600)
val AccentDark = Color(0xFFC7A500)
val SurfaceDark = Color(0xFF121212)
val SurfaceVariant = Color(0xFF1E1E1E)
val OnSurface = Color(0xFFE0E0E0)
val OnSurfaceVariant = Color(0xFFB0B0B0)

private val DarkColorScheme = darkColorScheme(
    primary = Accent,
    onPrimary = Color.Black,
    secondary = Accent,
    onSecondary = Color.Black,
    background = Color.Black,
    onBackground = OnSurface,
    surface = SurfaceDark,
    onSurface = OnSurface,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = OnSurfaceVariant,
    primaryContainer = AccentDark,
    onPrimaryContainer = Color.Black
)

@Composable
fun MplayTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        content = content
    )
}

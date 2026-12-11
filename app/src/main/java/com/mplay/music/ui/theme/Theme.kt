package com.mplay.music.ui.theme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val MplayColors = darkColorScheme(
    primary = Color(0xFFB7F397), onPrimary = Color(0xFF183800),
    background = Color(0xFF090B09), surface = Color(0xFF141714),
    surfaceVariant = Color(0xFF242A23), onSurface = Color(0xFFF1F3EE),
    onBackground = Color(0xFFF1F3EE)
)
@Composable fun MplayTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = MplayColors, content = content)
}

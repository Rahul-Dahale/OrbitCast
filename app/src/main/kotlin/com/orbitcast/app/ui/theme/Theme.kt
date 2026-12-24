package com.orbitcast.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object OrbitColors {
    val Obsidian = Color(0xFF0F1117)
    val Surface = Color(0xFF1A1D27)

    /** Translucent card colour so the orbit backdrop shows faintly through (glass effect). */
    val Glass = Color(0xD11A1D27)
    val Indigo = Color(0xFF6C5CE7)
    val Cyan = Color(0xFF00CEC9)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextMuted = Color(0xFF9AA0B4)
}

private val OrbitScheme = darkColorScheme(
    primary = OrbitColors.Indigo,
    onPrimary = Color.White,
    secondary = OrbitColors.Cyan,
    onSecondary = OrbitColors.Obsidian,
    background = OrbitColors.Obsidian,
    onBackground = OrbitColors.TextPrimary,
    surface = OrbitColors.Surface,
    onSurface = OrbitColors.TextPrimary,
    surfaceVariant = OrbitColors.Surface,
    onSurfaceVariant = OrbitColors.TextMuted,
)

private val OrbitShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun OrbitCastTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = OrbitScheme, shapes = OrbitShapes, content = content)
}

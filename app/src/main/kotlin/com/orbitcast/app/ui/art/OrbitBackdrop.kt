package com.orbitcast.app.ui.art

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.orbitcast.app.ui.theme.OrbitColors
import com.orbitcast.app.ui.theme.OrbitTheme
import kotlin.math.floor

private data class Star(val x: Float, val y: Float, val r: Float, val alpha: Float)

private fun frac(v: Float) = v - floor(v)

/**
 * App-wide background: two soft colour glows and one large orbit ring, with a few stars at night.
 * Deliberately still, so the animated art and the blurred navigation bar stand out.
 */
@Composable
fun OrbitBackdrop(modifier: Modifier = Modifier) {
    val colors = OrbitTheme.colors
    val stars = remember {
        List(44) { i ->
            Star(frac(i * 0.6180339f), frac(i * 0.7548776f + 0.13f), 0.5f + (i % 3) * 0.4f, 0.08f + (i % 4) * 0.05f)
        }
    }

    Canvas(
        modifier.background(
            Brush.verticalGradient(listOf(colors.background, colors.backgroundMid, colors.background)),
        ),
    ) {
        val w = size.width
        val h = size.height
        val unit = size.minDimension
        val strength = if (colors.isDark) 1f else 0.75f

        fun glow(color: Color, alpha: Float, center: Offset, radius: Float) = drawCircle(
            Brush.radialGradient(listOf(color.copy(alpha = alpha * strength), Color.Transparent), center, radius),
            radius, center,
        )
        glow(OrbitColors.Indigo, 0.30f, Offset(w * 0.95f, h * 0.04f), unit)
        glow(OrbitColors.Cyan, 0.18f, Offset(0f, h * 0.92f), unit * 0.9f)

        if (colors.isDark) {
            stars.forEach { s -> drawCircle(Color.White.copy(alpha = s.alpha), s.r.dp.toPx(), Offset(s.x * w, s.y * h)) }
        }

        val c = Offset(w * 0.85f, h * 0.16f)
        rotate(-28f, c) {
            drawOval(
                colors.accent.copy(alpha = 0.12f), Offset(c.x - unit * 0.7f, c.y - unit * 0.27f),
                Size(unit * 1.4f, unit * 0.54f), style = Stroke(1.dp.toPx()),
            )
        }
    }
}

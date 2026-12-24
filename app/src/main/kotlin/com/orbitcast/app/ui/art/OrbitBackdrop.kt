package com.orbitcast.app.ui.art

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.orbitcast.app.ui.theme.OrbitColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

private data class Star(val x: Float, val y: Float, val r: Float, val alpha: Float)

private fun frac(v: Float) = v - floor(v)

/**
 * Subtle app-wide background: deep gradient, two soft colour glows, faint tilted orbit rings
 * with slow-moving dots, and a sprinkle of stars. Draws behind every phone and TV screen.
 */
@Composable
fun OrbitBackdrop(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "backdrop")
    val phase = transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(240_000, easing = LinearEasing)),
        label = "phase",
    )
    val stars = remember {
        List(56) { i ->
            Star(
                x = frac(i * 0.6180339f),
                y = frac(i * 0.7548776f + 0.13f),
                r = 0.6f + (i % 3) * 0.5f,
                alpha = 0.06f + (i % 4) * 0.035f,
            )
        }
    }

    Canvas(
        modifier.background(
            Brush.verticalGradient(listOf(OrbitColors.Obsidian, Color(0xFF12152A), OrbitColors.Obsidian)),
        ),
    ) {
        val w = size.width
        val h = size.height
        val unit = size.minDimension

        // Soft glows
        drawCircle(
            Brush.radialGradient(
                listOf(OrbitColors.Indigo.copy(alpha = 0.24f), Color.Transparent),
                center = Offset(w * 0.92f, h * 0.06f), radius = unit * 0.9f,
            ),
            radius = unit * 0.9f, center = Offset(w * 0.92f, h * 0.06f),
        )
        drawCircle(
            Brush.radialGradient(
                listOf(OrbitColors.Cyan.copy(alpha = 0.12f), Color.Transparent),
                center = Offset(w * 0.05f, h * 0.95f), radius = unit * 0.8f,
            ),
            radius = unit * 0.8f, center = Offset(w * 0.05f, h * 0.95f),
        )

        // Stars
        stars.forEach { s ->
            drawCircle(Color.White.copy(alpha = s.alpha), s.r.dp.toPx(), Offset(s.x * w, s.y * h))
        }

        // Two orbit systems
        orbitSystem(Offset(w * 0.82f, h * 0.2f), unit * 0.55f, unit * 0.2f, -30f, phase.value, 1f)
        orbitSystem(Offset(w * 0.12f, h * 0.82f), unit * 0.42f, unit * 0.15f, 25f, phase.value, -1.4f)
    }
}

private fun DrawScope.orbitSystem(
    center: Offset, rx: Float, ry: Float, tilt: Float, phase: Float, speed: Float,
) {
    rotate(tilt, pivot = center) {
        for (k in 0..2) {
            val scale = 1f - k * 0.28f
            drawOval(
                Color.White.copy(alpha = 0.055f - k * 0.012f),
                topLeft = Offset(center.x - rx * scale, center.y - ry * scale),
                size = Size(rx * 2 * scale, ry * 2 * scale),
                style = Stroke(1.2.dp.toPx()),
            )
        }
        val angle = (phase * speed * 6f) * (PI.toFloat() / 180f)
        drawCircle(
            OrbitColors.Cyan.copy(alpha = 0.55f), 3.dp.toPx(),
            Offset(center.x + rx * cos(angle), center.y + ry * sin(angle)),
        )
        val angle2 = angle * 0.6f + 2.1f
        drawCircle(
            OrbitColors.Indigo.copy(alpha = 0.7f), 2.5.dp.toPx(),
            Offset(center.x + rx * 0.72f * cos(angle2), center.y + ry * 0.72f * sin(angle2)),
        )
    }
}

package com.orbitcast.app.ui.art

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import com.orbitcast.app.ui.theme.OrbitColors
import com.orbitcast.app.ui.theme.OrbitTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** A value that runs 0 to 1 forever. Read it inside a draw block so only drawing is repeated. */
@Composable
private fun loop(millis: Int): State<Float> =
    rememberInfiniteTransition(label = "loop").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(millis, easing = LinearEasing)),
        label = "t",
    )

private const val TAU = (2 * PI).toFloat()

/** Draws on a 100 x 100 grid, scaled and centred in the canvas. */
private fun DrawScope.grid100(block: DrawScope.() -> Unit) {
    val s = size.minDimension / 100f
    translate((size.width - 100f * s) / 2, (size.height - 100f * s) / 2) {
        scale(s, s, pivot = Offset.Zero, block = block)
    }
}

private fun planetBrush(c: Offset, r: Float) =
    Brush.linearGradient(
        listOf(OrbitColors.Violet, Color(0xFF5A45E0)),
        start = Offset(c.x - r, c.y - r), end = Offset(c.x + r, c.y + r),
    )

private fun DrawScope.playMark(c: Offset, r: Float) {
    val path = Path().apply {
        moveTo(c.x - r * 0.28f, c.y - r * 0.45f)
        lineTo(c.x + r * 0.48f, c.y)
        lineTo(c.x - r * 0.28f, c.y + r * 0.45f)
        close()
    }
    drawPath(path, Color.White)
    drawPath(path, Color.White, style = Stroke(r * 0.14f, join = StrokeJoin.Round))
}

/** Home hero: the Host as a planet, with nearby devices in orbit around it. */
@Composable
fun OrbitHero(modifier: Modifier = Modifier) {
    val t = loop(18_000)
    val colors = OrbitTheme.colors
    val ring = colors.accent.copy(alpha = if (colors.isDark) 0.28f else 0.22f)
    val deviceFill = colors.surface
    val deviceLine = colors.accent
    val signal = colors.signal

    Canvas(modifier) {
        val c = center
        val unit = minOf(size.width / 2f, size.height * 0.82f)
        val phase = t.value

        // Pulses leaving the Host
        for (i in 0..1) {
            val p = (phase * 6f + i * 0.5f) % 1f
            drawCircle(signal.copy(alpha = (1f - p) * 0.35f), unit * (0.24f + p * 0.62f), c, style = Stroke(1.5.dp.toPx()))
        }

        rotate(-14f, c) {
            val orbits = listOf(0.56f to 0.27f, 0.94f to 0.46f)
            orbits.forEach { (rx, ry) ->
                drawOval(
                    ring, Offset(c.x - unit * rx, c.y - unit * ry), Size(unit * rx * 2, unit * ry * 2),
                    style = Stroke(1.2.dp.toPx()),
                )
            }
        }

        val r = unit * 0.23f
        drawCircle(OrbitColors.Indigo.copy(alpha = 0.18f), r * 1.45f, c)
        drawCircle(planetBrush(c, r), r, c)
        playMark(c, r * 0.8f)

        fun onOrbit(rx: Float, ry: Float, angle: Float): Offset {
            val x = unit * rx * cos(angle)
            val y = unit * ry * sin(angle)
            val tilt = -14f * PI.toFloat() / 180f
            return Offset(c.x + x * cos(tilt) - y * sin(tilt), c.y + x * sin(tilt) + y * cos(tilt))
        }

        fun device(at: Offset, w: Float, h: Float) {
            val topLeft = Offset(at.x - w / 2, at.y - h / 2)
            drawRoundRect(deviceFill, topLeft, Size(w, h), CornerRadius(5.dp.toPx()))
            drawRoundRect(deviceLine, topLeft, Size(w, h), CornerRadius(5.dp.toPx()), style = Stroke(1.8.dp.toPx()))
            drawCircle(signal, 2.5.dp.toPx(), at)
        }

        device(onOrbit(0.94f, 0.46f, phase * TAU + 0.35f), 22.dp.toPx(), 36.dp.toPx()) // phone
        device(onOrbit(0.94f, 0.46f, phase * TAU + 3.6f), 40.dp.toPx(), 27.dp.toPx()) // TV
        drawCircle(signal, 5.dp.toPx(), onOrbit(0.56f, 0.27f, -phase * TAU * 2 + 2.2f))
        drawCircle(OrbitColors.Violet, 3.5.dp.toPx(), onOrbit(0.56f, 0.27f, -phase * TAU * 2 + 5.1f))
    }
}

/** Host art: a ringed planet sending out waves. */
@Composable
fun HostArt(modifier: Modifier = Modifier) {
    val t = loop(2_400)
    Canvas(modifier) {
        grid100 {
            val c = Offset(50f, 50f)
            for (i in 0..2) {
                val p = (t.value + i / 3f) % 1f
                val r = 20f + p * 28f
                for (start in listOf(-40f, 140f)) {
                    drawArc(
                        Color.White.copy(alpha = (1f - p) * 0.9f), start, 80f, useCenter = false,
                        topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2, r * 2),
                        style = Stroke(3.5f, cap = StrokeCap.Round),
                    )
                }
            }
            drawCircle(Color.White, 16f, c)
            rotate(-24f, c) {
                drawOval(OrbitColors.Cyan, Offset(24f, 41f), Size(52f, 18f), style = Stroke(3f))
            }
            drawCircle(OrbitColors.Indigo, 5f, c)
        }
    }
}

/** Client art: a satellite bobbing as the Host's signal reaches it. */
@Composable
fun ClientArt(modifier: Modifier = Modifier) {
    val t = loop(2_400)
    val colors = OrbitTheme.colors
    val body = colors.accent
    val signal = colors.signal
    Canvas(modifier) {
        grid100 {
            val bob = sin(t.value * TAU) * 2.5f
            translate(8f, -6f + bob) {
                val c = Offset(50f, 46f)
                rotate(45f, c) {
                    drawLine(body, Offset(20f, 46f), Offset(80f, 46f), 3f)
                    for (x in listOf(14f, 66f)) {
                        drawRoundRect(body, Offset(x, 37f), Size(20f, 18f), CornerRadius(4f))
                        drawLine(Color.White.copy(alpha = 0.6f), Offset(x + 10f, 39f), Offset(x + 10f, 53f), 1.5f)
                    }
                    drawRoundRect(OrbitColors.Indigo, Offset(38f, 34f), Size(24f, 24f), CornerRadius(7f))
                    drawCircle(Color.White, 5f, c)
                }
            }
            for (i in 0..2) {
                val p = (t.value + i / 3f) % 1f
                val r = 8f + (1f - p) * 24f // waves travel inward: this device is receiving
                drawArc(
                    signal.copy(alpha = p), 90f, 90f, useCenter = false,
                    topLeft = Offset(30f - r, 70f - r), size = Size(r * 2, r * 2),
                    style = Stroke(3.5f, cap = StrokeCap.Round),
                )
            }
        }
    }
}

/** Animated radar shown while searching for a Host. */
@Composable
fun RadarScan(modifier: Modifier = Modifier) {
    val t = loop(2_800)
    val colors = OrbitTheme.colors
    val ring = colors.accent.copy(alpha = 0.25f)
    val signal = colors.signal
    Canvas(modifier) {
        val c = center
        val r = size.minDimension / 2
        for (i in 1..3) drawCircle(ring, r * i / 3, c, style = Stroke(1.5.dp.toPx()))
        val pulse = t.value
        drawCircle(signal.copy(alpha = (1f - pulse) * 0.6f), r * pulse, c, style = Stroke(2.dp.toPx()))
        rotate(t.value * 360f, c) {
            drawCircle(
                Brush.sweepGradient(
                    0f to Color.Transparent, 0.75f to Color.Transparent, 1f to signal.copy(alpha = 0.45f),
                    center = c,
                ),
                r, c,
            )
            drawLine(signal, c, Offset(c.x + r, c.y), 2.dp.toPx(), StrokeCap.Round)
        }
        drawCircle(planetBrush(c, r * 0.17f), r * 0.17f, c)
        playMark(c, r * 0.13f)
    }
}

/** Shown when a list has nothing in it: an empty orbit. */
@Composable
fun EmptyArt(modifier: Modifier = Modifier) {
    val t = loop(9_000)
    val colors = OrbitTheme.colors
    val ring = colors.accent.copy(alpha = 0.45f)
    val signal = colors.signal
    Canvas(modifier) {
        grid100 {
            val c = Offset(50f, 50f)
            drawOval(ring, Offset(8f, 33f), Size(84f, 34f), style = Stroke(2f))
            drawCircle(ring.copy(alpha = 0.18f), 17f, c)
            drawCircle(ring, 17f, c, style = Stroke(2f))
            val a = t.value * TAU
            drawCircle(signal, 4.5f, Offset(50f + 42f * cos(a), 50f + 17f * sin(a)))
        }
    }
}

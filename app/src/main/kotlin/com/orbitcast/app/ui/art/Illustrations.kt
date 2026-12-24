package com.orbitcast.app.ui.art

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.orbitcast.app.ui.theme.OrbitColors

/** Animated radar shown while searching for a Host. */
@Composable
fun RadarScan(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "radar")
    val angle by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "sweep",
    )
    val pulse by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearOutSlowInEasing), RepeatMode.Restart),
        label = "pulse",
    )
    Canvas(modifier) {
        val c = center
        val r = size.minDimension / 2
        for (i in 1..3) {
            drawCircle(OrbitColors.Indigo.copy(alpha = 0.3f), r * i / 3, c, style = Stroke(2.dp.toPx()))
        }
        drawCircle(OrbitColors.Cyan.copy(alpha = (1f - pulse) * 0.5f), r * pulse, c, style = Stroke(3.dp.toPx()))
        rotate(angle, c) {
            drawArc(
                brush = Brush.sweepGradient(
                    0f to Color.Transparent,
                    0.83f to Color.Transparent,
                    1f to OrbitColors.Cyan.copy(alpha = 0.6f),
                    center = c,
                ),
                startAngle = -60f, sweepAngle = 60f, useCenter = true,
                topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2, r * 2),
            )
        }
        drawCircle(OrbitColors.Cyan, 6.dp.toPx(), c)
    }
}

/** Host card art: a device broadcasting. */
@Composable
fun HostArt(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val bodyW = w * 0.26f
        val bodyH = h * 0.72f
        val left = w * 0.2f
        val top = (h - bodyH) / 2
        drawRoundRect(OrbitColors.Indigo, Offset(left, top), Size(bodyW, bodyH), CornerRadius(14.dp.toPx()))
        drawRoundRect(
            OrbitColors.Obsidian, Offset(left + bodyW * 0.12f, top + bodyH * 0.1f),
            Size(bodyW * 0.76f, bodyH * 0.7f), CornerRadius(8.dp.toPx()),
        )
        drawCircle(OrbitColors.Cyan, bodyW * 0.09f, Offset(left + bodyW / 2, top + bodyH * 0.9f))
        val origin = Offset(left + bodyW, h / 2)
        for (i in 1..3) {
            val r = w * 0.12f * i
            drawArc(
                OrbitColors.Cyan.copy(alpha = 1f - i * 0.25f),
                startAngle = -45f, sweepAngle = 90f, useCenter = false,
                topLeft = Offset(origin.x - r, origin.y - r), size = Size(r * 2, r * 2),
                style = Stroke(4.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }
}

/** Client card art: a screen with a play button and a download arrow. */
@Composable
fun ClientArt(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.5f
        val sh = h * 0.6f
        val left = (w - sw) / 2
        val top = h * 0.1f
        drawRoundRect(OrbitColors.Indigo, Offset(left, top), Size(sw, sh), CornerRadius(14.dp.toPx()))
        val play = Path().apply {
            moveTo(left + sw * 0.42f, top + sh * 0.3f)
            lineTo(left + sw * 0.42f, top + sh * 0.7f)
            lineTo(left + sw * 0.68f, top + sh * 0.5f)
            close()
        }
        drawPath(play, Color.White.copy(alpha = 0.9f))
        val ax = w / 2
        val ay = top + sh + h * 0.08f
        val stroke = Stroke(4.dp.toPx(), cap = StrokeCap.Round)
        drawLine(OrbitColors.Cyan, Offset(ax, ay), Offset(ax, ay + h * 0.14f), 4.dp.toPx(), StrokeCap.Round)
        val head = Path().apply {
            moveTo(ax - w * 0.05f, ay + h * 0.09f)
            lineTo(ax, ay + h * 0.15f)
            lineTo(ax + w * 0.05f, ay + h * 0.09f)
        }
        drawPath(head, OrbitColors.Cyan, style = stroke)
    }
}

/** Shown when a list has nothing in it. */
@Composable
fun EmptyArt(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
        val folder = Path().apply {
            moveTo(w * 0.15f, h * 0.35f)
            lineTo(w * 0.15f, h * 0.8f)
            lineTo(w * 0.85f, h * 0.8f)
            lineTo(w * 0.85f, h * 0.4f)
            lineTo(w * 0.5f, h * 0.4f)
            lineTo(w * 0.42f, h * 0.3f)
            lineTo(w * 0.15f, h * 0.3f)
            close()
        }
        drawPath(folder, OrbitColors.Indigo, style = stroke)
        drawArc(
            OrbitColors.Cyan, startAngle = 200f, sweepAngle = 220f, useCenter = false,
            topLeft = Offset(w * 0.3f, h * 0.45f), size = Size(w * 0.4f, h * 0.22f), style = stroke,
        )
        drawCircle(OrbitColors.Cyan, 5.dp.toPx(), Offset(w * 0.7f, h * 0.56f))
    }
}

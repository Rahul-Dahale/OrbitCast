package com.orbitcast.app.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.orbitcast.app.ui.theme.OrbitColors
import com.orbitcast.core.client.DownloadItem
import com.orbitcast.core.client.DownloadStatus

/** Gradient bar with a moving shine while running, plus percent and time left. */
@Composable
fun DownloadProgress(item: DownloadItem, color: Color) {
    val fraction by animateFloatAsState(item.fraction, tween(500), label = "progress")
    val shine by rememberInfiniteTransition(label = "shine")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "shine")
    val running = item.status == DownloadStatus.RUNNING
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.fillMaxWidth().height(10.dp)) {
            val radius = CornerRadius(size.height / 2)
            val filled = Size(size.width * fraction, size.height)
            drawRoundRect(color.copy(alpha = 0.15f), cornerRadius = radius)
            drawRoundRect(Brush.horizontalGradient(listOf(OrbitColors.Indigo, OrbitColors.Cyan)), size = filled, cornerRadius = radius)
            if (running) {
                val x = filled.width * shine
                drawRoundRect(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.45f), Color.Transparent),
                        startX = x - 60f, endX = x + 60f,
                    ),
                    size = filled, cornerRadius = radius,
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${(item.fraction * 100).toInt()}%", color = color, style = MaterialTheme.typography.labelLarge)
            val left = if (running && item.speedBps > 0) (item.total - item.done) / item.speedBps else -1L
            Text(
                when {
                    left >= 3600 -> "${left / 3600}h ${left % 3600 / 60}m left"
                    left >= 0 -> "${left / 60}m ${left % 60}s left"
                    else -> item.status.name.lowercase().replaceFirstChar(Char::uppercase)
                },
                color = color.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

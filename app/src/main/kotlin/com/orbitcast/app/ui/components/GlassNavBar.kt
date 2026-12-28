package com.orbitcast.app.ui.components

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.orbitcast.app.ui.theme.OrbitColors
import com.orbitcast.app.ui.theme.OrbitTheme

data class NavItem(
    val label: String,
    val icon: ImageVector,
    val selected: Boolean,
    /** Small dot on the icon, e.g. while sharing is on or a download is running. */
    val badge: Boolean = false,
    val onClick: () -> Unit,
)

/** Records what [this] draws into [layer], so the navigation bar can blur it. */
fun Modifier.captureBackdrop(layer: GraphicsLayer): Modifier = drawWithContent {
    layer.record { this@drawWithContent.drawContent() }
    drawLayer(layer)
}

/**
 * Floating capsule bar with frosted glass: the content behind it is re-drawn, blurred and tinted.
 * Real blur needs Android 12 (API 31); older versions get a more solid tint instead.
 */
@Composable
fun GlassNavBar(items: List<NavItem>, backdrop: GraphicsLayer, modifier: Modifier = Modifier) {
    val colors = OrbitTheme.colors
    val blurred = rememberGraphicsLayer()
    var origin by remember { mutableStateOf(Offset.Zero) }
    val canBlur = Build.VERSION.SDK_INT >= 31
    val tint = if (canBlur) colors.glassTint else colors.surface.copy(alpha = 0.95f)

    Box(
        modifier
            .fillMaxWidth()
            .height(68.dp)
            .shadow(18.dp, CircleShape, clip = false, ambientColor = Color(0x66000000), spotColor = Color(0x66000000))
            .onGloballyPositioned { origin = it.positionInRoot() }
            .clip(CircleShape)
            .drawBehind {
                drawRect(colors.background)
                if (canBlur) {
                    val radius = 22.dp.toPx()
                    blurred.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
                    blurred.record { translate(-origin.x, -origin.y) { drawLayer(backdrop) } }
                    drawLayer(blurred)
                }
                drawRect(tint)
            }
            .border(
                1.dp,
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = if (colors.isDark) 0.28f else 0.95f), colors.border),
                ),
                CircleShape,
            )
            .padding(6.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val slot = maxWidth / items.size
            val index = items.indexOfFirst { it.selected }.coerceAtLeast(0)
            val x by animateDpAsState(
                slot * index,
                spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                label = "lens",
            )
            // The elliptical "lens" that slides under the selected item.
            Box(
                Modifier
                    .offset(x = x)
                    .width(slot)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(OrbitColors.Indigo.copy(alpha = if (colors.isDark) 0.34f else 0.16f)),
            )
            Row(Modifier.fillMaxSize()) {
                items.forEach { item ->
                    val color = if (item.selected) {
                        if (colors.isDark) Color.White else colors.accent
                    } else {
                        colors.muted
                    }
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .selectable(selected = item.selected, role = Role.Tab, onClick = item.onClick),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                    ) {
                        Box {
                            Icon(item.icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
                            if (item.badge) {
                                Box(
                                    Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-2).dp)
                                        .size(8.dp).clip(CircleShape).background(colors.signal),
                                )
                            }
                        }
                        Text(item.label, color = color, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }
        }
    }
}

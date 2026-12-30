package com.orbitcast.app.ui.player

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.orbitcast.app.ui.theme.OrbitColors
import kotlin.math.roundToInt

/** Frosted-glass surface: a translucent sheen with a bright top edge. */
fun Modifier.glass(shape: Shape, active: Boolean = false, focused: Boolean = false): Modifier = clip(shape)
    .background(
        Brush.verticalGradient(
            if (active) listOf(OrbitColors.Violet.copy(alpha = 0.85f), OrbitColors.Indigo.copy(alpha = 0.75f))
            else listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.06f)),
        ),
    )
    .border(
        if (focused) 2.dp else 1.dp,
        if (focused) SolidColor(Color.White)
        else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.06f))),
        shape,
    )

/** Places the panel's window at the side and blurs the video behind it (Android 12+). Returns whether blur is on. */
@Composable
fun glassWindow(): Boolean {
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window ?: return false
    val blur = Build.VERSION.SDK_INT >= 31 &&
        (view.context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).isCrossWindowBlurEnabled
    val radius = with(LocalDensity.current) { 28.dp.toPx() }
    val margin = with(LocalDensity.current) { 12.dp.roundToPx() }
    SideEffect {
        window.setDimAmount(0f)
        window.setGravity(Gravity.END or Gravity.CENTER_VERTICAL)
        window.attributes = window.attributes.apply { x = margin }
        if (Build.VERSION.SDK_INT >= 31 && blur) {
            window.setBackgroundDrawable(GradientDrawable().apply { setColor(0x01000000); cornerRadius = radius })
            window.setBackgroundBlurRadius(70)
        }
    }
    return blur
}

@Composable
private fun StepButton(symbol: String, label: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier.size(44.dp).onFocusChanged { focused = it.isFocused }.glass(CircleShape, focused = focused)
            .clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(symbol, color = Color.White, style = MaterialTheme.typography.titleLarge) }
}

/** Large slider: drag or tap the track, use - and +, or press left/right on a remote. */
@Composable
fun GlassSlider(name: String, value: Float, range: ClosedFloatingPointRange<Float>, default: Float, onChange: (Float) -> Unit) {
    val span = range.endInclusive - range.start
    val current by rememberUpdatedState(value)
    val change by rememberUpdatedState(onChange)
    fun set(v: Float) = change(v.coerceIn(range))
    fun step(direction: Int) = set(current + direction * span / 20f)
    var focused by remember { mutableStateOf(false) }
    val fraction = ((value - range.start) / span).coerceIn(0f, 1f)

    Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(20.dp)).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, color = Color.White, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            if (value != default) {
                Text(
                    "Reset", color = OrbitColors.Cyan, style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.clip(CircleShape).clickable { set(default) }.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Text("${(fraction * 100).roundToInt()}%", color = Color.White, style = MaterialTheme.typography.labelLarge)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepButton("\u2212", "Decrease $name") { step(-1) }
            Canvas(
                Modifier.weight(1f).height(48.dp).padding(horizontal = 14.dp)
                    .onFocusChanged { focused = it.isFocused }
                    .onKeyEvent {
                        val direction = when (it.key) {
                            Key.DirectionLeft -> -1
                            Key.DirectionRight -> 1
                            else -> 0
                        }
                        if (direction != 0 && it.type == KeyEventType.KeyDown) step(direction)
                        direction != 0
                    }
                    .focusable()
                    // Claims the touch at once, so the scrolling panel cannot take the drag away.
                    .pointerInput(range) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            fun moveTo(x: Float) = set(range.start + (x / size.width).coerceIn(0f, 1f) * span)
                            moveTo(down.position.x)
                            do {
                                val touch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (touch.pressed) moveTo(touch.position.x)
                                touch.consume()
                            } while (touch.pressed)
                        }
                    },
            ) {
                val y = center.y
                val x = size.width * fraction
                val thick = 10.dp.toPx()
                drawLine(Color.White.copy(alpha = 0.18f), Offset(0f, y), Offset(size.width, y), thick, StrokeCap.Round)
                drawLine(Brush.horizontalGradient(listOf(OrbitColors.Cyan, OrbitColors.Violet)), Offset(0f, y), Offset(x, y), thick, StrokeCap.Round)
                if (focused) drawCircle(Color.White.copy(alpha = 0.3f), 20.dp.toPx(), Offset(x, y))
                drawCircle(Color.White, 12.dp.toPx(), Offset(x, y))
                drawCircle(OrbitColors.Indigo, 5.dp.toPx(), Offset(x, y))
            }
            StepButton("+", "Increase $name") { step(1) }
        }
    }
}

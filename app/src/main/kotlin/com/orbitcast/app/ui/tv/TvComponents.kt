package com.orbitcast.app.ui.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import com.orbitcast.app.ui.theme.OrbitColors

/** A D-pad focusable card: grows slightly and gets a cyan ring when focused (10-foot UI). */
@Composable
fun TvSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onFocused: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.onFocusChanged { if (it.hasFocus) onFocused?.invoke() },
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(20.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) OrbitColors.Indigo.copy(alpha = 0.35f) else OrbitColors.Glass,
            contentColor = Color.White,
            focusedContainerColor = Color(0xFF2A3050),
            focusedContentColor = Color.White,
            pressedContainerColor = OrbitColors.Indigo,
            pressedContentColor = Color.White,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(BorderStroke(3.dp, OrbitColors.Cyan)),
        ),
    ) { content() }
}

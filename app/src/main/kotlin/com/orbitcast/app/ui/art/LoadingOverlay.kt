package com.orbitcast.app.ui.art

import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.widget.ImageView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.orbitcast.app.R
import kotlinx.coroutines.delay

/** Animated logo shown for one loop after launch, then faded away. */
@Composable
fun LoadingOverlay() {
    var visible by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(1920)
        visible = false
    }
    AnimatedVisibility(visible, exit = fadeOut()) {
        Box(
            Modifier.fillMaxSize().background(Color(0xFF0F1117)).pointerInput(Unit) { detectTapGestures { } },
            contentAlignment = Alignment.Center,
        ) {
            AndroidView(
                factory = { context ->
                    ImageView(context).apply {
                        if (Build.VERSION.SDK_INT >= 28) {
                            val drawable = ImageDecoder.decodeDrawable(
                                ImageDecoder.createSource(context.resources, R.raw.orbit_loading),
                            )
                            setImageDrawable(drawable)
                            (drawable as? AnimatedImageDrawable)?.start()
                        } else {
                            setImageResource(R.drawable.ic_launcher_foreground)
                        }
                    }
                },
                modifier = Modifier.size(224.dp),
            )
        }
    }
}

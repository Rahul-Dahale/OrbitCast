package com.orbitcast.app.ui.player

import android.content.Context
import android.graphics.*
import android.view.LayoutInflater
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.orbitcast.app.R

enum class RatioMode(val label: String, val ratio: Float?) {
    FIT("Fit", null), CROP("Crop", null), STRETCH("Stretch", null),
    WIDE("16:9", 16f / 9f), CLASSIC("4:3", 4f / 3f), CINEMA("21:9", 21f / 9f)
}

enum class Preset(val label: String, val brightness: Float, val contrast: Float, val saturation: Float, val warmth: Float) {
    ORIGINAL("Original", 0f, 1f, 1f, 0f), VIVID("Vivid", 0f, 1.12f, 1.35f, 0f),
    FILM("Cinema", -0.03f, 1.1f, 0.92f, 0.04f), WARM("Warm", 0f, 1f, 1.05f, 0.1f),
    NIGHT("Eye comfort", -0.08f, 0.95f, 0.9f, 0.14f), MONO("Mono", 0f, 1.1f, 0f, 0f)
}

class VideoSettings(context: Context) {
    private val prefs = context.getSharedPreferences("orbitcast_video", Context.MODE_PRIVATE)
    var ratio by mutableStateOf(RatioMode.entries.getOrElse(prefs.getInt("ratio", 0)) { RatioMode.FIT })
    var brightness by mutableFloatStateOf(prefs.getFloat("b", 0f))
    var contrast by mutableFloatStateOf(prefs.getFloat("c", 1f))
    var saturation by mutableFloatStateOf(prefs.getFloat("s", 1f))
    var warmth by mutableFloatStateOf(prefs.getFloat("w", 0f))

    fun use(p: Preset) {
        brightness = p.brightness; contrast = p.contrast; saturation = p.saturation; warmth = p.warmth
    }

    fun isUsing(p: Preset) =
        brightness == p.brightness && contrast == p.contrast && saturation == p.saturation && warmth == p.warmth

    fun save() = prefs.edit().putInt("ratio", ratio.ordinal).putFloat("b", brightness)
        .putFloat("c", contrast).putFloat("s", saturation).putFloat("w", warmth).apply()

    fun paint(): Paint {
        val m = ColorMatrix().apply { setSaturation(saturation) }
        val shift = (1f - contrast) * 128f + brightness * 255f
        m.postConcat(ColorMatrix(floatArrayOf(
            contrast * (1f + warmth), 0f, 0f, 0f, shift,
            0f, contrast, 0f, 0f, shift,
            0f, 0f, contrast * (1f - warmth), 0f, shift,
            0f, 0f, 0f, 1f, 0f,
        )))
        return Paint().apply { colorFilter = ColorMatrixColorFilter(m) }
    }
}

@Composable
fun rememberVideoSettings(): VideoSettings {
    val context = LocalContext.current
    return remember { VideoSettings(context.applicationContext) }
}

/** Video picture with the chosen screen ratio and colour adjustments. */
@OptIn(UnstableApi::class)
@Composable
fun VideoSurface(player: Player, settings: VideoSettings, modifier: Modifier = Modifier) {
    val mode = settings.ratio
    val paint = settings.paint()
    AndroidView(
        factory = { ctx ->
            (LayoutInflater.from(ctx).inflate(R.layout.player_texture, null) as PlayerView).apply {
                this.player = player
                keepScreenOn = true
            }
        },
        update = {
            it.resizeMode = when {
                mode == RatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                mode == RatioMode.CROP -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                else -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            }
            (it.videoSurfaceView as? TextureView)?.setLayerPaint(paint)
        },
        modifier = modifier.then(mode.ratio?.let { Modifier.aspectRatio(it) } ?: Modifier.fillMaxSize()),
    )
}

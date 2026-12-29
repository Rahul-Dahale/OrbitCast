package com.orbitcast.app.ui.player

import android.media.audiofx.DynamicsProcessing as DP
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.compose.ui.unit.dp

enum class SoundMode(val label: String) { OFF("Original"), NIGHT("Night: even volume, less bass"), BOOST("Boost quiet dialogue") }

class AudioEnhancer(private val session: Int) {
    var mode by mutableStateOf(SoundMode.OFF)
        private set
    private var fx: DP? = null

    fun apply(m: SoundMode) {
        release()
        if (m == SoundMode.OFF || Build.VERSION.SDK_INT < 28) return
        runCatching {
            val night = m == SoundMode.NIGHT
            val config = DP.Config.Builder(DP.VARIANT_FAVOR_FREQUENCY_RESOLUTION, 2, true, 2, true, 1, false, 0, true).build()
            fx = DP(0, session, config).apply {
                setPreEqAllChannelsTo(DP.Eq(true, true, 2).apply {
                    setBand(0, DP.EqBand(true, 150f, if (night) -7f else 0f))
                    setBand(1, DP.EqBand(true, 20000f, 0f))
                })
                setMbcAllChannelsTo(DP.Mbc(true, true, 1).apply {
                    setBand(0, DP.MbcBand(true, 20000f, 8f, 250f, if (night) 4f else 2f, -30f, 6f, -90f, 1f, 0f, if (night) 9f else 12f))
                })
                setLimiterAllChannelsTo(DP.Limiter(true, true, 0, 1f, 60f, 10f, -2f, 0f))
                enabled = true
            }
            mode = m
        }
    }

    fun release() {
        fx?.release()
        fx = null
        mode = SoundMode.OFF
    }
}

@Composable
fun rememberEnhancer(player: Player?): AudioEnhancer? {
    val e = remember(player) { (player as? ExoPlayer)?.let { AudioEnhancer(it.audioSessionId) } }
    DisposableEffect(e) { onDispose { e?.release() } }
    return e
}

@Composable
fun PlayerSettings(player: Player, enhancer: AudioEnhancer?, fill: Boolean, onFill: (Boolean) -> Unit, onDismiss: () -> Unit) {
    var tracks by remember { mutableStateOf(player.currentTracks) }
    var speed by remember { mutableFloatStateOf(player.playbackParameters.speed) }
    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onTracksChanged(t: Tracks) { tracks = t }
        }
        player.addListener(l)
        onDispose { player.removeListener(l) }
    }
    fun params() = player.trackSelectionParameters.buildUpon()

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        title = { Text("Playback settings") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Head("Speed")
                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { s ->
                    Option("${s}x", speed == s) { player.setPlaybackSpeed(s); speed = s }
                }
                Head("Picture")
                Option("Fit whole picture", !fill) { onFill(false) }
                Option("Zoom to fill screen", fill) { onFill(true) }
                if (enhancer != null && Build.VERSION.SDK_INT >= 28) {
                    Head("Sound")
                    SoundMode.entries.forEach { m -> Option(m.label, enhancer.mode == m) { enhancer.apply(m) } }
                }
                for ((type, name) in listOf(C.TRACK_TYPE_AUDIO to "Audio track", C.TRACK_TYPE_TEXT to "Subtitles")) {
                    val groups = tracks.groups.filter { it.type == type }
                    if (groups.isEmpty()) continue
                    Head(name)
                    if (type == C.TRACK_TYPE_TEXT) Option("Off", groups.none { it.isSelected }) {
                        player.trackSelectionParameters = params().setTrackTypeDisabled(type, true).build()
                    }
                    var n = 0
                    groups.forEach { g ->
                        for (i in 0 until g.length) {
                            if (!g.isTrackSupported(i)) continue
                            val f = g.getTrackFormat(i)
                            val label = f.label ?: f.language?.let { java.util.Locale.forLanguageTag(it).displayLanguage } ?: "Track ${++n}"
                            Option(label, g.isTrackSelected(i)) {
                                player.trackSelectionParameters = params()
                                    .setTrackTypeDisabled(type, false)
                                    .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, i))
                                    .build()
                            }
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun Head(text: String) = Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp))

@Composable
private fun Option(text: String, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    TextButton(onClick, Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
        .background(if (focused) Color.White.copy(alpha = 0.18f) else Color.Transparent)) {
        Text((if (selected) "✓  " else "     ") + text, Modifier.fillMaxWidth())
    }
}

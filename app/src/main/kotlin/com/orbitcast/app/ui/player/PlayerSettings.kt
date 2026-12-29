package com.orbitcast.app.ui.player

import android.media.audiofx.DynamicsProcessing as DP
import android.os.Build
import android.media.audiofx.BassBoost
import android.media.audiofx.LoudnessEnhancer
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.*
import androidx.compose.ui.graphics.vector.ImageVector
import com.orbitcast.app.ui.art.OrbitIcons
import com.orbitcast.app.ui.theme.OrbitColors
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
    private var loud: LoudnessEnhancer? = null
    private var bassFx: BassBoost? = null
    var boost by mutableFloatStateOf(0f)
        private set
    var bass by mutableFloatStateOf(0f)
        private set

    fun volumeBoost(v: Float) {
        runCatching {
            val e = loud ?: LoudnessEnhancer(session).also { loud = it }
            e.setTargetGain((v * 1200).toInt())
            e.enabled = v > 0f
            boost = v
        }
    }

    fun bassBoost(v: Float) {
        runCatching {
            val e = bassFx ?: BassBoost(0, session).also { bassFx = it }
            e.setStrength((v * 1000).toInt().toShort())
            e.enabled = v > 0f
            bass = v
        }
    }

    fun apply(m: SoundMode) {
        clearMode()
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
        clearMode()
        loud?.release(); loud = null
        bassFx?.release(); bassFx = null
    }

    private fun clearMode() {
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

enum class PanelTab(val label: String, val icon: ImageVector) {
    PICTURE("Picture", OrbitIcons.Tune), SCREEN("Screen", OrbitIcons.Ratio),
    AUDIO("Audio", OrbitIcons.Speaker), SPEED("Speed", OrbitIcons.Gauge)
}

/** Side panel over the video, so every change is visible while it is made. [video] is null for music. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerPanel(start: PanelTab, player: Player, enhancer: AudioEnhancer?, video: VideoSettings?, onDismiss: () -> Unit) {
    val tabs = PanelTab.entries.filter { video != null || it == PanelTab.AUDIO || it == PanelTab.SPEED }
    var tab by remember { mutableStateOf(if (start in tabs) start else tabs.first()) }
    var tracks by remember { mutableStateOf(player.currentTracks) }
    var speed by remember { mutableFloatStateOf(player.playbackParameters.speed) }
    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onTracksChanged(t: Tracks) { tracks = t }
        }
        player.addListener(l)
        onDispose { player.removeListener(l); video?.save() }
    }
    fun params() = player.trackSelectionParameters.buildUpon()

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f) }
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onDismiss() } }, contentAlignment = Alignment.CenterEnd) {
            Column(
                Modifier.fillMaxHeight().widthIn(max = 360.dp).fillMaxWidth()
                    .background(OrbitColors.Obsidian.copy(alpha = 0.92f))
                    .pointerInput(Unit) { detectTapGestures { } }
                    .verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tabs.forEach { t ->
                        Chip(tab == t, { tab = t }, Modifier.weight(1f)) {
                            Icon(t.icon, null, tint = Color.White)
                            Label(t.label)
                        }
                    }
                }
                when (tab) {
                    PanelTab.PICTURE -> video?.let { v ->
                        Head("Picture mode")
                        Choices { Preset.entries.forEach { p -> Chip(v.isUsing(p), { v.use(p) }) { Label(p.label) } } }
                        Level("Brightness", v.brightness, -0.25f..0.25f) { v.brightness = it }
                        Level("Contrast", v.contrast, 0.5f..1.5f) { v.contrast = it }
                        Level("Saturation", v.saturation, 0f..2f) { v.saturation = it }
                        Level("Warmth", v.warmth, -0.2f..0.2f) { v.warmth = it }
                    }
                    PanelTab.SCREEN -> video?.let { v ->
                        Head("Screen ratio")
                        Choices {
                            RatioMode.entries.forEach { r ->
                                Chip(v.ratio == r, { v.ratio = r }, Modifier.width(96.dp)) {
                                    val w = 24.dp * (r.ratio ?: 2f)
                                    Box(Modifier.width(w).height(24.dp).border(2.dp, Color.White, RoundedCornerShape(3.dp)))
                                    Label(r.label)
                                }
                            }
                        }
                    }
                    PanelTab.AUDIO -> {
                        if (enhancer != null) {
                            if (Build.VERSION.SDK_INT >= 28) {
                                Head("Sound mode")
                                Choices { SoundMode.entries.forEach { m -> Chip(enhancer.mode == m, { enhancer.apply(m) }) { Label(m.label) } } }
                            }
                            Level("Volume boost", enhancer.boost, 0f..1f) { enhancer.volumeBoost(it) }
                            Level("Bass boost", enhancer.bass, 0f..1f) { enhancer.bassBoost(it) }
                        }
                        for ((type, name) in listOf(C.TRACK_TYPE_AUDIO to "Audio track", C.TRACK_TYPE_TEXT to "Subtitles")) {
                            val groups = tracks.groups.filter { it.type == type }
                            if (groups.isEmpty()) continue
                            Head(name)
                            Choices {
                                if (type == C.TRACK_TYPE_TEXT) Chip(groups.none { it.isSelected }, {
                                    player.trackSelectionParameters = params().setTrackTypeDisabled(type, true).build()
                                }) { Label("Off") }
                                var n = 0
                                groups.forEach { g ->
                                    for (i in 0 until g.length) {
                                        if (!g.isTrackSupported(i)) continue
                                        val f = g.getTrackFormat(i)
                                        n++
                                        val label = f.label ?: f.language?.let { java.util.Locale.forLanguageTag(it).displayLanguage } ?: "Track $n"
                                        Chip(g.isTrackSelected(i), {
                                            player.trackSelectionParameters = params().setTrackTypeDisabled(type, false)
                                                .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, i)).build()
                                        }) { Label(label) }
                                    }
                                }
                            }
                        }
                    }
                    PanelTab.SPEED -> {
                        Head("Playback speed")
                        Choices {
                            listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { x ->
                                Chip(speed == x, { player.setPlaybackSpeed(x); speed = x }) { Label("${x}x") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Head(text: String) = Text(text, color = Color.White, style = MaterialTheme.typography.titleSmall)

@Composable
private fun Label(text: String) = Text(text, color = Color.White, style = MaterialTheme.typography.labelMedium)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Choices(content: @Composable () -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }

@Composable
private fun Level(name: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Head(name)
        Slider(value, onChange, valueRange = range)
    }
}

@Composable
private fun Chip(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier.onFocusChanged { focused = it.isFocused }.clip(shape)
            .background(if (selected) OrbitColors.Indigo else Color.White.copy(alpha = if (focused) 0.24f else 0.08f))
            .border(2.dp, if (focused) Color.White else Color.Transparent, shape)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally, content = content,
    )
}

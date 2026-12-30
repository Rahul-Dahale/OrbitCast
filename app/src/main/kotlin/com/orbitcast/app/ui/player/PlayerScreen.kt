package com.orbitcast.app.ui.player

import android.content.Context
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.media3.exoplayer.ExoPlayer
import com.orbitcast.app.ui.art.OrbitIcons
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.orbitcast.app.ui.theme.OrbitColors
import com.orbitcast.app.ui.viewer.ViewerViewModel
import com.orbitcast.core.model.Category
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private data class Hud(val text: String, val alignment: Alignment)

private val speeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

/**
 * Phone / tablet player for video and audio.
 *  - Tap: show / hide controls    - Double-tap left / right: seek -10s / +10s
 *  - Swipe up/down on the left half: brightness; on the right half: volume
 *  - Controls: previous / next, -10 / +10, play/pause, seek bar with buffering, speed, fit/fill, rotate
 */
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(onBack: () -> Unit, vm: ViewerViewModel = hiltViewModel()) {
    val now = vm.now
    if (now == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    val isAudio = now.file.category == Category.AUDIO
    val startIndex = remember(now) { now.playlist.indexOfFirst { it.id == now.file.id }.coerceAtLeast(0) }
    // Music plays inside OrbitMediaService (keeps going in the background); video plays in-screen.
    val player: Player? = if (isAudio) {
        rememberBackgroundAudioPlayer(now.playlist, startIndex, vm::url)
    } else {
        val queue = remember(now) { now.playlist.map { QueueItem(vm.url(it.id), it.name) } }
        rememberExoPlayer(queue, startIndex)
    }
    if (player == null) {
        BackHandler(onBack = onBack)
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Color.White)
        }
        return
    }
    val ui = rememberPlayerUiState(player)

    val context = LocalContext.current
    val activity = context.findActivity()
    val view = LocalView.current

    var controlsVisible by remember { mutableStateOf(true) }
    var interaction by remember { mutableIntStateOf(0) }
    val video = rememberVideoSettings()
    var panel by remember { mutableStateOf<PanelTab?>(null) }
    var locked by remember { mutableStateOf(false) }
    var landscape by remember { mutableStateOf(!isAudio) }
    var scrub by remember { mutableStateOf<Float?>(null) }
    var hud by remember { mutableStateOf<Hud?>(null) }

    BackHandler(onBack = onBack)
    val enhancer = rememberEnhancer(player)
    panel?.let { PlayerPanel(it, player, enhancer, if (isAudio) null else video) { panel = null } }

    // Videos go fullscreen + landscape; everything is restored on exit.
    DisposableEffect(isAudio) {
        val window = activity?.window
        val controller = window?.let { WindowInsetsControllerCompat(it, view) }
        if (!isAudio) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            controller?.show(WindowInsetsCompat.Type.systemBars())
            window?.let {
                val lp = it.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                it.attributes = lp
            }
        }
    }

    LaunchedEffect(controlsVisible, ui.isPlaying, interaction, scrub) {
        if (controlsVisible && ui.isPlaying && scrub == null) {
            delay(3500)
            controlsVisible = false
        }
    }
    LaunchedEffect(hud) {
        if (hud != null) {
            delay(700)
            hud = null
        }
    }

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volume by remember { mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume) }
    var brightness by remember { mutableFloatStateOf(0.5f) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (isAudio) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(OrbitColors.Obsidian, Color(0xFF12152A))))) {
                AudioArt(ui.isPlaying, ui.title, Modifier.fillMaxSize())
            }
        } else {
            VideoSurface(player, video, Modifier.align(Alignment.Center))
        }

        // Gesture layer
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            controlsVisible = !controlsVisible
                            interaction++
                        },
                        onDoubleTap = { o ->
                            val forward = o.x > size.width / 2
                            player.seekByMs(if (forward) 10_000L else -10_000L)
                            hud = Hud(if (forward) "+10s" else "−10s", if (forward) Alignment.CenterEnd else Alignment.CenterStart)
                        },
                    )
                }
                .then(
                    if (isAudio) Modifier else Modifier.pointerInput(Unit) {
                        var onLeft = false
                        detectVerticalDragGestures(
                            onDragStart = { o -> onLeft = o.x < size.width / 2 },
                            onVerticalDrag = { change, dy ->
                                change.consume()
                                val delta = -dy / size.height * 1.3f
                                if (onLeft) {
                                    brightness = (brightness + delta).coerceIn(0.02f, 1f)
                                    activity?.window?.let {
                                        val lp = it.attributes
                                        lp.screenBrightness = brightness
                                        it.attributes = lp
                                    }
                                    hud = Hud("Brightness ${(brightness * 100).roundToInt()}%", Alignment.Center)
                                } else {
                                    volume = (volume + delta).coerceIn(0f, 1f)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (volume * maxVolume).roundToInt(), 0)
                                    hud = Hud("Volume ${(volume * 100).roundToInt()}%", Alignment.Center)
                                }
                            },
                        )
                    },
                ),
        )

        if (ui.buffering && !ui.ended && ui.error == null) {
            CircularProgressIndicator(Modifier.align(Alignment.Center).size(48.dp), color = Color.White)
        }

        hud?.let { h ->
            Box(Modifier.align(h.alignment).padding(horizontal = 56.dp)) {
                Text(
                    h.text, color = Color.White, style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.clip(RoundedCornerShape(24.dp)).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        }

        ui.error?.let { message ->
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(message, color = Color.White)
                TextButton(onClick = { player.prepare(); player.play() }) { Text("Retry") }
            }
        }

        AnimatedVisibility(controlsVisible && !locked && panel == null, enter = fadeIn(), exit = fadeOut()) {
            Controls(
                ui = ui,
                player = player,
                isAudio = isAudio,
                scrub = scrub,
                onBack = onBack,
                onPanel = { panel = it },
                onLock = { locked = true },
                onRotate = {
                    landscape = !landscape
                    activity?.requestedOrientation =
                        if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                    interaction++
                },
                onScrub = { scrub = it },
                onInteract = { interaction++ },
            )
        }

        // Screen lock: swallows taps and swipes until unlocked.
        if (locked) {
            Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
                IconButton(
                    onClick = { locked = false; controlsVisible = true },
                    modifier = Modifier.align(Alignment.CenterStart).padding(24.dp).size(56.dp)
                        .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.5f)),
                ) { Icon(OrbitIcons.Lock, "Unlock controls", tint = OrbitColors.Cyan) }
            }
        }
    }
}

@Composable
private fun Controls(
    ui: PlayerUiState,
    player: Player,
    isAudio: Boolean,
    scrub: Float?,
    onBack: () -> Unit,
    onPanel: (PanelTab) -> Unit,
    onLock: () -> Unit,
    onRotate: () -> Unit,
    onScrub: (Float?) -> Unit,
    onInteract: () -> Unit,
) {

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxWidth().height(120.dp).align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent))),
        )
        Box(
            Modifier.fillMaxWidth().height(190.dp).align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))),
        )

        // Top bar
        Row(
            Modifier.align(Alignment.TopStart).fillMaxWidth().then(if (isAudio) Modifier.statusBarsPadding() else Modifier).padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, Modifier.glass(CircleShape)) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White) }
            Text(ui.title, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            // What the file really contains: resolution and codec.
            (player as? ExoPlayer)?.videoFormat?.takeIf { it.height > 0 }?.let {
                Text(
                    "${minOf(it.width, it.height)}p ${it.sampleMimeType?.substringAfter('/')?.uppercase().orEmpty()}",
                    color = Color.White, style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(OrbitColors.Indigo).padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }

        // Centre transport
        Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            if (ui.hasPrevious) {
                IconButton(onClick = { player.seekToPreviousMediaItem(); onInteract() }, Modifier.size(56.dp).glass(CircleShape)) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(36.dp))
                }
            }
            IconButton(onClick = { player.seekByMs(-10_000); onInteract() }, Modifier.size(56.dp).glass(CircleShape)) {
                Icon(Icons.Rounded.Replay10, "Back 10 seconds", tint = Color.White, modifier = Modifier.size(40.dp))
            }
            IconButton(
                onClick = {
                    when {
                        ui.ended -> { player.seekTo(0); player.play() }
                        ui.isPlaying -> player.pause()
                        else -> player.play()
                    }
                    onInteract()
                },
                modifier = Modifier.size(76.dp).glass(CircleShape),
            ) {
                Icon(
                    when { ui.ended -> Icons.Rounded.Replay; ui.isPlaying -> Icons.Rounded.Pause; else -> Icons.Rounded.PlayArrow },
                    contentDescription = if (ui.isPlaying) "Pause" else "Play",
                    tint = Color.White, modifier = Modifier.size(50.dp),
                )
            }
            IconButton(onClick = { player.seekByMs(10_000); onInteract() }, Modifier.size(56.dp).glass(CircleShape)) {
                Icon(Icons.Rounded.Forward10, "Forward 10 seconds", tint = Color.White, modifier = Modifier.size(40.dp))
            }
            if (ui.hasNext) {
                IconButton(onClick = { player.seekToNextMediaItem(); onInteract() }, Modifier.size(56.dp).glass(CircleShape)) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(36.dp))
                }
            }
        }

        // Bottom bar
        Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp).glass(RoundedCornerShape(24.dp)).padding(horizontal = 14.dp, vertical = 8.dp)) {
            val shown = scrub?.let { (it * ui.duration).toLong() } ?: ui.position
            Text(
                "${formatTime(shown)} / ${formatTime(ui.duration)}",
                color = Color.White, style = MaterialTheme.typography.labelLarge,
            )
            SeekBar(
                position = ui.position, buffered = ui.buffered, duration = ui.duration,
                onSeek = { player.seekTo(it); onInteract() },
                onScrub = onScrub,
            )
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!isAudio) {
                    Pill(OrbitIcons.Tune, "Picture") { onPanel(PanelTab.PICTURE) }
                    Pill(OrbitIcons.Ratio, "Screen") { onPanel(PanelTab.SCREEN) }
                }
                Pill(OrbitIcons.Speaker, "Audio") { onPanel(PanelTab.AUDIO) }
                Pill(OrbitIcons.Gauge, "${ui.speed}x") { onPanel(PanelTab.SPEED) }
                Pill(OrbitIcons.Lock, "Lock", onLock)
                if (!isAudio) Pill(OrbitIcons.Rotate, "Rotate", onRotate)
            }
        }
    }
}

@Composable
private fun Pill(icon: ImageVector, label: String, onClick: () -> Unit) {
    TextButton(onClick, Modifier.glass(CircleShape)) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
        Text(label, color = Color.White, modifier = Modifier.padding(start = 8.dp))
    }
}

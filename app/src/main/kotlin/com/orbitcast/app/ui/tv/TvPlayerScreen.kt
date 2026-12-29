package com.orbitcast.app.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.orbitcast.app.ui.player.AudioArt
import com.orbitcast.app.ui.player.QueueItem
import com.orbitcast.app.ui.player.SeekBar
import com.orbitcast.app.ui.player.formatTime
import com.orbitcast.app.ui.player.rememberExoPlayer
import com.orbitcast.app.ui.player.rememberPlayerUiState
import com.orbitcast.app.ui.player.seekByMs
import com.orbitcast.app.ui.theme.OrbitColors
import com.orbitcast.app.ui.viewer.ViewerViewModel
import com.orbitcast.core.model.Category
import kotlinx.coroutines.delay

/**
 * TV player, remote-driven:
 *  OK / Play-Pause toggles, Left / Right seek (hold to accelerate), Next / Previous change item,
 *  any key shows the overlay, Back leaves.
 */
@OptIn(UnstableApi::class)
@Composable
fun TvPlayerScreen(onBack: () -> Unit, vm: ViewerViewModel = hiltViewModel()) {
    val now = vm.now
    if (now == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    val isAudio = now.file.category == Category.AUDIO
    val queue = remember(now) { now.playlist.map { QueueItem(vm.url(it.id), it.name) } }
    val startIndex = remember(now) { now.playlist.indexOfFirst { it.id == now.file.id }.coerceAtLeast(0) }
    val player = rememberExoPlayer(queue, startIndex)
    val ui = rememberPlayerUiState(player)

    var overlay by remember { mutableStateOf(true) }
    var tick by remember { mutableIntStateOf(0) }
    var hud by remember { mutableStateOf<String?>(null) }
    var lastSeekKey by remember { mutableStateOf<Key?>(null) }
    var lastSeekTimeMs by remember { mutableStateOf(0L) }
    var seekStreak by remember { mutableIntStateOf(0) }
    val focus = remember { FocusRequester() }

    BackHandler(onBack = onBack)
    var settings by remember { mutableStateOf(false) }
    var fill by remember { mutableStateOf(false) }
    val enhancer = com.orbitcast.app.ui.player.rememberEnhancer(player)
    if (settings) com.orbitcast.app.ui.player.PlayerSettings(player, enhancer, fill, { fill = it }) { settings = false }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    LaunchedEffect(overlay, tick, ui.isPlaying) {
        if (overlay && ui.isPlaying) {
            delay(4000)
            overlay = false
        }
    }
    LaunchedEffect(hud) {
        if (hud != null) {
            delay(900)
            hud = null
        }
    }

    fun nextSeekMultiplier(key: Key): Int {
        val nowMs = android.os.SystemClock.uptimeMillis()
        seekStreak = if (key == lastSeekKey && nowMs - lastSeekTimeMs <= 450L) {
            (seekStreak + 1).coerceAtMost(8)
        } else {
            0
        }
        lastSeekKey = key
        lastSeekTimeMs = nowMs
        return 1 + seekStreak
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val handled = when (e.key) {
                    Key.DirectionCenter, Key.Enter, Key.MediaPlayPause, Key.Spacebar -> {
                        lastSeekKey = null
                        seekStreak = 0
                        if (ui.error != null) {
                            player.prepare()
                        } else if (ui.ended) {
                            player.seekTo(0)
                            player.play()
                        } else if (ui.isPlaying) {
                            player.pause()
                        } else {
                            player.play()
                        }
                        true
                    }
                    Key.MediaPlay -> { player.play(); true }
                    Key.MediaPause -> { player.pause(); true }
                    Key.DirectionRight, Key.MediaFastForward -> {
                        val step = 10_000L * nextSeekMultiplier(e.key)
                        player.seekByMs(step)
                        hud = "+${step / 1000}s"
                        true
                    }
                    Key.DirectionLeft, Key.MediaRewind -> {
                        val step = 10_000L * nextSeekMultiplier(e.key)
                        player.seekByMs(-step)
                        hud = "−${step / 1000}s"
                        true
                    }
                    Key.MediaNext -> { player.seekToNextMediaItem(); true }
                    Key.MediaPrevious -> { player.seekToPreviousMediaItem(); true }
                    Key.DirectionUp, Key.Menu -> { settings = true; true }
                    Key.DirectionDown -> true // just reveal the overlay
                    else -> false
                }
                if (handled) {
                    overlay = true
                    tick++
                }
                handled
            },
    ) {
        if (isAudio) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(OrbitColors.Obsidian, Color(0xFF12152A)))),
            ) {
                AudioArt(ui.isPlaying, ui.title, Modifier.fillMaxSize())
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        this.player = player
                        keepScreenOn = true
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                    }
                },
                update = {
                    it.resizeMode = if (fill) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (ui.buffering && !ui.ended && ui.error == null) {
            CircularProgressIndicator(
                Modifier.align(Alignment.Center).size(64.dp),
                color = Color.White,
            )
        }
        ui.error?.let {
            Text(
                it,
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        hud?.let {
            Text(
                it,
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 28.dp, vertical = 14.dp),
            )
        }

        AnimatedVisibility(
            overlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))))
                    .padding(horizontal = 56.dp, vertical = 32.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (ui.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(44.dp),
                    )
                    Text(
                        ui.title,
                        color = Color.White,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        modifier = Modifier.padding(start = 16.dp).weight(1f),
                    )
                    Text(
                        "${formatTime(ui.position)} / ${formatTime(ui.duration)}",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                SeekBar(
                    position = ui.position,
                    buffered = ui.buffered,
                    duration = ui.duration,
                    onSeek = { player.seekTo(it) },
                    onScrub = {},
                    modifier = Modifier.height(36.dp),
                )
                Text(
                    "◀ ▶ seek    OK play / pause    ▲ audio, subtitles, speed    Back exit",
                    color = Color.White.copy(alpha = 0.6f),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
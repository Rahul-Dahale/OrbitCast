package com.orbitcast.app.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.orbitcast.app.ui.theme.OrbitColors
import kotlinx.coroutines.delay
import java.util.Locale

data class QueueItem(val url: String, val title: String)

/** Observable snapshot of an [ExoPlayer], refreshed by [rememberPlayerUiState]. */
@Stable
class PlayerUiState(val player: Player) {
    var isPlaying by mutableStateOf(false)
    var buffering by mutableStateOf(true)
    var ended by mutableStateOf(false)
    var position by mutableLongStateOf(0L)
    var buffered by mutableLongStateOf(0L)
    var duration by mutableLongStateOf(0L)
    var title by mutableStateOf("")
    var error by mutableStateOf<String?>(null)
    var hasNext by mutableStateOf(false)
    var hasPrevious by mutableStateOf(false)
    var speed by mutableFloatStateOf(1f)
}

/** Creates a player for [queue] that starts at [startIndex] and is released when the screen leaves. */
@Composable
fun rememberExoPlayer(queue: List<QueueItem>, startIndex: Int): ExoPlayer {
    val context = LocalContext.current
    val player = remember {
        ExoPlayer.Builder(context, androidx.media3.exoplayer.DefaultRenderersFactory(context).setEnableDecoderFallback(true)
            .setExtensionRendererMode(androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                setMediaItems(
                    queue.map {
                        MediaItem.Builder()
                            .setUri(it.url)
                            .setMediaMetadata(MediaMetadata.Builder().setTitle(it.title).build())
                            .build()
                    },
                    startIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0)),
                    0L,
                )
                // Self-repair: retry dropped network reads up to three times.
                addListener(object : Player.Listener {
                    var retries = 0
                    override fun onPlayerError(error: PlaybackException) {
                        if (error.errorCode in 2000..2999 && retries++ < 3) prepare()
                    }
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY) retries = 0
                    }
                })
                prepare()
                playWhenReady = true
            }
    }
    DisposableEffect(player) { onDispose { player.release() } }

    // Background playback is a later module; until then, pause when the app leaves the screen.
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, player) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) player.pause()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return player
}

@Composable
fun rememberPlayerUiState(player: Player): PlayerUiState {
    val state = remember(player) { PlayerUiState(player) }

    DisposableEffect(player) {
        fun syncStructure() {
            state.title = player.mediaMetadata.title?.toString().orEmpty()
            state.hasNext = player.hasNextMediaItem()
            state.hasPrevious = player.hasPreviousMediaItem()
        }

        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                state.isPlaying = isPlaying
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                state.buffering = playbackState == Player.STATE_BUFFERING
                state.ended = playbackState == Player.STATE_ENDED
                if (playbackState == Player.STATE_READY) state.error = null
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = syncStructure()
            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) = syncStructure()
            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) = syncStructure()

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                state.speed = playbackParameters.speed
            }

            override fun onPlayerError(error: PlaybackException) {
                state.error = "Can't play this file (${error.errorCodeName})"
            }
        }
        player.addListener(listener)
        syncStructure()
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(player) {
        while (true) {
            state.position = player.currentPosition
            state.buffered = player.bufferedPosition
            state.duration = player.duration.coerceAtLeast(0L)
            delay(250)
        }
    }
    return state
}

fun Player.seekByMs(deltaMs: Long) {
    val dur = duration.takeIf { it > 0 } ?: Long.MAX_VALUE
    seekTo((currentPosition + deltaMs).coerceIn(0L, dur))
}

fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%d:%02d", m, s)
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Netflix-style progress bar: a thin track that grows while touched, with a buffered layer
 * and a draggable thumb. [onScrub] reports the drag fraction (null when released).
 */
@Composable
fun SeekBar(
    position: Long,
    buffered: Long,
    duration: Long,
    onSeek: (Long) -> Unit,
    onScrub: (Float?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val fraction = drag ?: if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val bufferedFraction = if (duration > 0) (buffered.toFloat() / duration).coerceIn(0f, 1f) else 0f

    Box(
        modifier
            .fillMaxWidth()
            .height(36.dp)
            .pointerInput(duration) {
                detectTapGestures { o -> onSeek((o.x / size.width * duration).toLong().coerceIn(0, duration)) }
            }
            .pointerInput(duration) {
                detectDragGestures(
                    onDragStart = { o ->
                        drag = (o.x / size.width).coerceIn(0f, 1f)
                        onScrub(drag)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        drag = (change.position.x / size.width).coerceIn(0f, 1f)
                        onScrub(drag)
                    },
                    onDragEnd = {
                        drag?.let { onSeek((it * duration).toLong()) }
                        drag = null
                        onScrub(null)
                    },
                    onDragCancel = {
                        drag = null
                        onScrub(null)
                    },
                )
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cy = size.height / 2
            val thickness = (if (drag != null) 6.dp else 4.dp).toPx()
            val cap = StrokeCap.Round
            drawLine(Color.White.copy(alpha = 0.22f), Offset(0f, cy), Offset(size.width, cy), thickness, cap)
            drawLine(
                Color.White.copy(alpha = 0.38f), Offset(0f, cy),
                Offset(size.width * bufferedFraction, cy), thickness, cap,
            )
            if (fraction > 0f) {
                drawLine(OrbitColors.Indigo, Offset(0f, cy), Offset(size.width * fraction, cy), thickness, cap)
            }
            val radius = (if (drag != null) 10.dp else 7.dp).toPx()
            drawCircle(Color.White, radius, Offset(size.width * fraction, cy))
            drawCircle(OrbitColors.Indigo, radius * 0.55f, Offset(size.width * fraction, cy))
        }
    }
}

/** Artwork for audio files: a spinning record with an orbit ring. */
@Composable
fun AudioArt(isPlaying: Boolean, title: String, modifier: Modifier = Modifier) {
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            while (true) rotation.animateTo(rotation.value + 360f, tween(14_000, easing = LinearEasing))
        }
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
        Canvas(Modifier.size(240.dp)) {
            val c = center
            val r = size.minDimension / 2
            rotate(rotation.value, c) {
                drawCircle(Brush.sweepGradient(listOf(Color(0xFF232739), OrbitColors.Indigo, Color(0xFF232739), OrbitColors.Cyan, Color(0xFF232739))), r, c)
                for (i in 1..5) drawCircle(Color.Black.copy(alpha = 0.18f), r * (0.35f + i * 0.11f), c, style = Stroke(1.dp.toPx()))
                drawCircle(OrbitColors.Obsidian, r * 0.28f, c)
                drawCircle(OrbitColors.Cyan, r * 0.06f, Offset(c.x + r * 0.2f, c.y))
            }
            drawArc(
                OrbitColors.Cyan.copy(alpha = 0.7f), startAngle = 200f, sweepAngle = 120f, useCenter = false,
                topLeft = Offset(c.x - r - 12.dp.toPx(), c.y - r - 12.dp.toPx()),
                size = Size((r + 12.dp.toPx()) * 2, (r + 12.dp.toPx()) * 2),
                style = Stroke(3.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        Text(
            title,
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 28.dp, start = 32.dp, end = 32.dp),
        )
    }
}

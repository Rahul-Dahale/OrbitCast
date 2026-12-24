package com.orbitcast.app.ui.player

import android.content.ComponentName
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.orbitcast.app.service.OrbitMediaService
import com.orbitcast.app.service.audioMediaItem
import com.orbitcast.core.model.SharedFile

/**
 * Connects to [OrbitMediaService] and queues [playlist]. Because playback lives in the service,
 * music keeps playing (with notification and lock-screen controls) after this screen is closed.
 * Returns null until the connection is ready.
 */
@Composable
fun rememberBackgroundAudioPlayer(
    playlist: List<SharedFile>,
    startIndex: Int,
    urlFor: (String) -> String,
): Player? {
    val context = LocalContext.current
    var player by remember { mutableStateOf<Player?>(null) }

    DisposableEffect(Unit) {
        val token = SessionToken(context, ComponentName(context, OrbitMediaService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                val controller = runCatching { future.get() }.getOrNull()
                if (controller != null) {
                    controller.setMediaItems(
                        playlist.map { audioMediaItem(it, urlFor(it.id), artist = null) },
                        startIndex.coerceIn(0, (playlist.size - 1).coerceAtLeast(0)),
                        0L,
                    )
                    controller.prepare()
                    controller.play()
                    player = controller
                }
            },
            ContextCompat.getMainExecutor(context),
        )
        onDispose {
            player = null
            // Disconnects this screen only; the service keeps playing.
            MediaController.releaseFuture(future)
        }
    }
    return player
}

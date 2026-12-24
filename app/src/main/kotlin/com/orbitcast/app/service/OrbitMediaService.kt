package com.orbitcast.app.service

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.orbitcast.app.MainActivity
import com.orbitcast.app.client.ClientSession
import com.orbitcast.core.model.Category
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.guava.future
import javax.inject.Inject

/**
 * Plays the Host's music in the background (notification + lock-screen controls) and exposes the
 * music library to Android Auto and other media browsers.
 *
 * Browse tree: root -> "Music" -> songs. Tapping a song queues the whole list starting there.
 * Music is read from the Host the app last connected to, reconnecting automatically.
 */
@AndroidEntryPoint
class OrbitMediaService : MediaLibraryService() {

    @Inject lateinit var session: ClientSession

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaSession: MediaLibrarySession? = null

    /** Last browsed songs by id, so ids sent by a browser can be resolved without another request. */
    private var songs: Map<String, MediaItem> = emptyMap()

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        mediaSession = MediaLibrarySession.Builder(this, player, LibraryCallback())
            .setSessionActivity(openApp)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        scope.cancel()
        super.onDestroy()
    }

    /** Every song on the connected Host, or an empty list if there is no reachable Host. */
    private suspend fun loadSongs(): List<MediaItem> {
        val client = session.ensureConnected() ?: return emptyList()
        val artist = session.info.value?.name
        val items = runCatching { client.files(Category.AUDIO) }.getOrDefault(emptyList())
            .map { audioMediaItem(it, client.streamUrl(it.id), artist) }
        songs = items.associateBy { it.mediaId }
        return items
    }

    /** Gives items that only carry an id (from Android Auto) a stream URL. */
    private suspend fun resolve(item: MediaItem): MediaItem {
        if (item.localConfiguration != null) return item
        val known = songs[item.mediaId] ?: loadSongs().firstOrNull { it.mediaId == item.mediaId }
        return known ?: item
    }

    private inner class LibraryCallback : MediaLibrarySession.Callback {

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> =
            Futures.immediateFuture(LibraryResult.ofItem(folderMediaItem(ROOT_ID, "OrbitCast"), params))

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = scope.future {
            val children = when (parentId) {
                ROOT_ID -> listOf(folderMediaItem(MUSIC_ID, "Music"))
                MUSIC_ID -> loadSongs()
                else -> emptyList()
            }
            LibraryResult.ofItemList(ImmutableList.copyOf(children), params)
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> = scope.future {
            when (mediaId) {
                ROOT_ID -> LibraryResult.ofItem(folderMediaItem(ROOT_ID, "OrbitCast"), null)
                MUSIC_ID -> LibraryResult.ofItem(folderMediaItem(MUSIC_ID, "Music"), null)
                else -> {
                    val item = resolve(MediaItem.Builder().setMediaId(mediaId).build())
                    if (item.localConfiguration != null) LibraryResult.ofItem(item, null)
                    else LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE)
                }
            }
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> = scope.future {
            mediaItems.map { resolve(it) }.toMutableList()
        }

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = scope.future {
            val resolved = mediaItems.map { resolve(it) }
            // A browser (Android Auto) sends just the tapped song: queue the whole list from there.
            if (resolved.size == 1) {
                val all = songs.values.toList().ifEmpty { loadSongs() }
                val index = all.indexOfFirst { it.mediaId == resolved[0].mediaId }
                if (index >= 0) {
                    return@future MediaSession.MediaItemsWithStartPosition(all, index, startPositionMs)
                }
            }
            MediaSession.MediaItemsWithStartPosition(resolved, startIndex, startPositionMs)
        }
    }

    private companion object {
        const val ROOT_ID = "orbit_root"
        const val MUSIC_ID = "orbit_music"
    }
}

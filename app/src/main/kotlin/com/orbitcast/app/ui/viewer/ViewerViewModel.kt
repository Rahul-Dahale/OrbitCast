package com.orbitcast.app.ui.viewer

import android.content.Context
import androidx.lifecycle.ViewModel
import com.orbitcast.app.client.ClientSession
import com.orbitcast.app.client.NowPlaying
import com.orbitcast.core.model.SharedFile
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

/** Gives the player / image / document screens what the Library chose to open. */
@HiltViewModel
class ViewerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val session: ClientSession,
) : ViewModel() {
    val now: NowPlaying? = session.nowPlaying.value

    fun url(id: String): String = session.streamUrl(id).orEmpty()

    /**
     * Copies [file] from the Host into the app's cache (never public storage) and returns it.
     * Cached copies are reused and are removed by Android when space runs low.
     */
    suspend fun fetchToCache(file: SharedFile, onProgress: (Long) -> Unit): File {
        val client = session.client.value ?: throw IllegalStateException("Not connected")
        val dir = File(context.cacheDir, "docs").apply { mkdirs() }
        val target = File(dir, "${file.id}-${file.size}")
        if (target.exists() && target.length() == file.size) return target

        val partial = File(dir, "${target.name}.part")
        client.downloadToFile(file.id, partial, onProgress)
        if (partial.length() != file.size || !partial.renameTo(target)) {
            partial.delete()
            throw java.io.IOException("Download incomplete")
        }
        return target
    }
}

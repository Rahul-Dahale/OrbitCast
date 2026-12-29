package com.orbitcast.app.ui.client

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import com.orbitcast.app.service.DownloadService
import dagger.hilt.android.qualifiers.ApplicationContext
import com.orbitcast.core.client.DownloadItem
import com.orbitcast.core.client.Downloader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val downloader: Downloader,
    @ApplicationContext private val app: Context,
) : ViewModel() {
    val items: StateFlow<List<DownloadItem>> = downloader.items

    val location = downloader.location.value
    val drives get() = downloader.location.drives()
    fun label(dir: String?) = downloader.location.label(dir)
    fun setLocation(dir: String?) = downloader.location.set(dir)
    fun setFolder(uri: Uri) {
        runCatching {
            app.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
        setLocation(uri.toString())
    }

    // Restarting the service after each action keeps the notification in step.
    private fun sync(action: () -> Unit) {
        action()
        DownloadService.start(app)
    }
    fun pause(id: String) = sync { downloader.pause(id) }
    fun resume(id: String) = sync { downloader.resume(id) }
    fun cancel(id: String) = sync { downloader.cancel(id) }
    fun dismiss(id: String) = downloader.dismiss(id)
}

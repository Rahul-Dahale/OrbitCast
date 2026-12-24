package com.orbitcast.app.ui.client

import androidx.lifecycle.ViewModel
import com.orbitcast.core.client.DownloadItem
import com.orbitcast.core.client.Downloader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val downloader: Downloader,
) : ViewModel() {
    val items: StateFlow<List<DownloadItem>> = downloader.items

    fun pause(id: String) = downloader.pause(id)
    fun resume(id: String) = downloader.resume(id)
    fun cancel(id: String) = downloader.cancel(id)
    fun dismiss(id: String) = downloader.dismiss(id)
}

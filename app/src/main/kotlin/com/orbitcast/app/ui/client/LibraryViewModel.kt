package com.orbitcast.app.ui.client

import android.content.Context
import androidx.lifecycle.ViewModel
import com.orbitcast.app.service.DownloadService
import dagger.hilt.android.qualifiers.ApplicationContext
import androidx.lifecycle.viewModelScope
import com.orbitcast.app.client.ClientSession
import com.orbitcast.core.client.Downloader
import com.orbitcast.core.model.Category
import com.orbitcast.core.model.SharedFile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class Viewer { PLAYER, IMAGE, DOCUMENT, NONE }

enum class LibraryTab(val label: String, val category: Category?) {
    VIDEOS("Videos", Category.VIDEO),
    MUSIC("Music", Category.AUDIO),
    PHOTOS("Photos", Category.IMAGE),
    DOCUMENTS("Documents", Category.DOCUMENT),
    ALL("All Files", null),
}

data class LibraryUi(
    val serverName: String = "",
    val loading: Boolean = true,
    val error: String? = null,
    val files: List<SharedFile> = emptyList(),
    val tab: LibraryTab = LibraryTab.ALL,
) {
    val visible: List<SharedFile>
        get() = tab.category?.let { c -> files.filter { it.category == c } } ?: files
}

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val session: ClientSession,
    private val downloader: Downloader,
    @ApplicationContext private val app: Context,
) : ViewModel() {

    private val _ui = MutableStateFlow(LibraryUi(serverName = session.info.value?.name.orEmpty()))
    val ui: StateFlow<LibraryUi> = _ui.asStateFlow()

    init {
        refresh()
        viewModelScope.launch {
            // Heartbeat: keeps this device counted in the Host's "connected clients".
            while (true) {
                session.client.value?.ping()
                delay(10_000)
            }
        }
    }

    fun refresh() {
        val client = session.client.value ?: return
        _ui.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            runCatching { client.files() }
                .onSuccess { files -> _ui.update { it.copy(loading = false, files = files) } }
                .onFailure { _ui.update { it.copy(loading = false, error = "Lost connection to the host.") } }
        }
    }

    val downloads = downloader.items
    val usesDefaultFolder get() = downloader.location.value.value == null

    fun select(tab: LibraryTab) = _ui.update { it.copy(tab = tab) }

    fun download(file: SharedFile) {
        val client = session.client.value ?: return
        downloader.enqueue(file, client.downloadUrl(file.id))
        DownloadService.start(app)
    }

    /** Tells the session what to open and which viewer should show it. */
    fun open(file: SharedFile): Viewer = when (file.category) {
        Category.VIDEO, Category.AUDIO -> {
            session.open(file, _ui.value.files.filter { it.category == file.category })
            Viewer.PLAYER
        }
        Category.IMAGE -> {
            session.open(file, _ui.value.files.filter { it.category == Category.IMAGE })
            Viewer.IMAGE
        }
        Category.DOCUMENT -> {
            session.open(file, listOf(file))
            Viewer.DOCUMENT
        }
        else -> Viewer.NONE
    }

    fun disconnect() = session.disconnect()
}

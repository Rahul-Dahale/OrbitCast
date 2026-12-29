package com.orbitcast.app.ui.host

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbitcast.app.service.ServerService
import com.orbitcast.core.library.LibraryStore
import com.orbitcast.core.library.SafFileRepository
import com.orbitcast.core.model.ClientInfo
import com.orbitcast.core.net.NetworkUtils
import com.orbitcast.core.server.ClientTracker
import com.orbitcast.core.server.HostSettings
import com.orbitcast.core.server.OrbitServer
import com.orbitcast.core.server.ServerState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HostUiState(
    val running: Boolean = false,
    val url: String? = null,
    /** What the QR code encodes: the address plus the PIN when one is required. */
    val qrPayload: String? = null,
    val clients: List<ClientInfo> = emptyList(),
    val fileCount: Int = 0,
    val pinEnabled: Boolean = true,
    val pin: String = "",
)

@HiltViewModel
class HostViewModel @Inject constructor(
    @ApplicationContext private val app: Context,
    private val store: LibraryStore,
    private val library: SafFileRepository,
    private val settings: HostSettings,
    server: OrbitServer,
    tracker: ClientTracker,
) : ViewModel() {

    val ui: StateFlow<HostUiState> =
        combine(server.state, tracker.clients, library.count, settings.state) { state, clients, count, auth ->
            val port = (state as? ServerState.Running)?.port
            val ip = NetworkUtils.localIpv4()
            val url = if (port != null && ip != null) NetworkUtils.serverUrl(ip, port) else null
            HostUiState(
                running = state is ServerState.Running,
                url = url,
                qrPayload = url?.let { if (auth.pinEnabled) "$it/?pin=${auth.pin}" else it },
                clients = clients,
                fileCount = count,
                pinEnabled = auth.pinEnabled,
                pin = auth.pin,
            )
        }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HostUiState())

    init {
        // Show the saved library size before the server is first started.
        viewModelScope.launch { library.rescan() }
    }

    val files = library.files
    fun remove(id: String) = library.remove(id)
    fun removeAll() = library.removeAll()

    fun addFolder(uri: Uri) = persistAndAdd(uri) { store.addTree(uri) }

    fun addFiles(uris: List<Uri>) = uris.forEach { u -> persistAndAdd(u) { store.addFile(u) } }

    fun setPinEnabled(enabled: Boolean) = settings.setPinEnabled(enabled)

    /** Connected clients using the old PIN will be refused until they re-enter the new one. */
    fun newPin() = settings.regeneratePin()

    fun start() = ServerService.start(app)

    fun stop() = ServerService.stop(app)

    private fun persistAndAdd(uri: Uri, add: () -> Unit) {
        // Keep read access across reboots; some providers refuse, in which case access lasts this session.
        runCatching {
            app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        add()
        viewModelScope.launch { library.rescan() }
    }
}

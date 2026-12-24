package com.orbitcast.app.ui.client

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbitcast.app.client.ClientSession
import com.orbitcast.app.client.ConnectResult
import com.orbitcast.core.client.JoinAddress
import com.orbitcast.core.discovery.DiscoveredServer
import com.orbitcast.core.discovery.NsdBrowser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** [pinPromptFor] is the Host address waiting for a PIN; while set, the PIN dialog is shown. */
data class ConnectUi(
    val connecting: Boolean = false,
    val error: String? = null,
    val pinPromptFor: String? = null,
)

@HiltViewModel
class ConnectViewModel @Inject constructor(
    browser: NsdBrowser,
    private val session: ClientSession,
) : ViewModel() {

    /** Hosts found over mDNS. Scanning runs only while the screen is visible. */
    val servers: StateFlow<List<DiscoveredServer>> = browser.discover()
        .catch { emit(emptyList()) } // mDNS can be blocked (some hotspots); manual / QR still work
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _ui = MutableStateFlow(ConnectUi())
    val ui: StateFlow<ConnectUi> = _ui.asStateFlow()

    fun connectTo(server: DiscoveredServer, onConnected: () -> Unit) =
        connect("http://${server.host}:${server.port}", null, onConnected)

    /** Used for both the typed address and a scanned QR payload (which may include the PIN). */
    fun connectToText(text: String, onConnected: () -> Unit) {
        val target = JoinAddress.parseTarget(text)
        if (target == null) {
            _ui.value = ConnectUi(error = "That doesn't look like an address. Try 192.168.43.1 or 192.168.43.1:8765.")
            return
        }
        connect(target.baseUrl, target.pin, onConnected)
    }

    fun submitPin(pin: String, onConnected: () -> Unit) {
        val url = _ui.value.pinPromptFor ?: return
        connect(url, pin.trim(), onConnected)
    }

    fun dismissPin() {
        _ui.value = ConnectUi()
    }

    private fun connect(url: String, pin: String?, onConnected: () -> Unit) {
        if (_ui.value.connecting) return
        _ui.value = ConnectUi(connecting = true, pinPromptFor = _ui.value.pinPromptFor)
        viewModelScope.launch {
            _ui.value = when (val result = session.connect(url, pin)) {
                is ConnectResult.Success -> {
                    onConnected()
                    ConnectUi()
                }
                ConnectResult.PinRequired -> ConnectUi(pinPromptFor = url)
                ConnectResult.WrongPin -> ConnectUi(
                    pinPromptFor = url,
                    error = "Wrong PIN. Check the number on the Host's screen.",
                )
                ConnectResult.Locked -> ConnectUi(error = "Too many wrong PINs. Wait a minute and try again.")
                ConnectResult.Unreachable -> ConnectUi(
                    error = "Couldn't reach $url. Are both devices on the same Wi-Fi or hotspot?",
                )
            }
        }
    }
}

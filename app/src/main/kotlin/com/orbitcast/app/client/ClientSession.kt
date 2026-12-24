package com.orbitcast.app.client

import android.content.Context
import com.orbitcast.core.client.OrbitClient
import com.orbitcast.core.model.ServerInfo
import com.orbitcast.core.model.SharedFile
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.plugins.ClientRequestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class NowPlaying(val file: SharedFile, val playlist: List<SharedFile>)

sealed interface ConnectResult {
    data class Success(val info: ServerInfo) : ConnectResult
    data object PinRequired : ConnectResult
    data object WrongPin : ConnectResult
    data object Locked : ConnectResult
    data object Unreachable : ConnectResult
}

/**
 * The Host this device is currently connected to. Shared by the screens and the media service.
 * The last successful Host (address + PIN) is remembered so Android Auto can browse music
 * even when the app UI isn't open.
 */
@Singleton
class ClientSession @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences("orbitcast_session", Context.MODE_PRIVATE)

    private val _client = MutableStateFlow<OrbitClient?>(null)
    val client: StateFlow<OrbitClient?> = _client

    private val _info = MutableStateFlow<ServerInfo?>(null)
    val info: StateFlow<ServerInfo?> = _info

    private val _now = MutableStateFlow<NowPlaying?>(null)
    val nowPlaying: StateFlow<NowPlaying?> = _now

    /** Records what the viewer screens should open: [file] plus the files of the same kind it sits among. */
    fun open(file: SharedFile, playlist: List<SharedFile>) {
        _now.value = NowPlaying(file, playlist)
    }

    fun streamUrl(id: String): String? = _client.value?.streamUrl(id)

    /** Verifies the Host (and PIN, if it needs one), then makes it the active connection. */
    suspend fun connect(baseUrl: String, pin: String? = null): ConnectResult {
        val candidate = OrbitClient(baseUrl, pin)
        return try {
            val info = candidate.info()
            if (info.pinRequired) {
                if (pin == null) {
                    candidate.close()
                    return ConnectResult.PinRequired
                }
                if (!candidate.checkPin()) {
                    candidate.close()
                    return ConnectResult.WrongPin
                }
            }
            _client.value?.close()
            _client.value = candidate
            _info.value = info
            prefs.edit().putString(KEY_URL, baseUrl).putString(KEY_PIN, pin).apply()
            ConnectResult.Success(info)
        } catch (e: CancellationException) {
            candidate.close()
            throw e
        } catch (e: ClientRequestException) {
            candidate.close()
            if (e.response.status.value == 429) ConnectResult.Locked else ConnectResult.Unreachable
        } catch (e: Exception) {
            candidate.close()
            ConnectResult.Unreachable
        }
    }

    /** The active client, reconnecting to the last Host if needed. Null if there is none or it is unreachable. */
    suspend fun ensureConnected(): OrbitClient? {
        _client.value?.let { return it }
        val url = prefs.getString(KEY_URL, null) ?: return null
        val pin = prefs.getString(KEY_PIN, null)
        return (connect(url, pin) as? ConnectResult.Success)?.let { _client.value }
    }

    fun disconnect() {
        _client.value?.close()
        _client.value = null
        _info.value = null
    }

    private companion object {
        const val KEY_URL = "last_url"
        const val KEY_PIN = "last_pin"
    }
}

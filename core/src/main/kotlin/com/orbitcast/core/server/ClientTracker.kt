package com.orbitcast.core.server

import com.orbitcast.core.model.ClientInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * Tracks which devices are currently using the server. A client counts as connected while it
 * has made any request (including the `/api/ping` heartbeat) within [ttlMs].
 */
class ClientTracker(
    private val ttlMs: Long = 30_000,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val seen = ConcurrentHashMap<String, ClientInfo>()
    private val _clients = MutableStateFlow<List<ClientInfo>>(emptyList())
    val clients: StateFlow<List<ClientInfo>> = _clients

    fun touch(address: String, userAgent: String?) {
        seen[address] = ClientInfo(address, userAgent, clock())
        publish()
    }

    /** Drops clients that went quiet. Called periodically by the service. */
    fun prune() {
        val cutoff = clock() - ttlMs
        seen.values.removeIf { it.lastSeenMs < cutoff }
        publish()
    }

    fun reset() {
        seen.clear()
        publish()
    }

    private fun publish() {
        val cutoff = clock() - ttlMs
        _clients.value = seen.values.filter { it.lastSeenMs >= cutoff }.sortedBy { it.address }
    }
}

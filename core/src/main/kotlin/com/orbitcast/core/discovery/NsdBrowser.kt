package com.orbitcast.core.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

data class DiscoveredServer(val name: String, val host: String, val port: Int)

/** Client side: finds Hosts announced by [NsdAdvertiser]. Collect the flow to scan; cancel to stop. */
class NsdBrowser(context: Context) {
    private val appContext = context.applicationContext
    private val nsd = appContext.getSystemService(NsdManager::class.java)

    fun discover(): Flow<List<DiscoveredServer>> = callbackFlow {
        // Many devices drop multicast packets to save power unless a lock is held.
        val multicastLock = appContext.getSystemService(WifiManager::class.java)
            .createMulticastLock("OrbitCast:nsd")
            .apply { setReferenceCounted(false); acquire() }

        val found = LinkedHashMap<String, DiscoveredServer>()
        fun publish() = trySend(synchronized(found) { found.values.toList() })

        // NsdManager can only resolve one service at a time on many Android versions, so queue them.
        val toResolve = Channel<NsdServiceInfo>(Channel.UNLIMITED)
        launch {
            for (service in toResolve) {
                val server = withTimeoutOrNull(RESOLVE_TIMEOUT_MS) { resolve(service) } ?: continue
                synchronized(found) { found[server.name] = server }
                publish()
            }
        }

        val listener = object : NsdManager.DiscoveryListener {
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                toResolve.trySend(serviceInfo)
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                synchronized(found) { found.remove(serviceInfo.serviceName) }
                publish()
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                close(IllegalStateException("NSD discovery failed: $errorCode"))
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onDiscoveryStarted(serviceType: String) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
        }
        nsd.discoverServices(NsdAdvertiser.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)

        awaitClose {
            runCatching { nsd.stopServiceDiscovery(listener) }
            toResolve.close()
            if (multicastLock.isHeld) multicastLock.release()
        }
    }

    @Suppress("DEPRECATION") // resolveService still works on every API level we support
    private suspend fun resolve(service: NsdServiceInfo): DiscoveredServer? =
        suspendCancellableCoroutine { cont: CancellableContinuation<DiscoveredServer?> ->
            nsd.resolveService(service, object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    if (cont.isActive) cont.resume(null)
                }

                override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                    val address = serviceInfo.host?.hostAddress
                    // Skip IPv6 results; the server binds IPv4 and URLs would need brackets.
                    val result = if (address == null || address.contains(':')) null
                    else DiscoveredServer(serviceInfo.serviceName, address, serviceInfo.port)
                    if (cont.isActive) cont.resume(result)
                }
            })
        }

    private companion object {
        const val RESOLVE_TIMEOUT_MS = 5_000L
    }
}

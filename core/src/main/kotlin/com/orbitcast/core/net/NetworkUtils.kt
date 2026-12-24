package com.orbitcast.core.net

import java.net.Inet4Address
import java.net.NetworkInterface

object NetworkUtils {
    // Cellular, VPN and virtual interfaces never carry the local Wi-Fi / hotspot clients.
    private val ignoredPrefixes = listOf("rmnet", "ccmni", "tun", "ppp", "dummy", "lo", "v4-", "clat")

    /**
     * The device's LAN IPv4 address. When acting as a hotspot the AP interface
     * (ap0 / swlan0 / wlan1 depending on the vendor) is preferred over a client wlan0.
     */
    fun localIpv4(): String? {
        val candidates = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { runCatching { it.isUp && !it.isLoopback }.getOrDefault(false) }
            .filter { nic -> ignoredPrefixes.none { nic.name.startsWith(it) } }
            .flatMap { nic ->
                nic.inetAddresses.toList()
                    .filterIsInstance<Inet4Address>()
                    .filter { it.isSiteLocalAddress }
                    .map { nic.name to it.hostAddress }
            }
        return candidates.minByOrNull { (name, _) -> priority(name) }?.second
    }

    private fun priority(name: String) = when {
        name.startsWith("ap") || name.startsWith("swlan") -> 0
        name.startsWith("wlan") -> 1
        name.startsWith("eth") -> 2
        else -> 3
    }

    fun serverUrl(ip: String, port: Int) = "http://$ip:$port"
}

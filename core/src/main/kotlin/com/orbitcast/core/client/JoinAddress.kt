package com.orbitcast.core.client

import com.orbitcast.core.server.OrbitServer

/** Where to connect, plus the PIN if the QR code carried one. */
data class JoinTarget(val baseUrl: String, val pin: String?)

/** Turns whatever the user typed or scanned into a base URL such as `http://192.168.1.5:8765`. */
object JoinAddress {
    private val hostPattern = Regex("^[A-Za-z0-9]([A-Za-z0-9.-]*[A-Za-z0-9])?$")
    private val pinPattern = Regex("^\\d{4,8}$")

    /**
     * Accepts `192.168.1.5`, `192.168.1.5:9000`, `http://192.168.1.5:8765/` and the Host's QR payload
     * `http://192.168.1.5:8765/?pin=123456`. Returns null if unusable.
     */
    fun parseTarget(input: String, defaultPort: Int = OrbitServer.DEFAULT_PORT): JoinTarget? {
        var text = input.trim()
        if (text.isEmpty()) return null
        text = text.removePrefix("http://").removePrefix("https://")

        val query = text.substringAfter('?', "")
        text = text.substringBefore('/').substringBefore('?')

        val host = text.substringBefore(':')
        val port = if (text.contains(':')) {
            text.substringAfter(':').toIntOrNull() ?: return null
        } else defaultPort

        if (port !in 1..65535) return null
        if (!hostPattern.matches(host)) return null

        val pin = query.split('&')
            .firstOrNull { it.startsWith("pin=") }
            ?.removePrefix("pin=")
            ?.takeIf { pinPattern.matches(it) }
        return JoinTarget("http://$host:$port", pin)
    }

    fun parse(input: String, defaultPort: Int = OrbitServer.DEFAULT_PORT): String? =
        parseTarget(input, defaultPort)?.baseUrl
}

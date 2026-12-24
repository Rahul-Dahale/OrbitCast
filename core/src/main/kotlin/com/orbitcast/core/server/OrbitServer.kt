package com.orbitcast.core.server

import com.orbitcast.core.library.FileRepository
import com.orbitcast.core.library.ResolvedFile
import com.orbitcast.core.model.Category
import com.orbitcast.core.model.FileListResponse
import com.orbitcast.core.model.ServerInfo
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.plugins.autohead.AutoHeadResponse
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.origin
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.URLEncoder

sealed interface ServerState {
    data object Stopped : ServerState
    data class Running(val port: Int) : ServerState
}

/**
 * The embedded HTTP server a Host runs.
 *
 * Endpoints
 *  - GET  /api/info                 server name, protocol version, file count
 *  - GET  /api/ping                 204 heartbeat (keeps the client counted as connected)
 *  - GET  /api/files[?category=]    JSON list of shared files
 *  - GET  /api/stream/{id}          inline body, honours Range (206 Partial Content)
 *  - GET  /api/download/{id}        same bytes with Content-Disposition: attachment
 *  - HEAD on the two file routes is answered automatically.
 */
class OrbitServer(
    private val repository: FileRepository,
    private val clients: ClientTracker,
    private val deviceName: String,
    private val pinProvider: () -> String? = { null },
    private val preferredPort: Int = DEFAULT_PORT,
) {
    private var engine: EmbeddedServer<*, *>? = null
    private val gate = PinGate()

    private val _state = MutableStateFlow<ServerState>(ServerState.Stopped)
    val state: StateFlow<ServerState> = _state

    @Synchronized
    fun start() {
        if (engine != null) return
        var lastError: Exception? = null
        // If the preferred port is taken (e.g. a previous instance), try the next few.
        for (port in preferredPort until preferredPort + PORT_ATTEMPTS) {
            try {
                val server = embeddedServer(CIO, port = port, host = "0.0.0.0") { orbitModule() }
                server.start(wait = false)
                engine = server
                _state.value = ServerState.Running(port)
                return
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw IllegalStateException("Could not bind any port in $preferredPort..${preferredPort + PORT_ATTEMPTS - 1}", lastError)
    }

    @Synchronized
    fun stop() {
        engine?.stop(gracePeriodMillis = 300, timeoutMillis = 1_500)
        engine = null
        clients.reset()
        _state.value = ServerState.Stopped
    }

    private fun Application.orbitModule() {
        install(ContentNegotiation) { json(Json { encodeDefaults = true }) }
        install(AutoHeadResponse)

        routing {
            // Open on purpose: lets a client learn whether a PIN is needed before asking for one.
            get("/api/info") {
                call.respond(
                    ServerInfo(deviceName, PROTOCOL_VERSION, repository.snapshot().size, pinRequired = pinProvider() != null),
                )
            }
            get("/api/ping") {
                if (!requirePin(call)) return@get
                call.respond(HttpStatusCode.NoContent)
            }
            get("/api/files") {
                if (!requirePin(call)) return@get
                val category = call.request.queryParameters["category"]
                    ?.let { runCatching { Category.valueOf(it.uppercase()) }.getOrNull() }
                val files = repository.snapshot()
                    .filter { category == null || it.category == category }
                    .sortedBy { it.name.lowercase() }
                call.respond(FileListResponse(files))
            }
            get("/api/stream/{id}") {
                if (!requirePin(call)) return@get
                serveFile(call, inline = true)
            }
            get("/api/download/{id}") {
                if (!requirePin(call)) return@get
                serveFile(call, inline = false)
            }
        }
    }

    /**
     * Accepts the PIN from the `X-Orbit-Pin` header (API calls) or `?pin=` (media players and image
     * loaders can't set headers). Only authorised requests count as "connected clients".
     */
    private suspend fun requirePin(call: ApplicationCall): Boolean {
        val address = call.request.origin.remoteAddress
        val supplied = call.request.headers[PIN_HEADER] ?: call.request.queryParameters["pin"]
        return when (gate.check(address, pinProvider(), supplied)) {
            PinGate.Check.ALLOWED -> {
                clients.touch(address, call.request.headers[HttpHeaders.UserAgent])
                true
            }
            PinGate.Check.DENIED -> {
                call.respond(HttpStatusCode.Unauthorized)
                false
            }
            PinGate.Check.LOCKED -> {
                call.respond(HttpStatusCode.TooManyRequests)
                false
            }
        }
    }

    private suspend fun serveFile(call: ApplicationCall, inline: Boolean) {
        val file = call.parameters["id"]?.let(repository::resolve)
            ?: return call.respond(HttpStatusCode.NotFound)

        val size = file.meta.size
        val contentType = runCatching { ContentType.parse(file.meta.mime) }
            .getOrDefault(ContentType.Application.OctetStream)

        call.response.header(HttpHeaders.AcceptRanges, "bytes")
        call.response.header(HttpHeaders.ContentDisposition, contentDisposition(file.meta.name, inline))

        when (val range = RangeParser.parse(call.request.headers[HttpHeaders.Range], size)) {
            RangeResult.Unsatisfiable -> {
                call.response.header(HttpHeaders.ContentRange, "bytes */$size")
                call.respond(HttpStatusCode.RequestedRangeNotSatisfiable)
            }
            RangeResult.Full -> call.respond(
                FileRangeContent(file, 0, size, contentType, HttpStatusCode.OK, Headers.Empty)
            )
            is RangeResult.Partial -> call.respond(
                FileRangeContent(
                    file, range.start, range.length, contentType, HttpStatusCode.PartialContent,
                    Headers.build { append(HttpHeaders.ContentRange, "bytes ${range.start}-${range.end}/$size") },
                )
            )
        }
    }

    /** Streams [length] bytes of [file] starting at [start]; Content-Length is known up front. */
    private class FileRangeContent(
        private val file: ResolvedFile,
        private val start: Long,
        private val length: Long,
        override val contentType: ContentType,
        private val code: HttpStatusCode,
        override val headers: Headers,
    ) : OutgoingContent.WriteChannelContent() {
        override val contentLength: Long get() = length
        override val status: HttpStatusCode get() = code

        override suspend fun writeTo(channel: ByteWriteChannel) {
            if (length <= 0) return
            val buffer = ByteArray(CHUNK_BYTES)
            try {
                file.openAt(start).use { input ->
                    var remaining = length
                    while (remaining > 0) {
                        val want = minOf(buffer.size.toLong(), remaining).toInt()
                        val read = withContext(Dispatchers.IO) { input.read(buffer, 0, want) }
                        if (read < 0) break
                        channel.writeFully(buffer, 0, read)
                        channel.flush()
                        remaining -= read
                    }
                }
            } catch (_: IOException) {
                // The player seeked or the client went away mid-transfer; nothing to report.
            }
        }
    }

    private fun contentDisposition(name: String, inline: Boolean): String {
        val type = if (inline) "inline" else "attachment"
        val ascii = name.replace(Regex("[^\\x20-\\x7E]"), "_").replace("\"", "'")
        val encoded = URLEncoder.encode(name, "UTF-8").replace("+", "%20")
        return "$type; filename=\"$ascii\"; filename*=UTF-8''$encoded"
    }

    companion object {
        const val DEFAULT_PORT = 8765
        const val PROTOCOL_VERSION = 2
        const val PIN_HEADER = "X-Orbit-Pin"
        private const val PORT_ATTEMPTS = 10
        private const val CHUNK_BYTES = 64 * 1024
    }
}

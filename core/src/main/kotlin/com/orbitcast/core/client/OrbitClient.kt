package com.orbitcast.core.client

import com.orbitcast.core.model.Category
import com.orbitcast.core.model.FileListResponse
import com.orbitcast.core.model.ServerInfo
import com.orbitcast.core.model.SharedFile
import com.orbitcast.core.server.OrbitServer
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder

/** Typed access to one Host's REST API. [pin] is sent with every request when the Host requires one. */
class OrbitClient(
    val baseUrl: String,
    val pin: String? = null,
    private val http: HttpClient = newHttpClient(pin),
) {

    suspend fun info(): ServerInfo = http.get("$baseUrl/api/info").body()

    /** True when the Host accepts our PIN (or needs none). Other failures propagate. */
    suspend fun checkPin(): Boolean = try {
        http.get("$baseUrl/api/ping")
        true
    } catch (e: ClientRequestException) {
        if (e.response.status == HttpStatusCode.Unauthorized) false else throw e
    }

    suspend fun files(category: Category? = null): List<SharedFile> =
        http.get("$baseUrl/api/files") {
            category?.let { parameter("category", it.name) }
        }.body<FileListResponse>().files

    /** Heartbeat so the Host keeps counting this device as connected. */
    suspend fun ping(): Boolean = runCatching { http.get("$baseUrl/api/ping").status.isSuccess() }.getOrDefault(false)

    /** URL a media player or image loader can open directly; carries the PIN because they can't set headers. */
    fun streamUrl(id: String) = withPin("$baseUrl/api/stream/$id")

    fun downloadUrl(id: String) = withPin("$baseUrl/api/download/$id")

    /** Fetches a whole file into [target] (used by the PDF / text viewer, which needs a local copy). */
    suspend fun downloadToFile(id: String, target: File, onProgress: (Long) -> Unit) {
        http.prepareGet("$baseUrl/api/download/$id").execute { response ->
            val channel = response.bodyAsChannel()
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            withContext(Dispatchers.IO) {
                FileOutputStream(target).use { out ->
                    while (true) {
                        val n = channel.readAvailable(buffer, 0, buffer.size)
                        if (n < 0) break
                        if (n == 0) continue
                        out.write(buffer, 0, n)
                        total += n
                        onProgress(total)
                    }
                }
            }
        }
    }

    fun close() = http.close()

    private fun withPin(url: String) =
        if (pin == null) url else "$url?pin=${URLEncoder.encode(pin, "UTF-8")}"

    companion object {
        fun newHttpClient(pin: String? = null): HttpClient = HttpClient(OkHttp) {
            expectSuccess = true
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            install(HttpTimeout) {
                connectTimeoutMillis = 5_000
                socketTimeoutMillis = 30_000
                // No request timeout: large downloads legitimately take a long time.
            }
            defaultRequest {
                if (pin != null) header(OrbitServer.PIN_HEADER, pin)
            }
        }
    }
}

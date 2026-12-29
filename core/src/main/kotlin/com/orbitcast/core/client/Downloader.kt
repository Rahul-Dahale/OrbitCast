package com.orbitcast.core.client

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.orbitcast.core.model.SharedFile
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream

enum class DownloadStatus { RUNNING, PAUSED, DONE, FAILED, CANCELED }

data class DownloadItem(
    val id: String,
    val name: String,
    val total: Long,
    val done: Long = 0,
    val speedBps: Long = 0,
    val status: DownloadStatus = DownloadStatus.RUNNING,
    val error: String? = null,
) {
    val fraction: Float get() = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
}

/**
 * Saves shared files permanently to the Client's Downloads/OrbitCast folder.
 * Android 10+ writes through MediaStore (no storage permission); 8-9 write to the public Downloads dir.
 * Pause cancels the transfer and keeps the partial file; resume continues with a `Range` request.
 *
 * Transfers live in this process only: they stop if Android kills the app.
 */
class Downloader(
    context: Context,
    private val http: HttpClient = OrbitClient.newHttpClient(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val context = context.applicationContext

    val location = DownloadLocation(this.context)

    private class Task(val file: SharedFile, val url: String, val dir: String?) {
        var job: Job? = null
        var mediaUri: Uri? = null
        var legacyFile: File? = null

        @Volatile
        var written = 0L
    }

    private val tasks = LinkedHashMap<String, Task>()
    private val _items = MutableStateFlow<List<DownloadItem>>(emptyList())
    val items: StateFlow<List<DownloadItem>> = _items

    fun enqueue(file: SharedFile, url: String) {
        val task = synchronized(tasks) {
            val existing = _items.value.firstOrNull { it.id == file.id }
            if (existing != null && existing.status in setOf(DownloadStatus.RUNNING, DownloadStatus.PAUSED)) return
            Task(file, url, location.value.value).also { tasks[file.id] = it }
        }
        _items.update { list -> list.filterNot { it.id == file.id } + DownloadItem(file.id, file.name, file.size) }
        launch(task)
    }

    fun pause(id: String) {
        val task = synchronized(tasks) { tasks[id] } ?: return
        if (_items.value.firstOrNull { it.id == id }?.status != DownloadStatus.RUNNING) return
        task.job?.cancel()
        patch(id) { it.copy(status = DownloadStatus.PAUSED, done = task.written, speedBps = 0) }
    }

    fun resume(id: String) {
        val task = synchronized(tasks) { tasks[id] } ?: return
        val status = _items.value.firstOrNull { it.id == id }?.status
        if (status != DownloadStatus.PAUSED && status != DownloadStatus.FAILED) return
        launch(task)
    }

    fun pauseAll() {
        _items.value.filter { it.status == DownloadStatus.RUNNING }.forEach { pause(it.id) }
    }

    fun resumeAll() {
        _items.value.filter { it.status == DownloadStatus.PAUSED }.forEach { resume(it.id) }
    }

    fun cancelAll() {
        _items.value.filter { it.status == DownloadStatus.RUNNING || it.status == DownloadStatus.PAUSED }
            .forEach { cancel(it.id) }
    }

    fun cancel(id: String) {
        val task = synchronized(tasks) { tasks[id] } ?: return
        task.job?.cancel()
        discardPartial(task)
        patch(id) { it.copy(status = DownloadStatus.CANCELED, speedBps = 0) }
    }

    /** Removes a finished / failed / canceled row from the list. */
    fun dismiss(id: String) {
        synchronized(tasks) { tasks.remove(id) }
        _items.update { list -> list.filterNot { it.id == id } }
    }

    private fun launch(task: Task) {
        patch(task.file.id) { it.copy(status = DownloadStatus.RUNNING, error = null, done = task.written) }
        val previous = task.job
        task.job = scope.launch {
            previous?.join() // let a paused transfer finish its last write before reading the offset
            run(task)
        }
    }

    private suspend fun run(task: Task) {
        val id = task.file.id
        try {
            val resuming = task.written > 0
            openOutput(task, resuming).use { out ->
                val startAt = task.written // openOutput resets this to 0 if it could not append
                http.prepareGet(task.url) {
                    if (startAt > 0) header(HttpHeaders.Range, "bytes=$startAt-")
                }.execute { response ->
                    if (startAt > 0 && response.status != HttpStatusCode.PartialContent) {
                        throw IOException("Host did not accept resume")
                    }
                    val channel = response.bodyAsChannel()
                    val buffer = ByteArray(64 * 1024)
                    var lastEmit = System.currentTimeMillis()
                    var bytesSinceEmit = 0L
                    while (true) {
                        val n = channel.readAvailable(buffer, 0, buffer.size)
                        if (n < 0) break
                        if (n == 0) continue
                        out.write(buffer, 0, n) // no suspension before counting, so the offset stays exact
                        task.written += n
                        bytesSinceEmit += n
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 500) {
                            val speed = bytesSinceEmit * 1000 / (now - lastEmit)
                            patch(id) { it.copy(done = task.written, speedBps = speed) }
                            lastEmit = now
                            bytesSinceEmit = 0
                        }
                    }
                }
            }
            if (task.written < task.file.size) throw IOException("Connection closed early")
            finish(task)
            patch(id) { it.copy(status = DownloadStatus.DONE, done = task.file.size, speedBps = 0) }
        } catch (e: CancellationException) {
            throw e // pause() / cancel() already updated the row
        } catch (e: Exception) {
            patch(id) {
                it.copy(
                    status = DownloadStatus.FAILED,
                    done = task.written,
                    speedBps = 0,
                    error = e.message ?: "Transfer failed",
                )
            }
        }
    }

    private fun openOutput(task: Task, resume: Boolean): OutputStream {
        val name = task.file.name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
        val dir = task.dir
        if (dir != null && dir.startsWith("content:")) {
            val resolver = context.contentResolver
            val tree = Uri.parse(dir)
            val uri = task.mediaUri ?: DocumentsContract.createDocument(
                resolver,
                DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree)),
                task.file.mime, name,
            )?.also { task.mediaUri = it } ?: throw IOException("Could not create the file")
            if (resume) runCatching { resolver.openOutputStream(uri, "wa") }.getOrNull()?.let { return it }
            task.written = 0
            return resolver.openOutputStream(uri, "wt") ?: throw IOException("Could not open the file")
        }

        if (dir == null && Build.VERSION.SDK_INT >= 29) {
            val resolver = context.contentResolver
            val uri = task.mediaUri ?: resolver.insert(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    put(MediaStore.Downloads.MIME_TYPE, task.file.mime)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/OrbitCast")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                },
            )?.also { task.mediaUri = it } ?: throw IOException("Could not create the file")

            if (resume && task.written > 0) {
                runCatching { resolver.openOutputStream(uri, "wa") }.getOrNull()?.let { return it }
            }
            task.written = 0
            return resolver.openOutputStream(uri, "w") ?: throw IOException("Could not open the file")
        }

        val folder = dir?.let(::File)
            ?: File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "OrbitCast")
        folder.mkdirs()
        val target = task.legacyFile ?: uniqueFile(folder, name).also { task.legacyFile = it }
        val append = resume && task.written > 0
        if (!append) task.written = 0
        return FileOutputStream(target, append)
    }

    private fun finish(task: Task) {
        val uri = task.mediaUri
        if (Build.VERSION.SDK_INT >= 29 && task.dir == null && uri != null) {
            context.contentResolver.update(
                uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null,
            )
        }
    }

    private fun discardPartial(task: Task) {
        task.mediaUri?.let {
            runCatching {
                if (task.dir != null) DocumentsContract.deleteDocument(context.contentResolver, it)
                else context.contentResolver.delete(it, null, null)
            }
        }
        task.legacyFile?.let { runCatching { it.delete() } }
        task.mediaUri = null
        task.legacyFile = null
        task.written = 0
    }

    private fun uniqueFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        var i = 1
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
        while (candidate.exists()) candidate = File(dir, "$base ($i)$ext").also { i++ }
        return candidate
    }

    private fun patch(id: String, change: (DownloadItem) -> DownloadItem) {
        _items.update { list -> list.map { if (it.id == id) change(it) else it } }
    }
}

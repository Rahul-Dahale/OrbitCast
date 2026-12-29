package com.orbitcast.core.library

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.orbitcast.core.model.Category
import com.orbitcast.core.model.SharedFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.InputStream
import java.security.MessageDigest

/**
 * Indexes the folders and files the Host picked through the Storage Access Framework.
 * Only these URIs are ever exposed; clients refer to them by opaque hashed ids, never by path.
 */
class SafFileRepository(
    private val context: Context,
    private val store: LibraryStore,
) : FileRepository {

    private class Entry(val meta: SharedFile, val uri: Uri)

    @Volatile
    private var entries: Map<String, Entry> = emptyMap()

    private val _count = MutableStateFlow(0)
    val count: StateFlow<Int> = _count
    private val _files = MutableStateFlow<List<SharedFile>>(emptyList())
    val files: StateFlow<List<SharedFile>> = _files

    /** Stops sharing one file at once, even while the server runs. The file itself is not deleted. */
    fun remove(id: String) {
        val entry = entries[id] ?: return
        if (entry.uri in store.files()) store.remove(entry.uri) else store.hide(entry.uri)
        publish(entries - id)
    }

    fun removeAll() {
        store.clear()
        publish(emptyMap())
    }

    private fun publish(next: Map<String, Entry>) {
        entries = next
        _files.value = next.values.map { it.meta }.sortedBy { it.name.lowercase() }
        _count.value = next.size
    }

    /** Re-reads every picked folder/file. Call after the selection changes or before starting the server. */
    suspend fun rescan() = withContext(Dispatchers.IO) {
        val out = LinkedHashMap<String, Entry>()
        store.trees().forEach { runCatching { walk(it, DocumentsContract.getTreeDocumentId(it), 0, out) } }
        store.files().forEach { runCatching { addSingle(it, out) } }
        val hidden = store.hidden()
        publish(out.filterValues { it.uri.toString() !in hidden })
    }

    override fun snapshot(): List<SharedFile> = entries.values.map { it.meta }

    override fun resolve(id: String): ResolvedFile? {
        val entry = entries[id] ?: return null
        return object : ResolvedFile {
            override val meta = entry.meta

            override fun openAt(offset: Long): InputStream {
                val pfd = context.contentResolver.openFileDescriptor(entry.uri, "r")
                    ?: throw FileNotFoundException(entry.uri.toString())
                val stream = ParcelFileDescriptor.AutoCloseInputStream(pfd)
                // Seeking through the channel is O(1); skip() would read and discard bytes.
                if (offset > 0) stream.channel.position(offset)
                return stream
            }
        }
    }

    private fun walk(tree: Uri, parentDocId: String, depth: Int, out: MutableMap<String, Entry>) {
        if (depth > MAX_DEPTH) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentDocId)
        val projection = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE,
            Document.COLUMN_LAST_MODIFIED,
        )
        val subDirs = mutableListOf<String>()
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val docId = c.getString(0)
                val name = c.getString(1) ?: continue
                val mime = c.getString(2).orEmpty()
                if (mime == Document.MIME_TYPE_DIR) {
                    subDirs += docId
                    continue
                }
                if (c.isNull(3)) continue // unknown size can't be range-served
                val uri = DocumentsContract.buildDocumentUriUsingTree(tree, docId)
                add(uri, name, mime, c.getLong(3), if (c.isNull(4)) 0L else c.getLong(4), out)
            }
        }
        subDirs.forEach { walk(tree, it, depth + 1, out) }
    }

    private fun addSingle(uri: Uri, out: MutableMap<String, Entry>) {
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (!c.moveToFirst()) return
            val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
            if (nameIdx < 0 || sizeIdx < 0 || c.isNull(sizeIdx)) return
            val mime = context.contentResolver.getType(uri).orEmpty()
            add(uri, c.getString(nameIdx), mime, c.getLong(sizeIdx), 0L, out)
        }
    }

    private fun add(uri: Uri, name: String, rawMime: String, size: Long, modified: Long, out: MutableMap<String, Entry>) {
        val mime = if (rawMime.isBlank() || rawMime == "application/octet-stream") {
            MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
                ?: "application/octet-stream"
        } else rawMime
        val id = idFor(uri)
        out[id] = Entry(SharedFile(id, name, mime, size, Category.fromMime(mime), modified), uri)
    }

    private fun idFor(uri: Uri): String =
        MessageDigest.getInstance("SHA-1")
            .digest(uri.toString().toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(16)

    private companion object {
        const val MAX_DEPTH = 8
    }
}

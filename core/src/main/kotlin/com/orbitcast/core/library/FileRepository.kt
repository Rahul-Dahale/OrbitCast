package com.orbitcast.core.library

import com.orbitcast.core.model.SharedFile
import java.io.InputStream

/** A shared file that can be opened for reading at an arbitrary byte offset. */
interface ResolvedFile {
    val meta: SharedFile

    /** Opens a stream positioned at [offset]. The caller must close it. */
    fun openAt(offset: Long): InputStream
}

/** What the server is allowed to expose. Anything not returned here is invisible to clients. */
interface FileRepository {
    fun snapshot(): List<SharedFile>
    fun resolve(id: String): ResolvedFile?
}

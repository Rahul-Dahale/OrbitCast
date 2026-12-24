package com.orbitcast.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class Category {
    VIDEO, AUDIO, IMAGE, DOCUMENT, OTHER;

    companion object {
        private val documentMimes = setOf(
            "application/pdf",
            "application/msword",
            "application/rtf",
            "application/epub+zip",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        )

        fun fromMime(mime: String): Category = when {
            mime.startsWith("video/") -> VIDEO
            mime.startsWith("audio/") -> AUDIO
            mime.startsWith("image/") -> IMAGE
            mime.startsWith("text/") || mime in documentMimes -> DOCUMENT
            else -> OTHER
        }
    }
}

/** One file the Host has chosen to share. [id] is opaque and stable for a given source URI. */
@Serializable
data class SharedFile(
    val id: String,
    val name: String,
    val mime: String,
    val size: Long,
    val category: Category,
    val modified: Long,
)

@Serializable
data class ServerInfo(
    val name: String,
    val protocol: Int,
    val fileCount: Int,
    val pinRequired: Boolean = false,
)

@Serializable
data class FileListResponse(
    val files: List<SharedFile>,
)

/** A device that has recently talked to the server. */
data class ClientInfo(
    val address: String,
    val userAgent: String?,
    val lastSeenMs: Long,
)

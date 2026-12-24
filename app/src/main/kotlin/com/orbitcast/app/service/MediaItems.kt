package com.orbitcast.app.service

import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.orbitcast.core.model.SharedFile

/** A playable song. [url] may be null when the item comes from a browser that only knows ids. */
fun audioMediaItem(file: SharedFile, url: String?, artist: String?): MediaItem {
    val builder = MediaItem.Builder()
        .setMediaId(file.id)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(file.name.substringBeforeLast('.'))
                .setArtist(artist)
                .setAlbumTitle("OrbitCast")
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .build(),
        )
    if (url != null) builder.setUri(url)
    return builder.build()
}

fun folderMediaItem(id: String, title: String): MediaItem =
    MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                .setIsBrowsable(true)
                .setIsPlayable(false)
                .build(),
        )
        .build()

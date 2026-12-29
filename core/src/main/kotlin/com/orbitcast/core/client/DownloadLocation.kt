package com.orbitcast.core.client

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Where downloads go: null = Downloads/OrbitCast, "content:..." = picked folder, else a directory path. */
class DownloadLocation(private val context: Context) {
    private val prefs = context.getSharedPreferences("orbitcast_download_dir", Context.MODE_PRIVATE)
    private val _value = MutableStateFlow(prefs.getString("dir", null))
    val value: StateFlow<String?> = _value

    fun set(dir: String?) {
        prefs.edit().putString("dir", dir).apply()
        _value.value = dir
    }

    /** App folders on internal storage, SD cards and USB drives. Android deletes them on uninstall. */
    fun drives(): List<String> = context.getExternalFilesDirs(null).filterNotNull().map { it.absolutePath }

    fun label(dir: String?): String = when {
        dir == null -> "Downloads/OrbitCast"
        dir.startsWith("content:") -> Uri.parse(dir).lastPathSegment?.replace("primary:", "") ?: "Chosen folder"
        else -> "App folder on " + if (dir.startsWith("/storage/emulated")) "internal storage" else "SD card / USB"
    }
}

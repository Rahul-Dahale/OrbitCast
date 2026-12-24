package com.orbitcast.app.ui.util

import java.util.Locale

fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var i = -1
    do {
        value /= 1024
        i++
    } while (value >= 1024 && i < units.lastIndex)
    return String.format(Locale.getDefault(), "%.1f %s", value, units[i])
}

fun formatSpeed(bytesPerSecond: Long): String = formatBytes(bytesPerSecond) + "/s"

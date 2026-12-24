package com.orbitcast.core.library

import android.content.Context
import android.net.Uri

/** Persists which SAF folders/files the Host chose to share. */
class LibraryStore(context: Context) {
    private val prefs = context.getSharedPreferences("orbitcast_library", Context.MODE_PRIVATE)

    fun trees(): List<Uri> = read(KEY_TREES)
    fun files(): List<Uri> = read(KEY_FILES)

    fun addTree(uri: Uri) = add(KEY_TREES, uri)
    fun addFile(uri: Uri) = add(KEY_FILES, uri)

    fun remove(uri: Uri) {
        remove(KEY_TREES, uri)
        remove(KEY_FILES, uri)
    }

    fun clear() = prefs.edit().remove(KEY_TREES).remove(KEY_FILES).apply()

    private fun read(key: String): List<Uri> =
        prefs.getStringSet(key, emptySet()).orEmpty().map(Uri::parse)

    private fun add(key: String, uri: Uri) {
        // getStringSet's result must not be mutated, so always copy.
        val next = prefs.getStringSet(key, emptySet()).orEmpty().toMutableSet().apply { add(uri.toString()) }
        prefs.edit().putStringSet(key, next).apply()
    }

    private fun remove(key: String, uri: Uri) {
        val next = prefs.getStringSet(key, emptySet()).orEmpty().toMutableSet().apply { remove(uri.toString()) }
        prefs.edit().putStringSet(key, next).apply()
    }

    private companion object {
        const val KEY_TREES = "trees"
        const val KEY_FILES = "files"
    }
}

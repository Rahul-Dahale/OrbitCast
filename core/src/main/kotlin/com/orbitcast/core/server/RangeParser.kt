package com.orbitcast.core.server

/** Result of interpreting an HTTP `Range` request header against a file of known size. */
sealed interface RangeResult {
    /** No usable Range header: reply 200 with the whole body. */
    data object Full : RangeResult

    /** A single satisfiable byte range (inclusive on both ends): reply 206. */
    data class Partial(val start: Long, val end: Long) : RangeResult {
        val length: Long get() = end - start + 1
    }

    /** Range starts past the end of the file: reply 416. */
    data object Unsatisfiable : RangeResult
}

/**
 * Pure parser for `Range: bytes=...` (RFC 9110 §14).
 *
 * Supported: `a-b`, `a-` and suffix `-n`. A header that is malformed, uses another unit,
 * or asks for several ranges is ignored (a server may do so), which yields [RangeResult.Full].
 */
object RangeParser {
    fun parse(header: String?, size: Long): RangeResult {
        if (header.isNullOrBlank() || size <= 0) return RangeResult.Full
        val h = header.trim()
        if (!h.startsWith("bytes=", ignoreCase = true)) return RangeResult.Full

        val spec = h.substring(6).trim()
        if (spec.contains(',')) return RangeResult.Full
        val dash = spec.indexOf('-')
        if (dash < 0) return RangeResult.Full

        val first = spec.substring(0, dash).trim()
        val last = spec.substring(dash + 1).trim()

        if (first.isEmpty()) {
            // Suffix range: the final n bytes.
            val n = last.toLongOrNull() ?: return RangeResult.Full
            if (n <= 0) return RangeResult.Unsatisfiable
            return RangeResult.Partial(maxOf(0L, size - n), size - 1)
        }

        val start = first.toLongOrNull() ?: return RangeResult.Full
        if (start < 0) return RangeResult.Full
        if (start >= size) return RangeResult.Unsatisfiable

        val end = if (last.isEmpty()) {
            size - 1
        } else {
            val e = last.toLongOrNull() ?: return RangeResult.Full
            if (e < start) return RangeResult.Full
            minOf(e, size - 1)
        }
        return RangeResult.Partial(start, end)
    }
}

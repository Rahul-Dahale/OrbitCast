package com.orbitcast.core.server

import java.security.MessageDigest

/**
 * Checks the Host PIN and slows down guessing: after [maxFailures] wrong or missing PINs from one
 * address within [windowMs], that address is locked out until the window passes.
 */
class PinGate(
    private val clock: () -> Long = System::currentTimeMillis,
    private val maxFailures: Int = 8,
    private val windowMs: Long = 60_000L,
) {
    enum class Check { ALLOWED, DENIED, LOCKED }

    private val failures = HashMap<String, ArrayDeque<Long>>()

    /** [expected] null means the Host runs without a PIN, so everything is allowed. */
    @Synchronized
    fun check(address: String, expected: String?, supplied: String?): Check {
        if (expected == null) return Check.ALLOWED

        val now = clock()
        val recent = failures.getOrPut(address) { ArrayDeque() }
        while (recent.isNotEmpty() && now - recent.first() > windowMs) recent.removeFirst()
        if (recent.size >= maxFailures) return Check.LOCKED

        val ok = supplied != null &&
            MessageDigest.isEqual(expected.toByteArray(), supplied.toByteArray())
        if (ok) {
            recent.clear()
            return Check.ALLOWED
        }
        recent.addLast(now)
        return Check.DENIED
    }
}

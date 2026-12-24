package com.orbitcast.core.server

import com.orbitcast.core.server.PinGate.Check
import org.junit.Assert.assertEquals
import org.junit.Test

class PinGateTest {
    private var now = 0L
    private val gate = PinGate(clock = { now }, maxFailures = 3, windowMs = 1_000)

    @Test fun noPinConfiguredAllowsEverything() =
        assertEquals(Check.ALLOWED, gate.check("a", null, null))

    @Test fun correctPinIsAllowed() =
        assertEquals(Check.ALLOWED, gate.check("a", "123456", "123456"))

    @Test fun wrongPinIsDenied() =
        assertEquals(Check.DENIED, gate.check("a", "123456", "000000"))

    @Test fun missingPinIsDenied() =
        assertEquals(Check.DENIED, gate.check("a", "123456", null))

    @Test fun repeatedFailuresLockTheAddressEvenForTheRightPin() {
        repeat(3) { gate.check("a", "123456", "bad") }
        assertEquals(Check.LOCKED, gate.check("a", "123456", "123456"))
    }

    @Test fun otherAddressesAreNotAffected() {
        repeat(3) { gate.check("a", "123456", "bad") }
        assertEquals(Check.ALLOWED, gate.check("b", "123456", "123456"))
    }

    @Test fun lockoutExpiresAfterTheWindow() {
        repeat(3) { gate.check("a", "123456", "bad") }
        now += 1_500
        assertEquals(Check.ALLOWED, gate.check("a", "123456", "123456"))
    }

    @Test fun successClearsEarlierFailures() {
        repeat(2) { gate.check("a", "123456", "bad") }
        gate.check("a", "123456", "123456")
        repeat(2) { gate.check("a", "123456", "bad") }
        assertEquals(Check.ALLOWED, gate.check("a", "123456", "123456"))
    }
}

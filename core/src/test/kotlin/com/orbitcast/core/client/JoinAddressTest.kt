package com.orbitcast.core.client

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JoinAddressTest {
    @Test fun bareIpUsesDefaultPort() =
        assertEquals("http://192.168.1.5:8765", JoinAddress.parse("192.168.1.5"))

    @Test fun ipWithPort() =
        assertEquals("http://192.168.43.1:9000", JoinAddress.parse("192.168.43.1:9000"))

    @Test fun fullUrlFromQr() =
        assertEquals("http://10.0.0.7:8765", JoinAddress.parse("http://10.0.0.7:8765/"))

    @Test fun whitespaceIsTrimmed() =
        assertEquals("http://10.0.0.7:8765", JoinAddress.parse("  10.0.0.7  "))

    @Test fun pathAndQueryAreDropped() =
        assertEquals("http://10.0.0.7:8765", JoinAddress.parse("http://10.0.0.7:8765/api/files?x=1"))

    @Test fun qrPayloadCarriesPin() {
        val target = JoinAddress.parseTarget("http://192.168.1.5:8765/?pin=123456")
        assertEquals("http://192.168.1.5:8765", target?.baseUrl)
        assertEquals("123456", target?.pin)
    }

    @Test fun malformedPinIsDropped() =
        assertNull(JoinAddress.parseTarget("http://192.168.1.5:8765/?pin=abc")?.pin)

    @Test fun plainAddressHasNoPin() =
        assertNull(JoinAddress.parseTarget("192.168.1.5")?.pin)

    @Test fun emptyIsRejected() = assertNull(JoinAddress.parse("   "))

    @Test fun badPortIsRejected() {
        assertNull(JoinAddress.parse("10.0.0.7:abc"))
        assertNull(JoinAddress.parse("10.0.0.7:70000"))
        assertNull(JoinAddress.parse("10.0.0.7:0"))
    }

    @Test fun garbageHostIsRejected() = assertNull(JoinAddress.parse("not a host!"))
}

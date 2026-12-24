package com.orbitcast.core.server

import org.junit.Assert.assertEquals
import org.junit.Test

class RangeParserTest {
    private val size = 1000L

    @Test fun noHeaderIsFull() = assertEquals(RangeResult.Full, RangeParser.parse(null, size))

    @Test fun closedRange() =
        assertEquals(RangeResult.Partial(0, 499), RangeParser.parse("bytes=0-499", size))

    @Test fun openEndedRange() =
        assertEquals(RangeResult.Partial(500, 999), RangeParser.parse("bytes=500-", size))

    @Test fun suffixRange() =
        assertEquals(RangeResult.Partial(900, 999), RangeParser.parse("bytes=-100", size))

    @Test fun suffixLargerThanFileReturnsWholeFile() =
        assertEquals(RangeResult.Partial(0, 999), RangeParser.parse("bytes=-5000", size))

    @Test fun endIsClampedToFileSize() =
        assertEquals(RangeResult.Partial(990, 999), RangeParser.parse("bytes=990-5000", size))

    @Test fun startPastEndIsUnsatisfiable() =
        assertEquals(RangeResult.Unsatisfiable, RangeParser.parse("bytes=1000-", size))

    @Test fun zeroSuffixIsUnsatisfiable() =
        assertEquals(RangeResult.Unsatisfiable, RangeParser.parse("bytes=-0", size))

    @Test fun multiRangeIsIgnored() =
        assertEquals(RangeResult.Full, RangeParser.parse("bytes=0-10,20-30", size))

    @Test fun otherUnitIsIgnored() =
        assertEquals(RangeResult.Full, RangeParser.parse("items=0-10", size))

    @Test fun garbageIsIgnored() =
        assertEquals(RangeResult.Full, RangeParser.parse("bytes=abc-def", size))

    @Test fun invertedRangeIsIgnored() =
        assertEquals(RangeResult.Full, RangeParser.parse("bytes=50-10", size))

    @Test fun lengthIsInclusive() =
        assertEquals(500L, (RangeParser.parse("bytes=0-499", size) as RangeResult.Partial).length)
}

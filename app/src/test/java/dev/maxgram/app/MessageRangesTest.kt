package dev.maxgram.app

import dev.maxgram.app.core.rust.MessageRanges
import dev.maxgram.app.core.rust.MessageTimeRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageRangesTest {
    @Test
    fun mergeAndCoveragePreventJumpingOverHistoryHoles() {
        var ranges = MessageRanges.EMPTY
        val tail = MessageRanges.coverageOfFetch(
            fromTimeMs = 10_000L,
            forward = 0,
            backward = 50,
            times = (9_000L..9_900L step 100L).toList(), // fewer than 50 -> reached start=0?
        )!!
        assertEquals(0L, tail.start)
        assertEquals(10_000L, tail.end)

        // Two separated ranges with a gap [3000..7000]
        ranges = ranges
            .merge(MessageTimeRange(1_000L, 3_000L))
            .merge(MessageTimeRange(7_000L, 10_000L))
        assertEquals(2, ranges.ranges.size)

        // Page crossing into the gap is rejected by coversOlderPage
        assertFalse(
            ranges.coversOlderPage(
                edgeTimeMs = 7_500L,
                pageTimes = listOf(6_500L, 7_100L),
                limit = 2,
            ),
        )

        // Contiguous page inside [7000..10000] is accepted
        assertTrue(
            ranges.coversOlderPage(
                edgeTimeMs = 9_000L,
                pageTimes = listOf(7_200L, 8_100L),
                limit = 2,
            ),
        )
    }
}

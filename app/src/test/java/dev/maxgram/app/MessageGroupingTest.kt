package dev.maxgram.app

import dev.maxgram.app.feature.chat.GroupingInput
import dev.maxgram.app.feature.chat.MessageGrouping
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class MessageGroupingTest {
    @Test
    fun groupsConsecutiveSameSenderWithinGapAndSplitsOnDateOrSenderChange() {
        val day1Base = 1_700_000_000_000L
        val day2Base = day1Base + 86_400_000L

        val items = listOf(
            GroupingInput(1, senderId = 10, timeMs = day1Base),
            GroupingInput(2, senderId = 10, timeMs = day1Base + 30_000),
            GroupingInput(3, senderId = 10, timeMs = day1Base + 300_000),
            GroupingInput(4, senderId = 20, timeMs = day1Base + 310_000),
            GroupingInput(5, senderId = 20, timeMs = day2Base),
        )

        val meta = MessageGrouping.compute(items, zoneId = ZoneOffset.UTC)
        assertEquals(5, meta.size)

        // 0: first of day1 and group [0,1]
        assertTrue(meta[0].showDateHeader)
        assertTrue(meta[0].isFirstInGroup)
        assertFalse(meta[0].isLastInGroup)

        // 1: last of group [0,1] because item 2 exceeds 3-min gap
        assertFalse(meta[1].showDateHeader)
        assertFalse(meta[1].isFirstInGroup)
        assertTrue(meta[1].isLastInGroup)

        // 2: singleton group before sender changes to 20
        assertTrue(meta[2].isFirstInGroup)
        assertTrue(meta[2].isLastInGroup)

        // 3: singleton group before date changes
        assertFalse(meta[3].showDateHeader)
        assertTrue(meta[3].isFirstInGroup)
        assertTrue(meta[3].isLastInGroup)

        // 4: new day forces new date header + new group even with same sender
        assertTrue(meta[4].showDateHeader)
        assertTrue(meta[4].isFirstInGroup)
        assertTrue(meta[4].isLastInGroup)
    }

    @Test
    fun incrementalGroupingUpdatesOnlyChangedMessageAndNeighbors() {
        val initial = listOf(
            GroupingInput(1L, 10L, 10_000L),
            GroupingInput(2L, 10L, 20_000L),
            GroupingInput(3L, 10L, 30_000L),
            GroupingInput(4L, 20L, 40_000L),
        )
        val initialMeta = MessageGrouping.compute(initial, ZoneOffset.UTC)
        val updated = listOf(
            GroupingInput(1L, 10L, 10_000L),
            GroupingInput(2L, 10L, 300_000L),
            GroupingInput(3L, 10L, 320_000L),
            GroupingInput(4L, 20L, 400_000L),
        )
        val incremental = MessageGrouping.updateIncremental(initial, initialMeta, updated, ZoneOffset.UTC)
        val full = MessageGrouping.compute(updated, ZoneOffset.UTC)
        assertEquals(full, incremental)
    }
}

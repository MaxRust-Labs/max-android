package dev.maxgram.app

import dev.maxgram.app.feature.chat.searchTargetIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchTargetIndexTest {
    @Test fun exactIdMapsToReversedIndex() {
        assertEquals(2, searchTargetIndex(listOf(10L, 20L, 30L), 10L))
        assertEquals(0, searchTargetIndex(listOf(10L, 20L, 30L), 30L))
    }
    @Test fun missingIdDoesNotScrollToDifferentMessage() {
        assertNull(searchTargetIndex(listOf(10L, 20L, 30L), 25L))
    }
}

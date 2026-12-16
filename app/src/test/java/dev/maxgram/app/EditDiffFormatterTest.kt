package dev.maxgram.app

import dev.maxgram.app.feature.chat.DiffKind
import dev.maxgram.app.feature.chat.EditDiffFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EditDiffFormatterTest {
    @Test
    fun producesReadableWordDiffWithRemovedAndAddedSegments() {
        val segments = EditDiffFormatter.diff(
            oldText = "Привет старый мир",
            newText = "Привет новый мир",
        )

        assertTrue(segments.any { it.kind == DiffKind.UNCHANGED && it.text.contains("Привет") })
        assertTrue(segments.any { it.kind == DiffKind.REMOVED && it.text == "старый" })
        assertTrue(segments.any { it.kind == DiffKind.ADDED && it.text == "новый" })
        assertTrue(segments.any { it.kind == DiffKind.UNCHANGED && it.text.contains("мир") })
    }

    @Test
    fun identicalStringsReturnSingleUnchangedSegment() {
        val segments = EditDiffFormatter.diff("без правок", "без правок")
        assertEquals(1, segments.size)
        assertEquals(DiffKind.UNCHANGED, segments[0].kind)
        assertEquals("без правок", segments[0].text)
    }
}

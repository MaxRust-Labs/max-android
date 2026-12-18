package dev.maxgram.app

import dev.maxgram.app.feature.chat.ChatScrollCandidate
import dev.maxgram.app.feature.chat.ChatScrollMemory
import dev.maxgram.app.feature.chat.ChatScrollPoint
import dev.maxgram.app.feature.chat.ScrollAnchorKind
import dev.maxgram.app.feature.chat.ScrollAnchorPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.nio.file.Files

class ChatScrollMemoryTest {
    @Test
    fun scrollMemoryPersistsOnFlushClearsNearBottomAndIsolatesAccounts() {
        val dir = Files.createTempDirectory("scroll-mem-test").toFile()
        try {
            val file = dir.resolve("scroll_memory.json")
            val mem = ChatScrollMemory(file)

            mem.remember(
                accountId = 10L,
                chatId = 500L,
                point = ChatScrollPoint("cid:500:1", 42L, 50_000L, 24),
                distanceFromBottomPx = 600,
                bottomClearThresholdPx = 300,
            )
            mem.remember(
                accountId = 20L,
                chatId = 500L,
                point = ChatScrollPoint("id:500:99", 99L, 80_000L, 12),
                distanceFromBottomPx = 600,
                bottomClearThresholdPx = 300,
            )
            mem.persistAllDirty()

            val reloaded = ChatScrollMemory(file)
            assertEquals(42L, reloaded.get(10L, 500L)?.messageId)
            assertEquals(24, reloaded.get(10L, 500L)?.offsetPx)
            assertEquals(99L, reloaded.get(20L, 500L)?.messageId)

            // Scrolling within <= 120 dp threshold clears saved position for that chat only.
            reloaded.remember(
                accountId = 10L,
                chatId = 500L,
                point = ChatScrollPoint("id:500:50", 50L, 55_000L, 0),
                distanceFromBottomPx = 100,
                bottomClearThresholdPx = 300,
            )
            assertNull(reloaded.get(10L, 500L))
            assertEquals(99L, reloaded.get(20L, 500L)?.messageId)

            reloaded.forgetAccount(20L)
            assertNull(reloaded.get(20L, 500L))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun scrollAnchorPolicyRespectsPriorityAndFallsBackWhenAnchorDeleted() {
        val candidates = listOf(
            ChatScrollCandidate("id:100:1", 1L, 1_000L),
            ChatScrollCandidate("id:100:2", 2L, 2_000L),
            ChatScrollCandidate("id:100:4", 4L, 4_000L),
            ChatScrollCandidate("id:100:5", 5L, 5_000L),
        )
        val savedDeleted = ChatScrollPoint("id:100:3", 3L, 3_100L, 18)

        val defaultPolicy = ScrollAnchorPolicy()
        val unreadWins = defaultPolicy.resolve(
            chronological = candidates,
            explicitTargetId = null,
            firstUnreadId = 4L,
            savedPoint = savedDeleted,
        )
        assertEquals(ScrollAnchorKind.FIRST_UNREAD, unreadWins.kind)
        assertEquals(2, unreadWins.index)

        val savedFirstPolicy = ScrollAnchorPolicy(ScrollAnchorPolicy.SAVED_FIRST_ORDER)
        val fallbackNearest = savedFirstPolicy.resolve(
            chronological = candidates,
            explicitTargetId = null,
            firstUnreadId = 5L,
            savedPoint = savedDeleted,
        )
        assertEquals(ScrollAnchorKind.SAVED_POSITION, fallbackNearest.kind)
        // Nearest to deleted time 3_100ms is id=4 (time 4_000ms, index 2).
        assertEquals(2, fallbackNearest.index)
        assertEquals(18, fallbackNearest.offsetPx)
    }
}

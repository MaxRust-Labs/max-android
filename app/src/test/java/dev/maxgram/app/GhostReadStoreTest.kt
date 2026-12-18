package dev.maxgram.app

import dev.maxgram.app.core.stealth.GhostModeConfig
import dev.maxgram.app.core.stealth.GhostModePolicy
import dev.maxgram.app.core.stealth.GhostReadStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.nio.file.Files

class GhostReadStoreTest {
    @Test
    fun ghostRead15To0To3PersistsAndNeverAllowsNetworkReadMark() {
        val dir = Files.createTempDirectory("ghost-read-test").toFile()
        try {
            val file = dir.resolve("ghost_reads.json")
            val store = GhostReadStore(file)
            val accountId = 101L
            val chatId = 505L

            // Ghost policy blocks network markRead
            assertFalse(
                GhostModePolicy.shouldSendReadMark(
                    GhostModeConfig(globalEnabled = true, hideReadReceipts = true),
                    chatId,
                ),
            )

            // User opens chat with 15 unread in Ghost mode -> reads locally to 0 left
            store.noteLocalRead(
                accountId = accountId,
                chatId = chatId,
                messageId = 9015L,
                markMs = 15_000L,
                left = 0,
                serverUnread = 15,
            )
            assertEquals(0, store.effectiveUnread(accountId, chatId, serverUnread = 15))

            // 3 new messages arrive on server -> serverUnread becomes 18 -> display becomes 3
            store.noteServer(accountId, chatId, serverUnread = 18)
            assertEquals(3, store.effectiveUnread(accountId, chatId, serverUnread = 18))

            // Reload from disk preserves 3 unread
            val reloaded = GhostReadStore(file)
            assertEquals(3, reloaded.effectiveUnread(accountId, chatId, serverUnread = 18))

            // Repeating server snapshot keeps 3
            reloaded.noteServer(accountId, chatId, serverUnread = 18)
            assertEquals(3, reloaded.effectiveUnread(accountId, chatId, serverUnread = 18))

            // Manual markRead clears ghost entry
            reloaded.markRevealed(accountId, chatId, 20_000L)
            reloaded.forget(accountId, chatId)
            assertNull(reloaded.of(accountId, chatId))
        } finally {
            dir.deleteRecursively()
        }
    }
}

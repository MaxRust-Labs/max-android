package dev.maxgram.app

import dev.maxgram.app.feature.chat.loadRecentChatHistory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Test

class RecentChatHistoryTest {
    @Test
    fun oneCachedStickerStillFetchesPageBackwardsFromNow() = runTest {
        val calls = mutableListOf<String>()
        val now = 1_798_000_000_000L
        val recent = loadRecentChatHistory(
            readLocal = {
                calls += "local"
                listOf("cached sticker")
            },
            fetchBefore = { cursor ->
                calls += "remote:$cursor"
                listOf("first real message", "latest real message")
            },
            nowMillis = { now },
        )

        assertEquals(listOf("local", "remote:$now"), calls)
        assertEquals(listOf("first real message", "latest real message"), recent)
    }

    @Test
    fun localStorageFailureDoesNotPreventRemoteHydration() = runTest {
        val recent = loadRecentChatHistory(
            readLocal = { error("Local store is unavailable") },
            fetchBefore = { listOf("remote message") },
            nowMillis = { 1_798_000_000_000L },
        )

        assertEquals(listOf("remote message"), recent)
    }

    @Test
    fun emptyRemotePageKeepsCachedMessages() = runTest {
        val recent = loadRecentChatHistory(
            readLocal = { listOf("local message") },
            fetchBefore = { emptyList() },
        )

        assertEquals(listOf("local message"), recent)
    }

    @Test
    fun remoteFailureIsNotReportedAsAnEmptyPage() = runTest {
        val failure = IllegalStateException("History request failed")
        val caught = runCatching {
            loadRecentChatHistory(
                readLocal = { listOf("local message") },
                fetchBefore = { throw failure },
            )
        }.exceptionOrNull()

        assertSame(failure, caught)
    }

    @Test
    fun cancellationDuringLocalLoadDoesNotStartRemoteRequest() = runTest {
        val cancellation = CancellationException("screen closed")
        var requested = false
        val caught = runCatching {
            loadRecentChatHistory(
                readLocal = { throw cancellation },
                fetchBefore = {
                    requested = true
                    listOf("unexpected")
                },
            )
        }.exceptionOrNull()

        assertSame(cancellation, caught)
        assertFalse(requested)
    }
}

package dev.maxgram.app

import dev.maxgram.app.core.rust.MessageRepository
import dev.maxgram.app.core.rust.MessageStoreBackend
import dev.maxgram.app.core.rust.stableMessageKey
import dev.maxgram.app.core.rust.uniffi.MessageCursorDto
import dev.maxgram.app.core.rust.uniffi.MessageDto
import dev.maxgram.app.core.rust.uniffi.ReactionCounterDto
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageRepositoryTest {
    private fun msg(
        id: Long,
        timeMs: Long,
        text: String = "msg-$id",
        cid: Long? = null,
        seq: Long = id.coerceAtLeast(0L),
        sendStatus: String = "sent",
        updateTimeMs: Long? = null,
        isEdited: Boolean = false,
        editCount: Int = 0,
        deletedRemotelyAt: Long? = null,
        reactions: List<ReactionCounterDto> = emptyList(),
    ) = MessageDto(
        id = id,
        cid = cid,
        seq = seq,
        chatId = 100L,
        senderId = 1L,
        senderName = "User",
        isOutgoing = false,
        timeMs = timeMs,
        updateTimeMs = updateTimeMs,
        text = text,
        decryptedText = null,
        isE2ee = false,
        isEdited = isEdited,
        editCount = editCount,
        deletedRemotelyAt = deletedRemotelyAt,
        sendStatus = sendStatus,
        isRead = true,
        replyToId = null,
        replySenderName = null,
        replyPreview = null,
        forwardFromName = null,
        attaches = emptyList(),
        reactions = reactions,
        rawJson = "{}",
    )

    private class FakeBackend(
        private val allMessages: List<MessageDto>,
    ) : MessageStoreBackend {
        override suspend fun getMessagesLocalBeforeCursor(
            chatId: Long,
            cursor: MessageCursorDto?,
            limit: Long,
        ): List<MessageDto> {
            val filtered = if (cursor == null) {
                allMessages
            } else {
                allMessages.filter {
                    it.timeMs < cursor.timeMs ||
                        (
                            it.timeMs == cursor.timeMs && (
                                it.seq < cursor.seq ||
                                    (it.seq == cursor.seq && it.id < cursor.messageId)
                                )
                            )
                }
            }
            return filtered.takeLast(limit.toInt())
        }

        override suspend fun getMessagesLocalAfterCursor(
            chatId: Long,
            cursor: MessageCursorDto,
            limit: Long,
        ): List<MessageDto> = allMessages.filter {
            it.timeMs > cursor.timeMs ||
                (
                    it.timeMs == cursor.timeMs && (
                        it.seq > cursor.seq ||
                            (it.seq == cursor.seq && it.id > cursor.messageId)
                        )
                    )
        }.take(limit.toInt())

        override suspend fun fetchChatHistory(
            chatId: Long,
            fromMs: Long,
            backward: Int,
            forward: Int,
        ): List<MessageDto> =
            allMessages.filter { it.timeMs < fromMs }.takeLast(backward)
    }

    @Test
    fun reactionAndDeleteIn500MessageHistoryPreserveAllOtherRowsAndOrder() = runTest {
        val total = 500
        val history = (1..total).map { i -> msg(id = i.toLong(), timeMs = i * 1000L) }
        val repo = MessageRepository(
            backendProvider = { FakeBackend(history) },
            pageSize = 50,
            maxInMemoryWindow = 600,
            nowMillis = { 999_999_999L },
        )

        repo.openChat(100L)
        repeat(9) {
            assertTrue(repo.loadOlder(100L, canFetchRemote = true))
        }
        assertEquals(500, repo.snapshot(100L).size)

        // Apply reaction to an older message (#120) and preserved delete to #250.
        val reaction = listOf(ReactionCounterDto(emoji = "🔥", count = 1, isMine = true))
        repo.applyReactions(100L, 120L, reaction)
        repo.applyMessagesDeleted(
            chatId = 100L,
            messageIds = listOf(250L),
            preserved = true,
            deletedAtMs = 777_000L,
        )

        val afterPreserved = repo.snapshot(100L)
        assertEquals(500, afterPreserved.size)
        assertEquals(120L, afterPreserved[119].id)
        assertEquals(reaction, afterPreserved[119].reactions)
        assertEquals(250L, afterPreserved[249].id)
        assertEquals(777_000L, afterPreserved[249].deletedRemotelyAt)

        // Hard delete #300 removes only #300 and retains all other 499 items.
        val anchorId = 420L
        val anchorIndexBefore = afterPreserved.indexOfFirst { it.id == anchorId }
        assertTrue(anchorIndexBefore >= 0)

        repo.applyMessagesDeleted(
            chatId = 100L,
            messageIds = listOf(300L),
            preserved = false,
            deletedAtMs = 0L,
        )
        val afterHardDelete = repo.snapshot(100L)
        assertEquals(499, afterHardDelete.size)
        assertFalse(afterHardDelete.any { it.id == 300L })
        assertEquals(1L, afterHardDelete.first().id)
        assertEquals(500L, afterHardDelete.last().id)
        // Anchor #420 shifted down by exactly 1 removed message above it.
        assertEquals(anchorIndexBefore - 1, afterHardDelete.indexOfFirst { it.id == anchorId })
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun editArrivingDuringInFlightPageLoadIsNotOverwrittenByStaleHistory() = runTest {
        val gate = CompletableDeferred<Unit>()
        var gateOnOlder = false
        val staleHistory = (1..40).map { i ->
            msg(id = i.toLong(), timeMs = i * 1000L, text = "stale-$i")
        }
        val gatedBackend = object : MessageStoreBackend {
            override suspend fun getMessagesLocalBeforeCursor(
                chatId: Long,
                cursor: MessageCursorDto?,
                limit: Long,
            ): List<MessageDto> =
                if (cursor == null) {
                    staleHistory.takeLast(20)
                } else {
                    emptyList()
                }

            override suspend fun getMessagesLocalAfterCursor(
                chatId: Long,
                cursor: MessageCursorDto,
                limit: Long,
            ): List<MessageDto> = emptyList()

            override suspend fun fetchChatHistory(
                chatId: Long,
                fromMs: Long,
                backward: Int,
                forward: Int,
            ): List<MessageDto> {
                if (gateOnOlder) gate.await()
                return staleHistory.filter { it.timeMs < fromMs }.takeLast(backward)
            }
        }
        val repo = MessageRepository(
            backendProvider = { gatedBackend },
            pageSize = 20,
            maxInMemoryWindow = 600,
        )
        repo.openChat(100L) // loads 21..40

        gateOnOlder = true
        val olderJob = async { repo.loadOlder(100L, canFetchRemote = true) }
        runCurrent() // suspends inside fetchChatHistory on gate.await()

        // Live edit for message #15 arrives while remote fetchChatHistory is in flight.
        repo.upsertMessage(
            100L,
            msg(
                id = 15L,
                timeMs = 15_000L,
                text = "edited-while-loading",
                updateTimeMs = 999_000L,
                isEdited = true,
                editCount = 1,
            ),
        )
        gate.complete(Unit)
        assertTrue(olderJob.await())

        val found = repo.snapshot(100L).first { it.id == 15L }
        assertEquals("edited-while-loading", found.text)
        assertTrue(found.isEdited)
        assertEquals(1, found.editCount)
    }

    @Test
    fun duplicateTextSendsKeepDistinctRowsWhileEarlyAckAndRepeatsMergeByCid() {
        val repo = MessageRepository(backendProvider = { null })

        // Two taps with identical text and timestamp get distinct cids -> two rows.
        val firstPending = msg(id = 0L, cid = 1001L, timeMs = 5_000L, text = "Ок", sendStatus = "pending")
        val secondPending = msg(id = 0L, cid = 1002L, timeMs = 5_000L, text = "Ок", sendStatus = "pending")
        repo.upsertMessage(100L, firstPending)
        repo.upsertMessage(100L, secondPending)
        assertEquals(2, repo.snapshot(100L).size)
        val firstKey = stableMessageKey(firstPending)
        val secondKey = stableMessageKey(secondPending)
        assertFalse(firstKey == secondKey)

        // Early ACK (NewMessage push) arrives before MsgSendResponse, then OutboxConfirmed repeats.
        val confirmedFirst = msg(id = 9001L, cid = 1001L, timeMs = 5_005L, text = "Ок", sendStatus = "sent")
        repo.upsertMessage(100L, confirmedFirst)
        repo.applyOutboxConfirmed(100L, 1001L, confirmedFirst)

        val snapshot = repo.snapshot(100L)
        assertEquals(2, snapshot.size)
        val updatedFirst = snapshot.first { it.cid == 1001L }
        assertEquals(9001L, updatedFirst.id)
        assertEquals("sent", updatedFirst.sendStatus)
        assertEquals(firstKey, stableMessageKey(updatedFirst))
    }

    @Test
    fun equalTimestampsAcross501MessagesPageCleanlyAndDeferredHoldsBottom() = runTest {
        val sharedTs = 1_750_000_000_000L
        val history = (1..501).map { i -> msg(id = i.toLong(), timeMs = sharedTs) }
        val repo = MessageRepository(
            backendProvider = { FakeBackend(history) },
            pageSize = 50,
            maxInMemoryWindow = 600,
        )

        repo.openChat(100L)
        assertEquals(50, repo.snapshot(100L).size)
        repeat(10) {
            repo.loadOlder(100L, canFetchRemote = true)
        }
        assertEquals(501, repo.snapshot(100L).size)
        assertEquals((1L..501L).toList(), repo.snapshot(100L).map { it.id })

        // Reading older history defers new incoming messages without shifting the snapshot.
        repo.setReadingOlder(100L, true)
        repo.upsertMessage(100L, msg(id = 502L, timeMs = sharedTs + 1_000L, text = "deferred"))
        assertEquals(501, repo.snapshot(100L).size)
        assertEquals(1, repo.deferredCountByChat.value[100L])

        // Returning to bottom flushes deferred messages cleanly.
        repo.setReadingOlder(100L, false)
        assertEquals(502, repo.snapshot(100L).size)
        assertEquals(null, repo.deferredCountByChat.value[100L])
    }

    @Test
    fun fresherMergeReplacesStaleMessageWithoutDroppingAntiDelete() = runTest {
        val stale = msg(
            id = 42L,
            timeMs = 5_000L,
            text = "original",
            deletedRemotelyAt = 9_000L,
        )
        val edited = msg(
            id = 42L,
            timeMs = 5_000L,
            text = "edited text",
            updateTimeMs = 8_000L,
            isEdited = true,
            editCount = 1,
        )
        val repo = MessageRepository(backendProvider = { null })
        repo.mergeIntoChat(100L, listOf(stale))
        repo.mergeIntoChat(100L, listOf(edited))

        val result = repo.snapshot(100L)
        assertEquals(1, result.size)
        assertEquals("edited text", result[0].text)
        assertTrue(result[0].isEdited)
        assertEquals(1, result[0].editCount)
        assertEquals(9_000L, result[0].deletedRemotelyAt)
    }

    @Test
    fun slidingWindowTrimsBottomAndReloadsNewerOnScrollDown() = runTest {
        val history = (1..120).map { i -> msg(id = i.toLong(), timeMs = i * 1000L) }
        val repo = MessageRepository(
            backendProvider = { FakeBackend(history) },
            pageSize = 30,
            maxInMemoryWindow = 60,
            nowMillis = { 999_999L },
        )

        repo.openChat(100L)
        assertEquals(30, repo.snapshot(100L).size)
        assertNull(repo.hasMoreNewerByChat.value[100L].takeIf { it == true })

        repo.loadOlder(100L, canFetchRemote = true)
        assertEquals(60, repo.snapshot(100L).size)

        // Next older page loads 31..60 -> exceeds 60 window -> trims bottom (91..120) and marks hasMoreNewer = true
        repo.loadOlder(100L, canFetchRemote = true)
        assertEquals(60, repo.snapshot(100L).size)
        assertEquals(31L, repo.snapshot(100L).first().id)
        assertEquals(90L, repo.snapshot(100L).last().id)
        assertTrue(repo.hasMoreNewerByChat.value[100L] == true)

        // Scroll back down loads newer messages (91..120)
        assertTrue(repo.loadNewer(100L))
        assertEquals(120L, repo.snapshot(100L).last().id)
    }

    @Test
    fun readPreviewRemoteQueriesFromCurrentTimeNotEpoch() = runTest {
        val history = (1..10).map { i -> msg(id = i.toLong(), timeMs = i * 1_000L) }
        val recordedFrom = mutableListOf<Long>()
        val backend = object : MessageStoreBackend {
            override suspend fun getMessagesLocalBeforeCursor(
                chatId: Long,
                cursor: MessageCursorDto?,
                limit: Long,
            ): List<MessageDto> = emptyList()

            override suspend fun getMessagesLocalAfterCursor(
                chatId: Long,
                cursor: MessageCursorDto,
                limit: Long,
            ): List<MessageDto> = emptyList()

            override suspend fun fetchChatHistory(
                chatId: Long,
                fromMs: Long,
                backward: Int,
                forward: Int,
            ): List<MessageDto> {
                recordedFrom += fromMs
                return history.filter { it.timeMs < fromMs }.takeLast(backward)
            }
        }
        val fixedNow = 1_750_000_000_000L
        val repo = MessageRepository(
            backendProvider = { backend },
            nowMillis = { fixedNow },
        )

        val preview = repo.readPreviewRemote(chatId = 100L, limit = 25)
        assertEquals(listOf(fixedNow), recordedFrom)
        assertEquals(10, preview.size)
        // Does not invent an open chat timeline if chat was never opened.
        assertTrue(repo.snapshot(100L).isEmpty())
    }
}

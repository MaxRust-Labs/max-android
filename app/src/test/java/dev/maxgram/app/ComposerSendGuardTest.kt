package dev.maxgram.app

import dev.maxgram.app.core.rust.refreshAfterAcceptedMessage
import dev.maxgram.app.feature.chat.ComposerSendGuard
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposerSendGuardTest {
    @Test
    fun failedSendRetainsTextAndReplyAndRetryClearsThem() = runTest {
        val guard = ComposerSendGuard()
        var draft: Pair<String, Long?> = "draft" to 42L
        val clear = { draft = "" to null }
        val failure = runCatching {
            guard.submit(guard.snapshot(), send = { error("Offline") }, onUnchangedSuccess = clear)
        }

        assertTrue(failure.isFailure)
        assertEquals("draft" to 42L, draft)

        val sent = mutableListOf<Pair<String, Long?>>()
        guard.submit(guard.snapshot(), send = { sent.add(draft) }, onUnchangedSuccess = clear)

        assertEquals(listOf("draft" to 42L), sent)
        assertEquals("" to null, draft)
    }

    @Test
    fun successfulSendDoesNotClearNewerTextOrReply() = runTest {
        val guard = ComposerSendGuard()
        val started = CompletableDeferred<Unit>()
        val delivered = CompletableDeferred<Unit>()
        var draft: Pair<String, Long?> = "first" to 42L
        val submitting = launch {
            guard.submit(
                revision = guard.snapshot(),
                send = {
                    started.complete(Unit)
                    delivered.await()
                },
                onUnchangedSuccess = { draft = "" to null },
            )
        }

        started.await()
        draft = "next" to 7L
        guard.noteDraftChange()

        delivered.complete(Unit)
        submitting.join()
        assertEquals("next" to 7L, draft)
    }

    @Test
    fun failedListRefreshDoesNotOfferToResendAcceptedMessage() = runTest {
        val guard = ComposerSendGuard()
        var draft = "accepted once"
        var accepted = 0
        var refreshFailures = 0

        guard.submit(
            revision = guard.snapshot(),
            send = {
                accepted++
                refreshAfterAcceptedMessage(
                    refresh = { error("Local list unavailable") },
                    onFailure = { refreshFailures++ },
                )
            },
            onUnchangedSuccess = { draft = "" },
        )

        assertEquals(1, accepted)
        assertEquals(1, refreshFailures)
        assertEquals("", draft)
    }
}

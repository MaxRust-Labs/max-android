package dev.maxgram.app

import dev.maxgram.app.core.prefs.DraftStore
import dev.maxgram.app.feature.chat.ui.computeEnterTransitionFrame
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class DraftStoreTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun debouncedSaveAndFlushIsolateByAccountAndChat() = runTest {
        val file = tempFolder.newFile("drafts.json")
        var now = 1_000L
        val store = DraftStore(file = file, debounceMs = 400L, clockMs = { now })

        store.scheduleSave(this, accountId = 10L, chatId = 100L, text = "first", replyToMessageId = 7L)
        store.scheduleSave(this, accountId = 10L, chatId = 100L, text = "updated draft", replyToMessageId = 8L)
        store.scheduleSave(this, accountId = 20L, chatId = 100L, text = "other account")

        advanceTimeBy(450L)

        val reloaded = DraftStore(file = file)
        val draftA = reloaded.load(10L, 100L)
        val draftB = reloaded.load(20L, 100L)
        assertEquals("updated draft", draftA?.text)
        assertEquals(8L, draftA?.replyToMessageId)
        assertEquals("other account", draftB?.text)
    }

    @Test
    fun e2eeChatNeverPersistsPlaintextDraft() = runTest {
        val file = tempFolder.newFile("drafts.json")
        val store = DraftStore(file = file, debounceMs = 100L)

        store.scheduleSave(this, accountId = 1L, chatId = 55L, text = "secret text", isE2ee = true)
        advanceTimeBy(200L)
        store.flush()

        val reloaded = DraftStore(file = file)
        assertNull(reloaded.load(1L, 55L, isE2ee = true))
        assertNull(reloaded.load(1L, 55L, isE2ee = false))
    }

    @Test
    fun clearBeforeSendPreservesLaterTypedDraftEvenOnFlush() = runTest {
        val file = tempFolder.newFile("drafts.json")
        val store = DraftStore(file = file, debounceMs = 400L)

        store.scheduleSave(this, accountId = 1L, chatId = 99L, text = "first message")
        advanceTimeBy(450L)

        // Synchronously clear prior snapshot right when Send begins:
        store.clear(1L, 99L)
        assertNull(DraftStore(file = file).load(1L, 99L))

        // User starts typing next message immediately while first send is in flight:
        store.scheduleSave(this, accountId = 1L, chatId = 99L, text = "second message")
        store.flush()

        assertEquals("second message", DraftStore(file = file).load(1L, 99L)?.text)
    }

    @Test
    fun textMessageEnterCurveMatchesTelegramInterpolators() {
        val start = computeEnterTransitionFrame(0f)
        assertEquals(1.125f, start.scale, 1e-4f)
        assertEquals(0f, start.bubbleAlpha, 1e-4f)

        val mid = computeEnterTransitionFrame(0.2f)
        assertEquals(0.5f, mid.bubbleAlpha, 1e-4f)
        assertTrue(mid.xProgress > mid.yProgress)
        assertTrue(mid.scale in 1.0f..1.125f)

        val alphaFull = computeEnterTransitionFrame(0.4f)
        assertEquals(1.0f, alphaFull.bubbleAlpha, 1e-4f)

        val end = computeEnterTransitionFrame(1f)
        assertEquals(1.0f, end.scale, 1e-4f)
        assertEquals(1.0f, end.yProgress, 1e-4f)
        assertEquals(1.0f, end.xProgress, 1e-4f)
        assertEquals(1.0f, end.bubbleAlpha, 1e-4f)
    }
}

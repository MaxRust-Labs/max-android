package dev.maxgram.app

import dev.maxgram.app.feature.chatlist.ChatPreviewLoader
import dev.maxgram.app.feature.chatlist.ChatPreviewState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatPreviewLoaderTest {
    @Test
    fun lateResultCannotReplaceNewlySelectedChat() = runTest {
        val oldResult = CompletableDeferred<List<String>>()
        val loader = ChatPreviewLoader<String, String>(
            scope = this,
            loadLocal = { chat -> if (chat == "A") emptyList() else listOf("message from B") },
            loadRemote = { chat ->
                if (chat == "A") {
                    withContext(NonCancellable) {
                        oldResult.await()
                    }
                } else {
                    listOf("message from B")
                }
            },
        )

        loader.open("A")
        runCurrent()
        assertTrue(loader.state.value.loading)

        loader.open("B")
        runCurrent()
        assertEquals(ChatPreviewState("B", listOf("message from B")), loader.state.value)

        oldResult.complete(listOf("late message from A"))
        runCurrent()
        assertEquals(ChatPreviewState("B", listOf("message from B")), loader.state.value)
    }

    @Test
    fun dismissKeepsPreviewEmptyAfterLateResult() = runTest {
        val lateResult = CompletableDeferred<List<String>>()
        val loader = ChatPreviewLoader<String, String>(
            scope = this,
            loadLocal = { emptyList() },
            loadRemote = { withContext(NonCancellable) { lateResult.await() } },
        )

        loader.open("A")
        runCurrent()
        loader.dismiss()
        lateResult.complete(listOf("late message"))
        runCurrent()

        assertEquals(ChatPreviewState<String, String>(), loader.state.value)
    }

    @Test
    fun failedLocalLoadFallsBackToRemote() = runTest {
        val loader = ChatPreviewLoader<String, String>(
            scope = this,
            loadLocal = { error("Local cache unavailable") },
            loadRemote = { chat -> listOf("message from $chat") },
        )

        loader.open("B")
        runCurrent()

        assertEquals(ChatPreviewState("B", listOf("message from B")), loader.state.value)
    }

    @Test
    fun partialLocalCacheStillRefreshesFromRemote() = runTest {
        val remoteGate = CompletableDeferred<List<String>>()
        val loader = ChatPreviewLoader<String, String>(
            scope = this,
            loadLocal = { (1..25).map { "old-$it" } },
            loadRemote = { remoteGate.await() },
        )

        loader.open("C")
        runCurrent()
        // Immediately shows cached messages while revalidating latest in background
        assertEquals(25, loader.state.value.messages.size)
        assertTrue(loader.state.value.refreshingRemote)
        assertEquals(false, loader.state.value.loading)

        remoteGate.complete(listOf("latest-21:24"))
        runCurrent()
        assertEquals(listOf("latest-21:24"), loader.state.value.messages)
        assertEquals(false, loader.state.value.refreshingRemote)
        assertNull(loader.state.value.error)
    }

    @Test
    fun emptyCacheWithRemoteErrorSurfacesErrorAndRetryRecovers() = runTest {
        var fail = true
        val loader = ChatPreviewLoader<String, String>(
            scope = this,
            loadLocal = { emptyList() },
            loadRemote = { chat ->
                if (fail) error("Нет сети") else listOf("loaded-$chat")
            },
        )

        loader.open("D")
        runCurrent()
        assertEquals("Нет сети", loader.state.value.error)
        assertTrue(loader.state.value.messages.isEmpty())

        fail = false
        loader.retry()
        runCurrent()
        assertNull(loader.state.value.error)
        assertEquals(listOf("loaded-D"), loader.state.value.messages)
    }
}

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
            loadRemote = { withContext(NonCancellable) { oldResult.await() } },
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
}

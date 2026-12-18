package dev.maxgram.app

import dev.maxgram.app.core.rust.MessageRepository
import dev.maxgram.app.core.rust.SyncEventDelegate
import dev.maxgram.app.core.rust.SyncManager
import dev.maxgram.app.core.rust.uniffi.ConnectionStateDto
import dev.maxgram.app.core.rust.uniffi.UpdateEventDto
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SyncManagerTest {
    @Test
    fun errorLaggedAndUnknownEventsAreSurfacedWithoutCrashing() = runTest {
        val messageRepo = MessageRepository(backendProvider = { null })
        var laggedSum = 0L
        var refreshes = 0
        val delegate = object : SyncEventDelegate {
            override fun onConnectionChanged(state: ConnectionStateDto) {}
            override suspend fun onLoggedIn(userId: Long, displayName: String) {}
            override suspend fun onRefreshChatsAndFolders() { refreshes++ }
            override fun onTyping(chatId: Long, label: String?) {}
            override fun onSessionExpired() {}
            override suspend fun onLagged(skipped: Long) { laggedSum += skipped }
        }
        val manager = SyncManager(
            scope = TestScope(testScheduler),
            messageRepository = messageRepo,
            delegate = delegate,
        )

        manager.dispatch(UpdateEventDto.Error("Network frame decode error"))
        assertEquals("Network frame decode error", manager.syncError.value)

        manager.dispatch(UpdateEventDto.ConnectionChanged(ConnectionStateDto.Connected))
        assertNull(manager.syncError.value)

        manager.dispatch(UpdateEventDto.Lagged(14u))
        assertEquals(14L, laggedSum)
        assertEquals(14L, manager.diagnostics.value.laggedEvents)

        manager.dispatch(UpdateEventDto.UnknownEvent("StoriesUpdated"))
        assertEquals(1L, manager.diagnostics.value.unknownEvents)
        assertEquals("StoriesUpdated", manager.diagnostics.value.lastUnknownEvent)

        manager.dispatch(UpdateEventDto.StorageError("upsert_message", "disk read-only"))
        assertEquals("upsert_message", manager.storageError.value?.operation)
        assertEquals("disk read-only", manager.storageError.value?.message)
        manager.clearStorageError()
        assertNull(manager.storageError.value)
    }
}

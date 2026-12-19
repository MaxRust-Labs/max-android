package dev.maxgram.app

import dev.maxgram.app.core.rust.ChatRepository
import dev.maxgram.app.core.rust.ChatStoreBackend
import dev.maxgram.app.core.rust.MessageRepository
import dev.maxgram.app.core.rust.SyncEventDelegate
import dev.maxgram.app.core.rust.SyncManager
import dev.maxgram.app.core.rust.uniffi.ChatDto
import dev.maxgram.app.core.rust.uniffi.ConnectionStateDto
import dev.maxgram.app.core.rust.uniffi.FolderDto
import dev.maxgram.app.core.rust.uniffi.UpdateEventDto
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatRepositoryTest {
    private fun chat(
        id: Long,
        unread: Int = 1,
        timeMs: Long = 10_000L,
        isMuted: Boolean = false,
    ) = ChatDto(
        id = id,
        chatType = "DIALOG",
        title = "Chat $id",
        subtitle = "online",
        avatarUrl = null,
        lastMessagePreview = "preview-$unread",
        lastMessageSender = null,
        lastMessageTimeMs = timeMs,
        lastMessageOutgoing = false,
        lastMessageRead = false,
        unreadCount = unread,
        isMuted = isMuted,
        isOnline = false,
        isSavedMessages = false,
        isService = false,
        typingLabel = null,
        partnerId = id + 1000L,
        isBot = false,
        isOfficial = false,
        lastMessageAttachType = null,
        lastMessageMediaThumbUrl = null,
    )

    @Test
    fun folderUpdatesDoNotReplaceLiveChatRowsOrResetOrdering() {
        val repository = ChatRepository { null }
        repository.setSnapshot(listOf(chat(1L)))
        repository.applyChatUpdated(chat(1L, unread = 7))
        val revision = repository.orderRevision.value
        val folder =
            FolderDto("work", "Work", null, 1, listOf(1L), emptyList(), emptyList(), emptyList(), false, emptyList())
        repository.applyFolders(listOf(folder))
        assertEquals(listOf(folder), repository.folders.value)
        assertEquals(7, repository.chats.value.single().unreadCount)
        assertEquals(revision, repository.orderRevision.value)
        repository.applyFolders(emptyList())
        assertTrue(repository.folders.value.isEmpty())
        assertEquals(revision, repository.orderRevision.value)
    }

    @Test
    fun unreadIncrementFrom1To5UpdatesSingleRowWithoutReshufflingOrReloadingFolders() = runTest {
        var listChatsCalls = 0
        var listFoldersCalls = 0
        val backend = object : ChatStoreBackend {
            override suspend fun listChats(filter: String, folderId: String?): List<ChatDto> {
                listChatsCalls++
                return listOf(chat(1L, unread = 1, timeMs = 20_000L), chat(2L, unread = 0, timeMs = 10_000L))
            }

            override suspend fun listFolders(): List<FolderDto> {
                listFoldersCalls++
                return listOf(
                    FolderDto(
                        id = "work",
                        title = "Work",
                        emoji = null,
                        unreadCount = 1,
                        includeIds = emptyList(),
                        excludeIds = emptyList(),
                        filters = emptyList(),
                        options = emptyList(),
                        isHiddenForAllFolder = false,
                        favorites = emptyList(),
                    ),
                )
            }

            override suspend fun getChat(chatId: Long): ChatDto? = null
            override suspend fun getChatsByIds(chatIds: List<Long>): List<ChatDto> = emptyList()
            override suspend fun fetchChatsInfo(chatIds: List<Long>): List<ChatDto> = emptyList()
        }

        val repo = ChatRepository { backend }
        repo.refreshAll()
        val initialRevision = repo.orderRevision.value
        assertEquals(1, listChatsCalls)
        assertEquals(1, listFoldersCalls)

        // 1 -> 5 unread at same timestamp must NOT reshape list or bump orderRevision.
        val updated = chat(1L, unread = 5, timeMs = 20_000L)
        assertFalse(ChatRepository.reshapesChatList(repo.chatsById.value[1L]!!, updated))
        repo.applyChatUpdated(updated)
        assertEquals(initialRevision, repo.orderRevision.value)
        assertEquals(5, repo.chatsById.value[1L]?.unreadCount)
        assertEquals(1, listFoldersCalls)

        // Crossing 0 <-> >0 DOES reshape list.
        val cleared = chat(1L, unread = 0, timeMs = 20_000L)
        assertTrue(ChatRepository.reshapesChatList(updated, cleared))
        repo.applyChatUpdated(cleared)
        assertEquals(initialRevision + 1, repo.orderRevision.value)

        // Verify SyncManager dispatches ChatUpdated without calling full refreshChatsAndFolders.
        var fullRefreshes = 0
        var targetedUpdates = 0
        val delegate = object : SyncEventDelegate {
            override fun onConnectionChanged(state: ConnectionStateDto) {}
            override suspend fun onLoggedIn(userId: Long, displayName: String) {}
            override suspend fun onRefreshChatsAndFolders() { fullRefreshes++ }
            override suspend fun onChatUpdated(chat: ChatDto) {
                targetedUpdates++
                repo.applyChatUpdated(chat)
            }
            override fun onTyping(chatId: Long, label: String?) {}
            override fun onSessionExpired() {}
            override suspend fun onLagged(skipped: Long) {}
        }
        val sync = SyncManager(TestScope(testScheduler), MessageRepository(backendProvider = { null }), delegate)
        sync.dispatch(UpdateEventDto.ChatUpdated(chat(1L, unread = 3, timeMs = 20_000L)))
        assertEquals(0, fullRefreshes)
        assertEquals(1, targetedUpdates)
        assertEquals(1, listFoldersCalls)
    }
}

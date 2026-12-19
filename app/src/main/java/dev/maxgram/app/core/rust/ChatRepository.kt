package dev.maxgram.app.core.rust

import dev.maxgram.app.core.rust.uniffi.ChatDto
import dev.maxgram.app.core.rust.uniffi.FolderDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

interface ChatStoreBackend {
    suspend fun listChats(filter: String, folderId: String?): List<ChatDto>
    suspend fun listFolders(): List<FolderDto>
    suspend fun getChat(chatId: Long): ChatDto?
    suspend fun getChatsByIds(chatIds: List<Long>): List<ChatDto>
    suspend fun fetchChatsInfo(chatIds: List<Long>): List<ChatDto>
}

/**
 * Targeted per-`chatId` repository (`PERF-01`).
 * Updates affected rows in place and only bumps `orderRevision` / resorts when
 * `reshapesChatList(old, updated)` is true, avoiding full chat+folder reloads on every message.
 */
class ChatRepository(
    private val backendProvider: () -> ChatStoreBackend?,
) {
    private val _chatsById = MutableStateFlow<Map<Long, ChatDto>>(emptyMap())
    val chatsById: StateFlow<Map<Long, ChatDto>> = _chatsById.asStateFlow()

    private val _chats = MutableStateFlow<List<ChatDto>>(emptyList())
    val chats: StateFlow<List<ChatDto>> = _chats.asStateFlow()

    private val _folders = MutableStateFlow<List<FolderDto>>(emptyList())
    val folders: StateFlow<List<FolderDto>> = _folders.asStateFlow()

    private val _orderRevision = MutableStateFlow(0L)
    val orderRevision: StateFlow<Long> = _orderRevision.asStateFlow()

    private val revisionCounter = AtomicLong(0L)

    fun clearAll() {
        _chatsById.value = emptyMap()
        _chats.value = emptyList()
        _folders.value = emptyList()
        _orderRevision.value = 0L
    }

    suspend fun refreshAll() {
        val backend = backendProvider() ?: return
        val list = backend.listChats("", null)
        val folders = backend.listFolders()
        setSnapshot(list, folders)
    }

    suspend fun refreshFoldersOnly() {
        val backend = backendProvider() ?: return
        _folders.value = backend.listFolders()
    }

    fun applyFolders(updated: List<FolderDto>) {
        _folders.value = updated
    }

    fun setSnapshot(list: List<ChatDto>, folders: List<FolderDto>? = null) {
        val map = LinkedHashMap<Long, ChatDto>(list.size)
        for (c in list) map[c.id] = c
        _chatsById.value = map
        _chats.value = sortChats(list)
        if (folders != null) {
            _folders.value = folders
        }
        _orderRevision.value = revisionCounter.incrementAndGet()
    }

    fun applyChatUpdated(updated: ChatDto) {
        val currentMap = _chatsById.value
        val old = currentMap[updated.id]
        val nextMap = currentMap + (updated.id to updated)
        _chatsById.value = nextMap

        if (old == null || reshapesChatList(old, updated)) {
            _chats.value = sortChats(nextMap.values.toList())
            _orderRevision.value = revisionCounter.incrementAndGet()
        } else {
            // In-place single-row replacement without triggering full list reshuffle or folder reload.
            _chats.update { list ->
                list.map { if (it.id == updated.id) updated else it }
            }
        }
    }

    fun applyReadMark(chatId: Long, unreadCount: Int) {
        val old = _chatsById.value[chatId] ?: return
        if (old.unreadCount == unreadCount) return
        applyChatUpdated(old.copy(unreadCount = unreadCount))
    }

    fun removeChat(chatId: Long) {
        if (!_chatsById.value.containsKey(chatId)) return
        _chatsById.update { it - chatId }
        _chats.update { list -> list.filterNot { it.id == chatId } }
        _orderRevision.value = revisionCounter.incrementAndGet()
    }

    fun applyTyping(chatId: Long, typingLabel: String?) {
        val old = _chatsById.value[chatId] ?: return
        if (old.typingLabel == typingLabel) return
        applyChatUpdated(old.copy(typingLabel = typingLabel))
    }

    suspend fun refreshSingleChat(chatId: Long) {
        val backend = backendProvider() ?: return
        val local = backend.getChat(chatId)
        if (local != null) {
            applyChatUpdated(local)
            return
        }
        val remote = runCatching { backend.fetchChatsInfo(listOf(chatId)) }.getOrNull().orEmpty()
        remote.firstOrNull()?.let(::applyChatUpdated)
    }

    suspend fun refreshByIds(chatIds: List<Long>) {
        if (chatIds.isEmpty()) return
        val backend = backendProvider() ?: return
        val fetched = backend.getChatsByIds(chatIds)
        for (chat in fetched) {
            applyChatUpdated(chat)
        }
    }

    private fun sortChats(list: List<ChatDto>): List<ChatDto> =
        list.sortedWith(
            compareByDescending<ChatDto> { it.lastMessageTimeMs }.thenBy { it.id },
        )

    companion object {
        /**
         * Matches Komet `ChatsModule.reshapesChatList`:
         * returns true only when list order or folder/unread membership changes,
         * so incrementing `unreadCount` from 1 -> 5 updates only that single row.
         */
        fun reshapesChatList(old: ChatDto, updated: ChatDto): Boolean =
            old.lastMessageTimeMs != updated.lastMessageTimeMs ||
                (old.unreadCount > 0) != (updated.unreadCount > 0) ||
                old.isMuted != updated.isMuted ||
                old.chatType != updated.chatType ||
                old.isService != updated.isService
    }
}

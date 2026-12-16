package dev.maxgram.app.feature.chatlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.maxgram.app.core.prefs.AppPreferences
import dev.maxgram.app.core.prefs.AppSettings
import dev.maxgram.app.core.prefs.ThemePreset
import dev.maxgram.app.core.rust.MaxRepository
import dev.maxgram.app.core.rust.uniffi.ChatDto
import dev.maxgram.app.core.rust.uniffi.ConnectionStateDto
import dev.maxgram.app.core.rust.uniffi.FolderDto
import dev.maxgram.app.core.rust.uniffi.FtsSearchHitDto
import dev.maxgram.app.core.rust.uniffi.MessageDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatTabItem(
    val id: String,
    val title: String,
    val badgeCount: Int = 0,
)

data class ChatListUiState(
    val myUserId: Long = 0L,
    val myDisplayName: String = "MaxGram",
    val connectionState: ConnectionStateDto = ConnectionStateDto.Disconnected,
    val pingMs: Long? = null,
    val settings: AppSettings = AppSettings(),
    val tabs: List<ChatTabItem> = listOf(ChatTabItem("all", "Все")),
    val chatsByTab: Map<String, List<ChatDto>> = emptyMap(),
    val searchActive: Boolean = false,
    val searchQuery: String = "",
    val ftsHits: List<FtsSearchHitDto> = emptyList(),
    val previewChat: ChatDto? = null,
    val previewMessages: List<MessageDto> = emptyList(),
    val isPreviewLoading: Boolean = false,
)

class ChatListViewModel(
    private val repository: MaxRepository,
    private val preferences: AppPreferences,
) : ViewModel() {

    private val _searchActive = MutableStateFlow(false)
    private val _searchQuery = MutableStateFlow("")
    private val _ftsHits = MutableStateFlow<List<FtsSearchHitDto>>(emptyList())
    private val _tabs = MutableStateFlow<List<ChatTabItem>>(listOf(ChatTabItem("all", "Все")))
    private val _chatsByTab = MutableStateFlow<Map<String, List<ChatDto>>>(emptyMap())
    private val _previewChat = MutableStateFlow<ChatDto?>(null)
    private val _previewMessages = MutableStateFlow<List<MessageDto>>(emptyList())
    private val _isPreviewLoading = MutableStateFlow(false)

    private val _uiState = MutableStateFlow(ChatListUiState())
    val uiState: StateFlow<ChatListUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                repository.chats,
                repository.folders,
                _searchQuery,
            ) { allChats, folders, query ->
                Triple(allChats, folders, query)
            }.collect { (allChats, folders, query) ->
                rebuildTabsAndLists(allChats, folders, query)
            }
        }

        viewModelScope.launch {
            combine(
                repository.myUserId,
                repository.myDisplayName,
                repository.connectionState,
                repository.pingMs,
                repository.settings,
            ) { uid, name, conn, ping, settings ->
                HeaderBundle(uid, name, conn, ping, settings)
            }.collect { h ->
                _uiState.update {
                    it.copy(
                        myUserId = h.uid,
                        myDisplayName = h.name,
                        connectionState = h.conn,
                        pingMs = h.ping,
                        settings = h.settings,
                    )
                }
            }
        }

        viewModelScope.launch {
            combine(
                _tabs,
                _chatsByTab,
                _searchActive,
                _searchQuery,
                _ftsHits,
            ) { tabs, chatsMap, sActive, sQuery, hits ->
                ListBundle(tabs, chatsMap, sActive, sQuery, hits)
            }.collect { b ->
                _uiState.update {
                    it.copy(
                        tabs = b.tabs,
                        chatsByTab = b.chatsMap,
                        searchActive = b.sActive,
                        searchQuery = b.sQuery,
                        ftsHits = b.hits,
                    )
                }
            }
        }

        viewModelScope.launch {
            combine(
                _previewChat,
                _previewMessages,
                _isPreviewLoading,
            ) { chat, msgs, loading ->
                Triple(chat, msgs, loading)
            }.collect { (chat, msgs, loading) ->
                _uiState.update {
                    it.copy(
                        previewChat = chat,
                        previewMessages = msgs,
                        isPreviewLoading = loading,
                    )
                }
            }
        }
    }

    private suspend fun rebuildTabsAndLists(
        allChats: List<ChatDto>,
        folders: List<FolderDto>,
        query: String,
    ) {
        val unreadTotal = allChats.count { it.unreadCount > 0 }
        val dialogsUnread = allChats.count { it.chatType == "DIALOG" && it.unreadCount > 0 }
        val groupsUnread = allChats.count { it.chatType == "CHAT" && it.unreadCount > 0 }
        val channelsUnread = allChats.count { it.chatType == "CHANNEL" && it.unreadCount > 0 }

        val builtTabs = buildList {
            add(ChatTabItem("all", "Все", unreadTotal))
            add(ChatTabItem("unread", "Непроч.", unreadTotal))
            add(ChatTabItem("dialogs", "Личные", dialogsUnread))
            add(ChatTabItem("groups", "Группы", groupsUnread))
            add(ChatTabItem("channels", "Каналы", channelsUnread))
            folders.forEach { f ->
                val prefix = f.emoji?.takeIf { it.isNotBlank() }?.let { "$it " } ?: ""
                add(ChatTabItem(f.id, "$prefix${f.title}", f.unreadCount))
            }
        }
        _tabs.value = builtTabs

        val map = LinkedHashMap<String, List<ChatDto>>(builtTabs.size)
        for (tab in builtTabs) {
            map[tab.id] = repository.filteredChats(query, tab.id)
        }
        _chatsByTab.value = map

        if (query.trim().length >= 2) {
            _ftsHits.value = runCatching {
                repository.searchLocalFts(query.trim(), chatId = null, limit = 25)
            }.getOrDefault(emptyList())
        } else {
            _ftsHits.value = emptyList()
        }
    }

    fun setSearchActive(active: Boolean) {
        _searchActive.value = active
        if (!active) {
            _searchQuery.value = ""
            _ftsHits.value = emptyList()
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun toggleGlobalGhost() {
        viewModelScope.launch {
            val current = repository.settings.value.ghost.globalEnabled
            preferences.setGhostGlobal(!current)
        }
    }

    fun cycleTheme() {
        viewModelScope.launch {
            val all = ThemePreset.entries
            val cur = repository.settings.value.theme
            val next = all[(all.indexOf(cur) + 1) % all.size]
            preferences.setTheme(next)
        }
    }

    fun refreshChats() {
        viewModelScope.launch {
            repository.refreshChatsAndFolders()
            repository.measurePing()
        }
    }

    fun openHoldPreview(chat: ChatDto) {
        _previewChat.value = chat
        _previewMessages.value = emptyList()
        _isPreviewLoading.value = true
        viewModelScope.launch {
            val local = runCatching { repository.loadLocalMessages(chat.id, limit = 12) }
                .getOrDefault(emptyList())
            _previewMessages.value = local
            if (local.isEmpty()) {
                val remote = runCatching { repository.fetchRemoteHistory(chat.id, 0L, 12) }
                    .getOrDefault(emptyList())
                _previewMessages.value = remote
            }
            _isPreviewLoading.value = false
        }
    }

    fun dismissHoldPreview() {
        _previewChat.value = null
        _previewMessages.value = emptyList()
        _isPreviewLoading.value = false
    }

    private data class HeaderBundle(
        val uid: Long,
        val name: String,
        val conn: ConnectionStateDto,
        val ping: Long?,
        val settings: AppSettings,
    )

    private data class ListBundle(
        val tabs: List<ChatTabItem>,
        val chatsMap: Map<String, List<ChatDto>>,
        val sActive: Boolean,
        val sQuery: String,
        val hits: List<FtsSearchHitDto>,
    )

    class Factory(
        private val repository: MaxRepository,
        private val preferences: AppPreferences,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChatListViewModel(repository, preferences) as T
        }
    }
}

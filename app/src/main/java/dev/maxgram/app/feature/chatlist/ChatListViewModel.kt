package dev.maxgram.app.feature.chatlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.maxgram.app.core.prefs.AppPreferences
import dev.maxgram.app.core.prefs.AppSettings
import dev.maxgram.app.core.prefs.CustomChatTab
import dev.maxgram.app.core.prefs.ThemePreset
import dev.maxgram.app.core.rust.MaxRepository
import dev.maxgram.app.core.rust.uniffi.ChatDto
import dev.maxgram.app.core.rust.uniffi.ConnectionStateDto
import dev.maxgram.app.core.rust.uniffi.FolderDto
import dev.maxgram.app.core.rust.uniffi.FtsSearchHitDto
import dev.maxgram.app.core.rust.uniffi.MessageDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class ChatTabItem(
    val id: String,
    val title: String,
    val badgeCount: Int = 0,
    val isCustom: Boolean = false,
    val isServerFolder: Boolean = false,
)

data class ChatListUiState(
    val myUserId: Long = 0L,
    val myDisplayName: String = "MaxGram",
    val myAvatarUrl: String? = null,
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
    val syncError: String? = null,
)

val PRESET_CUSTOM_TABS: List<CustomChatTab> = listOf(
    CustomChatTab(id = "preset_unread", title = "Непрочитанные", unreadOnly = true),
    CustomChatTab(id = "preset_dialogs", title = "Личные", chatTypes = setOf("DIALOG")),
    CustomChatTab(id = "preset_groups", title = "Группы", chatTypes = setOf("CHAT")),
    CustomChatTab(id = "preset_channels", title = "Каналы", chatTypes = setOf("CHANNEL")),
    CustomChatTab(id = "preset_bots", title = "Боты", chatTypes = setOf("BOT")),
    CustomChatTab(id = "preset_muted", title = "Без звука", mutedOnly = true),
)

@OptIn(FlowPreview::class)
class ChatListViewModel(
    private val repository: MaxRepository,
    private val preferences: AppPreferences,
) : ViewModel() {

    private val _searchActive = MutableStateFlow(false)
    private val _searchQuery = MutableStateFlow("")
    private val _ftsHits = MutableStateFlow<List<FtsSearchHitDto>>(emptyList())
    private val _tabs = MutableStateFlow<List<ChatTabItem>>(listOf(ChatTabItem("all", "Все")))
    private val _chatsByTab = MutableStateFlow<Map<String, List<ChatDto>>>(emptyMap())
    private val previewLoader = ChatPreviewLoader<ChatDto, MessageDto>(
        scope = viewModelScope,
        loadLocal = { chat -> repository.readPreviewLocal(chat.id, limit = 12) },
        loadRemote = { chat -> repository.readPreviewRemote(chat.id, limit = 12) },
    )

    private val _uiState = MutableStateFlow(ChatListUiState())
    val uiState: StateFlow<ChatListUiState> = _uiState.asStateFlow()

    init {
        val customTabsFlow = repository.settings
            .map { it.customTabs }
            .distinctUntilChanged()

        // Unfiltered tab computation happens completely in-memory on Dispatchers.Default (0 FFI calls).
        viewModelScope.launch {
            combine(
                repository.chats,
                repository.folders,
                customTabsFlow,
            ) { allChats, folders, customTabs ->
                computeTabsAndLists(allChats, folders, customTabs)
            }
                .flowOn(Dispatchers.Default)
                .collect { (tabs, map) ->
                    _tabs.value = tabs
                    if (_searchQuery.value.isBlank()) {
                        _chatsByTab.value = map
                    }
                }
        }

        // Only hit FFI / FTS5 when the user actually types a search query, debounced by 150 ms.
        viewModelScope.launch {
            _searchQuery
                .debounce(150L)
                .distinctUntilChanged()
                .collect { rawQuery ->
                    val q = rawQuery.trim()
                    if (q.isEmpty()) {
                        val (tabs, map) = computeTabsAndLists(
                            repository.chats.value,
                            repository.folders.value,
                            repository.settings.value.customTabs,
                        )
                        _tabs.value = tabs
                        _chatsByTab.value = map
                        _ftsHits.value = emptyList()
                    } else {
                        val matched = runCatching {
                            repository.filteredChats(q, null)
                        }.getOrDefault(emptyList())
                        _chatsByTab.value = mapOf("all" to matched)
                        _ftsHits.value = if (q.length >= 2) {
                            runCatching {
                                repository.searchLocalFts(q, chatId = null, limit = 25)
                            }.getOrDefault(emptyList())
                        } else {
                            emptyList()
                        }
                    }
                }
        }

        viewModelScope.launch {
            combine(
                repository.myUserId,
                repository.myDisplayName,
                repository.myAvatarUrl,
                repository.connectionState,
                repository.pingMs,
                repository.settings,
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                HeaderBundle(
                    uid = values[0] as Long,
                    name = values[1] as String,
                    avatarUrl = values[2] as String?,
                    conn = values[3] as ConnectionStateDto,
                    ping = values[4] as Long?,
                    settings = values[5] as AppSettings,
                )
            }.collect { h ->
                _uiState.update {
                    it.copy(
                        myUserId = h.uid,
                        myDisplayName = h.name,
                        myAvatarUrl = h.avatarUrl,
                        connectionState = h.conn,
                        pingMs = h.ping,
                        settings = h.settings,
                    )
                }
            }
        }

        viewModelScope.launch {
            repository.syncError.collect { err ->
                _uiState.update { it.copy(syncError = err) }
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
            previewLoader.state.collect { preview ->
                _uiState.update {
                    it.copy(
                        previewChat = preview.chat,
                        previewMessages = preview.messages,
                        isPreviewLoading = preview.loading,
                    )
                }
            }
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

    fun togglePresetTab(preset: CustomChatTab) {
        viewModelScope.launch {
            val current = repository.settings.value.customTabs
            if (current.any { it.id == preset.id }) {
                preferences.removeCustomTab(preset.id)
            } else {
                preferences.addCustomTab(preset)
            }
        }
    }

    fun addCustomTab(
        title: String,
        unreadOnly: Boolean,
        mutedOnly: Boolean,
        chatTypes: Set<String>,
    ) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            preferences.addCustomTab(
                CustomChatTab(
                    id = "custom_${UUID.randomUUID().toString().take(8)}",
                    title = clean,
                    unreadOnly = unreadOnly,
                    mutedOnly = mutedOnly,
                    chatTypes = chatTypes,
                ),
            )
        }
    }

    fun removeCustomTab(tabId: String) {
        viewModelScope.launch {
            preferences.removeCustomTab(tabId)
        }
    }

    fun toggleGlobalGhost() {
        viewModelScope.launch {
            val current = repository.settings.value.ghost.globalEnabled
            preferences.setGhostGlobal(!current)
        }
    }

    fun retrySync() {
        viewModelScope.launch {
            repository.reconnectNow()
        }
    }

    fun dismissSyncError() {
        repository.dismissSyncError()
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

    fun openHoldPreview(chat: ChatDto) = previewLoader.open(chat)

    fun dismissHoldPreview() = previewLoader.dismiss()

    private data class HeaderBundle(
        val uid: Long,
        val name: String,
        val avatarUrl: String?,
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

    companion object {
        /**
         * Builds top tabs purely from MAX's own server folders (falling back to a single
         * "Все" tab when offline/empty) plus user-added custom tabs. Zero hardcoded extra tabs!
         */
        internal fun computeTabsAndLists(
            allChats: List<ChatDto>,
            folders: List<FolderDto>,
            customTabs: List<CustomChatTab>,
        ): Pair<List<ChatTabItem>, Map<String, List<ChatDto>>> {
            val tabs = ArrayList<ChatTabItem>(folders.size + customTabs.size + 1)
            val lists = LinkedHashMap<String, List<ChatDto>>(folders.size + customTabs.size + 1)

            val hasAllFolder = folders.any {
                it.id == "all" || it.id == "0" || it.title.trim().equals("Все", ignoreCase = true)
            }
            if (folders.isEmpty() || !hasAllFolder) {
                val allUnread = allChats.count { it.unreadCount > 0 }
                tabs.add(ChatTabItem(id = "all", title = "Все", badgeCount = allUnread))
                lists["all"] = allChats
            }

            for (folder in folders) {
                val prefix = folder.emoji?.takeIf { it.isNotBlank() }?.let { "$it " } ?: ""
                val matched = allChats.filter { chatMatchesServerFolder(it, folder) }
                val unread = matched.count { it.unreadCount > 0 }
                tabs.add(
                    ChatTabItem(
                        id = folder.id,
                        title = "$prefix${folder.title}",
                        badgeCount = unread,
                        isServerFolder = true,
                    ),
                )
                lists[folder.id] = matched
            }

            for (custom in customTabs) {
                val matched = allChats.filter { chatMatchesCustomTab(it, custom) }
                val unread = matched.count { it.unreadCount > 0 }
                tabs.add(
                    ChatTabItem(
                        id = custom.id,
                        title = custom.title,
                        badgeCount = unread,
                        isCustom = true,
                    ),
                )
                lists[custom.id] = matched
            }

            return tabs to lists
        }
    }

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

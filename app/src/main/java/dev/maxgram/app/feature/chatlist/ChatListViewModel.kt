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
    val allUnreadMuted: Boolean = false,
    val isCustom: Boolean = false,
    val isServerFolder: Boolean = false,
)

enum class SearchFilter {
    ALL,
    CHATS,
    MESSAGES,
    UNREAD,
}

data class ChatListUiState(
    val myUserId: Long = 0L,
    val myDisplayName: String = "MaxGram",
    val myAvatarUrl: String? = null,
    val connectionState: ConnectionStateDto = ConnectionStateDto.Disconnected,
    val pingMs: Long? = null,
    val settings: AppSettings = AppSettings(),
    val tabs: List<ChatTabItem> = listOf(ChatTabItem("all", "Все")),
    val chatsByTab: Map<String, List<ChatDto>> = emptyMap(),
    val archivedChats: List<ChatDto> = emptyList(),
    val showArchive: Boolean = false,
    val selectedChatIds: Set<Long> = emptySet(),
    val searchActive: Boolean = false,
    val searchQuery: String = "",
    val searchFilter: SearchFilter = SearchFilter.ALL,
    val ftsHits: List<FtsSearchHitDto> = emptyList(),
    val previewChat: ChatDto? = null,
    val previewMessages: List<MessageDto> = emptyList(),
    val isPreviewLoading: Boolean = false,
    val isPreviewRefreshing: Boolean = false,
    val previewError: String? = null,
    val pinnedChatIdSet: Set<Long> = emptySet(),
    val draftsByChatId: Map<Long, String> = emptyMap(),
    val syncError: String? = null,
)

data class RootTabsChromeState(
    val unreadTotal: Int = 0,
    val searchActive: Boolean = false,
    val hasSelection: Boolean = false,
    val hasPreview: Boolean = false,
    val myUserId: Long = 0L,
    val myDisplayName: String = "MaxGram",
    val myAvatarUrl: String? = null,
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
    private val _searchFilter = MutableStateFlow(SearchFilter.ALL)
    private val _showArchive = MutableStateFlow(false)
    private val _selectedChatIds = MutableStateFlow<Set<Long>>(emptySet())
    private val _ftsHits = MutableStateFlow<List<FtsSearchHitDto>>(emptyList())
    private val _tabs = MutableStateFlow<List<ChatTabItem>>(listOf(ChatTabItem("all", "Все")))
    private val _chatsByTab = MutableStateFlow<Map<String, List<ChatDto>>>(emptyMap())
    private val _archivedChats = MutableStateFlow<List<ChatDto>>(emptyList())
    private val previewLoader = ChatPreviewLoader<ChatDto, MessageDto>(
        scope = viewModelScope,
        loadLocal = { chat -> repository.readPreviewLocal(chat.id, limit = 25) },
        loadRemote = { chat -> repository.readPreviewRemote(chat.id, limit = 25) },
        mergeMessages = { local, remote ->
            if (remote.isEmpty()) local else dev.maxgram.app.core.rust.mergeMessageLists(local, remote).takeLast(25)
        },
    )

    private val _uiState = MutableStateFlow(ChatListUiState())
    val uiState: StateFlow<ChatListUiState> = _uiState.asStateFlow()

    val rootChromeState: StateFlow<RootTabsChromeState> = MutableStateFlow(RootTabsChromeState()).also { flow ->
        viewModelScope.launch {
            _uiState.map { s ->
                RootTabsChromeState(
                    unreadTotal = s.tabs.firstOrNull()?.badgeCount ?: 0,
                    searchActive = s.searchActive,
                    hasSelection = s.selectedChatIds.isNotEmpty(),
                    hasPreview = s.previewChat != null,
                    myUserId = s.myUserId,
                    myDisplayName = s.myDisplayName,
                    myAvatarUrl = s.myAvatarUrl,
                )
            }
                .distinctUntilChanged()
                .collect { flow.value = it }
        }
    }

    init {
        val tabSettingsFlow = repository.settings
            .map { TabSettingsKey(it.archivedChatIds, it.pinnedChatIds, it.customTabs, it.localMutedChatIds) }
            .distinctUntilChanged()

        // Unfiltered tab computation happens completely in-memory on Dispatchers.Default (0 FFI calls).
        viewModelScope.launch {
            combine(
                repository.chats,
                repository.folders,
                tabSettingsFlow,
            ) { allChats, folders, ts ->
                val activeChats = sortChatsWithPins(
                    allChats.filterNot { ts.archivedChatIds.contains(it.id) },
                    ts.pinnedChatIds,
                )
                val archived = sortChatsWithPins(
                    allChats.filter { ts.archivedChatIds.contains(it.id) },
                    ts.pinnedChatIds,
                )
                Triple(
                    computeTabsAndLists(activeChats, folders, ts.customTabs, ts.localMutedChatIds),
                    archived,
                    ts.pinnedChatIds.toSet(),
                )
            }
                .flowOn(Dispatchers.Default)
                .collect { (tabsAndMap, archived, pinnedSet) ->
                    _tabs.value = tabsAndMap.first
                    _archivedChats.value = archived
                    _uiState.update { it.copy(pinnedChatIdSet = pinnedSet) }
                    if (_searchQuery.value.isBlank()) {
                        _chatsByTab.value = tabsAndMap.second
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
                        val settings = repository.settings.value
                        val activeChats = sortChatsWithPins(
                            repository.chats.value.filterNot { settings.archivedChatIds.contains(it.id) },
                            settings.pinnedChatIds,
                        )
                        val (tabs, map) = computeTabsAndLists(
                            activeChats,
                            repository.folders.value,
                            settings.customTabs,
                            settings.localMutedChatIds,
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
                _archivedChats,
                _showArchive,
                _selectedChatIds,
            ) { tabs, chatsMap, archived, showArch, selected ->
                UiListsSlice(tabs, chatsMap, archived, showArch, selected)
            }.collect { slice ->
                _uiState.update {
                    it.copy(
                        tabs = slice.tabs,
                        chatsByTab = slice.chatsMap,
                        archivedChats = slice.archived,
                        showArchive = slice.showArchive,
                        selectedChatIds = slice.selected,
                    )
                }
            }
        }

        viewModelScope.launch {
            combine(
                _searchActive,
                _searchQuery,
                _searchFilter,
                _ftsHits,
            ) { sActive, sQuery, sFilter, hits ->
                SearchSlice(sActive, sQuery, sFilter, hits)
            }.collect { s ->
                _uiState.update {
                    it.copy(
                        searchActive = s.active,
                        searchQuery = s.query,
                        searchFilter = s.filter,
                        ftsHits = s.hits,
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
                        isPreviewRefreshing = preview.refreshingRemote,
                        previewError = preview.error,
                    )
                }
            }
        }

        viewModelScope.launch {
            combine(
                repository.myUserId,
                repository.draftStore.draftsVersion,
            ) { uid, _ ->
                repository.draftStore.snapshotForAccount(uid).mapValues { it.value.text }
            }
                .flowOn(Dispatchers.Default)
                .collect { drafts ->
                    _uiState.update { it.copy(draftsByChatId = drafts) }
                }
        }
    }

    fun setSearchActive(active: Boolean) {
        _searchActive.value = active
        if (!active) {
            _searchQuery.value = ""
            _searchFilter.value = SearchFilter.ALL
            _ftsHits.value = emptyList()
        }
    }

    fun onSearchFilterSelected(filter: SearchFilter) {
        _searchFilter.value = filter
    }

    fun setShowArchive(show: Boolean) {
        _showArchive.value = show
    }

    fun setArchiveHiddenInList(hidden: Boolean) {
        viewModelScope.launch { preferences.setArchiveHiddenInList(hidden) }
    }

    fun setDialogThreeLines(enabled: Boolean) {
        viewModelScope.launch { preferences.setDialogThreeLines(enabled) }
    }

    fun markChatRead(chat: ChatDto) {
        viewModelScope.launch {
            repository.markReadIfAllowed(
                chatId = chat.id,
                markMs = chat.lastMessageTimeMs.coerceAtLeast(System.currentTimeMillis()),
                messageId = null,
                forceManual = true,
                remainingUnreadEstimate = 0,
            )
        }
    }

    fun toggleChatSelection(chatId: Long) {
        _selectedChatIds.update { cur ->
            if (cur.contains(chatId)) cur - chatId else cur + chatId
        }
    }

    fun clearSelection() {
        _selectedChatIds.value = emptySet()
    }

    fun togglePinChat(chatId: Long) {
        viewModelScope.launch { preferences.togglePinnedChat(chatId) }
    }

    fun setChatArchived(chatId: Long, archived: Boolean) {
        viewModelScope.launch { preferences.setChatArchived(chatId, archived) }
    }

    fun toggleLocalMuteChat(chatId: Long) {
        viewModelScope.launch { preferences.toggleLocalMute(chatId) }
    }

    fun pinSelected() {
        val ids = _selectedChatIds.value
        if (ids.isEmpty()) return
        val pinned = repository.settings.value.pinnedChatIds.toSet()
        val shouldPin = ids.any { !pinned.contains(it) }
        viewModelScope.launch {
            preferences.setChatsPinned(ids, shouldPin)
            clearSelection()
        }
    }

    fun muteSelected() {
        val ids = _selectedChatIds.value
        if (ids.isEmpty()) return
        val muted = repository.settings.value.localMutedChatIds
        val shouldMute = ids.any { !muted.contains(it) }
        viewModelScope.launch {
            preferences.setChatsLocalMuted(ids, shouldMute)
            clearSelection()
        }
    }

    fun archiveSelected() {
        val ids = _selectedChatIds.value
        if (ids.isEmpty()) return
        val archiveTarget = !_showArchive.value
        viewModelScope.launch {
            preferences.setChatsArchived(ids, archiveTarget)
            clearSelection()
        }
    }

    fun markSelectedRead() {
        val ids = _selectedChatIds.value
        if (ids.isEmpty()) return
        val chatsById = repository.chats.value.associateBy { it.id }
        viewModelScope.launch {
            for (id in ids) {
                val chat = chatsById[id] ?: continue
                if (chat.unreadCount > 0) {
                    repository.markReadIfAllowed(
                        chatId = id,
                        markMs = chat.lastMessageTimeMs.coerceAtLeast(System.currentTimeMillis()),
                        messageId = null,
                        forceManual = true,
                        remainingUnreadEstimate = 0,
                    )
                }
            }
            clearSelection()
        }
    }

    fun createServerFolder(title: String, filters: List<Int>, emoji: String? = null) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val id = "folder_${UUID.randomUUID().toString().take(8)}"
        viewModelScope.launch {
            repository.updateServerFolder(
                folderId = id,
                title = clean,
                filters = filters,
                emoji = emoji,
            )
        }
    }

    fun deleteServerFolder(folderId: String) {
        viewModelScope.launch {
            repository.deleteServerFolders(listOf(folderId))
        }
    }

    fun moveServerFolder(folderId: String, moveUp: Boolean) {
        viewModelScope.launch {
            repository.moveServerFolder(folderId, moveUp)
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

    fun retryHoldPreview() = previewLoader.retry()

    fun dismissHoldPreview() = previewLoader.dismiss()

    fun deleteChat(chat: ChatDto, forAll: Boolean = false, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                repository.deleteChat(chat.id, chat.lastMessageTimeMs, forAll)
            }.onFailure { err ->
                onError(err.message?.takeIf(String::isNotBlank) ?: "Не удалось удалить чат")
            }
        }
    }

    private data class TabSettingsKey(
        val archivedChatIds: Set<Long>,
        val pinnedChatIds: List<Long>,
        val customTabs: List<CustomChatTab>,
        val localMutedChatIds: Set<Long>,
    )

    private data class HeaderBundle(
        val uid: Long,
        val name: String,
        val avatarUrl: String?,
        val conn: ConnectionStateDto,
        val ping: Long?,
        val settings: AppSettings,
    )

    private data class UiListsSlice(
        val tabs: List<ChatTabItem>,
        val chatsMap: Map<String, List<ChatDto>>,
        val archived: List<ChatDto>,
        val showArchive: Boolean,
        val selected: Set<Long>,
    )

    private data class SearchSlice(
        val active: Boolean,
        val query: String,
        val filter: SearchFilter,
        val hits: List<FtsSearchHitDto>,
    )

    companion object {
        internal fun sortChatsWithPins(chats: List<ChatDto>, pinnedIds: List<Long>): List<ChatDto> {
            if (pinnedIds.isEmpty()) return chats
            val pinOrder = pinnedIds.withIndex().associate { it.value to it.index }
            return chats.sortedWith(
                compareBy<ChatDto>(
                    { pinOrder[it.id] ?: Int.MAX_VALUE },
                    { -it.lastMessageTimeMs },
                ),
            )
        }
        /**
         * Builds top tabs purely from MAX's own server folders (falling back to a single
         * "Все" tab when offline/empty) plus user-added custom tabs. Zero hardcoded extra tabs!
         */
        internal fun computeTabsAndLists(
            allChats: List<ChatDto>,
            folders: List<FolderDto>,
            customTabs: List<CustomChatTab>,
            localMutedIds: Set<Long> = emptySet(),
        ): Pair<List<ChatTabItem>, Map<String, List<ChatDto>>> {
            val tabs = ArrayList<ChatTabItem>(folders.size + customTabs.size + 1)
            val lists = LinkedHashMap<String, List<ChatDto>>(folders.size + customTabs.size + 1)

            fun countBadges(list: List<ChatDto>): Pair<Int, Boolean> {
                var totalUnread = 0
                var unmutedUnread = 0
                for (c in list) {
                    if (c.unreadCount > 0) {
                        totalUnread++
                        if (!c.isMuted && !localMutedIds.contains(c.id)) {
                            unmutedUnread++
                        }
                    }
                }
                return if (unmutedUnread > 0) unmutedUnread to false else totalUnread to (totalUnread > 0)
            }

            val hasAllFolder = folders.any {
                it.id == "all" || it.id == "0" || it.title.trim().equals("Все", ignoreCase = true)
            }
            if (folders.isEmpty() || !hasAllFolder) {
                val (badge, allMuted) = countBadges(allChats)
                tabs.add(ChatTabItem(id = "all", title = "Все", badgeCount = badge, allUnreadMuted = allMuted))
                lists["all"] = allChats
            }

            for (folder in folders) {
                val prefix = folder.emoji?.takeIf { it.isNotBlank() }?.let { "$it " } ?: ""
                val matched = allChats.filter { chatMatchesServerFolder(it, folder) }
                val (badge, allMuted) = countBadges(matched)
                tabs.add(
                    ChatTabItem(
                        id = folder.id,
                        title = "$prefix${folder.title}",
                        badgeCount = badge,
                        allUnreadMuted = allMuted,
                        isServerFolder = true,
                    ),
                )
                lists[folder.id] = matched
            }

            for (custom in customTabs) {
                val matched = allChats.filter { chatMatchesCustomTab(it, custom) }
                val (badge, allMuted) = countBadges(matched)
                tabs.add(
                    ChatTabItem(
                        id = custom.id,
                        title = custom.title,
                        badgeCount = badge,
                        allUnreadMuted = allMuted,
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

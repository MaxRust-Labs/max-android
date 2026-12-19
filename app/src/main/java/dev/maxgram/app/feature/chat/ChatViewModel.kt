package dev.maxgram.app.feature.chat

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.maxgram.app.core.prefs.AppPreferences
import dev.maxgram.app.core.prefs.AppSettings
import dev.maxgram.app.core.rust.MaxRepository
import dev.maxgram.app.core.rust.StorageErrorInfo
import dev.maxgram.app.core.rust.readableMessage
import dev.maxgram.app.core.rust.stableMessageKey
import dev.maxgram.app.core.rust.uniffi.ChatDto
import dev.maxgram.app.core.rust.uniffi.EditHistoryEntryDto
import dev.maxgram.app.core.rust.uniffi.MessageDto
import dev.maxgram.app.core.service.MaxNotificationHelper
import dev.maxgram.app.core.stealth.GhostModePolicy
import dev.maxgram.app.feature.chat.ui.ActiveTextEnterTransition
import dev.maxgram.app.feature.chat.ui.ComposerInputSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ChatMessageItem(
    val message: MessageDto,
    val meta: MessageGroupMeta,
)

data class ComposerUiState(
    val composerText: String = "",
    val replyingTo: MessageDto? = null,
    val editingMessage: MessageDto? = null,
    val isSending: Boolean = false,
)

data class ChatUiState(
    val chatId: Long = 0L,
    val chat: ChatDto? = null,
    val typingLabel: String? = null,
    val settings: AppSettings = AppSettings(),
    val isGhostActive: Boolean = false,
    val items: List<ChatMessageItem> = emptyList(),
    val reversedItems: List<ChatMessageItem> = emptyList(),
    val isLoadingHistory: Boolean = false,
    val hasMoreNewer: Boolean = false,
    val deferredCount: Int = 0,
    val initialAnchor: ResolvedScrollAnchor? = null,
    val editHistoryEntries: List<EditHistoryEntryDto> = emptyList(),
    val editHistoryTarget: MessageDto? = null,
    val errorBanner: String? = null,
    val syncError: String? = null,
    val storageError: StorageErrorInfo? = null,
    val searchTargetId: Long? = null,
    val searchItems: List<ChatMessageItem> = emptyList(),
    val reversedSearchItems: List<ChatMessageItem> = emptyList(),
    val loadingSearch: Boolean = false,
)

class ChatViewModel(
    private val chatId: Long,
    private val repository: MaxRepository,
    private val preferences: AppPreferences,
    private val appContext: Context,
    private val searchMessageId: Long = 0L,
    private val searchTimeMs: Long = 0L,
) : ViewModel() {

    private val composerSend = ComposerSendGuard()
    private val _composerText = MutableStateFlow("")
    private val _replyingTo = MutableStateFlow<MessageDto?>(null)
    private val _editingMessage = MutableStateFlow<MessageDto?>(null)
    private val _isLoadingHistory = MutableStateFlow(false)
    private val _isSending = MutableStateFlow(false)
    private val _editHistoryTarget = MutableStateFlow<MessageDto?>(null)
    private val _editHistoryEntries = MutableStateFlow<List<EditHistoryEntryDto>>(emptyList())
    private val _errorBanner = MutableStateFlow<String?>(null)
    private val _initialAnchor = MutableStateFlow<ResolvedScrollAnchor?>(null)
    private var initialAnchorResolved = false
    private val _activeEnterTransition = MutableStateFlow<ActiveTextEnterTransition?>(null)
    val activeEnterTransition: StateFlow<ActiveTextEnterTransition?> = _activeEnterTransition.asStateFlow()

    private var lastTypingSentMs = 0L
    private var reachedRemoteEnd = false
    private var previousGroupingInputs: List<GroupingInput> = emptyList()
    private var previousGroupingMetas: List<MessageGroupMeta> = emptyList()
    private var lastReadingOlderFlag: Boolean? = null
    private var lastSavedAnchorIdx: Int = -1

    @Volatile private var highestVisibleChronoIndex = -1

    private val readMarkerGate = ReadMarkerGate(
        scope = viewModelScope,
        onFlush = { flushVisibleReadMark() },
    )

    val allChats: StateFlow<List<ChatDto>> = repository.chats

    private val _composerState = MutableStateFlow(ComposerUiState())
    val composerState: StateFlow<ComposerUiState> = _composerState.asStateFlow()

    private val _uiState = MutableStateFlow(
        ChatUiState(
            chatId = chatId,
            searchTargetId = searchMessageId.takeIf { it != 0L },
            loadingSearch = searchMessageId != 0L,
        ),
    )
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    init {
        repository.setActiveChatId(chatId)
        MaxNotificationHelper.cancelChatNotification(appContext, chatId)
        if (searchMessageId == 0L) {
            val savedDraft = repository.draftStore.load(repository.myUserId.value, chatId)
            if (savedDraft != null && _composerText.value.isEmpty()) {
                _composerText.value = savedDraft.text
                if (savedDraft.replyToMessageId != null) {
                    val replyMsg = repository.messageRepository.snapshot(chatId)
                        .firstOrNull { it.id == savedDraft.replyToMessageId }
                    if (replyMsg != null) {
                        _replyingTo.value = replyMsg
                    }
                }
            }
        }

        viewModelScope.launch {
            val thisChatFlow = repository.chats
                .map { list -> list.firstOrNull { it.id == chatId } }
                .distinctUntilChanged()
            val thisMessagesFlow = repository.messagesByChat
                .map { map -> map[chatId].orEmpty() }
                .distinctUntilChanged()
            val thisTypingFlow = repository.typingByChat
                .map { map -> map[chatId] }
                .distinctUntilChanged()
            val thisMoreNewerFlow = repository.hasMoreNewerByChat
                .map { map -> map[chatId] == true }
                .distinctUntilChanged()
            val thisDeferredFlow = repository.deferredCountByChat
                .map { map -> map[chatId] ?: 0 }
                .distinctUntilChanged()

            combine(
                thisChatFlow,
                thisMessagesFlow,
                thisTypingFlow,
                repository.settings,
                thisMoreNewerFlow,
            ) { chat, rawMsgs, typing, settings, hasMoreNewer ->
                val inputs = rawMsgs.map { GroupingInput(it.id, it.senderId, it.timeMs) }
                val metas = MessageGrouping.updateIncremental(
                    previousInput = previousGroupingInputs,
                    previousMeta = previousGroupingMetas,
                    updatedInput = inputs,
                )
                previousGroupingInputs = inputs
                previousGroupingMetas = metas
                val grouped = rawMsgs.zip(metas) { m, meta -> ChatMessageItem(m, meta) }
                DataSlice(
                    chat = chat,
                    typing = typing ?: chat?.typingLabel,
                    settings = settings,
                    ghostActive = GhostModePolicy.isGhostActiveForChat(settings.ghost, chatId),
                    items = grouped,
                    reversedItems = grouped.asReversed(),
                    hasMoreNewer = hasMoreNewer,
                )
            }
                .flowOn(Dispatchers.Default)
                .combine(thisDeferredFlow) { d, deferredCount ->
                    d to deferredCount
                }
                .combine(_initialAnchor) { (d, deferredCount), anchor ->
                    Triple(d, deferredCount, anchor)
                }
                .collect { (d, deferredCount, anchor) ->
                    if (d.items.any { it.message.isE2ee }) {
                        repository.draftStore.clear(repository.myUserId.value, chatId)
                    }
                    _uiState.update {
                        it.copy(
                            chat = d.chat,
                            typingLabel = d.typing,
                            settings = d.settings,
                            isGhostActive = d.ghostActive,
                            items = d.items,
                            reversedItems = d.reversedItems,
                            hasMoreNewer = d.hasMoreNewer,
                            deferredCount = deferredCount,
                            initialAnchor = anchor,
                        )
                    }
                }
        }

        // Composer updates stay isolated from ChatUiState so typing never recomposes the message list!
        viewModelScope.launch {
            combine(
                _composerText,
                _replyingTo,
                _editingMessage,
                _isSending,
            ) { text, reply, edit, sending ->
                ComposerUiState(
                    composerText = text,
                    replyingTo = reply,
                    editingMessage = edit,
                    isSending = sending,
                )
            }.collect { c ->
                _composerState.value = c
            }
        }

        viewModelScope.launch {
            _isLoadingHistory.collect { loading ->
                _uiState.update { it.copy(isLoadingHistory = loading) }
            }
        }

        viewModelScope.launch {
            combine(
                _editHistoryTarget,
                _editHistoryEntries,
                _errorBanner,
                repository.syncError,
                repository.storageError,
            ) { target, entries, err, syncErr, storageErr ->
                ErrorSlice(target, entries, err, syncErr, storageErr)
            }.collect { e ->
                _uiState.update {
                    it.copy(
                        editHistoryTarget = e.target,
                        editHistoryEntries = e.entries,
                        errorBanner = e.err,
                        syncError = e.syncErr,
                        storageError = e.storageErr,
                    )
                }
            }
        }

        if (searchMessageId == 0L) loadInitial() else loadSearchContext()
    }

    private fun loadSearchContext() {
        viewModelScope.launch {
            val page = try {
                repository.readLocalSearchPage(chatId, searchTimeMs.coerceAtMost(Long.MAX_VALUE - 1) + 1)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
            val sorted = page.sortedWith(compareBy<MessageDto> { it.timeMs }.thenBy { it.id })
            val meta = MessageGrouping.compute(sorted.map { GroupingInput(it.id, it.senderId, it.timeMs) })
            val grouped = sorted.zip(meta) { m, group -> ChatMessageItem(m, group) }
            _uiState.update { state ->
                state.copy(
                    searchItems = grouped,
                    reversedSearchItems = grouped.asReversed(),
                    loadingSearch = false,
                )
            }
        }
    }

    fun openLatestFromSearch() {
        _uiState.update {
            it.copy(
                searchTargetId = null,
                searchItems = emptyList(),
                reversedSearchItems = emptyList(),
                loadingSearch = false
            )
        }
        loadInitial()
    }

    override fun onCleared() {
        readMarkerGate.dispose()
        repository.messageRepository.setReadingOlder(chatId, false)
        repository.scrollMemory.persistIfDirty(repository.myUserId.value, chatId)
        repository.draftStore.flush()
        if (repository.activeChatId.value == chatId) {
            repository.setActiveChatId(null)
        }
        super.onCleared()
    }

    fun onScrollPositionChanged(
        firstVisibleReversedIndex: Int,
        firstVisibleOffsetPx: Int,
        distanceFromBottomPx: Int,
        bottomClearThresholdPx: Int,
    ) {
        val isReadingOlder = firstVisibleReversedIndex > 2
        if (lastReadingOlderFlag != isReadingOlder) {
            lastReadingOlderFlag = isReadingOlder
            repository.messageRepository.setReadingOlder(chatId, isReadingOlder)
        }
        val items = _uiState.value.items
        if (items.isEmpty()) return
        val chronoIdx = (items.lastIndex - firstVisibleReversedIndex).coerceIn(0, items.lastIndex)
        if (chronoIdx > highestVisibleChronoIndex) {
            highestVisibleChronoIndex = chronoIdx
            readMarkerGate.schedule()
        }
        if (chronoIdx == lastSavedAnchorIdx && distanceFromBottomPx > bottomClearThresholdPx) {
            return
        }
        lastSavedAnchorIdx = chronoIdx
        val anchorMsg = items[chronoIdx].message
        repository.scrollMemory.remember(
            accountId = repository.myUserId.value,
            chatId = chatId,
            point = ChatScrollPoint(
                messageKey = stableMessageKey(anchorMsg),
                messageId = anchorMsg.id,
                timeMs = anchorMsg.timeMs,
                offsetPx = firstVisibleOffsetPx,
            ),
            distanceFromBottomPx = distanceFromBottomPx,
            bottomClearThresholdPx = bottomClearThresholdPx,
        )
    }

    fun consumeInitialAnchor() {
        _initialAnchor.value = null
        readMarkerGate.release()
    }

    private suspend fun flushVisibleReadMark() {
        val items = _uiState.value.items
        if (items.isEmpty()) return
        val idx = highestVisibleChronoIndex.coerceIn(0, items.lastIndex)
        val visible = items[idx].message
        if (visible.id == 0L) return
        val remaining = (items.lastIndex - idx).coerceAtLeast(0)
        repository.markReadIfAllowed(
            chatId = chatId,
            markMs = visible.timeMs,
            messageId = visible.id,
            forceManual = false,
            remainingUnreadEstimate = remaining,
        )
    }

    private fun loadInitial() {
        viewModelScope.launch {
            _isLoadingHistory.value = true
            readMarkerGate.hold()
            try {
                reachedRemoteEnd = false
                val recent = repository.openChat(chatId)
                val allLoaded = repository.messageRepository.snapshot(chatId).ifEmpty { recent }
                if (!initialAnchorResolved && allLoaded.isNotEmpty()) {
                    initialAnchorResolved = true
                    val accountId = repository.myUserId.value
                    val saved = repository.scrollMemory.get(accountId, chatId)
                    val firstUnread = _uiState.value.chat?.unreadCount?.takeIf { it > 0 }?.let { unread ->
                        val idx = (allLoaded.size - unread).coerceIn(0, allLoaded.lastIndex)
                        allLoaded[idx].id
                    }
                    val candidates = allLoaded.map {
                        ChatScrollCandidate(
                            stableKey = stableMessageKey(it),
                            messageId = it.id,
                            timeMs = it.timeMs,
                        )
                    }
                    val anchor = repository.scrollAnchorPolicy.resolve(
                        chronological = candidates,
                        explicitTargetId = searchMessageId.takeIf { it != 0L },
                        firstUnreadId = firstUnread,
                        savedPoint = saved,
                    )
                    highestVisibleChronoIndex = anchor.index
                    _initialAnchor.value = anchor
                } else {
                    readMarkerGate.release()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                readMarkerGate.release()
                _errorBanner.value = e.readableMessage()
            } finally {
                _isLoadingHistory.value = false
            }
        }
    }

    fun loadOlderHistory() {
        if (_isLoadingHistory.value) return
        if (_uiState.value.items.isEmpty()) return
        viewModelScope.launch {
            _isLoadingHistory.value = true
            try {
                val hasRemoteMore = repository.loadOlderHistory(chatId, !reachedRemoteEnd)
                if (!hasRemoteMore) {
                    reachedRemoteEnd = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorBanner.value = e.readableMessage()
            } finally {
                _isLoadingHistory.value = false
            }
        }
    }

    fun loadNewerHistory() {
        if (_isLoadingHistory.value || !_uiState.value.hasMoreNewer) return
        viewModelScope.launch {
            _isLoadingHistory.value = true
            try {
                repository.loadNewerHistory(chatId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorBanner.value = e.readableMessage()
            } finally {
                _isLoadingHistory.value = false
            }
        }
    }

    fun jumpToLatest() {
        viewModelScope.launch {
            runCatching { repository.jumpToLatest(chatId) }
                .onFailure { _errorBanner.value = it.readableMessage() }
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

    fun dismissStorageError() {
        repository.dismissStorageError()
    }

    fun retryStorageRecovery() {
        viewModelScope.launch {
            repository.dismissStorageError()
            runCatching { repository.messageRepository.reconcileActiveChat(chatId) }
                .onFailure { _errorBanner.value = it.readableMessage() }
        }
    }

    fun completeEnterTransition(cid: Long) {
        _activeEnterTransition.update { if (it?.cid == cid) null else it }
    }

    private fun isCurrentChatE2ee(): Boolean =
        _uiState.value.items.any { it.message.isE2ee } || _composerText.value.startsWith("MAXE2EE")

    fun onComposerTextChanged(text: String) {
        composerSend.noteDraftChange()
        _composerText.value = text
        if (_editingMessage.value == null) {
            repository.draftStore.scheduleSave(
                scope = viewModelScope,
                accountId = repository.myUserId.value,
                chatId = chatId,
                text = text,
                replyToMessageId = _replyingTo.value?.id,
                isE2ee = isCurrentChatE2ee(),
            )
        }
        val now = System.currentTimeMillis()
        if (text.isNotBlank() && _editingMessage.value == null && now - lastTypingSentMs > 4000L) {
            lastTypingSentMs = now
            viewModelScope.launch {
                repository.sendTypingIfAllowed(chatId)
            }
        }
    }

    fun startReply(message: MessageDto) {
        if (!hasServerMessageId(message.id)) return
        composerSend.noteDraftChange()
        _editingMessage.value = null
        _replyingTo.value = message
        repository.draftStore.scheduleSave(
            scope = viewModelScope,
            accountId = repository.myUserId.value,
            chatId = chatId,
            text = _composerText.value,
            replyToMessageId = message.id,
            isE2ee = isCurrentChatE2ee(),
        )
    }

    fun startEdit(message: MessageDto) {
        composerSend.noteDraftChange()
        _replyingTo.value = null
        _editingMessage.value = message
        _composerText.value = message.text
    }

    fun cancelReplyOrEdit() {
        composerSend.noteDraftChange()
        val wasEditing = _editingMessage.value != null
        if (wasEditing) {
            val saved = repository.draftStore.load(
                accountId = repository.myUserId.value,
                chatId = chatId,
                isE2ee = isCurrentChatE2ee(),
            )
            _composerText.value = saved?.text.orEmpty()
        } else {
            repository.draftStore.scheduleSave(
                scope = viewModelScope,
                accountId = repository.myUserId.value,
                chatId = chatId,
                text = _composerText.value,
                replyToMessageId = null,
                isE2ee = isCurrentChatE2ee(),
            )
        }
        _replyingTo.value = null
        _editingMessage.value = null
    }

    fun send(
        silent: Boolean = false,
        scheduleAtMs: Long? = null,
        enterSnapshot: ComposerInputSnapshot? = null,
    ) {
        val rawText = _composerText.value
        val trimmed = rawText.trim()
        val editing = _editingMessage.value
        if (trimmed.isEmpty()) return
        if (editing != null && _isSending.value) return

        val replyTo = _replyingTo.value

        val (effectiveSilent, effectiveText) = if (editing == null && trimmed.startsWith("/silent ")) {
            true to trimmed.removePrefix("/silent ").trim()
        } else {
            silent to trimmed
        }
        if (effectiveText.isEmpty()) return

        if (editing == null) {
            // Clear draft snapshot synchronously BEFORE network send so rapid follow-up typing
            // or a late ACK/failure never erases new text.
            composerSend.noteDraftChange()
            repository.draftStore.clear(repository.myUserId.value, chatId)
            _composerText.value = ""
            _replyingTo.value = null

            viewModelScope.launch {
                _errorBanner.value = null
                try {
                    repository.sendTextMessage(
                        chatId = chatId,
                        text = effectiveText,
                        replyToId = replyTo?.id,
                        silent = effectiveSilent,
                        scheduleAtMs = scheduleAtMs,
                        onOptimisticCreated = { cid ->
                            if (scheduleAtMs == null && enterSnapshot != null) {
                                _activeEnterTransition.value = ActiveTextEnterTransition(
                                    cid = cid,
                                    text = effectiveText,
                                    startBoundsInWindow = enterSnapshot.boundsInWindow,
                                    lineCount = enterSnapshot.lineCount,
                                )
                            }
                        },
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _errorBanner.value = e.readableMessage()
                }
            }
            return
        }

        val submittedRevision = composerSend.snapshot()
        _isSending.value = true
        viewModelScope.launch {
            _errorBanner.value = null
            try {
                composerSend.submit(
                    revision = submittedRevision,
                    send = {
                        repository.editMessage(chatId, editing.id, effectiveText)
                    },
                    onUnchangedSuccess = {
                        _editingMessage.value = null
                        _composerText.value = ""
                        _replyingTo.value = null
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorBanner.value = e.readableMessage()
            } finally {
                _isSending.value = false
            }
        }
    }

    fun reactQuick(message: MessageDto) {
        if (message.id == 0L) return
        val emoji = _uiState.value.settings.quickReactionEmoji
        react(message, emoji)
    }

    fun react(message: MessageDto, emoji: String) {
        if (message.id == 0L) return
        viewModelScope.launch {
            runCatching { repository.toggleReaction(chatId, message.id, emoji) }
                .onFailure { _errorBanner.value = it.readableMessage() }
        }
    }

    fun deleteMessage(message: MessageDto, forMe: Boolean) {
        if (message.id == 0L) return
        viewModelScope.launch {
            runCatching { repository.deleteMessages(chatId, listOf(message.id), forMe) }
                .onFailure { _errorBanner.value = it.readableMessage() }
        }
    }

    fun retryMessage(message: MessageDto) {
        val cid = message.cid ?: return
        viewModelScope.launch {
            runCatching { repository.retryOutboxMessage(chatId, cid) }
                .onFailure { _errorBanner.value = it.readableMessage() }
        }
    }

    fun forwardMessage(
        message: MessageDto,
        targetChatId: Long,
        withoutAuthor: Boolean,
    ) {
        if (message.id == 0L) return
        viewModelScope.launch {
            runCatching {
                repository.forwardMessage(
                    toChatId = targetChatId,
                    fromChatId = chatId,
                    messageId = message.id,
                    caption = null,
                    withoutAuthor = withoutAuthor,
                )
            }.onFailure { _errorBanner.value = it.readableMessage() }
        }
    }

    fun sendPhotoUri(uri: Uri) = sendAttachment(uri, "photo.jpg") { name, bytes, caption ->
        repository.sendPhoto(chatId, name, bytes, caption)
    }

    fun sendFileUri(uri: Uri) = sendAttachment(uri, "file.bin") { name, bytes, caption ->
        repository.sendFile(chatId, name, bytes, caption)
    }

    private fun sendAttachment(
        uri: Uri,
        fallbackName: String,
        send: suspend (String, ByteArray, String?) -> Unit,
    ) {
        if (_isSending.value) return
        val draft = composerSend.snapshotAttachment(_composerText.value)
        _isSending.value = true
        viewModelScope.launch {
            _errorBanner.value = null
            try {
                composerSend.submit(
                    revision = draft.revision,
                    send = {
                        val (name, bytes) = readUriBytes(uri, fallbackName)
                        send(name, bytes, draft.caption)
                    },
                    onUnchangedSuccess = { _composerText.value = "" },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorBanner.value = e.readableMessage()
            } finally {
                _isSending.value = false
            }
        }
    }

    fun openFileDownloadUrl(fileId: Long, messageId: Long, onUrl: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { repository.getFileDownloadUrl(fileId, chatId, messageId) }
                .onSuccess(onUrl)
                .onFailure { _errorBanner.value = it.readableMessage() }
        }
    }

    fun loadEditHistory(message: MessageDto) {
        _editHistoryTarget.value = message
        viewModelScope.launch {
            val entries = runCatching { repository.getEditHistory(chatId, message.id) }
                .getOrDefault(emptyList())
            _editHistoryEntries.value = entries
        }
    }

    fun dismissEditHistory() {
        _editHistoryTarget.value = null
        _editHistoryEntries.value = emptyList()
    }

    fun toggleChatGhost() {
        viewModelScope.launch {
            val currentActive = _uiState.value.isGhostActive
            preferences.setChatGhostOverride(chatId, !currentActive)
        }
    }

    fun markReadManually() {
        val latest = _uiState.value.items.lastOrNull()?.message ?: return
        viewModelScope.launch {
            repository.markReadIfAllowed(
                chatId = chatId,
                markMs = latest.timeMs,
                messageId = latest.id.takeIf { it != 0L },
                forceManual = true,
            )
        }
    }

    fun showFileOpenError() {
        _errorBanner.value = "Не удалось открыть файл на устройстве"
    }

    fun clearError() {
        _errorBanner.value = null
    }

    private suspend fun readUriBytes(uri: Uri, fallbackName: String): Pair<String, ByteArray> =
        withContext(Dispatchers.IO) {
            val resolver = appContext.contentResolver
            var name = fallbackName
            resolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) {
                    name = cursor.getString(idx) ?: fallbackName
                }
            }
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Не удалось прочитать файл")
            name to bytes
        }

    private data class DataSlice(
        val chat: ChatDto?,
        val typing: String?,
        val settings: AppSettings,
        val ghostActive: Boolean,
        val items: List<ChatMessageItem>,
        val reversedItems: List<ChatMessageItem>,
        val hasMoreNewer: Boolean,
    )

    suspend fun loadRawJson(messageId: Long): String =
        withContext(Dispatchers.IO) { repository.getMessageRawJson(chatId, messageId) }

    private data class ErrorSlice(
        val target: MessageDto?,
        val entries: List<EditHistoryEntryDto>,
        val err: String?,
        val syncErr: String?,
        val storageErr: StorageErrorInfo?,
    )

    class Factory(
        private val chatId: Long,
        private val repository: MaxRepository,
        private val preferences: AppPreferences,
        private val appContext: Context,
        private val searchMessageId: Long = 0L,
        private val searchTimeMs: Long = 0L,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChatViewModel(chatId, repository, preferences, appContext, searchMessageId, searchTimeMs) as T
        }
    }
}

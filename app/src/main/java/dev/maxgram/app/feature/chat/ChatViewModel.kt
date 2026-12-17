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
import dev.maxgram.app.core.rust.readableMessage
import dev.maxgram.app.core.rust.uniffi.ChatDto
import dev.maxgram.app.core.rust.uniffi.EditHistoryEntryDto
import dev.maxgram.app.core.rust.uniffi.MessageDto
import dev.maxgram.app.core.service.MaxNotificationHelper
import dev.maxgram.app.core.stealth.GhostModePolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ChatMessageItem(
    val message: MessageDto,
    val meta: MessageGroupMeta,
)

data class ChatUiState(
    val chatId: Long = 0L,
    val chat: ChatDto? = null,
    val allChats: List<ChatDto> = emptyList(),
    val typingLabel: String? = null,
    val settings: AppSettings = AppSettings(),
    val isGhostActive: Boolean = false,
    val items: List<ChatMessageItem> = emptyList(),
    val isLoadingHistory: Boolean = false,
    val isSending: Boolean = false,
    val composerText: String = "",
    val replyingTo: MessageDto? = null,
    val editingMessage: MessageDto? = null,
    val editHistoryEntries: List<EditHistoryEntryDto> = emptyList(),
    val editHistoryTarget: MessageDto? = null,
    val errorBanner: String? = null,
    val searchTargetId: Long? = null,
    val searchItems: List<ChatMessageItem> = emptyList(),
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

    private var lastTypingSentMs = 0L
    private var reachedRemoteEnd = false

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

        viewModelScope.launch {
            combine(
                repository.chats,
                repository.messagesByChat,
                repository.typingByChat,
                repository.settings,
            ) { chats, msgMap, typingMap, settings ->
                val chat = chats.firstOrNull { it.id == chatId }
                val rawMsgs = msgMap[chatId].orEmpty()
                val metas = MessageGrouping.compute(
                    rawMsgs.map { GroupingInput(it.id, it.senderId, it.timeMs) },
                )
                val grouped = rawMsgs.zip(metas) { m, meta -> ChatMessageItem(m, meta) }
                DataSlice(
                    chat = chat,
                    allChats = chats,
                    typing = typingMap[chatId] ?: chat?.typingLabel,
                    settings = settings,
                    ghostActive = GhostModePolicy.isGhostActiveForChat(settings.ghost, chatId),
                    items = grouped,
                )
            }.collect { d ->
                _uiState.update {
                    it.copy(
                        chat = d.chat,
                        allChats = d.allChats,
                        typingLabel = d.typing,
                        settings = d.settings,
                        isGhostActive = d.ghostActive,
                        items = d.items,
                    )
                }
            }
        }

        viewModelScope.launch {
            combine(
                _composerText,
                _replyingTo,
                _editingMessage,
                _isLoadingHistory,
                _isSending,
            ) { text, reply, edit, loading, sending ->
                ComposerSlice(text, reply, edit, loading, sending)
            }.collect { c ->
                _uiState.update {
                    it.copy(
                        composerText = c.text,
                        replyingTo = c.reply,
                        editingMessage = c.edit,
                        isLoadingHistory = c.loading,
                        isSending = c.sending,
                    )
                }
            }
        }

        viewModelScope.launch {
            combine(
                _editHistoryTarget,
                _editHistoryEntries,
                _errorBanner,
            ) { target, entries, err ->
                Triple(target, entries, err)
            }.collect { (target, entries, err) ->
                _uiState.update {
                    it.copy(
                        editHistoryTarget = target,
                        editHistoryEntries = entries,
                        errorBanner = err,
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
            _uiState.update { state ->
                state.copy(
                    searchItems = sorted.zip(meta) { m, group -> ChatMessageItem(m, group) },
                    loadingSearch = false,
                )
            }
        }
    }

    fun openLatestFromSearch() {
        _uiState.update { it.copy(searchTargetId = null, searchItems = emptyList(), loadingSearch = false) }
        loadInitial()
    }

    override fun onCleared() {
        if (repository.activeChatId.value == chatId) {
            repository.setActiveChatId(null)
        }
        super.onCleared()
    }

    private fun loadInitial() {
        viewModelScope.launch {
            _isLoadingHistory.value = true
            try {
                val recent = loadRecentChatHistory(
                    readLocal = { repository.loadLocalMessages(chatId, limit = 60) },
                    fetchBefore = { anchorMs ->
                        repository.fetchRemoteHistory(chatId, fromMs = anchorMs, backward = 50)
                    },
                )
                val latest = recent.lastOrNull()
                if (latest != null && latest.id != 0L) {
                    repository.markReadIfAllowed(chatId, latest.timeMs, latest.id)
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

    fun loadOlderHistory() {
        if (_isLoadingHistory.value) return
        val oldest = _uiState.value.items.firstOrNull()?.message ?: return
        viewModelScope.launch {
            _isLoadingHistory.value = true
            try {
                val olderLocal = repository.loadLocalMessages(
                    chatId = chatId,
                    beforeTimeMs = oldest.timeMs,
                    limit = 50,
                )
                if (olderLocal.isEmpty() && !reachedRemoteEnd) {
                    val fetched = repository.fetchRemoteHistory(
                        chatId = chatId,
                        fromMs = oldest.timeMs,
                        backward = 40,
                    )
                    if (fetched.isEmpty()) {
                        reachedRemoteEnd = true
                    }
                }
            } catch (e: Exception) {
                _errorBanner.value = e.readableMessage()
            } finally {
                _isLoadingHistory.value = false
            }
        }
    }

    fun onComposerTextChanged(text: String) {
        composerSend.noteDraftChange()
        _composerText.value = text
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
    }

    fun startEdit(message: MessageDto) {
        composerSend.noteDraftChange()
        _replyingTo.value = null
        _editingMessage.value = message
        _composerText.value = message.text
    }

    fun cancelReplyOrEdit() {
        composerSend.noteDraftChange()
        if (_editingMessage.value != null) {
            _composerText.value = ""
        }
        _replyingTo.value = null
        _editingMessage.value = null
    }

    fun send(silent: Boolean = false, scheduleAtMs: Long? = null) {
        val rawText = _composerText.value
        val trimmed = rawText.trim()
        if (trimmed.isEmpty() || _isSending.value) return

        val editing = _editingMessage.value
        val replyTo = _replyingTo.value

        val (effectiveSilent, effectiveText) = if (editing == null && trimmed.startsWith("/silent ")) {
            true to trimmed.removePrefix("/silent ").trim()
        } else {
            silent to trimmed
        }
        if (effectiveText.isEmpty()) return

        val submittedRevision = composerSend.snapshot()
        _isSending.value = true
        viewModelScope.launch {
            _errorBanner.value = null
            try {
                composerSend.submit(
                    revision = submittedRevision,
                    send = {
                        if (editing != null) {
                            repository.editMessage(chatId, editing.id, effectiveText)
                        } else {
                            repository.sendTextMessage(
                                chatId = chatId,
                                text = effectiveText,
                                replyToId = replyTo?.id,
                                silent = effectiveSilent,
                                scheduleAtMs = scheduleAtMs,
                            )
                        }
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
        val allChats: List<ChatDto>,
        val typing: String?,
        val settings: AppSettings,
        val ghostActive: Boolean,
        val items: List<ChatMessageItem>,
    )

    private data class ComposerSlice(
        val text: String,
        val reply: MessageDto?,
        val edit: MessageDto?,
        val loading: Boolean,
        val sending: Boolean,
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

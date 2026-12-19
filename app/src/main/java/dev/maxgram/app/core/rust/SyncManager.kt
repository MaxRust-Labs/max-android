package dev.maxgram.app.core.rust

import android.util.Log
import dev.maxgram.app.core.rust.uniffi.ChatDto
import dev.maxgram.app.core.rust.uniffi.ConnectionStateDto
import dev.maxgram.app.core.rust.uniffi.MaxEventListener
import dev.maxgram.app.core.rust.uniffi.UpdateEventDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SyncDiagnostics(
    val laggedEvents: Long = 0L,
    val unknownEvents: Long = 0L,
    val lastUnknownEvent: String? = null,
)

data class StorageErrorInfo(
    val operation: String,
    val message: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

interface SyncEventDelegate {
    fun onConnectionChanged(state: ConnectionStateDto)
    suspend fun onLoggedIn(userId: Long, displayName: String)
    suspend fun onProfileUpdated(userId: Long, displayName: String, avatarUrl: String?) {}
    suspend fun onRefreshChatsAndFolders()
    suspend fun onChatUpdated(chat: ChatDto) { onRefreshChatsAndFolders() }
    suspend fun onReadMark(chatId: Long, unreadCount: Int, markMs: Long) { onRefreshChatsAndFolders() }
    suspend fun onChatMessageChanged(chatId: Long) { onRefreshChatsAndFolders() }
    suspend fun onRefreshFoldersOnly() { onRefreshChatsAndFolders() }
    suspend fun onPresenceUpdated(userId: Long, isOnline: Boolean) {}
    fun onTyping(chatId: Long, label: String?)
    fun onSessionExpired()
    suspend fun onLagged(skipped: Long)
}

class SyncManager(
    private val scope: CoroutineScope,
    private val messageRepository: MessageRepository,
    private val delegate: SyncEventDelegate,
    private val logWarn: (String) -> Unit = { msg -> runCatching { Log.w("SyncManager", msg) } },
    private val logDebug: (String) -> Unit = { msg -> runCatching { Log.d("SyncManager", msg) } },
) {
    private val _events = MutableSharedFlow<UpdateEventDto>(extraBufferCapacity = 256)
    val events: SharedFlow<UpdateEventDto> = _events.asSharedFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private val _storageError = MutableStateFlow<StorageErrorInfo?>(null)
    val storageError: StateFlow<StorageErrorInfo?> = _storageError.asStateFlow()

    private val _diagnostics = MutableStateFlow(SyncDiagnostics())
    val diagnostics: StateFlow<SyncDiagnostics> = _diagnostics.asStateFlow()

    private var consumer: Job? = null

    fun reportFolderError(message: String) {
        _syncError.value = message
    }

    fun clearError() {
        _syncError.value = null
        _storageError.value = null
    }

    fun clearStorageError() {
        _storageError.value = null
    }

    suspend fun stop() {
        consumer?.cancelAndJoin()
        consumer = null
    }

    fun cancelActive() {
        consumer?.cancel()
    }

    // Each native client owns a queue. Late callbacks cannot reach its successor.
    suspend fun replaceListener(): MaxEventListener {
        consumer?.cancelAndJoin()
        val updates = Channel<UpdateEventDto>(Channel.UNLIMITED)
        consumer = scope.launch {
            for (event in updates) {
                try {
                    _events.emit(event)
                    dispatch(event)
                    if (event is UpdateEventDto.SessionExpired) break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logWarn("Could not apply a session update: ${e.javaClass.simpleName}")
                }
            }
        }.also { job -> job.invokeOnCompletion { updates.cancel() } }

        return object : MaxEventListener {
            override fun onEvent(event: UpdateEventDto) {
                updates.trySend(event)
            }
        }
    }

    internal suspend fun dispatch(event: UpdateEventDto) {
        when (event) {
            is UpdateEventDto.ConnectionChanged -> {
                if (event.state is ConnectionStateDto.Connected) {
                    _syncError.value = null
                }
                delegate.onConnectionChanged(event.state)
            }
            is UpdateEventDto.LoggedIn -> {
                _syncError.value = null
                delegate.onLoggedIn(event.userId, event.displayName)
            }
            is UpdateEventDto.ProfileUpdated -> {
                delegate.onProfileUpdated(event.userId, event.displayName, event.avatarUrl)
            }
            is UpdateEventDto.NewMessage -> {
                messageRepository.upsertMessage(event.chatId, event.message)
                delegate.onTyping(event.chatId, null)
                delegate.onChatMessageChanged(event.chatId)
            }
            is UpdateEventDto.MessageEdited -> {
                messageRepository.upsertMessage(event.chatId, event.message)
                delegate.onChatMessageChanged(event.chatId)
            }
            is UpdateEventDto.MessagesDeleted -> {
                messageRepository.applyMessagesDeleted(
                    chatId = event.chatId,
                    messageIds = event.messageIds,
                    preserved = event.preserved,
                    deletedAtMs = event.deletedAtMs,
                )
                delegate.onChatMessageChanged(event.chatId)
            }
            is UpdateEventDto.Typing -> {
                delegate.onTyping(event.chatId, event.label)
            }
            is UpdateEventDto.ChatUpdated -> {
                delegate.onChatUpdated(event.chat)
            }
            is UpdateEventDto.ReadMark -> {
                delegate.onReadMark(event.chatId, event.unreadCount, event.markMs)
            }
            is UpdateEventDto.FoldersUpdated -> {
                delegate.onRefreshFoldersOnly()
            }
            is UpdateEventDto.PresenceUpdated -> {
                delegate.onPresenceUpdated(event.userId, event.isOnline)
            }
            is UpdateEventDto.OutboxConfirmed -> {
                messageRepository.applyOutboxConfirmed(
                    chatId = event.chatId,
                    cid = event.cid,
                    message = event.message,
                )
                delegate.onChatMessageChanged(event.chatId)
            }
            is UpdateEventDto.OutboxFailed -> {
                messageRepository.applyOutboxFailed(
                    chatId = event.chatId,
                    cid = event.cid,
                    permanent = event.permanent,
                )
                if (event.permanent && event.reason.isNotBlank()) {
                    _syncError.value = event.reason
                }
            }
            is UpdateEventDto.ReactionsChanged -> {
                messageRepository.applyReactions(
                    chatId = event.chatId,
                    messageId = event.messageId,
                    reactions = event.reactions,
                )
            }
            is UpdateEventDto.Lagged -> {
                val skipped = event.skipped.toLong().coerceAtLeast(1L)
                _diagnostics.update { it.copy(laggedEvents = it.laggedEvents + skipped) }
                delegate.onLagged(skipped)
            }
            is UpdateEventDto.UnknownEvent -> {
                _diagnostics.update {
                    it.copy(
                        unknownEvents = it.unknownEvents + 1L,
                        lastUnknownEvent = event.eventType,
                    )
                }
                logDebug("Observed unhandled SDK event type=${event.eventType}")
            }
            is UpdateEventDto.SessionExpired -> {
                _syncError.value = null
                delegate.onSessionExpired()
            }
            is UpdateEventDto.StorageError -> {
                _storageError.value = StorageErrorInfo(
                    operation = event.operation,
                    message = event.message.ifBlank { "Ошибка записи локальной базы данных" },
                )
                logWarn("SQLite write error during ${event.operation}: ${event.message}")
            }
            is UpdateEventDto.Error -> {
                val msg = event.message.ifBlank { "Ошибка синхронизации с сервером" }
                _syncError.value = msg
                logWarn("SDK reported an update error")
            }
        }
    }
}

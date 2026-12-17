package dev.maxgram.app.core.rust

import android.content.Context
import android.util.Log
import dev.maxgram.app.core.prefs.AppPreferences
import dev.maxgram.app.core.prefs.AppSettings
import dev.maxgram.app.core.prefs.ResourceProfileOption
import dev.maxgram.app.core.rust.uniffi.AuthStateDto
import dev.maxgram.app.core.rust.uniffi.ChatDto
import dev.maxgram.app.core.rust.uniffi.ClientOptionsDto
import dev.maxgram.app.core.rust.uniffi.ConnectionStateDto
import dev.maxgram.app.core.rust.uniffi.EditHistoryEntryDto
import dev.maxgram.app.core.rust.uniffi.FfiException
import dev.maxgram.app.core.rust.uniffi.FolderDto
import dev.maxgram.app.core.rust.uniffi.FtsSearchHitDto
import dev.maxgram.app.core.rust.uniffi.IntegrityInfoDto
import dev.maxgram.app.core.rust.uniffi.MaxAndroidBridge
import dev.maxgram.app.core.rust.uniffi.MaxEventListener
import dev.maxgram.app.core.rust.uniffi.MessageDto
import dev.maxgram.app.core.rust.uniffi.ResourceProfileDto
import dev.maxgram.app.core.rust.uniffi.UpdateEventDto
import dev.maxgram.app.core.rust.uniffi.createBridge
import dev.maxgram.app.core.rust.uniffi.initAndroidLogging
import dev.maxgram.app.core.stealth.ExifStripper
import dev.maxgram.app.core.stealth.GhostModePolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

class MaxRepository(
    private val context: Context,
    private val preferences: AppPreferences,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bridgeMutex = Mutex()
    private var bridge: MaxAndroidBridge? = null

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _connectionState = MutableStateFlow<ConnectionStateDto>(ConnectionStateDto.Disconnected)
    val connectionState: StateFlow<ConnectionStateDto> = _connectionState.asStateFlow()

    private val _pingMs = MutableStateFlow<Long?>(null)
    val pingMs: StateFlow<Long?> = _pingMs.asStateFlow()

    private val _myUserId = MutableStateFlow(0L)
    val myUserId: StateFlow<Long> = _myUserId.asStateFlow()

    private val _myDisplayName = MutableStateFlow("MaxGram")
    val myDisplayName: StateFlow<String> = _myDisplayName.asStateFlow()

    private val _isLoggedIn = MutableStateFlow(false)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _sessionExpired = MutableStateFlow(false)
    val sessionExpired: StateFlow<Boolean> = _sessionExpired.asStateFlow()

    private val _chats = MutableStateFlow<List<ChatDto>>(emptyList())
    val chats: StateFlow<List<ChatDto>> = _chats.asStateFlow()

    private val _folders = MutableStateFlow<List<FolderDto>>(emptyList())
    val folders: StateFlow<List<FolderDto>> = _folders.asStateFlow()

    private val _messagesByChat = MutableStateFlow<Map<Long, List<MessageDto>>>(emptyMap())
    val messagesByChat: StateFlow<Map<Long, List<MessageDto>>> = _messagesByChat.asStateFlow()

    private val _typingByChat = MutableStateFlow<Map<Long, String?>>(emptyMap())
    val typingByChat: StateFlow<Map<Long, String?>> = _typingByChat.asStateFlow()

    @Volatile private var foreground = false

    fun setForeground(visible: Boolean) {
        foreground = visible
        if (visible && _isLoggedIn.value && _connectionState.value is ConnectionStateDto.Disconnected) {
            scope.launch { reconnectNow() }
        }
    }

    fun isChatVisible(chatId: Long): Boolean = foreground && activeChatId.value == chatId

    private val _activeChatId = MutableStateFlow<Long?>(null)
    val activeChatId: StateFlow<Long?> = _activeChatId.asStateFlow()

    private val _events = MutableSharedFlow<UpdateEventDto>(extraBufferCapacity = 256)
    val events: SharedFlow<UpdateEventDto> = _events.asSharedFlow()

    private val sessionMutex = Mutex()
    private var consumer: Job? = null
    private var appliedConnectOptions: ClientOptionsDto? = null

    // Each native client owns a queue. Late callbacks cannot reach its successor.
    private suspend fun replaceListener(): MaxEventListener {
        consumer?.cancelAndJoin()
        val updates = Channel<UpdateEventDto>(Channel.UNLIMITED)
        consumer = scope.launch {
            for (event in updates) {
                try {
                    _events.emit(event)
                    handleUpdateEvent(event)
                    if (event is UpdateEventDto.SessionExpired) break
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    Log.w("MaxRepository", "Could not apply a session update")
                }
            }
        }.also { job -> job.invokeOnCompletion { updates.cancel() } }
        return object : MaxEventListener {
            override fun onEvent(event: UpdateEventDto) {
                updates.trySend(event)
            }
        }
    }

    private suspend fun <T> connect(block: suspend (MaxEventListener) -> T): T {
        val listener = replaceListener()
        _connectionState.value = ConnectionStateDto.Connecting
        _sessionExpired.value = false
        try {
            return block(listener)
        } catch (e: Exception) {
            consumer?.cancel()
            _connectionState.value = ConnectionStateDto.Disconnected
            throw e
        }
    }

    init {
        initAndroidLogging()
        scope.launch {
            preferences.settingsFlow.collect { newSettings ->
                val prev = _settings.value
                _settings.value = newSettings
                val b = bridge
                if (b != null && (prev.proxyUrl != newSettings.proxyUrl ||
                        prev.devicePreset != newSettings.devicePreset ||
                        prev.preserveDeletedMessages != newSettings.preserveDeletedMessages ||
                        prev.resourceProfile != newSettings.resourceProfile)
                ) {
                    b.updateOptions(newSettings.toClientOptions())
                }
            }
        }
    }

    fun setActiveChatId(chatId: Long?) {
        _activeChatId.value = chatId
    }

    private fun dbFilePath(): String {
        val dir = File(context.filesDir, "maxgram")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "max_session.db").absolutePath
    }

    private fun ResourceProfileOption.toDto(): ResourceProfileDto = when (this) {
        ResourceProfileOption.COMPACT -> ResourceProfileDto.COMPACT
        ResourceProfileOption.STANDARD -> ResourceProfileDto.STANDARD
        ResourceProfileOption.DESKTOP -> ResourceProfileDto.DESKTOP
    }

    private fun AppSettings.toClientOptions(): ClientOptionsDto = ClientOptionsDto(
        dbPath = dbFilePath(),
        proxyUrl = proxyUrl.trim().takeIf { it.isNotEmpty() },
        devicePreset = devicePreset.id,
        preserveDeletedMessages = preserveDeletedMessages,
        resourceProfile = resourceProfile.toDto(),
        connectTimeoutSecs = 15u,
        requestTimeoutSecs = 20u,
        maxReconnectAttempts = null,
    )

    private suspend fun ensureBridge(): MaxAndroidBridge {
        bridge?.let { return it }
        return bridgeMutex.withLock {
            bridge?.let { return@withLock it }
            val currentSettings = preferences.settingsFlow.first()
            _settings.value = currentSettings
            val created = createBridge(currentSettings.toClientOptions())
            bridge = created
            created
        }
    }

    suspend fun hasSavedSession(): Boolean = !_sessionExpired.value && ensureBridge().hasSavedSession()

    suspend fun importSessionJson(json: String) {
        ensureBridge().importSessionJson(json)
        _sessionExpired.value = false
    }

    suspend fun connectWithSavedSession() = sessionMutex.withLock {
        if (_isLoggedIn.value) return@withLock
        val b = ensureBridge()
        val opts = _settings.value.toClientOptions()
        b.updateOptions(opts)
        connect { b.connect(it) }
        appliedConnectOptions = opts
        _connectionState.value = b.connectionState()
        val uid = b.myUserId()
        val name = b.myDisplayName()
        if (!_sessionExpired.value) onAuthLoggedIn(uid, name)
    }

    suspend fun connectForAuth(): AuthStateDto = sessionMutex.withLock {
        val b = ensureBridge()
        val opts = _settings.value.toClientOptions()
        b.updateOptions(opts)
        connect { b.connectForAuth(it) }.also {
            appliedConnectOptions = opts
        }
    }

    suspend fun requestAuthCode(phone: String, resend: Boolean = false): AuthStateDto {
        return ensureBridge().requestAuthCode(phone, resend)
    }

    suspend fun verifyAuthCode(code: String): AuthStateDto {
        val res = ensureBridge().verifyAuthCode(code)
        if (res is AuthStateDto.LoggedIn) {
            onAuthLoggedIn(res.userId, res.displayName)
        }
        return res
    }

    suspend fun verifyAuthPassword(password: String): AuthStateDto {
        val res = ensureBridge().verifyAuthPassword(password)
        if (res is AuthStateDto.LoggedIn) {
            onAuthLoggedIn(res.userId, res.displayName)
        }
        return res
    }

    suspend fun confirmRegistration(firstName: String, lastName: String?): AuthStateDto {
        val res = ensureBridge().confirmRegistration(firstName, lastName)
        if (res is AuthStateDto.LoggedIn) {
            onAuthLoggedIn(res.userId, res.displayName)
        }
        return res
    }

    private suspend fun onAuthLoggedIn(userId: Long, displayName: String) {
        _isLoggedIn.value = true
        _myUserId.value = userId
        _myDisplayName.value = displayName
        refreshChatsAndFolders()
        measurePing()
    }

    private val reconnectMutex = Mutex()

    suspend fun reconnectNow() {
        val b = bridge ?: return
        if (!reconnectMutex.tryLock()) return
        try {
            sessionMutex.withLock {
                if (!_isLoggedIn.value) return
                val opts = _settings.value.toClientOptions()
                b.updateOptions(opts)
                val needsFreshClient =
                    b.connectionState() is ConnectionStateDto.Disconnected ||
                        appliedConnectOptions != opts
                if (needsFreshClient) {
                    connect { b.connect(it) }
                    appliedConnectOptions = opts
                    _connectionState.value = b.connectionState()
                } else {
                    try {
                        b.reconnectNow()
                    } catch (_: FfiException.NotConnected) {
                        connect { b.connect(it) }
                        appliedConnectOptions = opts
                        _connectionState.value = b.connectionState()
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _connectionState.value = ConnectionStateDto.Disconnected
        } finally {
            reconnectMutex.unlock()
        }
    }

    suspend fun measurePing() {
        val b = bridge ?: return
        runCatching {
            val ms = b.pingMs().toLong()
            _pingMs.value = ms
        }
    }

    suspend fun refreshChatsAndFolders() {
        val b = bridge ?: return
        _chats.value = b.listChats("", null)
        _folders.value = b.listFolders()
    }

    suspend fun filteredChats(filter: String, folderId: String?): List<ChatDto> {
        val b = bridge ?: return emptyList()
        return b.listChats(filter, folderId)
    }

    // Search context is intentionally not merged with the live timeline: there may be a gap.
    suspend fun readLocalSearchPage(chatId: Long, beforeTimeMs: Long): List<MessageDto> =
        ensureBridge().getMessagesLocal(chatId, beforeTimeMs, 60)

    suspend fun loadLocalMessages(chatId: Long, beforeTimeMs: Long? = null, limit: Long = 50): List<MessageDto> {
        val b = ensureBridge()
        val loaded = b.getMessagesLocal(chatId, beforeTimeMs, limit)
        if (beforeTimeMs == null) {
            _messagesByChat.update { it + (chatId to loaded) }
        } else if (loaded.isNotEmpty()) {
            _messagesByChat.update { map ->
                val existing = map[chatId].orEmpty()
                val merged = (loaded + existing)
                    .distinctBy { if (it.id != 0L) "id:${it.id}" else "t:${it.timeMs}:${it.text}" }
                    .sortedWith(compareBy<MessageDto> { it.timeMs }.thenBy { it.id })
                map + (chatId to merged)
            }
        }
        return loaded
    }

    suspend fun fetchRemoteHistory(chatId: Long, fromMs: Long = 0L, backward: Int = 50): List<MessageDto> {
        val b = ensureBridge()
        val fetched = b.fetchChatHistory(chatId, fromMs, backward)
        val reloaded = b.getMessagesLocal(chatId, null, 80)
        _messagesByChat.update { map ->
            val current = map[chatId].orEmpty()
            val merged = (current + reloaded + fetched)
                .distinctBy { if (it.id != 0L) "id:${it.id}" else "t:${it.timeMs}:${it.text}" }
                .sortedWith(compareBy<MessageDto> { it.timeMs }.thenBy { it.id })
            map + (chatId to merged)
        }
        refreshChatsAndFolders()
        return fetched
    }

    suspend fun sendTextMessage(
        chatId: Long,
        text: String,
        replyToId: Long? = null,
        silent: Boolean = false,
        scheduleAtMs: Long? = null,
    ): MessageDto {
        val b = ensureBridge()
        val sent = b.sendTextMessage(chatId, text, replyToId, silent, scheduleAtMs)
        if (scheduleAtMs == null) {
            upsertMessageInState(chatId, sent)
            if (GhostModePolicy.shouldSendReadMark(_settings.value.ghost, chatId, triggeredByReply = true)) {
                runCatching { b.markRead(chatId, sent.timeMs, sent.id) }
            }
            refreshAfterMessageChange()
        }
        return sent
    }

    suspend fun editMessage(chatId: Long, messageId: Long, newText: String): MessageDto {
        val updated = ensureBridge().editMessage(chatId, messageId, newText)
        upsertMessageInState(chatId, updated)
        refreshAfterMessageChange()
        return updated
    }

    private suspend fun refreshAfterMessageChange() {
        refreshAfterAcceptedMessage(
            refresh = ::refreshChatsAndFolders,
            onFailure = { Log.w("MaxRepository", "Could not refresh chat list after accepted message change") },
        )
    }

    suspend fun deleteMessages(chatId: Long, messageIds: List<Long>, forMe: Boolean) {
        ensureBridge().deleteMessages(chatId, messageIds, forMe)
        val idSet = messageIds.toSet()
        _messagesByChat.update { map ->
            val current = map[chatId].orEmpty().filterNot { it.id in idSet }
            map + (chatId to current)
        }
        refreshChatsAndFolders()
    }

    suspend fun forwardMessage(
        toChatId: Long,
        fromChatId: Long,
        messageId: Long,
        caption: String? = null,
        withoutAuthor: Boolean = false,
    ): MessageDto {
        val sent = ensureBridge().forwardMessage(toChatId, fromChatId, messageId, caption, withoutAuthor)
        upsertMessageInState(sent.chatId, sent)
        refreshChatsAndFolders()
        return sent
    }

    suspend fun toggleReaction(chatId: Long, messageId: Long, emoji: String) {
        val current = _messagesByChat.value[chatId].orEmpty().firstOrNull { it.id == messageId }
        val alreadyMine = current?.reactions?.any { it.emoji == emoji && it.isMine } == true
        val b = ensureBridge()
        if (alreadyMine) {
            b.cancelReaction(chatId, messageId)
        } else {
            b.reactMessage(chatId, messageId, emoji)
        }
        val reloaded = b.getMessagesLocal(chatId, null, 80)
        _messagesByChat.update { it + (chatId to reloaded) }
    }

    suspend fun markReadIfAllowed(
        chatId: Long,
        markMs: Long,
        messageId: Long?,
        forceManual: Boolean = false,
    ) {
        if (!forceManual && !GhostModePolicy.shouldSendReadMark(_settings.value.ghost, chatId)) {
            return
        }
        runCatching {
            ensureBridge().markRead(chatId, markMs, messageId)
            refreshChatsAndFolders()
        }
    }

    suspend fun sendTypingIfAllowed(chatId: Long) {
        if (!GhostModePolicy.shouldSendTyping(_settings.value.ghost, chatId)) {
            return
        }
        runCatching { ensureBridge().sendTyping(chatId) }
    }

    suspend fun sendPhoto(chatId: Long, filename: String, rawBytes: ByteArray, caption: String? = null): MessageDto {
        val payloadBytes = if (_settings.value.stripExif) {
            ExifStripper.strip(context, rawBytes, filename)
        } else {
            rawBytes
        }
        val sent = ensureBridge().sendPhoto(chatId, filename, payloadBytes, caption)
        upsertMessageInState(sent.chatId, sent)
        refreshChatsAndFolders()
        return sent
    }

    suspend fun sendFile(chatId: Long, filename: String, bytes: ByteArray, caption: String? = null): MessageDto {
        val sent = ensureBridge().sendFile(chatId, filename, bytes, caption)
        upsertMessageInState(sent.chatId, sent)
        refreshChatsAndFolders()
        return sent
    }

    suspend fun getFileDownloadUrl(fileId: Long, chatId: Long, messageId: Long): String {
        return ensureBridge().getFileDownloadUrl(fileId, chatId, messageId)
    }

    suspend fun getEditHistory(chatId: Long, messageId: Long): List<EditHistoryEntryDto> {
        return ensureBridge().getEditHistory(chatId, messageId)
    }

    suspend fun searchLocalFts(query: String, chatId: Long? = null, limit: Long = 30): List<FtsSearchHitDto> {
        return ensureBridge().searchLocalFts(query, chatId, limit)
    }

    suspend fun extractAndSaveIntegrityFromApk(apkPath: String, version: String): IntegrityInfoDto {
        return ensureBridge().extractAndSaveIntegrityFromApk(apkPath, version)
    }

    suspend fun getActiveIntegrityInfo(): IntegrityInfoDto? {
        return ensureBridge().getActiveIntegrityInfo()
    }

    suspend fun rawRpcJson(opcode: Int, jsonBody: String): String {
        return ensureBridge().rawRpcJson(opcode.toUShort(), jsonBody)
    }

    suspend fun logout() = sessionMutex.withLock {
        ensureBridge().logout()
        consumer?.cancelAndJoin()
        consumer = null
        clearAccountState(expired = false)
    }

    private fun clearAccountState(expired: Boolean) {
        appliedConnectOptions = null
        _activeChatId.value = null
        _typingByChat.value = emptyMap()
        _pingMs.value = null
        _myDisplayName.value = "MaxGram"
        _sessionExpired.value = expired
        _isLoggedIn.value = false
        _chats.value = emptyList()
        _folders.value = emptyList()
        _messagesByChat.value = emptyMap()
        _myUserId.value = 0L
        _connectionState.value = ConnectionStateDto.Disconnected
    }

    private fun upsertMessageInState(chatId: Long, msg: MessageDto) {
        _messagesByChat.update { map ->
            val list = map[chatId].orEmpty().toMutableList()
            val idx = if (msg.id != 0L) list.indexOfFirst { it.id == msg.id } else -1
            if (idx >= 0) {
                list[idx] = msg
            } else {
                list.add(msg)
            }
            list.sortWith(compareBy<MessageDto> { it.timeMs }.thenBy { it.id })
            map + (chatId to list)
        }
    }

    private suspend fun handleUpdateEvent(event: UpdateEventDto) {
        when (event) {
            is UpdateEventDto.ConnectionChanged -> {
                _connectionState.value = event.state
                if (event.state is ConnectionStateDto.Connected) {
                    measurePing()
                }
            }
            is UpdateEventDto.LoggedIn -> {
                _isLoggedIn.value = true
                _myUserId.value = event.userId
                _myDisplayName.value = event.displayName
                refreshChatsAndFolders()
            }
            is UpdateEventDto.NewMessage -> {
                upsertMessageInState(event.chatId, event.message)
                _typingByChat.update { it - event.chatId }
                refreshChatsAndFolders()
            }
            is UpdateEventDto.MessageEdited -> {
                upsertMessageInState(event.chatId, event.message)
                refreshChatsAndFolders()
            }
            is UpdateEventDto.MessagesDeleted -> {
                if (event.preserved) {
                    val reloaded = bridge?.getMessagesLocal(event.chatId, null, 80)
                    if (reloaded != null) {
                        _messagesByChat.update { it + (event.chatId to reloaded) }
                    }
                } else {
                    val delSet = event.messageIds.toSet()
                    _messagesByChat.update { map ->
                        val filtered = map[event.chatId].orEmpty().filterNot { it.id in delSet }
                        map + (event.chatId to filtered)
                    }
                }
                refreshChatsAndFolders()
            }
            is UpdateEventDto.Typing -> {
                _typingByChat.update { it + (event.chatId to event.label) }
            }
            is UpdateEventDto.ChatUpdated,
            is UpdateEventDto.ReadMark,
            is UpdateEventDto.FoldersUpdated,
            is UpdateEventDto.PresenceUpdated -> {
                refreshChatsAndFolders()
            }
            is UpdateEventDto.ReactionsChanged -> {
                val reloaded = bridge?.getMessagesLocal(event.chatId, null, 80)
                if (reloaded != null) {
                    _messagesByChat.update { it + (event.chatId to reloaded) }
                }
            }
            is UpdateEventDto.SessionExpired -> clearAccountState(expired = true)
            is UpdateEventDto.Error -> Log.w("MaxRepository", "SDK reported an update error")
        }
    }
}

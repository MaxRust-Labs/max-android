package dev.maxgram.app.core.rust

import android.content.Context
import android.util.Log
import dev.maxgram.app.core.prefs.AppPreferences
import dev.maxgram.app.core.prefs.AppSettings
import dev.maxgram.app.core.prefs.DraftStore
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
import dev.maxgram.app.core.rust.uniffi.MessageCursorDto
import dev.maxgram.app.core.rust.uniffi.MessageDto
import dev.maxgram.app.core.rust.uniffi.UpdateEventDto
import dev.maxgram.app.core.rust.uniffi.createBridge
import dev.maxgram.app.core.rust.uniffi.initAndroidLogging
import dev.maxgram.app.core.stealth.ExifStripper
import dev.maxgram.app.core.stealth.GhostModePolicy
import dev.maxgram.app.core.stealth.GhostReadStore
import dev.maxgram.app.feature.chat.ChatScrollMemory
import dev.maxgram.app.feature.chat.ScrollAnchorPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.concurrent.atomic.AtomicLong

internal val ALL_FOLDER_IDS = setOf("all.chat.folder", "all", "0")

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

    private val _myAvatarUrl = MutableStateFlow<String?>(null)
    val myAvatarUrl: StateFlow<String?> = _myAvatarUrl.asStateFlow()

    private val _isLoggedIn = MutableStateFlow(false)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _sessionExpired = MutableStateFlow(false)
    val sessionExpired: StateFlow<Boolean> = _sessionExpired.asStateFlow()

    private val _typingByChat = MutableStateFlow<Map<Long, String?>>(emptyMap())
    val typingByChat: StateFlow<Map<Long, String?>> = _typingByChat.asStateFlow()

    private val _activeChatId = MutableStateFlow<Long?>(null)
    val activeChatId: StateFlow<Long?> = _activeChatId.asStateFlow()

    @Volatile private var foreground = false

    val scrollMemory = ChatScrollMemory(File(context.filesDir, "scroll_memory.json"))
    var scrollAnchorPolicy = ScrollAnchorPolicy()
    val ghostReadStore = GhostReadStore(File(context.filesDir, "ghost_reads.json"), asyncPersist = true)
    val draftStore = DraftStore(File(context.filesDir, "drafts.json"))

    private val chatBackend = object : ChatStoreBackend {
        override suspend fun listChats(filter: String, folderId: String?): List<ChatDto> =
            bridge?.listChats(filter, folderId).orEmpty()

        override suspend fun listFolders(): List<FolderDto> =
            bridge?.listFolders().orEmpty()

        override suspend fun getChat(chatId: Long): ChatDto? =
            bridge?.getChat(chatId)

        override suspend fun getChatsByIds(chatIds: List<Long>): List<ChatDto> =
            bridge?.getChatsByIds(chatIds).orEmpty()

        override suspend fun fetchChatsInfo(chatIds: List<Long>): List<ChatDto> =
            bridge?.fetchChatsInfo(chatIds).orEmpty()
    }

    val chatRepository = ChatRepository(backendProvider = { chatBackend })
    val chats: StateFlow<List<ChatDto>> = chatRepository.chats
    val folders: StateFlow<List<FolderDto>> = chatRepository.folders

    private val messageBackend = object : MessageStoreBackend {
        override suspend fun getMessagesLocalBeforeCursor(
            chatId: Long,
            cursor: MessageCursorDto?,
            limit: Long,
        ): List<MessageDto> = ensureBridge().getMessagesLocalBeforeCursor(chatId, cursor, limit)

        override suspend fun getMessagesLocalAfterCursor(
            chatId: Long,
            cursor: MessageCursorDto,
            limit: Long,
        ): List<MessageDto> = ensureBridge().getMessagesLocalAfterCursor(chatId, cursor, limit)

        override suspend fun fetchChatHistory(
            chatId: Long,
            fromMs: Long,
            backward: Int,
            forward: Int,
        ): List<MessageDto> = ensureBridge().fetchChatHistory(chatId, fromMs, backward, forward)
    }

    val messageRepository = MessageRepository(backendProvider = { messageBackend })

    val messagesByChat: StateFlow<Map<Long, List<MessageDto>>> = messageRepository.messagesByChat
    val hasMoreNewerByChat: StateFlow<Map<Long, Boolean>> = messageRepository.hasMoreNewerByChat
    val deferredCountByChat: StateFlow<Map<Long, Int>> = messageRepository.deferredCountByChat

    private val syncDelegate = object : SyncEventDelegate {
        override fun onConnectionChanged(state: ConnectionStateDto) {
            _connectionState.value = state
            if (state is ConnectionStateDto.Connected) {
                scope.launch { measurePing() }
            }
        }

        override suspend fun onLoggedIn(userId: Long, displayName: String) {
            _isLoggedIn.value = true
            _myUserId.value = userId
            _myDisplayName.value = displayName
            _myAvatarUrl.value = runCatching { bridge?.myAvatarUrl() }.getOrNull()
            refreshChatsAndFolders()
        }

        override suspend fun onProfileUpdated(userId: Long, displayName: String, avatarUrl: String?) {
            if (userId != 0L) {
                _myUserId.value = userId
            }
            if (displayName.isNotBlank()) {
                _myDisplayName.value = displayName
            }
            if (!avatarUrl.isNullOrBlank()) {
                _myAvatarUrl.value = avatarUrl
            }
        }

        override suspend fun onRefreshChatsAndFolders() {
            refreshChatsAndFolders()
        }

        override suspend fun onChatUpdated(chat: ChatDto) {
            val uid = _myUserId.value
            if (uid != 0L) {
                ghostReadStore.noteServer(uid, chat.id, serverUnread = chat.unreadCount)
            }
            chatRepository.applyChatUpdated(withGhostUnread(uid, chat))
        }

        override suspend fun onReadMark(chatId: Long, unreadCount: Int, markMs: Long) {
            val uid = _myUserId.value
            if (uid != 0L) {
                ghostReadStore.noteServer(uid, chatId, serverUnread = unreadCount, serverOwnMarkMs = markMs)
            }
            val current = chatRepository.chatsById.value[chatId]
            if (current != null) {
                val updated = withGhostUnread(uid, current.copy(unreadCount = unreadCount))
                chatRepository.applyChatUpdated(updated)
            } else {
                chatRepository.refreshSingleChat(chatId)
            }
        }

        override suspend fun onChatMessageChanged(chatId: Long) {
            val uid = _myUserId.value
            val fetched = runCatching {
                chatBackend.getChat(chatId) ?: chatBackend.fetchChatsInfo(listOf(chatId)).firstOrNull()
            }.getOrNull() ?: return
            if (uid != 0L) {
                ghostReadStore.noteServer(uid, chatId, serverUnread = fetched.unreadCount)
            }
            chatRepository.applyChatUpdated(withGhostUnread(uid, fetched))
        }

        override suspend fun onRefreshFoldersOnly() {
            val epoch = sessionEpoch
            val uid = _myUserId.value
            folderMutex.withLock {
                val backend = bridge ?: return
                if (uid == 0L || epoch != sessionEpoch || uid != _myUserId.value) return
                val updated = backend.listFolders()
                if (epoch == sessionEpoch && uid == _myUserId.value && bridge === backend) {
                    chatRepository.applyFolders(
                        updated
                    )
                }
            }
        }

        override suspend fun onPresenceUpdated(userId: Long, isOnline: Boolean) {
            val affected = chatRepository.chatsById.value.values.filter { it.partnerId == userId }
            for (chat in affected) {
                if (chat.isOnline != isOnline) {
                    chatRepository.applyChatUpdated(chat.copy(isOnline = isOnline))
                }
            }
        }

        override fun onTyping(chatId: Long, label: String?) {
            if (label == null) {
                _typingByChat.update { it - chatId }
            } else {
                _typingByChat.update { it + (chatId to label) }
            }
            chatRepository.applyTyping(chatId, label)
        }

        override fun onSessionExpired() {
            clearAccountState(expired = true)
        }

        override suspend fun onLagged(skipped: Long) {
            val active = _activeChatId.value
            runCatching { ensureBridge().reconcileAfterLag(active) }
            refreshChatsAndFolders()
            active?.let { cid ->
                messageRepository.reconcileActiveChat(cid)
            }
        }
    }

    val syncManager = SyncManager(
        scope = scope,
        messageRepository = messageRepository,
        delegate = syncDelegate,
    )

    val events: SharedFlow<UpdateEventDto> = syncManager.events
    val syncError: StateFlow<String?> = syncManager.syncError
    val storageError: StateFlow<StorageErrorInfo?> = syncManager.storageError
    val syncDiagnostics: StateFlow<SyncDiagnostics> = syncManager.diagnostics

    private val sessionMutex = Mutex()
    private val folderMutex = Mutex()
    private val reconnectMutex = Mutex()
    private val nextCid = AtomicLong(System.currentTimeMillis() * 1000L)

    @Volatile private var sessionEpoch = 1L
    private var appliedConnectOptions: ClientOptionsDto? = null

    fun nextClientMessageId(): Long = nextCid.incrementAndGet()

    fun setForeground(visible: Boolean) {
        foreground = visible
        if (visible && _isLoggedIn.value && _connectionState.value is ConnectionStateDto.Disconnected) {
            scope.launch { reconnectNow() }
        }
    }

    fun isChatVisible(chatId: Long): Boolean = foreground && activeChatId.value == chatId

    fun dismissSyncError() {
        syncManager.clearError()
    }

    fun dismissStorageError() {
        syncManager.clearStorageError()
    }

    private suspend fun <T> connect(block: suspend (MaxEventListener) -> T): T {
        val listener = syncManager.replaceListener()
        _connectionState.value = ConnectionStateDto.Connecting
        _sessionExpired.value = false
        try {
            return block(listener)
        } catch (e: Exception) {
            syncManager.cancelActive()
            _connectionState.value = ConnectionStateDto.Disconnected
            throw e
        }
    }

    init {
        initAndroidLogging()
        scope.launch {
            myUserId.collect { uid -> preferences.migrateArchive(uid) }
        }
        scope.launch {
            preferences.accountSettings(myUserId).collect { newSettings ->
                val prev = _settings.value
                _settings.value = newSettings
                val b = bridge
                if (b != null && (
                        prev.proxyUrl != newSettings.proxyUrl ||
                            prev.preserveDeletedMessages != newSettings.preserveDeletedMessages ||
                            prev.deviceIdMode != newSettings.deviceIdMode ||
                            prev.customDeviceId != newSettings.customDeviceId
                        )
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

    private fun AppSettings.toClientOptions(webHandshake: Boolean = false): ClientOptionsDto = ClientOptionsDto(
        dbPath = dbFilePath(),
        proxyUrl = proxyUrl.trim().takeIf { it.isNotEmpty() },
        devicePreset = "",
        userAgent = if (webHandshake) {
            AndroidDeviceProfile.buildWebUserAgent()
        } else {
            AndroidDeviceProfile.buildUserAgent(context)
        },
        deviceId = if (_isLoggedIn.value) null else AndroidDeviceProfile.resolveDeviceId(context, this),
        preserveDeletedMessages = preserveDeletedMessages,
        resourceProfile = AndroidDeviceProfile.autoResourceProfile(context),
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

    suspend fun connectForAuth(webHandshake: Boolean = false): AuthStateDto = sessionMutex.withLock {
        val b = ensureBridge()
        val opts = _settings.value.toClientOptions(webHandshake = webHandshake)
        b.updateOptions(opts)
        connect { b.connectForAuth(it) }.also {
            appliedConnectOptions = opts
        }
    }

    suspend fun requestAuthCode(phone: String, resend: Boolean = false): AuthStateDto =
        ensureBridge().requestAuthCode(phone, resend)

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
        _myAvatarUrl.value = runCatching { bridge?.myAvatarUrl() }.getOrNull()
        refreshChatsAndFolders()
        measurePing()
    }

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
            syncManager.clearError()
            _activeChatId.value?.let { messageRepository.reconcileActiveChat(it) }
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

    private fun withGhostUnread(accountId: Long, chat: ChatDto): ChatDto {
        if (accountId == 0L) return chat
        if (!GhostModePolicy.isGhostActiveForChat(_settings.value.ghost, chat.id)) return chat
        val effective = ghostReadStore.effectiveUnread(
            accountId = accountId,
            chatId = chat.id,
            serverUnread = chat.unreadCount,
            lastMessageTimeMs = chat.lastMessageTimeMs,
        )
        return if (effective == chat.unreadCount) chat else chat.copy(unreadCount = effective)
    }

    suspend fun refreshChatsAndFolders() {
        val b = bridge ?: return
        val epoch = sessionEpoch
        val uid = _myUserId.value
        val rawChats = b.listChats("", null).map { chat ->
            if (uid != 0L) {
                ghostReadStore.noteServer(uid, chat.id, serverUnread = chat.unreadCount)
            }
            withGhostUnread(uid, chat)
        }
        if (epoch != sessionEpoch || uid != _myUserId.value || bridge !== b) return
        chatRepository.setSnapshot(rawChats)
        folderMutex.withLock {
            if (epoch != sessionEpoch || uid != _myUserId.value || bridge !== b) return
            val foldersList = b.listFolders()
            if (epoch == sessionEpoch && uid == _myUserId.value && bridge === b) {
                chatRepository.applyFolders(
                    foldersList
                )
            }
        }
    }

    suspend fun filteredChats(filter: String, folderId: String?): List<ChatDto> {
        val b = bridge ?: return emptyList()
        val uid = _myUserId.value
        return b.listChats(filter, folderId).map { withGhostUnread(uid, it) }
    }

    suspend fun changeFolderMembership(folderId: String, ids: Set<Long>, add: Boolean) =
        changeFolders("Не удалось изменить состав папки") { backend ->
            val folder = backend.refreshFolders().first { it.id == folderId && it.id !in ALL_FOLDER_IDS }
            val include = if (add) folder.includeIds + ids else folder.includeIds - ids
            val exclude = if (add) folder.excludeIds - ids else folder.excludeIds + ids
            backend.updateFolder(
                folder.id,
                folder.title,
                include.distinct(),
                exclude.distinct(),
                folder.filters,
                folder.emoji,
            )
        }

    suspend fun refreshServerFolders() = changeFolders("Не удалось обновить папки") {
        it.refreshFolders()
    }

    suspend fun setPins(ids: Set<Long>, pinned: Boolean) =
        changeFolders("MAX не подтвердил закрепления. Обновите список папок") {
            val result = it.setChatPins(ids.toList(), pinned)
            val all = result.firstOrNull { folder -> folder.id in ALL_FOLDER_IDS }
            check(all != null && ids.all { id -> (id in all.favorites) == pinned })
            result
        }

    private val muteMutex = Mutex()

    suspend fun setMuted(ids: Set<Long>, muted: Boolean): Set<Long> {
        val epoch = sessionEpoch
        val uid = myUserId.value
        val backend = bridge ?: return ids
        return muteMutex.withLock {
            val failed = ids.toMutableSet()
            for (id in ids) {
                if (epoch != sessionEpoch || uid != myUserId.value || uid == 0L) break
                try {
                    val confirmed = backend.setChatMuted(id, muted)
                    if (epoch != sessionEpoch || uid != myUserId.value) break
                    chatRepository.chatsById.value[id]?.let { chat ->
                        chatRepository.applyChatUpdated(chat.copy(isMuted = confirmed))
                    }
                    if (confirmed == muted) failed.remove(id)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: FfiException) {
                    // Preserve failed selections so the user can retry just those chats.
                }
            }
            if (failed.isNotEmpty() && epoch == sessionEpoch && uid == myUserId.value) {
                syncManager.reportFolderError("Не удалось изменить уведомления для чатов: ${failed.size}")
            }
            failed
        }
    }

    suspend fun updateServerFolder(
        folderId: String,
        title: String,
        includeChatIds: List<Long> = emptyList(),
        excludeChatIds: List<Long> = emptyList(),
        filters: List<Int> = emptyList(),
        emoji: String? = null,
    ): Result<List<FolderDto>> = changeFolders("РќРµ СѓРґР°Р»РѕСЃСЊ СЃРѕС…СЂР°РЅРёС‚СЊ РїР°РїРєСѓ") { backend ->
        backend.updateFolder(
            folderId = folderId,
            title = title,
            includeChatIds = includeChatIds,
            excludeChatIds = excludeChatIds,
            filters = filters,
            emoji = emoji,
        )
    }

    suspend fun reorderServerFolders(folderIds: List<String>): Result<List<FolderDto>> =
        changeFolders("РќРµ СѓРґР°Р»РѕСЃСЊ РёР·РјРµРЅРёС‚СЊ РїРѕСЂСЏРґРѕРє РїР°РїРѕРє") { it.reorderFolders(folderIds) }

    suspend fun moveServerFolder(folderId: String, moveUp: Boolean) =
        changeFolders("РќРµ СѓРґР°Р»РѕСЃСЊ РїРµСЂРµРјРµСЃС‚РёС‚СЊ РїР°РїРєСѓ") { backend ->
            val current = folders.value
            val ids = current.map { it.id }.toMutableList()
            val index = ids.indexOf(folderId)
            val target = index + if (moveUp) -1 else 1
            if (index < 0 || target !in ids.indices) return@changeFolders current
            java.util.Collections.swap(ids, index, target)
            backend.reorderFolders(ids)
        }

    suspend fun deleteServerFolders(folderIds: List<String>): Result<List<FolderDto>> =
        changeFolders("РќРµ СѓРґР°Р»РѕСЃСЊ СѓРґР°Р»РёС‚СЊ РїР°РїРєСѓ") { it.deleteFolders(folderIds) }

    private suspend fun changeFolders(
        error: String,
        write: suspend (MaxAndroidBridge) -> List<FolderDto>,
    ): Result<List<FolderDto>> {
        val epoch = sessionEpoch
        val uid = _myUserId.value
        val backend = bridge
        return folderMutex.withLock {
            if (uid == 0L || epoch != sessionEpoch || uid != _myUserId.value || backend == null || bridge !== backend) {
                return@withLock Result.failure(IllegalStateException("РќРµС‚ Р°РєС‚РёРІРЅРѕР№ СЃРµСЃСЃРёРё"))
            }
            try {
                val updated = write(backend)
                if (epoch != sessionEpoch || uid != _myUserId.value || bridge !== backend) {
                    return@withLock Result.failure(IllegalStateException("РЎРµСЃСЃРёСЏ РёР·РјРµРЅРёР»Р°СЃСЊ"))
                }
                chatRepository.applyFolders(updated)
                Result.success(updated)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (epoch == sessionEpoch && uid == _myUserId.value && bridge === backend) {
                    syncManager.reportFolderError(
                        error
                    )
                }
                Result.failure(failure)
            }
        }
    }

    suspend fun getMessageRawJson(chatId: Long, messageId: Long): String =
        runCatching { ensureBridge().getMessageRawJson(chatId, messageId) }.getOrDefault("")

    // Search context is intentionally not merged with the live timeline: there may be a gap.
    suspend fun readLocalSearchPage(chatId: Long, beforeTimeMs: Long): List<MessageDto> =
        ensureBridge().getMessagesLocal(chatId, beforeTimeMs, 60)

    suspend fun openChat(chatId: Long): List<MessageDto> = messageRepository.openChat(chatId)

    suspend fun loadOlderHistory(chatId: Long, canFetchRemote: Boolean): Boolean =
        messageRepository.loadOlder(chatId, canFetchRemote)

    suspend fun loadNewerHistory(chatId: Long): Boolean = messageRepository.loadNewer(chatId)

    suspend fun jumpToLatest(chatId: Long) = messageRepository.jumpToLatest(chatId)

    suspend fun readPreviewLocal(chatId: Long, limit: Int = MessageRepository.DEFAULT_PREVIEW_LIMIT): List<MessageDto> =
        messageRepository.readPreviewLocal(chatId, limit)

    suspend fun readPreviewRemote(chatId: Long, limit: Int = MessageRepository.DEFAULT_PREVIEW_LIMIT): List<MessageDto> =
        messageRepository.readPreviewRemote(chatId, limit)

    suspend fun deleteChat(chatId: Long, lastEventTimeMs: Long, forAll: Boolean = false) {
        ensureBridge().deleteChat(chatId, lastEventTimeMs, forAll)
        val uid = _myUserId.value
        if (uid != 0L) {
            ghostReadStore.forget(uid, chatId)
            draftStore.clear(uid, chatId)
            scrollMemory.forget(uid, chatId)
        }
        chatRepository.removeChat(chatId)
    }

    suspend fun sendTextMessage(
        chatId: Long,
        text: String,
        replyToId: Long? = null,
        silent: Boolean = false,
        scheduleAtMs: Long? = null,
        onOptimisticCreated: ((Long) -> Unit)? = null,
    ): MessageDto {
        val b = ensureBridge()
        val cid = if (scheduleAtMs == null) nextClientMessageId() else null
        val epochAtStart = sessionEpoch
        if (cid != null) {
            val localPending = MessageDto(
                id = 0L,
                cid = cid,
                seq = 0L,
                chatId = chatId,
                senderId = _myUserId.value,
                senderName = _myDisplayName.value,
                isOutgoing = true,
                timeMs = System.currentTimeMillis(),
                updateTimeMs = null,
                text = text,
                decryptedText = null,
                isE2ee = false,
                isEdited = false,
                editCount = 0,
                deletedRemotelyAt = null,
                sendStatus = "pending",
                isRead = false,
                replyToId = replyToId,
                replySenderName = null,
                replyPreview = null,
                forwardFromName = null,
                attaches = emptyList(),
                reactions = emptyList(),
                rawJson = "{}",
            )
            messageRepository.upsertMessage(chatId, localPending)
            onOptimisticCreated?.invoke(cid)
        }
        val sent = try {
            b.sendTextMessage(chatId, text, replyToId, silent, scheduleAtMs, cid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (cid != null && epochAtStart == sessionEpoch) {
                messageRepository.applyOutboxFailed(chatId, cid, permanent = false)
            }
            throw e
        }
        if (scheduleAtMs == null && epochAtStart == sessionEpoch) {
            val withCid = if (sent.cid == null && cid != null) sent.copy(cid = cid) else sent
            messageRepository.upsertMessage(chatId, withCid)
            if (GhostModePolicy.shouldSendReadMark(_settings.value.ghost, chatId, triggeredByReply = true)) {
                runCatching { b.markRead(chatId, withCid.timeMs, withCid.id) }
            }
            refreshAfterMessageChange()
            return withCid
        }
        return sent
    }

    suspend fun retryOutboxMessage(chatId: Long, cid: Long): Boolean {
        val requeued = ensureBridge().retryOutboxMessage(chatId, cid)
        if (requeued) {
            val current = messageRepository.snapshot(chatId).firstOrNull { it.cid == cid }
            if (current != null) {
                messageRepository.upsertMessage(chatId, current.copy(sendStatus = "pending"))
            }
        }
        return requeued
    }

    suspend fun editMessage(chatId: Long, messageId: Long, newText: String): MessageDto {
        val updated = ensureBridge().editMessage(chatId, messageId, newText)
        messageRepository.upsertMessage(chatId, updated)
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
        messageRepository.applyMessagesDeleted(
            chatId = chatId,
            messageIds = messageIds,
            preserved = false,
            deletedAtMs = 0L,
        )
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
        messageRepository.upsertMessage(sent.chatId, sent)
        refreshChatsAndFolders()
        return sent
    }

    suspend fun toggleReaction(chatId: Long, messageId: Long, emoji: String) {
        val current = messageRepository.snapshot(chatId).firstOrNull { it.id == messageId }
        val alreadyMine = current?.reactions?.any { it.emoji == emoji && it.isMine } == true
        val b = ensureBridge()
        val updatedReactions = if (alreadyMine) {
            b.cancelReaction(chatId, messageId)
        } else {
            b.reactMessage(chatId, messageId, emoji)
        }
        messageRepository.applyReactions(chatId, messageId, updatedReactions)
    }

    suspend fun markReadIfAllowed(
        chatId: Long,
        markMs: Long,
        messageId: Long?,
        forceManual: Boolean = false,
        remainingUnreadEstimate: Int = 0,
    ) {
        val uid = _myUserId.value
        if (!forceManual && !GhostModePolicy.shouldSendReadMark(_settings.value.ghost, chatId)) {
            if (uid != 0L) {
                val serverUnread = chatRepository.chatsById.value[chatId]?.unreadCount ?: 0
                ghostReadStore.noteLocalRead(
                    accountId = uid,
                    chatId = chatId,
                    messageId = messageId,
                    markMs = markMs,
                    left = remainingUnreadEstimate,
                    serverUnread = serverUnread,
                )
                chatRepository.chatsById.value[chatId]?.let { chat ->
                    chatRepository.applyChatUpdated(withGhostUnread(uid, chat))
                }
            }
            return
        }
        runCatching {
            ensureBridge().markRead(chatId, markMs, messageId)
            if (uid != 0L) {
                ghostReadStore.markRevealed(uid, chatId, markMs)
                ghostReadStore.forget(uid, chatId)
            }
            chatRepository.applyReadMark(chatId, remainingUnreadEstimate)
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
        messageRepository.upsertMessage(sent.chatId, sent)
        refreshChatsAndFolders()
        return sent
    }

    suspend fun sendFile(chatId: Long, filename: String, bytes: ByteArray, caption: String? = null): MessageDto {
        val sent = ensureBridge().sendFile(chatId, filename, bytes, caption)
        messageRepository.upsertMessage(sent.chatId, sent)
        refreshChatsAndFolders()
        return sent
    }

    suspend fun getFileDownloadUrl(fileId: Long, chatId: Long, messageId: Long): String =
        ensureBridge().getFileDownloadUrl(fileId, chatId, messageId)

    suspend fun getEditHistory(chatId: Long, messageId: Long): List<EditHistoryEntryDto> =
        ensureBridge().getEditHistory(chatId, messageId)

    suspend fun searchLocalFts(query: String, chatId: Long? = null, limit: Long = 30): List<FtsSearchHitDto> =
        ensureBridge().searchLocalFts(query, chatId, limit)

    suspend fun extractAndSaveIntegrityFromApk(apkPath: String, version: String): IntegrityInfoDto =
        ensureBridge().extractAndSaveIntegrityFromApk(apkPath, version)

    suspend fun getActiveIntegrityInfo(): IntegrityInfoDto? =
        ensureBridge().getActiveIntegrityInfo()

    suspend fun rawRpcJson(opcode: Int, jsonBody: String): String =
        ensureBridge().rawRpcJson(opcode.toUShort(), jsonBody)

    suspend fun logout() = sessionMutex.withLock {
        ensureBridge().logout()
        syncManager.stop()
        clearAccountState(expired = false)
    }

    private fun clearAccountState(expired: Boolean) {
        sessionEpoch++
        appliedConnectOptions = null
        syncManager.cancelActive()
        syncManager.clearError()
        _activeChatId.value = null
        _typingByChat.value = emptyMap()
        _pingMs.value = null
        _myDisplayName.value = "MaxGram"
        _myAvatarUrl.value = null
        _sessionExpired.value = expired
        _isLoggedIn.value = false
        chatRepository.clearAll()
        messageRepository.clearAll()
        val prevUid = _myUserId.value
        if (prevUid != 0L) {
            scrollMemory.forgetAccount(prevUid)
            ghostReadStore.forgetAccount(prevUid)
            draftStore.forgetAccount(prevUid)
        }
        _myUserId.value = 0L
        _connectionState.value = ConnectionStateDto.Disconnected
    }
}

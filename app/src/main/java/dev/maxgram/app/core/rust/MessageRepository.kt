package dev.maxgram.app.core.rust

import dev.maxgram.app.core.rust.uniffi.MessageCursorDto
import dev.maxgram.app.core.rust.uniffi.MessageDto
import dev.maxgram.app.core.rust.uniffi.ReactionCounterDto
import dev.maxgram.app.feature.chat.loadRecentChatHistory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

interface MessageStoreBackend {
    suspend fun getMessagesLocalBeforeCursor(
        chatId: Long,
        cursor: MessageCursorDto?,
        limit: Long,
    ): List<MessageDto>

    suspend fun getMessagesLocalAfterCursor(
        chatId: Long,
        cursor: MessageCursorDto,
        limit: Long,
    ): List<MessageDto>

    suspend fun fetchChatHistory(
        chatId: Long,
        fromMs: Long,
        backward: Int,
        forward: Int = 0,
    ): List<MessageDto>
}

class MessageRepository(
    private val backendProvider: () -> MessageStoreBackend?,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val pageSize: Int = DEFAULT_PAGE_SIZE,
    private val maxInMemoryWindow: Int = DEFAULT_MAX_WINDOW,
) {
    private val _messagesByChat = MutableStateFlow<Map<Long, List<MessageDto>>>(emptyMap())
    val messagesByChat: StateFlow<Map<Long, List<MessageDto>>> = _messagesByChat.asStateFlow()

    private val _hasMoreNewerByChat = MutableStateFlow<Map<Long, Boolean>>(emptyMap())
    val hasMoreNewerByChat: StateFlow<Map<Long, Boolean>> = _hasMoreNewerByChat.asStateFlow()

    private val _deferredCountByChat = MutableStateFlow<Map<Long, Int>>(emptyMap())
    val deferredCountByChat: StateFlow<Map<Long, Int>> = _deferredCountByChat.asStateFlow()

    private val rangesByChat = mutableMapOf<Long, MessageRanges>()
    private val readingOlderByChat = mutableMapOf<Long, Boolean>()
    private val deferredMessagesByChat = mutableMapOf<Long, MutableList<MessageDto>>()

    private val chatLocks = mutableMapOf<Long, Mutex>()
    private val locksGuard = Any()

    private fun lockFor(chatId: Long): Mutex = synchronized(locksGuard) {
        chatLocks.getOrPut(chatId) { Mutex() }
    }

    fun clearAll() {
        _messagesByChat.value = emptyMap()
        _hasMoreNewerByChat.value = emptyMap()
        _deferredCountByChat.value = emptyMap()
        synchronized(locksGuard) {
            rangesByChat.clear()
            readingOlderByChat.clear()
            deferredMessagesByChat.clear()
        }
    }

    fun rangesSnapshot(chatId: Long): MessageRanges = synchronized(locksGuard) {
        rangesByChat[chatId] ?: MessageRanges.EMPTY
    }

    fun setReadingOlder(chatId: Long, readingOlder: Boolean) {
        var toFlush: List<MessageDto> = emptyList()
        synchronized(locksGuard) {
            readingOlderByChat[chatId] = readingOlder
            if (!readingOlder && _hasMoreNewerByChat.value[chatId] != true) {
                toFlush = deferredMessagesByChat.remove(chatId)?.toList().orEmpty()
            }
        }
        if (toFlush.isNotEmpty()) {
            mergeIntoChat(chatId, toFlush, trimBottomIfOverWindow = false)
            _deferredCountByChat.update { it - chatId }
        }
    }

    fun snapshot(chatId: Long): List<MessageDto> = _messagesByChat.value[chatId].orEmpty()

    suspend fun openChat(chatId: Long): List<MessageDto> {
        val backend = backendProvider() ?: return snapshot(chatId)
        val anchorNow = nowMillis()
        val recent = loadRecentChatHistory(
            readLocal = {
                val local = backend.getMessagesLocalBeforeCursor(chatId, null, pageSize.toLong())
                if (local.isNotEmpty()) {
                    mergeIntoChat(chatId, local, trimBottomIfOverWindow = false)
                }
                local
            },
            fetchBefore = { anchorMs ->
                val remote = backend.fetchChatHistory(chatId, anchorMs, pageSize, 0)
                recordRange(chatId, anchorMs, backward = pageSize, forward = 0, items = remote)
                val hydratedLocal = backend.getMessagesLocalBeforeCursor(chatId, null, pageSize.toLong())
                mergeIntoChat(chatId, hydratedLocal + remote, trimBottomIfOverWindow = false)
                remote.ifEmpty { hydratedLocal }
            },
            nowMillis = { anchorNow },
        )
        _hasMoreNewerByChat.update { it + (chatId to false) }
        _deferredCountByChat.update { it - chatId }
        return recent
    }

    suspend fun loadOlder(chatId: Long, canFetchRemote: Boolean): Boolean = lockFor(chatId).withLock {
        val backend = backendProvider() ?: return@withLock false
        val oldest = _messagesByChat.value[chatId].orEmpty().firstOrNull() ?: return@withLock false
        val cursor = oldest.toCursorDto()
        val rawOlderLocal = backend.getMessagesLocalBeforeCursor(chatId, cursor, pageSize.toLong())
        val ranges = rangesSnapshot(chatId)
        val olderLocal = if (!ranges.isEmpty && ranges.at(oldest.timeMs) != null) {
            ranges.clipOlder(rawOlderLocal, oldest.timeMs) { it.timeMs }
        } else {
            rawOlderLocal
        }
        val localCovers = ranges.coversOlderPage(
            edgeTimeMs = oldest.timeMs,
            pageTimes = olderLocal.map { it.timeMs },
            limit = pageSize,
        )
        var reachedRemoteEnd = !canFetchRemote
        val fetched = if (!localCovers && olderLocal.size < pageSize && canFetchRemote) {
            val remote = backend.fetchChatHistory(chatId, oldest.timeMs, pageSize, 0)
            recordRange(chatId, oldest.timeMs, backward = pageSize, forward = 0, items = remote)
            if (remote.isEmpty()) reachedRemoteEnd = true
            remote
        } else {
            emptyList()
        }
        val combined = olderLocal + fetched
        if (combined.isNotEmpty()) {
            mergeIntoChat(chatId, combined, trimBottomIfOverWindow = true)
        }
        !reachedRemoteEnd
    }

    suspend fun loadNewer(chatId: Long): Boolean = lockFor(chatId).withLock {
        if (_hasMoreNewerByChat.value[chatId] != true) return@withLock false
        val backend = backendProvider() ?: return@withLock false
        val newest = _messagesByChat.value[chatId].orEmpty().lastOrNull() ?: return@withLock false
        val newerLocal = backend.getMessagesLocalAfterCursor(chatId, newest.toCursorDto(), pageSize.toLong())
        if (newerLocal.isNotEmpty()) {
            mergeIntoChat(chatId, newerLocal, trimTopIfOverWindow = true)
        }
        val stillMore = newerLocal.size >= pageSize
        _hasMoreNewerByChat.update { it + (chatId to stillMore) }
        if (!stillMore) {
            setReadingOlder(chatId, false)
        }
        stillMore
    }

    suspend fun jumpToLatest(chatId: Long) = lockFor(chatId).withLock {
        val backend = backendProvider() ?: return@withLock
        val now = nowMillis()
        val local = backend.getMessagesLocalBeforeCursor(chatId, null, pageSize.toLong())
        val remote = runCatching { backend.fetchChatHistory(chatId, now, pageSize, 0) }.getOrDefault(emptyList())
        if (remote.isNotEmpty()) {
            recordRange(chatId, now, backward = pageSize, forward = 0, items = remote)
        }
        val deferred = synchronized(locksGuard) {
            readingOlderByChat[chatId] = false
            deferredMessagesByChat.remove(chatId)?.toList().orEmpty()
        }
        val latest = mergeMessageLists(local + deferred, remote)
        _messagesByChat.update { it + (chatId to latest) }
        _hasMoreNewerByChat.update { it + (chatId to false) }
        _deferredCountByChat.update { it - chatId }
    }

    suspend fun reconcileActiveChat(chatId: Long) = lockFor(chatId).withLock {
        val backend = backendProvider() ?: return@withLock
        val now = nowMillis()
        val local = runCatching {
            backend.getMessagesLocalBeforeCursor(chatId, null, pageSize.toLong())
        }.getOrDefault(emptyList())
        val remote = runCatching { backend.fetchChatHistory(chatId, now, pageSize, 0) }.getOrDefault(emptyList())
        if (remote.isNotEmpty()) {
            recordRange(chatId, now, backward = pageSize, forward = 0, items = remote)
        }
        val combined = local + remote
        if (combined.isNotEmpty()) {
            mergeIntoChat(chatId, combined, trimBottomIfOverWindow = false)
        }
    }

    suspend fun readPreviewLocal(chatId: Long, limit: Int = DEFAULT_PREVIEW_LIMIT): List<MessageDto> {
        val backend = backendProvider() ?: return emptyList()
        return backend.getMessagesLocalBeforeCursor(chatId, null, limit.toLong())
    }

    suspend fun readPreviewRemote(chatId: Long, limit: Int = DEFAULT_PREVIEW_LIMIT): List<MessageDto> {
        val backend = backendProvider() ?: return emptyList()
        val anchorMs = nowMillis()
        // Query backwards from current time, never from epoch 0L (unopened chats would return empty).
        val fetched = backend.fetchChatHistory(chatId, anchorMs, limit, 0)
        if (fetched.isNotEmpty()) {
            recordRange(chatId, anchorMs, backward = limit, forward = 0, items = fetched)
        }
        // Merge safely without wiping an already loaded longer timeline.
        if (fetched.isNotEmpty() && _messagesByChat.value.containsKey(chatId)) {
            mergeIntoChat(chatId, fetched, trimBottomIfOverWindow = false)
        }
        return fetched
    }

    fun upsertMessage(chatId: Long, message: MessageDto) {
        val current = _messagesByChat.value[chatId].orEmpty()
        val existsInWindow = (message.id != 0L && current.any { it.id == message.id }) ||
            (message.cid != null && current.any { it.cid == message.cid })
        val isReadingAway = synchronized(locksGuard) { readingOlderByChat[chatId] == true }
        val hasNewer = _hasMoreNewerByChat.value[chatId] == true

        if (!existsInWindow && !message.isOutgoing && (hasNewer || isReadingAway)) {
            synchronized(locksGuard) {
                val list = deferredMessagesByChat.getOrPut(chatId) { mutableListOf() }
                if (list.none { it.id != 0L && it.id == message.id }) {
                    list.add(message)
                    _deferredCountByChat.update { it + (chatId to list.size) }
                }
            }
            return
        }
        mergeIntoChat(chatId, listOf(message), trimBottomIfOverWindow = false)
    }

    private fun recordRange(
        chatId: Long,
        fromTimeMs: Long?,
        backward: Int,
        forward: Int,
        items: List<MessageDto>,
    ) {
        val added = MessageRanges.coverageOfFetch(
            fromTimeMs = fromTimeMs,
            forward = forward,
            backward = backward,
            times = items.map { it.timeMs },
        ) ?: return
        synchronized(locksGuard) {
            val prev = rangesByChat[chatId] ?: MessageRanges.EMPTY
            rangesByChat[chatId] = prev.merge(added)
        }
    }

    fun applyOutboxConfirmed(chatId: Long, cid: Long, message: MessageDto) {
        val withCid = if (message.cid == null) message.copy(cid = cid) else message
        upsertMessage(chatId, withCid)
    }

    fun applyOutboxFailed(chatId: Long, cid: Long, permanent: Boolean) {
        val nextStatus = if (permanent) "failed" else "uncertain"
        _messagesByChat.update { map ->
            val current = map[chatId] ?: return@update map
            var changed = false
            val updated = current.map { msg ->
                if (msg.cid == cid && msg.id == 0L) {
                    changed = true
                    msg.copy(sendStatus = nextStatus)
                } else {
                    msg
                }
            }
            if (changed) map + (chatId to updated) else map
        }
    }

    fun applyReactions(chatId: Long, messageId: Long, reactions: List<ReactionCounterDto>) {
        _messagesByChat.update { map ->
            val current = map[chatId] ?: return@update map
            var changed = false
            val updated = current.map { msg ->
                if (msg.id == messageId) {
                    changed = true
                    msg.copy(reactions = reactions)
                } else {
                    msg
                }
            }
            if (changed) map + (chatId to updated) else map
        }
    }

    fun applyMessagesDeleted(
        chatId: Long,
        messageIds: List<Long>,
        preserved: Boolean,
        deletedAtMs: Long,
    ) {
        if (messageIds.isEmpty()) return
        val idSet = messageIds.toSet()
        _messagesByChat.update { map ->
            val current = map[chatId] ?: return@update map
            val updated = if (preserved) {
                var changed = false
                val mapped = current.map { msg ->
                    if (msg.id in idSet) {
                        changed = true
                        msg.copy(deletedRemotelyAt = msg.deletedRemotelyAt ?: deletedAtMs)
                    } else {
                        msg
                    }
                }
                if (!changed) return@update map
                mapped
            } else {
                val filtered = current.filterNot { it.id in idSet }
                if (filtered.size == current.size) return@update map
                filtered
            }
            map + (chatId to updated)
        }
    }

    fun mergeIntoChat(
        chatId: Long,
        incoming: List<MessageDto>,
        trimBottomIfOverWindow: Boolean = false,
        trimTopIfOverWindow: Boolean = false,
    ) {
        if (incoming.isEmpty()) return
        _messagesByChat.update { map ->
            val current = map[chatId].orEmpty()
            var merged = mergeMessageLists(current, incoming)
            if (merged.size > maxInMemoryWindow) {
                if (trimBottomIfOverWindow) {
                    merged = merged.take(maxInMemoryWindow)
                    _hasMoreNewerByChat.update { it + (chatId to true) }
                } else if (trimTopIfOverWindow) {
                    merged = merged.takeLast(maxInMemoryWindow)
                }
            }
            map + (chatId to merged)
        }
    }

    companion object {
        const val DEFAULT_PAGE_SIZE = 50
        const val DEFAULT_MAX_WINDOW = 600
        const val DEFAULT_PREVIEW_LIMIT = 25
    }
}

internal fun MessageDto.toCursorDto(): MessageCursorDto = MessageCursorDto(
    timeMs = timeMs,
    seq = seq,
    messageId = id,
    cid = cid,
)

internal fun stableMessageKey(msg: MessageDto): String = when {
    msg.cid != null -> "cid:${msg.chatId}:${msg.cid}"
    msg.id != 0L -> "id:${msg.chatId}:${msg.id}"
    else -> "tmp:${msg.chatId}:${msg.senderId}:${msg.timeMs}:${msg.text.hashCode()}"
}

internal fun mergeMessageLists(
    existing: List<MessageDto>,
    incoming: List<MessageDto>,
): List<MessageDto> {
    if (existing.isEmpty() && incoming.isEmpty()) return emptyList()
    val merged = ArrayList<MessageDto>(existing.size + incoming.size)
    val indexByServerId = HashMap<Long, Int>(existing.size + incoming.size)
    val indexByCid = HashMap<Long, Int>(existing.size + incoming.size)
    val indexByTmpKey = HashMap<String, Int>()

    fun ingest(raw: MessageDto) {
        val cidMatch = raw.cid?.let { indexByCid[it] }
        val idMatch = if (raw.id != 0L) indexByServerId[raw.id] else null
        val tmpKey = if (raw.id == 0L && raw.cid == null) stableMessageKey(raw) else null
        val tmpMatch = tmpKey?.let { indexByTmpKey[it] }

        val matchIdx = idMatch ?: cidMatch ?: tmpMatch
        if (matchIdx != null) {
            val combined = pickFresherMessage(merged[matchIdx], raw)
            merged[matchIdx] = combined
            if (combined.id != 0L) indexByServerId[combined.id] = matchIdx
            combined.cid?.let { indexByCid[it] = matchIdx }
        } else {
            val idx = merged.size
            merged.add(raw)
            if (raw.id != 0L) indexByServerId[raw.id] = idx
            raw.cid?.let { indexByCid[it] = idx }
            if (tmpKey != null) indexByTmpKey[tmpKey] = idx
        }
    }

    for (msg in existing) ingest(msg)
    for (msg in incoming) ingest(msg)

    return merged.sortedWith(
        compareBy<MessageDto> { it.timeMs }.thenBy { it.seq }.thenBy { it.id }.thenBy { it.cid ?: 0L }
    )
}

private fun sendStatusRank(status: String): Int = when (status) {
    "sent" -> 4
    "failed", "error" -> 3
    "uncertain" -> 2
    "sending" -> 1
    else -> 0
}

internal fun pickFresherMessage(old: MessageDto, incoming: MessageDto): MessageDto {
    val oldUpdate = old.updateTimeMs ?: 0L
    val newUpdate = incoming.updateTimeMs ?: 0L

    val winner = when {
        incoming.id != 0L && old.id == 0L -> incoming
        old.id != 0L && incoming.id == 0L -> old
        newUpdate > oldUpdate -> incoming
        oldUpdate > newUpdate -> old
        incoming.isEdited && !old.isEdited -> incoming
        old.isEdited && !incoming.isEdited -> old
        incoming.editCount > old.editCount -> incoming
        old.editCount > incoming.editCount -> old
        sendStatusRank(incoming.sendStatus) > sendStatusRank(old.sendStatus) -> incoming
        sendStatusRank(old.sendStatus) > sendStatusRank(incoming.sendStatus) -> old
        else -> incoming
    }
    val loser = if (winner === incoming) old else incoming

    return winner.copy(
        cid = winner.cid ?: loser.cid,
        seq = maxOf(winner.seq, loser.seq),
        isEdited = old.isEdited || incoming.isEdited,
        editCount = maxOf(old.editCount, incoming.editCount),
        deletedRemotelyAt = winner.deletedRemotelyAt ?: loser.deletedRemotelyAt,
        decryptedText = winner.decryptedText ?: loser.decryptedText,
        isRead = old.isRead || incoming.isRead,
        reactions = if (winner.reactions.isNotEmpty() || winner !== old) winner.reactions else loser.reactions,
    )
}

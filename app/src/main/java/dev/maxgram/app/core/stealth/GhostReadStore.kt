package dev.maxgram.app.core.stealth

import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

data class GhostReadState(
    val markMs: Long,
    val messageId: Long?,
    val revealedMarkMs: Long,
    val serverUnread: Int,
    val serverOwnMarkMs: Long,
    val baseUnread: Int,
    val left: Int,
) {
    val needsReveal: Boolean get() = revealedMarkMs < markMs

    /**
     * Komet formula: `(serverUnread - baseUnread + left).clamp(0, serverUnread)`,
     * returning 0 if the chat's latest message timestamp is already at or before `markMs`.
     */
    fun unreadFor(currentServerUnread: Int, lastMessageTimeMs: Long? = null): Int {
        if (currentServerUnread <= 0) return 0
        if (lastMessageTimeMs != null && lastMessageTimeMs <= markMs) return 0
        return (currentServerUnread - baseUnread + left).coerceIn(0, currentServerUnread)
    }
}

/**
 * Per-`(accountId, chatId)` persistent local read-state store for Ghost Mode.
 * Tracks local reading progress without sending server `markRead` packets, and accurately
 * computes `15 -> 0 -> 3` when new messages arrive on the server.
 */
class GhostReadStore(
    private val storageFile: File? = null,
    private val asyncPersist: Boolean = false,
) {
    private val states = ConcurrentHashMap<String, GhostReadState>()
    private val lock = Any()
    private val persistScheduled = AtomicBoolean(false)
    @Volatile private var loaded = false

    private fun key(accountId: Long, chatId: Long): String = "$accountId/$chatId"

    fun primeIfNeeded() {
        val file = storageFile ?: return
        if (loaded) return
        synchronized(lock) {
            if (loaded) return
            loaded = true
            if (!file.exists()) return
            runCatching {
                for (line in file.readLines(Charsets.UTF_8)) {
                    if (line.isBlank()) continue
                    val parts = line.split('\t', limit = 8)
                    if (parts.size != 8) continue
                    val k = parts[0]
                    states[k] = GhostReadState(
                        markMs = parts[1].toLongOrNull() ?: continue,
                        messageId = parts[2].takeIf { it.isNotEmpty() }?.toLongOrNull(),
                        revealedMarkMs = parts[3].toLongOrNull() ?: continue,
                        serverUnread = parts[4].toIntOrNull() ?: continue,
                        serverOwnMarkMs = parts[5].toLongOrNull() ?: continue,
                        baseUnread = parts[6].toIntOrNull() ?: continue,
                        left = parts[7].toIntOrNull() ?: continue,
                    )
                }
            }
        }
    }

    fun of(accountId: Long, chatId: Long): GhostReadState? {
        primeIfNeeded()
        return states[key(accountId, chatId)]
    }

    fun effectiveUnread(
        accountId: Long,
        chatId: Long,
        serverUnread: Int,
        lastMessageTimeMs: Long? = null,
    ): Int {
        val entry = of(accountId, chatId) ?: return serverUnread
        return entry.unreadFor(serverUnread, lastMessageTimeMs)
    }

    fun noteLocalRead(
        accountId: Long,
        chatId: Long,
        messageId: Long?,
        markMs: Long,
        left: Int,
        serverUnread: Int,
        serverOwnMarkMs: Long = 0L,
    ) {
        primeIfNeeded()
        val k = key(accountId, chatId)
        val prev = states[k]
        val knownServerUnread = prev?.serverUnread ?: serverUnread
        val prevMark = prev?.markMs ?: -1L
        val advanced = markMs > prevMark
        states[k] = GhostReadState(
            markMs = if (advanced) markMs else prevMark,
            messageId = if (advanced) messageId else (prev?.messageId ?: messageId),
            revealedMarkMs = prev?.revealedMarkMs ?: 0L,
            serverUnread = knownServerUnread,
            serverOwnMarkMs = prev?.serverOwnMarkMs ?: serverOwnMarkMs,
            baseUnread = knownServerUnread,
            left = left.coerceAtLeast(0),
        )
        persist()
    }

    fun noteServer(
        accountId: Long,
        chatId: Long,
        serverUnread: Int? = null,
        serverOwnMarkMs: Long? = null,
    ) {
        primeIfNeeded()
        val k = key(accountId, chatId)
        val prev = states[k] ?: return
        val nextUnread = serverUnread ?: prev.serverUnread
        val nextOwnMark = serverOwnMarkMs ?: prev.serverOwnMarkMs
        if (nextUnread == prev.serverUnread && nextOwnMark == prev.serverOwnMarkMs) return
        if (nextUnread == 0 && (serverOwnMarkMs == null || nextOwnMark >= prev.markMs)) {
            states.remove(k)
        } else {
            states[k] = prev.copy(serverUnread = nextUnread, serverOwnMarkMs = nextOwnMark)
        }
        persist()
    }

    fun markRevealed(accountId: Long, chatId: Long, markMs: Long) {
        primeIfNeeded()
        val k = key(accountId, chatId)
        val prev = states[k] ?: return
        if (markMs <= prev.revealedMarkMs) return
        states[k] = prev.copy(revealedMarkMs = markMs)
        persist()
    }

    fun forget(accountId: Long, chatId: Long) {
        primeIfNeeded()
        if (states.remove(key(accountId, chatId)) != null) {
            persist()
        }
    }

    fun forgetAccount(accountId: Long) {
        primeIfNeeded()
        val prefix = "$accountId/"
        if (states.keys.removeIf { it.startsWith(prefix) }) {
            persist()
        }
    }

    private fun persist() {
        val file = storageFile ?: return
        if (!asyncPersist) {
            writeSnapshotNow(file)
            return
        }
        if (persistScheduled.compareAndSet(false, true)) {
            ioExecutor.execute {
                persistScheduled.set(false)
                writeSnapshotNow(file)
            }
        }
    }

    private fun writeSnapshotNow(file: File) {
        synchronized(lock) {
            runCatching {
                file.parentFile?.mkdirs()
                val payload = buildString {
                    for ((k, v) in states) {
                        append(k).append('\t')
                            .append(v.markMs).append('\t')
                            .append(v.messageId?.toString().orEmpty()).append('\t')
                            .append(v.revealedMarkMs).append('\t')
                            .append(v.serverUnread).append('\t')
                            .append(v.serverOwnMarkMs).append('\t')
                            .append(v.baseUnread).append('\t')
                            .append(v.left).append('\n')
                    }
                }
                val tmp = File(file.parentFile, "${file.name}.tmp")
                tmp.writeText(payload, Charsets.UTF_8)
                if (!tmp.renameTo(file)) {
                    file.writeText(payload, Charsets.UTF_8)
                    tmp.delete()
                }
            }
        }
    }

    companion object {
        private val ioExecutor = Executors.newSingleThreadExecutor { r ->
            Thread(r, "ghost-read-store").apply { isDaemon = true }
        }
    }
}

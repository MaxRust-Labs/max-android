package dev.maxgram.app.core.prefs

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap

data class ChatDraft(
    val text: String,
    val replyToMessageId: Long? = null,
    val updatedAtMs: Long,
)

/**
 * Persistent composer draft store keyed by `(accountId, chatId)`.
 *
 * - Debounces disk writes (400 ms by default) and supports immediate [flush] on pause/stop.
 * - Never persists plaintext drafts for E2EE chats.
 * - [clear] removes the snapshot synchronously before network send so a late ACK or failure
 *   from an earlier send never overwrites newly typed text.
 */
class DraftStore(
    private val file: File? = null,
    private val debounceMs: Long = DEFAULT_DEBOUNCE_MS,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    private val lock = Any()
    private val entries = ConcurrentHashMap<String, ChatDraft>()
    private val debounceJobs = ConcurrentHashMap<String, Job>()
    private val _draftsVersion = MutableStateFlow(0L)
    val draftsVersion: StateFlow<Long> = _draftsVersion.asStateFlow()

    @Volatile
    private var loadedFromDisk = false

    @Volatile
    private var dirty = false

    /** Returns a lightweight snapshot of non-empty drafts for [accountId] without disk I/O. */
    fun snapshotForAccount(accountId: Long): Map<Long, ChatDraft> {
        ensureLoaded()
        val prefix = "$accountId:"
        val result = HashMap<Long, ChatDraft>()
        for ((k, v) in entries) {
            if (k.startsWith(prefix) && v.text.isNotBlank()) {
                val chatId = k.substring(prefix.length).toLongOrNull() ?: continue
                result[chatId] = v
            }
        }
        return result
    }

    fun load(accountId: Long, chatId: Long, isE2ee: Boolean = false): ChatDraft? {
        ensureLoaded()
        val k = key(accountId, chatId)
        if (isE2ee) {
            clear(accountId, chatId)
            return null
        }
        return entries[k]
    }

    fun scheduleSave(
        scope: CoroutineScope,
        accountId: Long,
        chatId: Long,
        text: String,
        replyToMessageId: Long? = null,
        isE2ee: Boolean = false,
    ) {
        ensureLoaded()
        if (isE2ee) {
            clear(accountId, chatId)
            return
        }
        val k = key(accountId, chatId)
        debounceJobs.remove(k)?.cancel()

        if (text.isEmpty() && replyToMessageId == null) {
            if (entries.remove(k) != null) {
                dirty = true
                _draftsVersion.update { it + 1L }
            }
        } else {
            entries[k] = ChatDraft(
                text = text,
                replyToMessageId = replyToMessageId,
                updatedAtMs = clockMs(),
            )
            dirty = true
            _draftsVersion.update { it + 1L }
        }

        if (file == null) return

        val job = scope.launch {
            if (debounceMs > 0L) {
                delay(debounceMs)
            }
            debounceJobs.remove(k)
            flush()
        }
        debounceJobs[k] = job
    }

    fun clear(accountId: Long, chatId: Long) {
        ensureLoaded()
        val k = key(accountId, chatId)
        debounceJobs.remove(k)?.cancel()
        if (entries.remove(k) != null) {
            dirty = true
            _draftsVersion.update { it + 1L }
            flush()
        }
    }

    fun forgetAccount(accountId: Long) {
        ensureLoaded()
        val prefix = "$accountId:"
        var changed = false
        val keys = entries.keys.filter { it.startsWith(prefix) }
        for (k in keys) {
            debounceJobs.remove(k)?.cancel()
            if (entries.remove(k) != null) {
                changed = true
            }
        }
        if (changed) {
            dirty = true
            _draftsVersion.update { it + 1L }
            flush()
        }
    }

    fun flush() {
        ensureLoaded()
        if (file == null || !dirty) return
        persistToDisk(file)
    }

    private fun ensureLoaded() {
        if (loadedFromDisk) return
        synchronized(lock) {
            if (loadedFromDisk) return
            val target = file
            if (target != null && target.exists()) {
                runCatching {
                    val decoder = Base64.getDecoder()
                    for (line in target.readLines(Charsets.UTF_8)) {
                        if (line.isBlank()) continue
                        val parts = line.split('\t', limit = 4)
                        if (parts.size != 4) continue
                        val k = parts[0]
                        val updatedAt = parts[1].toLongOrNull() ?: continue
                        val replyId = parts[2].toLongOrNull()?.takeIf { it != 0L }
                        val text = String(decoder.decode(parts[3]), Charsets.UTF_8)
                        if (text.isNotEmpty() || replyId != null) {
                            entries[k] = ChatDraft(
                                text = text,
                                replyToMessageId = replyId,
                                updatedAtMs = updatedAt,
                            )
                        }
                    }
                }
            }
            loadedFromDisk = true
            _draftsVersion.update { it + 1L }
        }
    }

    private fun persistToDisk(target: File) {
        synchronized(lock) {
            val encoder = Base64.getEncoder()
            val payload = buildString {
                for ((k, draft) in entries) {
                    val encodedText = encoder.encodeToString(draft.text.toByteArray(Charsets.UTF_8))
                    append(k).append('\t')
                        .append(draft.updatedAtMs).append('\t')
                        .append(draft.replyToMessageId ?: 0L).append('\t')
                        .append(encodedText).append('\n')
                }
            }
            runCatching {
                target.parentFile?.mkdirs()
                val tmp = File(target.parentFile, "${target.name}.tmp")
                tmp.writeText(payload, Charsets.UTF_8)
                if (!tmp.renameTo(target)) {
                    target.writeText(payload, Charsets.UTF_8)
                    tmp.delete()
                }
            }
            dirty = false
        }
    }

    companion object {
        const val DEFAULT_DEBOUNCE_MS = 400L

        private fun key(accountId: Long, chatId: Long): String = "$accountId:$chatId"
    }
}

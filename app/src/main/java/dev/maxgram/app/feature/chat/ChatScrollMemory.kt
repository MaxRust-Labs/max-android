package dev.maxgram.app.feature.chat

import java.io.File
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

data class ChatScrollPoint(
    val messageKey: String,
    val messageId: Long,
    val timeMs: Long,
    val offsetPx: Int,
)

enum class ScrollAnchorKind {
    EXPLICIT_TARGET,
    FIRST_UNREAD,
    SAVED_POSITION,
    BOTTOM,
}

/**
 * Configurable initial scroll anchor strategy.
 * Default matches Komet: Explicit Target > First Unread > Saved Position > Bottom.
 * Switchable in one line to `SAVED_FIRST_ORDER` without rewriting chat navigation.
 */
data class ScrollAnchorPolicy(
    val order: List<ScrollAnchorKind> = DEFAULT_ORDER,
) {
    fun resolve(
        chronological: List<ChatScrollCandidate>,
        explicitTargetId: Long?,
        firstUnreadId: Long?,
        savedPoint: ChatScrollPoint?,
    ): ResolvedScrollAnchor {
        if (chronological.isEmpty()) return ResolvedScrollAnchor(index = 0, offsetPx = 0, kind = ScrollAnchorKind.BOTTOM)

        for (kind in order) {
            when (kind) {
                ScrollAnchorKind.EXPLICIT_TARGET -> {
                    if (explicitTargetId != null && explicitTargetId != 0L) {
                        val idx = findClosestIndexByIdOrTime(chronological, explicitTargetId, null)
                        if (idx != null) {
                            return ResolvedScrollAnchor(idx, 0, ScrollAnchorKind.EXPLICIT_TARGET)
                        }
                    }
                }
                ScrollAnchorKind.FIRST_UNREAD -> {
                    if (firstUnreadId != null && firstUnreadId != 0L) {
                        val idx = chronological.indexOfFirst { it.messageId == firstUnreadId }
                        if (idx >= 0) {
                            return ResolvedScrollAnchor(idx, 0, ScrollAnchorKind.FIRST_UNREAD)
                        }
                    }
                }
                ScrollAnchorKind.SAVED_POSITION -> {
                    if (savedPoint != null) {
                        val idx = findClosestIndexByKeyIdOrTime(chronological, savedPoint)
                        if (idx != null) {
                            return ResolvedScrollAnchor(idx, savedPoint.offsetPx, ScrollAnchorKind.SAVED_POSITION)
                        }
                    }
                }
                ScrollAnchorKind.BOTTOM -> {
                    return ResolvedScrollAnchor(
                        index = chronological.lastIndex,
                        offsetPx = 0,
                        kind = ScrollAnchorKind.BOTTOM,
                    )
                }
            }
        }
        return ResolvedScrollAnchor(chronological.lastIndex, 0, ScrollAnchorKind.BOTTOM)
    }

    private fun findClosestIndexByIdOrTime(
        list: List<ChatScrollCandidate>,
        targetId: Long,
        targetTimeMs: Long?,
    ): Int? {
        val exact = list.indexOfFirst { it.messageId == targetId }
        if (exact >= 0) return exact
        if (targetTimeMs == null) return null
        return list.indices.minByOrNull { abs(list[it].timeMs - targetTimeMs) }
    }

    private fun findClosestIndexByKeyIdOrTime(
        list: List<ChatScrollCandidate>,
        point: ChatScrollPoint,
    ): Int? {
        val byKey = list.indexOfFirst { it.stableKey == point.messageKey }
        if (byKey >= 0) return byKey
        if (point.messageId != 0L) {
            val byId = list.indexOfFirst { it.messageId == point.messageId }
            if (byId >= 0) return byId
        }
        return list.indices.minByOrNull { abs(list[it].timeMs - point.timeMs) }
    }

    companion object {
        val DEFAULT_ORDER = listOf(
            ScrollAnchorKind.EXPLICIT_TARGET,
            ScrollAnchorKind.FIRST_UNREAD,
            ScrollAnchorKind.SAVED_POSITION,
            ScrollAnchorKind.BOTTOM,
        )

        val SAVED_FIRST_ORDER = listOf(
            ScrollAnchorKind.EXPLICIT_TARGET,
            ScrollAnchorKind.SAVED_POSITION,
            ScrollAnchorKind.FIRST_UNREAD,
            ScrollAnchorKind.BOTTOM,
        )
    }
}

data class ChatScrollCandidate(
    val stableKey: String,
    val messageId: Long,
    val timeMs: Long,
)

data class ResolvedScrollAnchor(
    val index: Int,
    val offsetPx: Int,
    val kind: ScrollAnchorKind,
)

/**
 * In-memory scroll anchor store per `(accountId, chatId)` with disk flush only on pause/exit
 * and automatic bottom-zone clearing (`<= 120 dp`).
 */
class ChatScrollMemory(
    private val storageFile: File? = null,
) {
    private val points = ConcurrentHashMap<String, ChatScrollPoint>()
    private val dirtyKeys = ConcurrentHashMap.newKeySet<String>()
    private val lock = Any()
    @Volatile private var loadedFromDisk = false

    private fun key(accountId: Long, chatId: Long): String = "$accountId:$chatId"

    fun primeFromDiskIfNeeded() {
        val file = storageFile ?: return
        if (loadedFromDisk) return
        synchronized(lock) {
            if (loadedFromDisk) return
            loadedFromDisk = true
            if (!file.exists()) return
            runCatching {
                val decoder = Base64.getDecoder()
                for (line in file.readLines(Charsets.UTF_8)) {
                    if (line.isBlank()) continue
                    val parts = line.split('\t', limit = 5)
                    if (parts.size != 5) continue
                    val k = parts[0]
                    if (dirtyKeys.contains(k)) continue
                    val messageId = parts[1].toLongOrNull() ?: continue
                    val timeMs = parts[2].toLongOrNull() ?: continue
                    val offsetPx = parts[3].toIntOrNull() ?: continue
                    val mKey = String(decoder.decode(parts[4]), Charsets.UTF_8)
                    if (mKey.isEmpty()) continue
                    points[k] = ChatScrollPoint(
                        messageKey = mKey,
                        messageId = messageId,
                        timeMs = timeMs,
                        offsetPx = offsetPx,
                    )
                }
            }
        }
    }

    fun get(accountId: Long, chatId: Long): ChatScrollPoint? {
        primeFromDiskIfNeeded()
        return points[key(accountId, chatId)]
    }

    fun remember(
        accountId: Long,
        chatId: Long,
        point: ChatScrollPoint?,
        distanceFromBottomPx: Int = Int.MAX_VALUE,
        bottomClearThresholdPx: Int = 0,
    ) {
        val k = key(accountId, chatId)
        val effective = if (point != null && bottomClearThresholdPx > 0 && distanceFromBottomPx <= bottomClearThresholdPx) {
            null
        } else {
            point
        }
        val prev = points[k]
        if (prev == effective) return
        if (effective == null) {
            points.remove(k)
        } else {
            points[k] = effective
        }
        dirtyKeys.add(k)
    }

    fun forget(accountId: Long, chatId: Long) {
        remember(accountId, chatId, null)
    }

    fun forgetAccount(accountId: Long) {
        val prefix = "$accountId:"
        points.keys.removeIf { it.startsWith(prefix) }
        dirtyKeys.removeIf { it.startsWith(prefix) }
        persistNow()
    }

    fun persistIfDirty(accountId: Long, chatId: Long) {
        val k = key(accountId, chatId)
        if (!dirtyKeys.remove(k)) return
        persistNow()
    }

    fun persistAllDirty() {
        if (dirtyKeys.isEmpty()) return
        dirtyKeys.clear()
        persistNow()
    }

    private fun persistNow() {
        val file = storageFile ?: return
        synchronized(lock) {
            runCatching {
                file.parentFile?.mkdirs()
                val encoder = Base64.getEncoder()
                val payload = buildString {
                    for ((k, v) in points) {
                        val encodedKey = encoder.encodeToString(v.messageKey.toByteArray(Charsets.UTF_8))
                        append(k).append('\t')
                            .append(v.messageId).append('\t')
                            .append(v.timeMs).append('\t')
                            .append(v.offsetPx).append('\t')
                            .append(encodedKey).append('\n')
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
}

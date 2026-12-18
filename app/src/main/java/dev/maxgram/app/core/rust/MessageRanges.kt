package dev.maxgram.app.core.rust

import kotlin.math.max
import kotlin.math.min

data class MessageTimeRange(
    val start: Long,
    val end: Long,
) {
    fun contains(timeMs: Long): Boolean = timeMs in start..end

    fun touches(other: MessageTimeRange): Boolean = start <= other.end && other.start <= end

    fun union(other: MessageTimeRange): MessageTimeRange =
        MessageTimeRange(min(start, other.start), max(end, other.end))
}

/**
 * Tracks contiguous covered message time ranges per chat (ported from Komet `MessageRanges`)
 * so pagination never jumps across un-fetched history holes.
 */
class MessageRanges(
    ranges: Iterable<MessageTimeRange> = emptyList(),
) {
    val ranges: List<MessageTimeRange> = ranges.sortedBy { it.start }

    val isEmpty: Boolean get() = ranges.isEmpty()

    val newest: MessageTimeRange? get() = ranges.lastOrNull()

    fun at(timeMs: Long): MessageTimeRange? = ranges.firstOrNull { it.contains(timeMs) }

    fun merge(added: MessageTimeRange): MessageRanges {
        var merged = added
        val kept = ArrayList<MessageTimeRange>(ranges.size + 1)
        for (range in ranges) {
            if (range.touches(merged)) {
                merged = merged.union(range)
            } else {
                kept.add(range)
            }
        }
        kept.add(merged)
        return MessageRanges(kept)
    }

    fun <T> clipOlder(olderDesc: List<T>, edgeTimeMs: Long, timeOf: (T) -> Long): List<T> {
        val range = at(edgeTimeMs) ?: return emptyList()
        return olderDesc.filter { timeOf(it) >= range.start }
    }

    fun <T> clipNewer(newerAsc: List<T>, edgeTimeMs: Long, timeOf: (T) -> Long): List<T> {
        val range = at(edgeTimeMs) ?: return emptyList()
        return newerAsc.filter { timeOf(it) <= range.end }
    }

    fun coversOlderPage(
        edgeTimeMs: Long,
        pageTimes: List<Long>,
        limit: Int,
    ): Boolean {
        val range = at(edgeTimeMs) ?: return false
        if (pageTimes.any { it < range.start }) return false
        return pageTimes.size >= limit || range.start == 0L
    }

    fun coversNewerPage(
        edgeTimeMs: Long,
        pageTimes: List<Long>,
        limit: Int,
        newestKnownTimeMs: Long?,
    ): Boolean {
        val range = at(edgeTimeMs) ?: return false
        if (pageTimes.any { it > range.end }) return false
        if (pageTimes.size >= limit) return true
        return newestKnownTimeMs != null && range.end >= newestKnownTimeMs
    }

    companion object {
        val EMPTY = MessageRanges(emptyList())

        fun coverageOfFetch(
            fromTimeMs: Long?,
            forward: Int,
            backward: Int,
            times: List<Long>,
        ): MessageTimeRange? {
            if (times.isEmpty() && fromTimeMs == null) return null
            val oldest = if (times.isEmpty()) fromTimeMs!! else times.min()
            val newest = if (times.isEmpty()) fromTimeMs!! else times.max()

            var start = oldest
            if (backward > 0) {
                val olderCount = if (fromTimeMs == null) times.size else times.count { it <= fromTimeMs }
                if (olderCount < backward) start = 0L
            } else if (fromTimeMs != null) {
                start = min(oldest, fromTimeMs)
            }

            var end = newest
            if (forward <= 0 && fromTimeMs != null) {
                end = max(newest, fromTimeMs)
            }
            return MessageTimeRange(start, end)
        }
    }
}

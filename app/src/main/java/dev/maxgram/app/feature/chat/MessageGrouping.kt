package dev.maxgram.app.feature.chat

import java.time.Instant
import java.time.ZoneId

data class GroupingInput(
    val id: Long,
    val senderId: Long,
    val timeMs: Long,
)

data class MessageGroupMeta(
    val isFirstInGroup: Boolean,
    val isLastInGroup: Boolean,
    val showDateHeader: Boolean,
)

object MessageGrouping {
    private const val DEFAULT_GROUP_GAP_MS = 180_000L

    fun compute(
        chronological: List<GroupingInput>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        groupGapMs: Long = DEFAULT_GROUP_GAP_MS,
    ): List<MessageGroupMeta> {
        if (chronological.isEmpty()) return emptyList()

        val dates = chronological.map {
            Instant.ofEpochMilli(it.timeMs).atZone(zoneId).toLocalDate()
        }

        val showDate = BooleanArray(chronological.size) { i ->
            i == 0 || dates[i] != dates[i - 1]
        }

        return chronological.indices.map { i -> computeAt(chronological, dates, showDate, i, groupGapMs) }
    }

    /**
     * Incremental neighbor-only recomputation (`PERF-02`):
     * when lists match in size and only a subset of items changed, recomputes only changed indices
     * and their direct neighbors (`i - 1`, `i`, `i + 1`) instead of regrouping the full timeline.
     */
    fun updateIncremental(
        previousInput: List<GroupingInput>,
        previousMeta: List<MessageGroupMeta>,
        updatedInput: List<GroupingInput>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        groupGapMs: Long = DEFAULT_GROUP_GAP_MS,
    ): List<MessageGroupMeta> {
        if (previousInput.size != updatedInput.size || previousMeta.size != updatedInput.size) {
            return compute(updatedInput, zoneId, groupGapMs)
        }
        if (updatedInput.isEmpty()) return emptyList()

        val dirty = BooleanArray(updatedInput.size)
        var anyDirty = false
        for (i in updatedInput.indices) {
            if (previousInput[i] != updatedInput[i]) {
                anyDirty = true
                if (i > 0) dirty[i - 1] = true
                dirty[i] = true
                if (i < updatedInput.lastIndex) dirty[i + 1] = true
            }
        }
        if (!anyDirty) return previousMeta

        val dates = updatedInput.map {
            Instant.ofEpochMilli(it.timeMs).atZone(zoneId).toLocalDate()
        }
        val showDate = BooleanArray(updatedInput.size) { i ->
            i == 0 || dates[i] != dates[i - 1]
        }
        return updatedInput.indices.map { i ->
            if (dirty[i]) {
                computeAt(updatedInput, dates, showDate, i, groupGapMs)
            } else {
                previousMeta[i]
            }
        }
    }

    private fun computeAt(
        chronological: List<GroupingInput>,
        dates: List<java.time.LocalDate>,
        showDate: BooleanArray,
        i: Int,
        groupGapMs: Long,
    ): MessageGroupMeta {
        val curr = chronological[i]
        val isFirst = i == 0 ||
            showDate[i] ||
            chronological[i - 1].senderId != curr.senderId ||
            (curr.timeMs - chronological[i - 1].timeMs) > groupGapMs

        val isLast = i == chronological.lastIndex ||
            showDate[i + 1] ||
            chronological[i + 1].senderId != curr.senderId ||
            (chronological[i + 1].timeMs - curr.timeMs) > groupGapMs

        return MessageGroupMeta(
            isFirstInGroup = isFirst,
            isLastInGroup = isLast,
            showDateHeader = showDate[i],
        )
    }
}

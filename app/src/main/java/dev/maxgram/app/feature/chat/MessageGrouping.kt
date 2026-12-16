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

        return chronological.indices.map { i ->
            val curr = chronological[i]
            val isFirst = i == 0 ||
                showDate[i] ||
                chronological[i - 1].senderId != curr.senderId ||
                (curr.timeMs - chronological[i - 1].timeMs) > groupGapMs

            val isLast = i == chronological.lastIndex ||
                showDate[i + 1] ||
                chronological[i + 1].senderId != curr.senderId ||
                (chronological[i + 1].timeMs - curr.timeMs) > groupGapMs

            MessageGroupMeta(
                isFirstInGroup = isFirst,
                isLastInGroup = isLast,
                showDateHeader = showDate[i],
            )
        }
    }
}

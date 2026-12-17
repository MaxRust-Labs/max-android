package dev.maxgram.app.feature.chat

/** LazyColumn uses reverse layout with rows supplied newest first. */
internal fun searchTargetIndex(chronologicalIds: List<Long>, exactId: Long): Int? =
    chronologicalIds.indexOfLast { it == exactId }
        .takeIf { it >= 0 }
        ?.let { chronologicalIds.lastIndex - it }

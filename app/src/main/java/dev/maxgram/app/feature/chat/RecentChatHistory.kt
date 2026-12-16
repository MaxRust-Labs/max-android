package dev.maxgram.app.feature.chat

import kotlinx.coroutines.CancellationException

/**
 * Show cached messages immediately, but always hydrate the latest server page, even when
 * the cache contains only a single message (or is temporarily unreadable).
 */
internal suspend fun <T> loadRecentChatHistory(
    readLocal: suspend () -> List<T>,
    fetchBefore: suspend (Long) -> List<T>,
    nowMillis: () -> Long = System::currentTimeMillis,
): List<T> {
    val cached = try {
        Result.success(readLocal())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // The pinned SDK forwards the cursor as-is. Query backwards from now, not the epoch.
    val remote = fetchBefore(nowMillis())
    return remote.ifEmpty { cached.getOrThrow() }
}

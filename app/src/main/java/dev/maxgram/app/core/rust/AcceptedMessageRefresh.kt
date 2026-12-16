package dev.maxgram.app.core.rust

import kotlinx.coroutines.CancellationException

/**
 * A local list refresh is secondary to an accepted message change. Its failure must not
 * offer to resend an already accepted message.
 */
internal suspend fun refreshAfterAcceptedMessage(
    refresh: suspend () -> Unit,
    onFailure: () -> Unit,
) {
    try {
        refresh()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        onFailure()
    }
}

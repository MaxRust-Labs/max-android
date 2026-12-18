package dev.maxgram.app.feature.chat

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Komet `ReadMarkerGate`: 350 ms trailing debounce with hold/release ref-counting
 * so programmatic jumps/transitions never prematurely mark unread messages as read.
 */
class ReadMarkerGate(
    private val scope: CoroutineScope,
    private val onFlush: suspend () -> Unit,
    private val debounceMs: Long = DEFAULT_DEBOUNCE_MS,
) {
    private var timerJob: Job? = null
    private var holds = 0

    val isHeld: Boolean get() = holds > 0

    fun hold() {
        holds++
        cancelPending()
    }

    fun release() {
        if (holds > 0) holds--
        if (holds == 0) schedule()
    }

    fun schedule() {
        cancelPending()
        if (holds > 0) return
        timerJob = scope.launch {
            delay(debounceMs)
            timerJob = null
            if (!isHeld) {
                onFlush()
            }
        }
    }

    fun flush() {
        if (isHeld) return
        cancelPending()
        scope.launch {
            if (!isHeld) {
                onFlush()
            }
        }
    }

    fun dispose() {
        cancelPending()
    }

    private fun cancelPending() {
        timerJob?.cancel()
        timerJob = null
    }

    companion object {
        const val DEFAULT_DEBOUNCE_MS = 350L
    }
}

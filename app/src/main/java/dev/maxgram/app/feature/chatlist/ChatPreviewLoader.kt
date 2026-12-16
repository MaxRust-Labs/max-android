package dev.maxgram.app.feature.chatlist

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class ChatPreviewState<C, M>(
    val chat: C? = null,
    val messages: List<M> = emptyList(),
    val loading: Boolean = false,
)

internal class ChatPreviewLoader<C, M>(
    private val scope: CoroutineScope,
    private val loadLocal: suspend (C) -> List<M>,
    private val loadRemote: suspend (C) -> List<M>,
) {
    private val _state = MutableStateFlow(ChatPreviewState<C, M>())
    val state = _state.asStateFlow()
    private var request = 0L
    private var loadJob: Job? = null

    fun open(chat: C) {
        val current = ++request
        loadJob?.cancel()
        _state.value = ChatPreviewState(chat = chat, loading = true)
        loadJob = scope.launch {
            val local = loadOrEmpty { loadLocal(chat) }
            if (request != current) return@launch
            val messages = local.ifEmpty { loadOrEmpty { loadRemote(chat) } }
            if (request == current) {
                _state.value = ChatPreviewState(chat = chat, messages = messages)
            }
        }
    }

    fun dismiss() {
        request++
        loadJob?.cancel()
        loadJob = null
        _state.value = ChatPreviewState()
    }

    private suspend fun loadOrEmpty(load: suspend () -> List<M>): List<M> = try {
        load()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }
}

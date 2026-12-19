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
    val refreshingRemote: Boolean = false,
    val error: String? = null,
)

internal class ChatPreviewLoader<C, M>(
    private val scope: CoroutineScope,
    private val loadLocal: suspend (C) -> List<M>,
    private val loadRemote: suspend (C) -> List<M>,
    private val mergeMessages: (local: List<M>, remote: List<M>) -> List<M> = { local, remote ->
        remote.ifEmpty { local }
    },
    private val errorMessage: (
        Throwable
    ) -> String = { it.message?.takeIf(String::isNotBlank) ?: "Не удалось загрузить сообщения" },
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
            val local = try {
                loadLocal(chat)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
            if (request != current) return@launch

            if (local.isNotEmpty()) {
                _state.value = ChatPreviewState(
                    chat = chat,
                    messages = local,
                    loading = false,
                    refreshingRemote = true,
                )
            }

            // Always revalidate latest page from server even when cache has 20+ older rows.
            val remoteResult = try {
                Result.success(loadRemote(chat))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            if (request != current) return@launch

            remoteResult.fold(
                onSuccess = { remote ->
                    val merged = mergeMessages(local, remote)
                    _state.value = ChatPreviewState(
                        chat = chat,
                        messages = merged,
                        loading = false,
                        refreshingRemote = false,
                        error = null,
                    )
                },
                onFailure = { err ->
                    _state.value = ChatPreviewState(
                        chat = chat,
                        messages = local,
                        loading = false,
                        refreshingRemote = false,
                        error = if (local.isEmpty()) errorMessage(err) else null,
                    )
                },
            )
        }
    }

    fun retry() {
        val chat = _state.value.chat ?: return
        open(chat)
    }

    fun dismiss() {
        request++
        loadJob?.cancel()
        loadJob = null
        _state.value = ChatPreviewState()
    }
}

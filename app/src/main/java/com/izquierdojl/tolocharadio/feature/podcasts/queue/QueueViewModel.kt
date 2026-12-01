package com.izquierdojl.tolocharadio.feature.podcasts.queue

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.core.network.userMessage
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.data.repo.PodcastSubscriptionsRepo
import com.izquierdojl.tolocharadio.data.repo.QueuePosition
import com.izquierdojl.tolocharadio.data.repo.QueueRepo
import com.izquierdojl.tolocharadio.data.repo.QueueState
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodeSessionCoordinator
import com.izquierdojl.tolocharadio.feature.podcasts.ALREADY_PLAYING_MESSAGE
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** UI de la cola (US4, FR-019–FR-022). */
sealed interface QueueUiState {
    data object Loading : QueueUiState

    data object Empty : QueueUiState

    /** [current] es «En reproducción»; [items], «A continuación». */
    data class Content(
        val items: List<PodcastEpisode>,
        val revision: Long,
        val limit: Int,
        val current: PodcastEpisode? = null,
    ) : QueueUiState

    data class Error(val message: String) : QueueUiState
}

/** Cola de reproducción con revisión optimista y vaciado seguro (US4). */
@HiltViewModel
@Suppress("TooManyFunctions")
class QueueViewModel
    @Inject
    constructor(
        private val repo: QueueRepo,
        private val subscriptions: PodcastSubscriptionsRepo,
        private val player: EpisodeSessionCoordinator,
    ) : ViewModel() {
        private val _ui = MutableStateFlow<QueueUiState>(QueueUiState.Loading)
        val ui: StateFlow<QueueUiState> = _ui.asStateFlow()

        private val _message = MutableStateFlow<String?>(null)
        val message: StateFlow<String?> = _message.asStateFlow()

        /** Orden pendiente de arrastre (se confirma con [commitOrder]). */
        private var pendingOrder: List<Long>? = null

        init {
            refresh()
            viewModelScope.launch {
                repo.queue.collect { render(it) }
            }
        }

        fun refresh() {
            viewModelScope.launch {
                _ui.value = QueueUiState.Loading
                when (val r = repo.load()) {
                    is ApiResult.Ok -> render(r.value)
                    is ApiResult.Err -> _ui.value = QueueUiState.Error(r.error.userMessage())
                }
            }
        }

        /** Recarga sin tapar la lista mientras se mantiene el contenido visible. */
        fun refreshSilently() {
            viewModelScope.launch {
                repo.load()
            }
        }

        fun addToQueue(
            episodeId: Long,
            position: QueuePosition,
        ) {
            viewModelScope.launch {
                when (val r = repo.add(episodeId, position)) {
                    is ApiResult.Ok -> {
                        if (r.value.current?.id == episodeId) _message.value = ALREADY_PLAYING_MESSAGE
                        render(r.value)
                    }
                    is ApiResult.Err -> _message.value = r.error.userMessage()
                }
            }
        }

        /** Quita de la cola; si está cargado en el reproductor, lo descarga. */
        fun remove(episodeId: Long) {
            viewModelScope.launch {
                when (val r = player.removeFromQueue(episodeId)) {
                    is ApiResult.Ok -> Unit
                    is ApiResult.Err -> _message.value = r.error.userMessage()
                }
            }
        }

        /** Vacía «a continuación» conservando el episodio en reproducción. */
        fun clear() {
            viewModelScope.launch {
                when (val r = repo.clear()) {
                    is ApiResult.Ok -> render(r.value)
                    is ApiResult.Err -> _message.value = r.error.userMessage()
                }
            }
        }

        /** Mueve una tarjeta en el orden visible (arrastre); guarda con [commitOrder]. */
        fun moveItem(
            from: Int,
            to: Int,
        ) {
            val base = pendingOrder ?: repo.queue.value.items.map { it.id }
            if (from !in base.indices || to !in base.indices || from == to) return
            val moved = base.toMutableList()
            val item = moved.removeAt(from)
            moved.add(to, item)
            pendingOrder = moved
            render(repo.queue.value, orderOverride = moved)
        }

        /** Confirma el orden arrastrado (PUT con revisión, FR-022). */
        fun commitOrder() {
            val order = pendingOrder ?: return
            pendingOrder = null
            reorder(order)
        }

        /** Reordena «a continuación». */
        fun reorder(order: List<Long>) {
            viewModelScope.launch {
                when (val r = repo.reorder(order)) {
                    is ApiResult.Ok -> render(r.value)
                    is ApiResult.Err -> {
                        _message.value =
                            if (r.error is DomainError.Conflict) {
                                "La cola cambió en otro dispositivo. Vista actualizada."
                            } else {
                                r.error.userMessage()
                            }
                        render(repo.queue.value)
                    }
                }
            }
        }

        /** Programa del episodio para la reproducción (carátula/artista). */
        fun podcastFor(episode: PodcastEpisode): PodcastSummary? =
            subscriptions.subscriptions.value.firstOrNull { it.id == episode.podcastId }

        fun clearMessage() {
            _message.value = null
        }

        private fun render(
            state: QueueState,
            orderOverride: List<Long>? = null,
        ) {
            val items =
                if (orderOverride != null) {
                    val byId = state.items.associateBy { it.id }
                    orderOverride.mapNotNull { byId[it] }
                } else {
                    state.items
                }
            _ui.value =
                if (items.isEmpty() && state.current == null) {
                    QueueUiState.Empty
                } else {
                    QueueUiState.Content(items, state.revision, state.limit, state.current)
                }
        }
    }

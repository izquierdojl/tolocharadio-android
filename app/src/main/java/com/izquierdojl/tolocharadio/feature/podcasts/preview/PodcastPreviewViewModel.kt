package com.izquierdojl.tolocharadio.feature.podcasts.preview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.userMessage
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.data.repo.EpisodesRepo
import com.izquierdojl.tolocharadio.data.repo.PodcastSubscriptionsRepo
import com.izquierdojl.tolocharadio.domain.podcasts.SubscribePodcastUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Número máximo de episodios visibles en la previsualización (D6). */
const val PREVIEW_EPISODE_LIMIT = 10

/** Mensaje de confirmación o error de la suscripción dentro de la hoja. */
data class PreviewFeedback(
    val message: String,
    val isError: Boolean,
)

/** Estado observable de la previsualización de podcasts (spec 0070, D2). */
sealed interface PodcastPreviewUi {
    /** Hoja cerrada; no hay peticiones activas. */
    data object Closed : PodcastPreviewUi

    /** Resolviendo el feed de la tarjeta; la hoja puede cerrarse. */
    data class Loading(
        val feedUrl: String,
    ) : PodcastPreviewUi

    /** Error al resolver el feed; permite reintentar y cerrar. */
    data class Error(
        val feedUrl: String,
        val message: String,
    ) : PodcastPreviewUi

    /** Contenido resuelto del podcast y sus primeros 10 episodios. */
    data class Ready(
        val feedUrl: String,
        val podcast: PodcastSummary,
        val episodes: List<PodcastEpisode>,
        val subscribed: Boolean,
        val subscribing: Boolean = false,
        val feedback: PreviewFeedback? = null,
    ) : PodcastPreviewUi
}

/**
 * Dueño del estado de la previsualización (spec 0070): resuelve el feed al
 * abrir/reintentar, suscribe el podcast y cancela trabajos al cerrar.
 *
 * Hilos: hilo principal (ViewModelScope); las llamadas de red son suspensas.
 */
@HiltViewModel
class PodcastPreviewViewModel
    @Inject
    constructor(
        private val subscriptions: PodcastSubscriptionsRepo,
        private val subscribePodcast: SubscribePodcastUseCase,
        private val episodes: EpisodesRepo,
    ) : ViewModel() {
        private val _ui = MutableStateFlow<PodcastPreviewUi>(PodcastPreviewUi.Closed)

        /** Estado actual de la hoja de previsualización. */
        val ui: StateFlow<PodcastPreviewUi> = _ui.asStateFlow()

        private var resolveJob: Job? = null
        private var subscribeJob: Job? = null
        private var generation = 0

        /**
         * Abre la previsualización para [feedUrl] y lanza `POST /podcasts/resolve`.
         * Cancela cualquier resolución o suscripción anterior.
         */
        fun open(feedUrl: String) {
            resolve(feedUrl)
        }

        /** Reintenta la resolución fallida con el mismo feed. */
        fun retry() {
            val failed = _ui.value as? PodcastPreviewUi.Error ?: return
            resolve(failed.feedUrl)
        }

        /** Cierra la hoja y descarta respuestas tardías. */
        fun close() {
            generation++
            resolveJob?.cancel()
            subscribeJob?.cancel()
            resolveJob = null
            subscribeJob = null
            _ui.value = PodcastPreviewUi.Closed
        }

        /**
         * Suscribe el podcast mostrado una sola vez. En éxito actualiza el
         * estado, confirma e invalida la portada; en error conserva el estado.
         */
        @Suppress("ReturnCount")
        fun subscribe() {
            val ready = _ui.value as? PodcastPreviewUi.Ready ?: return
            if (ready.subscribed || ready.subscribing) return
            val token = generation
            val feedUrl = ready.feedUrl
            val podcast = ready.podcast
            _ui.value = ready.copy(subscribing = true, feedback = null)
            subscribeJob =
                viewModelScope.launch {
                    when (val result = subscribePodcast(podcast.id)) {
                        is ApiResult.Ok -> {
                            if (token != generation) return@launch
                            val current = _ui.value as? PodcastPreviewUi.Ready ?: return@launch
                            if (current.feedUrl != feedUrl) return@launch
                            episodes.invalidateHome()
                            val title = result.value.title.ifBlank { podcast.title }
                            _ui.value =
                                current.copy(
                                    subscribed = true,
                                    subscribing = false,
                                    feedback = PreviewFeedback("Te has suscrito a $title.", isError = false),
                                )
                        }
                        is ApiResult.Err -> {
                            if (token != generation) return@launch
                            val current = _ui.value as? PodcastPreviewUi.Ready ?: return@launch
                            if (current.feedUrl != feedUrl) return@launch
                            _ui.value =
                                current.copy(
                                    subscribing = false,
                                    feedback = PreviewFeedback(result.error.userMessage(), isError = true),
                                )
                        }
                    }
                }
        }

        private fun resolve(feedUrl: String) {
            resolveJob?.cancel()
            subscribeJob?.cancel()
            val token = ++generation
            _ui.value = PodcastPreviewUi.Loading(feedUrl)
            resolveJob =
                viewModelScope.launch {
                    when (val result = subscriptions.resolveFeed(feedUrl)) {
                        is ApiResult.Ok -> {
                            if (token != generation) return@launch
                            if (_ui.value !is PodcastPreviewUi.Loading) return@launch
                            val value = result.value
                            _ui.value =
                                PodcastPreviewUi.Ready(
                                    feedUrl = feedUrl,
                                    podcast = value.podcast,
                                    episodes = value.episodes.items.take(PREVIEW_EPISODE_LIMIT),
                                    subscribed = value.podcast.isSubscribed,
                                )
                        }
                        is ApiResult.Err -> {
                            if (token != generation) return@launch
                            if (_ui.value !is PodcastPreviewUi.Loading) return@launch
                            _ui.value =
                                PodcastPreviewUi.Error(
                                    feedUrl = feedUrl,
                                    message = result.error.userMessage(),
                                )
                        }
                    }
                }
        }
    }

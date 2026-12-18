package com.izquierdojl.tolocharadio.feature.podcasts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.userMessage
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadRecord
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadStatus
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.repo.DownloadsRepo
import com.izquierdojl.tolocharadio.data.repo.EpisodeFavoritesRepo
import com.izquierdojl.tolocharadio.data.repo.ProgressRepo
import com.izquierdojl.tolocharadio.data.repo.QueuePosition
import com.izquierdojl.tolocharadio.data.repo.QueueRepo
import com.izquierdojl.tolocharadio.data.repo.SystemRepo
import com.izquierdojl.tolocharadio.domain.podcasts.CleanupDownloadsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/** Milisegundos por segundo para reportar tiempo escuchado. */
private const val MS_PER_SEC = 1_000L

/** Aviso al intentar encolar el episodio en reproducción (spec 0063, FR-032). */
const val ALREADY_PLAYING_MESSAGE = "Ya está en reproducción"

/** Fallo de favorito que la UI puede reintentar con el estado original. */
data class EpisodeFavoriteFailure(
    val episodeId: Long,
    val isFavorite: Boolean,
    val message: String,
)

/**
 * Acciones compartidas sobre episodios (filas, ficha y portada):
 * favorito, cola, descarga y descarte. Un ViewModel por pantalla
 * no: se comparte a ámbito de actividad para estado coherente.
 */
@HiltViewModel
class EpisodeActionsViewModel
    @Inject
    constructor(
        private val favorites: EpisodeFavoritesRepo,
        private val queue: QueueRepo,
        private val downloads: DownloadsRepo,
        private val progress: ProgressRepo,
        private val system: SystemRepo,
        private val cleanupDownloads: CleanupDownloadsUseCase,
    ) : ViewModel() {
        val favoriteIds: StateFlow<Set<Long>> = favorites.favoriteIds
        val favoritesLoaded: StateFlow<Boolean> = favorites.loaded
        val downloadRecords = downloads.records
        val downloadProgress = downloads.progress

        private val _downloadsEnabled = MutableStateFlow(false)
        val downloadsEnabled: StateFlow<Boolean> = _downloadsEnabled.asStateFlow()

        private val _message = MutableStateFlow<String?>(null)
        val message: StateFlow<String?> = _message.asStateFlow()

        private val _favoriteFailure = MutableStateFlow<EpisodeFavoriteFailure?>(null)

        /** Último fallo de favorito, con el estado necesario para reintentarlo. */
        val favoriteFailure: StateFlow<EpisodeFavoriteFailure?> = _favoriteFailure.asStateFlow()

        private val _progressChanged = MutableSharedFlow<Long>(extraBufferCapacity = 1)

        /** Emite el id del episodio cuyo estado reproducido/pendiente cambió. */
        val progressChanged: SharedFlow<Long> = _progressChanged.asSharedFlow()

        init {
            viewModelScope.launch {
                progress.progressChanged.collect { _progressChanged.tryEmit(it) }
            }
            viewModelScope.launch { favorites.list() }
            viewModelScope.launch {
                downloads.refresh()
                cleanupDownloads()
            }
            viewModelScope.launch {
                _downloadsEnabled.value =
                    when (val r = system.podcastCapabilities()) {
                        is ApiResult.Ok -> r.value.downloads
                        is ApiResult.Err -> false
                    }
            }
            viewModelScope.launch {
                var previous = emptyMap<Long, DownloadRecord>()
                downloads.records.collect { records ->
                    records.values
                        .filter {
                            it.status == DownloadStatus.FAILED &&
                                previous[it.episodeId]?.status == DownloadStatus.RUNNING
                        }.forEach {
                            _message.value = "No se pudo completar la descarga. Puedes reintentarla."
                        }
                    previous = records
                }
            }
        }

        fun toggleFavorite(episode: PodcastEpisode) {
            val current =
                if (favorites.loaded.value) {
                    episode.id in favorites.favoriteIds.value
                } else {
                    episode.isFavorite
                }
            toggleFavorite(episode.id, current)
        }

        /** Alterna el favorito con el estado explícito que muestra la UI. */
        fun toggleFavorite(
            episodeId: Long,
            isFavorite: Boolean,
        ) {
            viewModelScope.launch {
                when (val r = favorites.toggle(episodeId, isFavorite)) {
                    is ApiResult.Ok -> _favoriteFailure.value = null
                    is ApiResult.Err -> {
                        _favoriteFailure.value =
                            EpisodeFavoriteFailure(
                                episodeId = episodeId,
                                isFavorite = isFavorite,
                                message = r.error.userMessage(),
                            )
                    }
                }
            }
        }

        /** Reintenta el último cambio de favorito fallido con el estado original. */
        fun retryFavorite() {
            val failure = _favoriteFailure.value ?: return
            // Se limpia antes de reintentar para que un nuevo fallo vuelva a emitir.
            _favoriteFailure.value = null
            toggleFavorite(failure.episodeId, failure.isFavorite)
        }

        /** Limpia el aviso al cerrar la ficha o el reproductor. */
        fun clearFavoriteFailure() {
            _favoriteFailure.value = null
        }

        fun addToQueue(
            episodeId: Long,
            position: QueuePosition,
        ) {
            viewModelScope.launch {
                when (val r = queue.add(episodeId, position)) {
                    is ApiResult.Ok ->
                        _message.value =
                            when {
                                r.value.current?.id == episodeId -> ALREADY_PLAYING_MESSAGE
                                position == QueuePosition.NEXT -> "Suena a continuación."
                                else -> "Añadido al final de la cola."
                            }
                    is ApiResult.Err -> _message.value = r.error.userMessage()
                }
            }
        }

        fun download(episode: PodcastEpisode) {
            viewModelScope.launch {
                when (val r = downloads.download(episode)) {
                    is ApiResult.Ok -> _message.value = "Descarga iniciada."
                    is ApiResult.Err -> _message.value = r.error.userMessage()
                }
            }
        }

        fun dismiss(episodeId: Long) {
            viewModelScope.launch {
                when (val r = progress.dismiss(episodeId)) {
                    is ApiResult.Ok -> _message.value = "Episodio descartado."
                    is ApiResult.Err -> _message.value = r.error.userMessage()
                }
            }
        }

        /**
         * Alterna reproducido/pendiente. Un episodio completado se
         * desmarca con un informe explícito `completed=false` en la
         * posición cero; el pendiente se marca completado con
         * `completed=true` en su duración.
         */
        fun togglePlayed(episode: PodcastEpisode) {
            val wasCompleted = episode.progress?.completed == true
            viewModelScope.launch {
                val duration = episode.durationSec?.coerceAtLeast(0)
                val position = if (wasCompleted) 0 else duration ?: 0
                val result =
                    progress.report(
                        episodeId = episode.id,
                        sessionId = UUID.randomUUID().toString(),
                        sequence = 1,
                        positionSec = position,
                        durationSec = duration,
                        listenedMs = if (wasCompleted) 0 else (duration ?: 0) * MS_PER_SEC,
                        completed = !wasCompleted,
                    )
                when (result) {
                    is ApiResult.Ok -> {
                        if (wasCompleted && result.value.completed) {
                            _message.value =
                                "El servidor no ha permitido marcar el episodio como pendiente."
                        } else {
                            _message.value =
                                if (wasCompleted) {
                                    "Marcado como pendiente."
                                } else {
                                    "Marcado como reproducido."
                                }
                            _progressChanged.tryEmit(episode.id)
                            // El servidor retira de la cola lo marcado como reproducido.
                            if (!wasCompleted) queue.load()
                        }
                    }
                    is ApiResult.Err -> _message.value = result.error.userMessage()
                }
            }
        }

        fun clearMessage() {
            _message.value = null
        }
    }

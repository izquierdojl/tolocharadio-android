package com.izquierdojl.tolocharadio.feature.podcasts.lists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadStatus
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastListSummary
import com.izquierdojl.tolocharadio.data.repo.EpisodeFavoritesRepo
import com.izquierdojl.tolocharadio.data.repo.PodcastListsRepo
import com.izquierdojl.tolocharadio.data.repo.SystemRepo
import com.izquierdojl.tolocharadio.domain.podcasts.ListValidation
import com.izquierdojl.tolocharadio.domain.podcasts.ObserveDownloadLibraryUseCase
import com.izquierdojl.tolocharadio.domain.podcasts.ValidatePodcastListUseCase
import com.izquierdojl.tolocharadio.domain.podcasts.toListMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Listas fijas: siempre primero y sin edición ni borrado (FR-006). */
enum class FixedList(val title: String, val editable: Boolean = false) {
    FAVORITES("Favoritos"),
    DOWNLOADS("Descargas"),
}

enum class PodcastListsStatus { LOADING, READY, ERROR }

/**
 * Estado del índice «Listas». Con [offline] la información viene de la
 * caché y es de solo lectura; con `ERROR` las filas fijas siguen disponibles.
 */
data class PodcastListsUi(
    val status: PodcastListsStatus = PodcastListsStatus.LOADING,
    val fixed: List<FixedList> = FixedList.entries.toList(),
    val favoritesCount: Int = 0,
    val downloadsCount: Int = 0,
    val downloadsBytes: Long = 0,
    val lists: List<PodcastListSummary> = emptyList(),
    val offline: Boolean = false,
    val error: String? = null,
    /** Servidor >= 0.49.0 con listas inteligentes anunciadas (spec 0067). */
    val smartLists: Boolean = false,
)

/** Índice de listas: Favoritos, Descargas y las personalizadas del servidor. */
@HiltViewModel
class PodcastListsViewModel
    @Inject
    constructor(
        private val repo: PodcastListsRepo,
        private val favorites: EpisodeFavoritesRepo,
        library: ObserveDownloadLibraryUseCase,
        private val validate: ValidatePodcastListUseCase,
        private val system: SystemRepo,
    ) : ViewModel() {
        private val loadError = MutableStateFlow<String?>(null)
        private val smartLists = MutableStateFlow(false)

        private val _message = MutableStateFlow<String?>(null)
        val message: StateFlow<String?> = _message.asStateFlow()

        val ui: StateFlow<PodcastListsUi> =
            combine(repo.state, favorites.favoriteIds, library(), loadError, smartLists) {
                    lists, favoriteIds, downloads, error, smart ->
                val ready = lists.loaded
                PodcastListsUi(
                    status =
                        when {
                            ready -> PodcastListsStatus.READY
                            error != null -> PodcastListsStatus.ERROR
                            else -> PodcastListsStatus.LOADING
                        },
                    favoritesCount = favoriteIds.size,
                    downloadsCount = downloads.items.count { it.record.status == DownloadStatus.COMPLETE },
                    downloadsBytes = downloads.totalBytes,
                    lists = lists.lists,
                    offline = lists.stale,
                    error = if (ready) null else error,
                    smartLists = smart,
                )
            }.stateIn(viewModelScope, SharingStarted.Eagerly, PodcastListsUi())

        init {
            retry()
            viewModelScope.launch {
                val capabilities = system.podcastCapabilities()
                if (capabilities is ApiResult.Ok) smartLists.value = capabilities.value.smartLists
            }
        }

        /** Vuelve a pedir el índice al servidor. */
        fun retry() {
            viewModelScope.launch {
                loadError.value = null
                viewModelScope.launch { favorites.list() }
                when (val r = repo.load()) {
                    is ApiResult.Ok -> Unit
                    is ApiResult.Err -> loadError.value = r.error.toListMessage()
                }
            }
        }

        /** Crea una lista; devuelve los errores por campo si no se puede. */
        suspend fun create(
            name: String,
            description: String?,
        ): ListFormResult =
            when (val v = validate(name, description)) {
                is ListValidation.Invalid -> ListFormResult.Invalid(v.nameError, v.descriptionError)
                is ListValidation.Valid ->
                    when (val r = repo.create(v.name, v.description)) {
                        is ApiResult.Ok -> ListFormResult.Done
                        is ApiResult.Err -> r.error.toFormResult(validate)
                    }
            }

        /** Edita una lista personalizada; devuelve los errores por campo si no se puede. */
        suspend fun edit(
            id: Long,
            name: String,
            description: String?,
        ): ListFormResult =
            when (val v = validate(name, description)) {
                is ListValidation.Invalid -> ListFormResult.Invalid(v.nameError, v.descriptionError)
                is ListValidation.Valid ->
                    when (val r = repo.update(id, v.name, v.description)) {
                        is ApiResult.Ok -> ListFormResult.Done
                        is ApiResult.Err -> r.error.toFormResult(validate)
                    }
            }

        fun delete(id: Long) {
            viewModelScope.launch {
                when (val r = repo.delete(id)) {
                    is ApiResult.Ok -> Unit
                    is ApiResult.Err -> _message.value = r.error.toListMessage()
                }
            }
        }

        fun clearMessage() {
            _message.value = null
        }
    }

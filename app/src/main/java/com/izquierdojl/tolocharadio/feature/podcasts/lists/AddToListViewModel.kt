package com.izquierdojl.tolocharadio.feature.podcasts.lists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastListSummary
import com.izquierdojl.tolocharadio.data.repo.PodcastListsRepo
import com.izquierdojl.tolocharadio.domain.podcasts.ListValidation
import com.izquierdojl.tolocharadio.domain.podcasts.ToggleEpisodeInListUseCase
import com.izquierdojl.tolocharadio.domain.podcasts.ToggleOutcome
import com.izquierdojl.tolocharadio.domain.podcasts.ValidatePodcastListUseCase
import com.izquierdojl.tolocharadio.domain.podcasts.toListMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val OFFLINE_ACTION = "Sin conexión: no se pueden modificar las listas."

enum class AddToListStatus { CLOSED, LOADING, READY, ERROR }

/** Fila de la hoja: una lista y si contiene el episodio. */
data class AddToListRow(
    val list: PodcastListSummary,
    val contains: Boolean,
)

/** Estado de la hoja «Añadir a lista»; con [offline] solo se puede consultar. */
data class AddToListUi(
    val episode: PodcastEpisode? = null,
    val status: AddToListStatus = AddToListStatus.CLOSED,
    val rows: List<AddToListRow> = emptyList(),
    val offline: Boolean = false,
    val error: String? = null,
)

/**
 * «Añadir a lista» (spec 0065, US3). A ámbito de actividad, como
 * `EpisodeActionsViewModel`: cualquier fila, ficha o reproductor pide abrir
 * la hoja con [open] y un único anfitrión la dibuja.
 */
@HiltViewModel
class AddToListViewModel
    @Inject
    constructor(
        private val repo: PodcastListsRepo,
        private val toggleInList: ToggleEpisodeInListUseCase,
        private val validate: ValidatePodcastListUseCase,
    ) : ViewModel() {
        private val _ui = MutableStateFlow(AddToListUi())
        val ui: StateFlow<AddToListUi> = _ui.asStateFlow()

        private val _message = MutableStateFlow<String?>(null)
        val message: StateFlow<String?> = _message.asStateFlow()

        /** Abre la hoja para [episode] y carga las listas con su pertenencia. */
        fun open(episode: PodcastEpisode) {
            _ui.value = AddToListUi(episode = episode, status = AddToListStatus.LOADING)
            load(episode)
        }

        fun retry() {
            _ui.value.episode?.let(::open)
        }

        fun close() {
            _ui.value = AddToListUi()
        }

        /** Alterna el episodio en la lista [listId] sin cerrar la hoja. */
        fun toggle(listId: Long) {
            val state = _ui.value
            val episode = state.episode ?: return
            val row = state.rows.firstOrNull { it.list.id == listId } ?: return
            if (state.offline) {
                _message.value = OFFLINE_ACTION
                return
            }
            viewModelScope.launch {
                when (val r = toggleInList(listId, episode.id, row.contains)) {
                    is ToggleOutcome.Changed -> replaceRow(listId, r.contains, r.list.episodeCount, r.list.revision)
                    is ToggleOutcome.Failed -> _message.value = r.message
                }
            }
        }

        /** Crea una lista y añade el episodio; devuelve los errores por campo si no se puede. */
        suspend fun create(
            name: String,
            description: String?,
        ): ListFormResult {
            val episode = _ui.value.episode
            if (_ui.value.offline) return ListFormResult.Invalid(message = OFFLINE_ACTION)
            return when (val v = validate(name, description)) {
                is ListValidation.Invalid -> ListFormResult.Invalid(v.nameError, v.descriptionError)
                is ListValidation.Valid ->
                    when (val r = repo.create(v.name, v.description)) {
                        is ApiResult.Ok -> {
                            addCreated(r.value.toSummary(), episode)
                            ListFormResult.Done
                        }
                        is ApiResult.Err -> r.error.toFormResult(validate)
                    }
            }
        }

        fun clearMessage() {
            _message.value = null
        }

        private fun load(episode: PodcastEpisode) {
            viewModelScope.launch {
                when (val r = repo.listsFor(episode.id)) {
                    is ApiResult.Ok ->
                        _ui.update {
                            it.copy(
                                status = AddToListStatus.READY,
                                // Defensa extra: el repo ya filtra, pero la hoja
                                // nunca enumera listas inteligentes (FR-008).
                                rows =
                                    r.value.lists
                                        .filterNot { it.isSmart }
                                        .map { list -> AddToListRow(list, list.containsEpisode == true) },
                                offline = r.value.stale,
                            )
                        }
                    is ApiResult.Err ->
                        _ui.update { it.copy(status = AddToListStatus.ERROR, error = r.error.toListMessage()) }
                }
            }
        }

        private suspend fun addCreated(
            created: PodcastListSummary,
            episode: PodcastEpisode?,
        ) {
            val contains =
                episode != null &&
                    when (val r = toggleInList(created.id, episode.id, contains = false)) {
                        is ToggleOutcome.Changed -> true
                        is ToggleOutcome.Failed -> {
                            _message.value = r.message
                            false
                        }
                    }
            _ui.update { state ->
                val row = AddToListRow(created.copy(episodeCount = if (contains) 1 else 0), contains)
                state.copy(rows = (state.rows + row).sortedBy { it.list.name.lowercase() })
            }
        }

        private fun replaceRow(
            listId: Long,
            contains: Boolean,
            count: Int,
            revision: Int,
        ) {
            _ui.update { state ->
                state.copy(
                    rows =
                        state.rows.map {
                            if (it.list.id == listId) {
                                AddToListRow(it.list.copy(episodeCount = count, revision = revision), contains)
                            } else {
                                it
                            }
                        },
                )
            }
        }
    }

package com.izquierdojl.tolocharadio.feature.podcasts.lists

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastList
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.data.repo.PodcastListsRepo
import com.izquierdojl.tolocharadio.data.repo.PodcastSubscriptionsRepo
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodeSessionCoordinator
import com.izquierdojl.tolocharadio.domain.podcasts.ListValidation
import com.izquierdojl.tolocharadio.domain.podcasts.ReorderOutcome
import com.izquierdojl.tolocharadio.domain.podcasts.ReorderPodcastListUseCase
import com.izquierdojl.tolocharadio.domain.podcasts.ValidatePodcastListUseCase
import com.izquierdojl.tolocharadio.domain.podcasts.toListMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class PodcastListDetailStatus { LOADING, READY, ERROR, GONE }

/** Estado del detalle; con [offline] los episodios son los guardados y de solo lectura. */
data class PodcastListDetailUi(
    val status: PodcastListDetailStatus = PodcastListDetailStatus.LOADING,
    val list: PodcastList? = null,
    val items: List<PodcastEpisode> = emptyList(),
    val offline: Boolean = false,
    val error: String? = null,
    /** Lista inteligente (spec 0067): detalle en solo lectura, sin quitar ni reordenar. */
    val smart: Boolean = false,
)

/** Resultado de enviar el formulario de crear o editar una lista. */
sealed interface ListFormResult {
    data object Done : ListFormResult

    /** Errores por campo, o un [message] general si no son del formulario. */
    data class Invalid(
        val nameError: String? = null,
        val descriptionError: String? = null,
        val message: String? = null,
    ) : ListFormResult
}

/** Convierte el error de una mutación de lista en errores del formulario. */
internal fun DomainError.toFormResult(validate: ValidatePodcastListUseCase): ListFormResult.Invalid {
    val code =
        when (this) {
            is DomainError.Conflict -> code
            is DomainError.Rejected -> code
            else -> null
        }
    val nameError = code?.let(validate::nameErrorFor)
    return ListFormResult.Invalid(nameError = nameError, message = if (nameError == null) toListMessage() else null)
}

/** Detalle de una lista: reproducir, quitar, reordenar, editar y eliminar. */
@HiltViewModel
@Suppress("TooManyFunctions", "LongParameterList")
class PodcastListDetailViewModel
    @Inject
    constructor(
        savedState: SavedStateHandle,
        private val repo: PodcastListsRepo,
        private val subscriptions: PodcastSubscriptionsRepo,
        private val player: EpisodeSessionCoordinator,
        private val reorder: ReorderPodcastListUseCase,
        private val validate: ValidatePodcastListUseCase,
    ) : ViewModel() {
        private val listId: Long = savedState.get<Long>("listId") ?: 0L

        private val _ui = MutableStateFlow(PodcastListDetailUi())
        val ui: StateFlow<PodcastListDetailUi> = _ui.asStateFlow()

        private val _message = MutableStateFlow<String?>(null)
        val message: StateFlow<String?> = _message.asStateFlow()

        /** Orden de arrastre aún sin guardar y el orden confirmado al que volver. */
        private var pendingOrder: List<Long>? = null
        private var confirmedOrder: List<Long> = emptyList()

        init {
            load()
        }

        fun load() {
            viewModelScope.launch {
                _ui.update { it.copy(status = PodcastListDetailStatus.LOADING, error = null) }
                when (val r = repo.detail(listId)) {
                    is ApiResult.Ok -> show(r.value.list, r.value.stale)
                    is ApiResult.Err -> {
                        val gone = r.error is DomainError.NotFound
                        _ui.update {
                            it.copy(
                                status = if (gone) PodcastListDetailStatus.GONE else PodcastListDetailStatus.ERROR,
                                error = r.error.toListMessage(),
                            )
                        }
                    }
                }
            }
        }

        /**
         * Recarga silenciosa tras cambiar el progreso de un episodio: mantiene
         * la lista visible mientras llega la respuesta y no pasa por Loading.
         */
        fun refreshSilently() {
            viewModelScope.launch {
                when (val r = repo.detail(listId)) {
                    is ApiResult.Ok -> show(r.value.list, r.value.stale)
                    is ApiResult.Err -> Unit
                }
            }
        }

        /** Quita [episodeId] de la lista; no afecta a favoritos, descargas ni cola (FR-013). En smart es no-op. */
        fun remove(episodeId: Long) {
            if (_ui.value.smart) return
            viewModelScope.launch {
                when (val r = repo.removeItem(listId, episodeId)) {
                    is ApiResult.Ok -> show(r.value, offline = false)
                    is ApiResult.Err -> _message.value = r.error.toListMessage()
                }
            }
        }

        /** Sustituye la cola por la lista y empieza por el episodio actual (clarificación 4). */
        fun play() {
            viewModelScope.launch {
                when (val r = repo.play(listId)) {
                    is ApiResult.Ok -> r.value.current?.let { player.play(it, podcastFor(it)) }
                    is ApiResult.Err -> _message.value = r.error.toListMessage()
                }
            }
        }

        /** Mueve un episodio en la vista (arrastre); se guarda con [commitOrder]. En smart es no-op. */
        fun move(
            from: Int,
            to: Int,
        ) {
            if (_ui.value.smart) return
            val base = pendingOrder ?: _ui.value.items.map { it.id }
            val next = reorder.move(base, from, to)
            if (next == base) return
            if (pendingOrder == null) confirmedOrder = base
            pendingOrder = next
            val byId = _ui.value.items.associateBy { it.id }
            _ui.update { it.copy(items = next.mapNotNull(byId::get)) }
        }

        /** Guarda el orden arrastrado con la revisión conocida. En smart es no-op. */
        fun commitOrder() {
            if (_ui.value.smart) return
            val order = pendingOrder ?: return
            val previous = confirmedOrder
            val revision = _ui.value.list?.revision ?: return
            pendingOrder = null
            viewModelScope.launch {
                when (val outcome = reorder.save(listId, revision, previous, order)) {
                    is ReorderOutcome.Saved -> show(outcome.list, offline = false)
                    is ReorderOutcome.Reloaded -> {
                        show(outcome.list, offline = false)
                        _message.value = outcome.message
                    }
                    is ReorderOutcome.Restored -> {
                        val byId = _ui.value.items.associateBy { it.id }
                        _ui.update { it.copy(items = outcome.order.mapNotNull(byId::get)) }
                        _message.value = outcome.message
                    }
                }
            }
        }

        /**
         * Edita nombre y descripción de una lista manual; devuelve los errores por
         * campo si no se puede. En smart no aplica: solo se editan las reglas
         * desde el editor inteligente (spec 0067).
         */
        suspend fun edit(
            name: String,
            description: String?,
        ): ListFormResult =
            if (_ui.value.smart) {
                ListFormResult.Invalid(message = SMART_EDIT_MESSAGE)
            } else {
                when (val v = validate(name, description)) {
                    is ListValidation.Invalid -> ListFormResult.Invalid(v.nameError, v.descriptionError)
                    is ListValidation.Valid ->
                        when (val r = repo.update(listId, v.name, v.description)) {
                            is ApiResult.Ok -> {
                                val (newName, newDescription) = r.value.name to r.value.description
                                _ui.update {
                                    it.copy(list = it.list?.copy(name = newName, description = newDescription))
                                }
                                ListFormResult.Done
                            }
                            is ApiResult.Err -> r.error.toFormResult(validate)
                        }
                }
            }

        fun delete() {
            viewModelScope.launch {
                when (val r = repo.delete(listId)) {
                    is ApiResult.Ok -> _ui.update { it.copy(status = PodcastListDetailStatus.GONE) }
                    is ApiResult.Err -> _message.value = r.error.toListMessage()
                }
            }
        }

        fun clearMessage() {
            _message.value = null
        }

        /** Programa del episodio para la reproducción (carátula/artista). */
        fun podcastFor(episode: PodcastEpisode): PodcastSummary? =
            subscriptions.subscriptions.value.firstOrNull { it.id == episode.podcastId }

        private fun show(
            list: PodcastList,
            offline: Boolean,
        ) {
            pendingOrder = null
            _ui.value =
                PodcastListDetailUi(
                    status = PodcastListDetailStatus.READY,
                    list = list,
                    items = list.items,
                    offline = offline,
                    smart = list.isSmart,
                )
        }

        private companion object {
            const val SMART_EDIT_MESSAGE =
                "Es una lista inteligente: aquí solo se cambian las reglas"
        }
    }

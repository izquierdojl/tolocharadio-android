package com.izquierdojl.tolocharadio.feature.podcasts.lists

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastListPreview
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.data.remote.dto.SmartListRules
import com.izquierdojl.tolocharadio.data.repo.PodcastListsRepo
import com.izquierdojl.tolocharadio.data.repo.PodcastSubscriptionsRepo
import com.izquierdojl.tolocharadio.domain.podcasts.ListValidation
import com.izquierdojl.tolocharadio.domain.podcasts.SmartListRulesValidation
import com.izquierdojl.tolocharadio.domain.podcasts.ValidatePodcastListUseCase
import com.izquierdojl.tolocharadio.domain.podcasts.filterSubscriptionsByTitle
import com.izquierdojl.tolocharadio.domain.podcasts.toListMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Plantilla inicial del constructor inteligente (spec 0067, FR-003). */
enum class SmartTemplate { NOVEDADES, SIN_ESCUCHAR }

/** Estado de la vista previa: guarda las reglas con las que se pidió (frescura). */
sealed interface SmartPreviewState {
    data object Idle : SmartPreviewState

    data object Loading : SmartPreviewState

    data class Ready(
        val rules: SmartListRules,
        val preview: PodcastListPreview,
    ) : SmartPreviewState

    data class Failed(
        val rules: SmartListRules,
        val message: String,
    ) : SmartPreviewState
}

/** Máximo de resultados visibles en el desplegable del buscador (FR-004). */
const val SMART_SUGGESTIONS_MAX = 8

/** Episodios mostrados en la vista previa antes de guardar (clarificación FR-005). */
const val SMART_PREVIEW_SHOWN = 10

/**
 * Estado del editor de listas inteligentes. [canSave] exige validación espejo sin
 * errores, nombre válido y una vista previa OK y fresca de las reglas actuales:
 * ni en debounce ni en vuelo se puede guardar (clarificación FR-005).
 */
data class SmartListEditorUi(
    val name: String = "",
    val description: String = "",
    val nameError: String? = null,
    val descriptionError: String? = null,
    val formError: String? = null,
    val editMode: Boolean = false,
    val loadedExisting: Boolean = false,
    val template: SmartTemplate? = null,
    val rules: SmartListRules = SmartListRules(),
    val categoriesText: String = "",
    val searchQuery: String = "",
    val subscriptions: List<PodcastSummary> = emptyList(),
    val suggestions: List<PodcastSummary> = emptyList(),
    val suggestionsMoreCount: Int = 0,
    val hasUnsubscribedSelection: Boolean = false,
    val validationError: String? = null,
    val preview: SmartPreviewState = SmartPreviewState.Idle,
    val saving: Boolean = false,
    val done: Boolean = false,
    /** Nombre/descripción válidos según la validación de listas (sin mostrar error aún). */
    val nameValid: Boolean = false,
) {
    /** `true` solo con preview OK y fresca de las reglas actuales, sin errores. */
    val canSave: Boolean
        get() =
            !saving &&
                !done &&
                validationError == null &&
                nameValid &&
                (preview as? SmartPreviewState.Ready)?.rules == rules
}

/**
 * Constructor/editor de listas inteligentes (spec 0067, US1/US3). Mantiene el
 * borrador de reglas en un flujo con debounce de 400 ms hacia
 * `POST /podcasts/lists/preview`; el servidor evalúa siempre y la app nunca
 * calcula el resultado en local. En edición solo se guardan las reglas.
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@Suppress("TooManyFunctions")
@HiltViewModel
class SmartListEditorViewModel
    @Inject
    constructor(
        savedState: SavedStateHandle,
        private val repo: PodcastListsRepo,
        private val subscriptions: PodcastSubscriptionsRepo,
        private val validateList: ValidatePodcastListUseCase,
    ) : ViewModel() {
        private val listId: Long = savedState.get<Long>("listId") ?: 0L

        private val _ui = MutableStateFlow(SmartListEditorUi(editMode = listId != 0L))
        val ui: StateFlow<SmartListEditorUi> = _ui.asStateFlow()

        private val draft = MutableStateFlow(SmartListRules())

        init {
            viewModelScope.launch { subscriptions.list() }
            viewModelScope.launch {
                subscriptions.subscriptions.collect { subs ->
                    _ui.update { it.copy(subscriptions = subs).withDerived() }
                }
            }
            if (listId != 0L) {
                viewModelScope.launch {
                    when (val r = repo.detail(listId)) {
                        is ApiResult.Ok -> {
                            val list = r.value.list
                            val rules = list.rules ?: SmartListRules()
                            _ui.update {
                                it.copy(
                                    name = list.name,
                                    description = list.description.orEmpty(),
                                    rules = rules,
                                    categoriesText = rules.categories.joinToString(", "),
                                    loadedExisting = true,
                                ).withDerived()
                            }
                            draft.value = rules
                        }
                        is ApiResult.Err ->
                            _ui.update { it.copy(formError = r.error.toListMessage()) }
                    }
                }
            }
            viewModelScope.launch {
                draft
                    .debounce(PREVIEW_DEBOUNCE_MS)
                    .distinctUntilChanged()
                    .flatMapLatest { rules ->
                        _ui.update { it.copy(preview = SmartPreviewState.Loading) }
                        flowOf(rules)
                    }.collect { rules ->
                        when (val r = repo.preview(rules)) {
                            is ApiResult.Ok ->
                                _ui.update {
                                    it.copy(preview = SmartPreviewState.Ready(rules, r.value)).withDerived()
                                }
                            is ApiResult.Err ->
                                _ui.update {
                                    it.copy(
                                        preview = SmartPreviewState.Failed(rules, r.error.toListMessage()),
                                    )
                                }
                        }
                    }
            }
        }

        fun setName(value: String) = publish { it.copy(name = value, nameError = null, formError = null) }

        fun setDescription(value: String) {
            publish { it.copy(description = value, descriptionError = null, formError = null) }
        }

        fun applyTemplate(template: SmartTemplate) {
            val rules =
                when (template) {
                    SmartTemplate.NOVEDADES -> SmartListRulesValidation.templateNovedades
                    SmartTemplate.SIN_ESCUCHAR -> SmartListRulesValidation.templateSinEscuchar
                }
            publish { it.copy(template = template, rules = rules) }
            draft.value = rules
        }

        fun setSubscribedOnly(value: Boolean) = updateRules { it.copy(subscribedOnly = value) }

        fun setSearchQuery(value: String) = publish { it.copy(searchQuery = value) }

        fun addPodcast(podcastId: Long) =
            updateRules { rules ->
                if (podcastId in rules.podcastIds) rules else rules.copy(podcastIds = rules.podcastIds + podcastId)
            }

        fun removePodcast(podcastId: Long) = updateRules { it.copy(podcastIds = it.podcastIds - podcastId) }

        fun setCategoriesText(value: String) {
            publish { it.copy(categoriesText = value) }
            updateRules { it.copy(categories = SmartListRulesValidation.parseCategories(value)) }
        }

        fun setTitleQuery(value: String) = updateRules { it.copy(q = value.trim().ifEmpty { null }) }

        fun setPublishedWithinDays(days: Int?) = updateRules { it.copy(publishedWithinDays = days) }

        fun setStatus(status: String) = updateRules { it.copy(status = status) }

        fun setFavoritesOnly(value: Boolean) = updateRules { it.copy(favoritesOnly = value) }

        fun setMinMinutes(minutes: Int?) {
            updateRules { it.copy(minDurationSec = SmartListRulesValidation.minutesToSeconds(minutes)) }
        }

        fun setMaxMinutes(minutes: Int?) {
            updateRules { it.copy(maxDurationSec = SmartListRulesValidation.minutesToSeconds(minutes)) }
        }

        fun setSeasonNumber(season: Int?) = updateRules { it.copy(seasonNumber = season) }

        fun setSort(sort: String) = updateRules { it.copy(sort = sort) }

        fun setLimit(limit: Int) = updateRules { it.copy(limit = limit) }

        /** Guarda la lista (crear) o solo las reglas (editar); no-op si no se puede. */
        fun save() {
            val state = _ui.value
            if (!state.canSave) return
            viewModelScope.launch {
                _ui.update { it.copy(saving = true, formError = null) }
                val result =
                    when (val v = validateList(state.name, state.description.ifBlank { null })) {
                        is ListValidation.Invalid -> {
                            _ui.update {
                                it.copy(
                                    saving = false,
                                    nameError = v.nameError,
                                    descriptionError = v.descriptionError,
                                )
                            }
                            return@launch
                        }
                        is ListValidation.Valid ->
                            if (state.editMode) {
                                repo.updateSmartRules(listId, state.rules)
                            } else {
                                repo.createSmart(v.name, v.description, state.rules)
                            }
                    }
                when (result) {
                    is ApiResult.Ok -> _ui.update { it.copy(saving = false, done = true) }
                    is ApiResult.Err -> {
                        val invalid = result.error.toFormResult(validateList)
                        _ui.update {
                            it.copy(saving = false, nameError = invalid.nameError, formError = invalid.message)
                        }
                    }
                }
            }
        }

        private fun updateRules(transform: (SmartListRules) -> SmartListRules) {
            val next = transform(_ui.value.rules)
            if (next == _ui.value.rules) return
            publish { it.copy(rules = next) }
            draft.value = next
        }

        private fun publish(transform: (SmartListEditorUi) -> SmartListEditorUi) {
            _ui.update { transform(it).withDerived() }
        }

        /** Recalcula validación, buscador, aviso de no suscritos y errores de nombre. */
        private fun SmartListEditorUi.withDerived(): SmartListEditorUi {
            val matches =
                filterSubscriptionsByTitle(subscriptions, searchQuery)
                    .filterNot { it.id in rules.podcastIds }
            val visible = matches.take(SMART_SUGGESTIONS_MAX)
            val nameCheck = validateList(name, description.ifBlank { null })
            return copy(
                suggestions = visible,
                suggestionsMoreCount = (matches.size - visible.size).coerceAtLeast(0),
                hasUnsubscribedSelection =
                    rules.podcastIds.any { id -> subscriptions.none { it.id == id } },
                validationError = SmartListRulesValidation.validate(rules),
                // El error por campo solo se muestra tras intentar guardar; aquí
                // solo se deriva si el formulario es válido para `canSave`.
                nameValid = editMode || nameCheck is ListValidation.Valid,
                nameError = if (editMode) null else nameError,
                descriptionError = if (editMode) null else descriptionError,
            )
        }

        private companion object {
            const val PREVIEW_DEBOUNCE_MS = 400L
        }
    }

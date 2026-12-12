package com.izquierdojl.tolocharadio.feature.podcasts.lists
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.izquierdojl.tolocharadio.core.ui.components.EpisodeRow
import com.izquierdojl.tolocharadio.core.ui.components.SectionHeader
import com.izquierdojl.tolocharadio.core.ui.components.TolochaTestTags
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaSpacing
import com.izquierdojl.tolocharadio.domain.podcasts.SmartListRulesValidation

private const val NAME_LIMIT = 100
private const val DESCRIPTION_LIMIT = 500

private val STATUS_OPTIONS =
    listOf(
        "all" to "Todos",
        "unplayed" to "Sin escuchar",
        "in_progress" to "En curso",
        "completed" to "Completados",
    )

private val SORT_OPTIONS =
    listOf(
        "recent" to "Más recientes",
        "oldest" to "Más antiguos",
        "title" to "Por título",
        "duration_desc" to "Más largos",
        "duration_asc" to "Más cortos",
    )

/** Acciones del editor inteligente, agrupadas para probar la pantalla sin Hilt. */
internal data class SmartListEditorActions(
    val onNameChange: (String) -> Unit = {},
    val onDescriptionChange: (String) -> Unit = {},
    val onTemplate: (SmartTemplate) -> Unit = {},
    val onSubscribedOnly: (Boolean) -> Unit = {},
    val onSearchQuery: (String) -> Unit = {},
    val onAddPodcast: (Long) -> Unit = {},
    val onRemovePodcast: (Long) -> Unit = {},
    val onCategoriesText: (String) -> Unit = {},
    val onTitleQuery: (String) -> Unit = {},
    val onDays: (Int?) -> Unit = {},
    val onStatus: (String) -> Unit = {},
    val onFavoritesOnly: (Boolean) -> Unit = {},
    val onMinMinutes: (Int?) -> Unit = {},
    val onMaxMinutes: (Int?) -> Unit = {},
    val onSeason: (Int?) -> Unit = {},
    val onSort: (String) -> Unit = {},
    val onLimit: (Int) -> Unit = {},
    val onSave: () -> Unit = {},
)

/**
 * Constructor y editor de listas inteligentes (spec 0067). En edición el nombre y la
 * descripción se muestran en solo lectura: el servidor solo admite cambiar las reglas.
 */
@Composable
fun SmartListEditorScreen(
    onBack: () -> Unit,
    viewModel: SmartListEditorViewModel = hiltViewModel(),
) {
    val ui by viewModel.ui.collectAsState()
    LaunchedEffect(ui.done) { if (ui.done) onBack() }
    SmartListEditorContent(
        ui = ui,
        onBack = onBack,
        actions =
            SmartListEditorActions(
                onNameChange = viewModel::setName,
                onDescriptionChange = viewModel::setDescription,
                onTemplate = viewModel::applyTemplate,
                onSubscribedOnly = viewModel::setSubscribedOnly,
                onSearchQuery = viewModel::setSearchQuery,
                onAddPodcast = viewModel::addPodcast,
                onRemovePodcast = viewModel::removePodcast,
                onCategoriesText = viewModel::setCategoriesText,
                onTitleQuery = viewModel::setTitleQuery,
                onDays = viewModel::setPublishedWithinDays,
                onStatus = viewModel::setStatus,
                onFavoritesOnly = viewModel::setFavoritesOnly,
                onMinMinutes = viewModel::setMinMinutes,
                onMaxMinutes = viewModel::setMaxMinutes,
                onSeason = viewModel::setSeasonNumber,
                onSort = viewModel::setSort,
                onLimit = viewModel::setLimit,
                onSave = viewModel::save,
            ),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Suppress("CyclomaticComplexMethod")
@Composable
internal fun SmartListEditorContent(
    ui: SmartListEditorUi,
    onBack: () -> Unit,
    actions: SmartListEditorActions,
) {
    val rules = ui.rules
    var limitText by remember(rules.limit) { mutableStateOf(rules.limit.toString()) }
    var searchFocused by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag(TolochaTestTags.SMART_EDITOR),
    ) {
        SectionHeader(
            title = if (ui.editMode) "Editar lista inteligente" else "Nueva lista inteligente",
            subtitle = "Se actualiza sola según tus reglas",
            actions = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                }
            },
        )
        Column(Modifier.padding(horizontal = TolochaSpacing.large)) {
            OutlinedTextField(
                value = ui.name,
                onValueChange = actions.onNameChange,
                label = { Text("Nombre") },
                singleLine = true,
                enabled = !ui.editMode,
                isError = ui.nameError != null,
                supportingText = { Text(ui.nameError ?: "${ui.name.length}/$NAME_LIMIT") },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .testTag(TolochaTestTags.SMART_EDITOR_NAME),
            )
            OutlinedTextField(
                value = ui.description,
                onValueChange = actions.onDescriptionChange,
                label = { Text("Descripción (opcional)") },
                enabled = !ui.editMode,
                minLines = 2,
                isError = ui.descriptionError != null,
                supportingText = {
                    Text(ui.descriptionError ?: "${ui.description.length}/$DESCRIPTION_LIMIT")
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Plantillas", style = MaterialTheme.typography.titleSmall)
            FlowRow {
                FilterChip(
                    selected = ui.template == SmartTemplate.NOVEDADES,
                    onClick = { actions.onTemplate(SmartTemplate.NOVEDADES) },
                    label = { Text("Novedades de la semana") },
                    modifier = Modifier.testTag(TolochaTestTags.SMART_TEMPLATE_NOVEDADES),
                )
                Spacer(Modifier.padding(horizontal = TolochaSpacing.micro))
                FilterChip(
                    selected = ui.template == SmartTemplate.SIN_ESCUCHAR,
                    onClick = { actions.onTemplate(SmartTemplate.SIN_ESCUCHAR) },
                    label = { Text("Sin escuchar") },
                    modifier = Modifier.testTag(TolochaTestTags.SMART_TEMPLATE_SIN_ESCUCHAR),
                )
            }
            Spacer(Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = rules.subscribedOnly, onCheckedChange = actions.onSubscribedOnly)
                Spacer(Modifier.padding(horizontal = TolochaSpacing.small))
                Text("Solo mis suscripciones")
            }
            Text(
                "Si eliges podcasts concretos, se incluyen aunque no estén suscritos.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))

            // Resultados en línea bajo el campo: sin espacio fijo (solo se
            // muestran con el foco en el buscador) y empujan el resto hacia
            // abajo; al elegir se limpia la búsqueda y se puede seguir añadiendo.
            OutlinedTextField(
                value = ui.searchQuery,
                onValueChange = actions.onSearchQuery,
                label = { Text("Buscar en tus suscripciones") },
                singleLine = true,
                trailingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null)
                },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .onFocusChanged { searchFocused = it.isFocused }
                        .testTag(TolochaTestTags.SMART_EDITOR_SEARCH),
            )
            if (searchFocused && (ui.suggestions.isNotEmpty() || ui.suggestionsMoreCount > 0)) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = TolochaSpacing.micro),
                ) {
                    ui.suggestions.forEach { podcast ->
                        ListItem(
                            headlineContent = { Text(podcast.title, maxLines = 1) },
                            modifier =
                                Modifier.clickable {
                                    actions.onAddPodcast(podcast.id)
                                    actions.onSearchQuery("")
                                },
                        )
                    }
                    if (ui.suggestionsMoreCount > 0) {
                        Text(
                            "y ${ui.suggestionsMoreCount} más",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier =
                                Modifier.padding(
                                    horizontal = TolochaSpacing.large,
                                    vertical = TolochaSpacing.small,
                                ),
                        )
                    }
                }
            }
            if (rules.podcastIds.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                FlowRow {
                    rules.podcastIds.forEach { podcastId ->
                        val title =
                            ui.subscriptions.firstOrNull { it.id == podcastId }?.title ?: "Podcast $podcastId"
                        AssistChip(
                            onClick = { actions.onRemovePodcast(podcastId) },
                            label = { Text(title, maxLines = 1) },
                            trailingIcon = {
                                Icon(Icons.Filled.Close, contentDescription = "Quitar $title")
                            },
                        )
                        Spacer(Modifier.padding(horizontal = TolochaSpacing.micro))
                    }
                }
            }
            if (ui.hasUnsubscribedSelection) {
                Text(
                    "Estos podcasts se incluyen aunque no estén suscritos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = ui.categoriesText,
                onValueChange = actions.onCategoriesText,
                label = { Text("Categorías (separadas por comas)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = rules.q.orEmpty(),
                onValueChange = actions.onTitleQuery,
                label = { Text("Texto en el título") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            SmartNumberField(
                label = "Publicados en los últimos días",
                value = rules.publishedWithinDays,
                onValue = actions.onDays,
            )
            Text("Estado", style = MaterialTheme.typography.titleSmall)
            FlowRow {
                STATUS_OPTIONS.forEach { (value, label) ->
                    FilterChip(
                        selected = rules.status == value,
                        onClick = { actions.onStatus(value) },
                        label = { Text(label) },
                    )
                    Spacer(Modifier.padding(horizontal = TolochaSpacing.micro))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = rules.favoritesOnly, onCheckedChange = actions.onFavoritesOnly)
                Spacer(Modifier.padding(horizontal = TolochaSpacing.small))
                Text("Solo favoritos")
            }
            SmartNumberField(
                "Duración mínima (minutos)",
                SmartListRulesValidation.secondsToMinutes(rules.minDurationSec),
                actions.onMinMinutes,
            )
            SmartNumberField(
                "Duración máxima (minutos)",
                SmartListRulesValidation.secondsToMinutes(rules.maxDurationSec),
                actions.onMaxMinutes,
            )
            SmartNumberField("Temporada", rules.seasonNumber, actions.onSeason)
            Text("Orden", style = MaterialTheme.typography.titleSmall)
            FlowRow {
                SORT_OPTIONS.forEach { (value, label) ->
                    FilterChip(
                        selected = rules.sort == value,
                        onClick = { actions.onSort(value) },
                        label = { Text(label) },
                    )
                    Spacer(Modifier.padding(horizontal = TolochaSpacing.micro))
                }
            }
            OutlinedTextField(
                value = limitText,
                onValueChange = { text ->
                    limitText = text.filter(Char::isDigit)
                    limitText.toIntOrNull()?.let(actions.onLimit)
                },
                label = { Text("Máximo de episodios (1–200)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )

            ui.validationError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            ui.formError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(12.dp))

            Text("Vista previa", style = MaterialTheme.typography.titleMedium)
            Column(Modifier.testTag(TolochaTestTags.SMART_EDITOR_PREVIEW)) {
                when (val preview = ui.preview) {
                    SmartPreviewState.Idle, SmartPreviewState.Loading ->
                        CircularProgressIndicator(Modifier.padding(TolochaSpacing.large))
                    is SmartPreviewState.Failed ->
                        Text(preview.message, color = MaterialTheme.colorScheme.error)
                    is SmartPreviewState.Ready -> {
                        Text(
                            if (preview.preview.totalCount == 1) {
                                "1 episodio cumpliría las reglas"
                            } else {
                                "${preview.preview.totalCount} episodios cumplirían las reglas"
                            },
                        )
                        preview.preview.items.take(SMART_PREVIEW_SHOWN).forEach { episode ->
                            EpisodeRow(
                                episode = episode,
                                podcast = ui.subscriptions.firstOrNull { it.id == episode.podcastId },
                                isPlaying = false,
                                onPlayPause = {},
                                onOpenDetail = {},
                                onToggleFavorite = {},
                                onAddToList = null,
                            )
                        }
                        if (preview.preview.totalCount > SMART_PREVIEW_SHOWN) {
                            Text(
                                "+${preview.preview.totalCount - SMART_PREVIEW_SHOWN} más",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = actions.onSave,
                enabled = ui.canSave,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .testTag(TolochaTestTags.SMART_EDITOR_SAVE),
            ) {
                Text(if (ui.editMode) "Guardar cambios" else "Crear lista inteligente")
            }
            TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Cancelar") }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Campo numérico de reglas: muestra [value] y avisa de cada cambio (`null` si vacío). */
@Composable
private fun SmartNumberField(
    label: String,
    value: Int?,
    onValue: (Int?) -> Unit,
) {
    var text by remember(value) { mutableStateOf(value?.toString().orEmpty()) }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            text = raw.filter(Char::isDigit)
            onValue(text.toIntOrNull())
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}

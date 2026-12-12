package com.izquierdojl.tolocharadio.feature.podcasts.lists
import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import com.izquierdojl.tolocharadio.core.ui.components.EmptyState
import com.izquierdojl.tolocharadio.core.ui.components.ErrorBanner
import com.izquierdojl.tolocharadio.core.ui.components.SectionHeader
import com.izquierdojl.tolocharadio.core.ui.components.TolochaTestTags
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaSpacing
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastListSummary
import com.izquierdojl.tolocharadio.domain.podcasts.PodcastActivityFormat
import com.izquierdojl.tolocharadio.domain.podcasts.SmartListRulesSummary

private const val OFFLINE_NOTICE = "Sin conexión. Puede estar desactualizado."
private const val OFFLINE_ACTION = "Sin conexión: no se pueden modificar las listas."

/** Acciones del índice, agrupadas para probar el contenido sin Hilt. */
internal data class PodcastListsActions(
    val onOpenFavorites: () -> Unit,
    val onOpenDownloads: () -> Unit,
    val onOpenList: (PodcastListSummary) -> Unit,
    val onRetry: () -> Unit,
    val onCreate: suspend (String, String) -> ListFormResult = { _, _ -> ListFormResult.Done },
    val onEdit: suspend (Long, String, String) -> ListFormResult = { _, _, _ -> ListFormResult.Done },
    val onDelete: (Long) -> Unit = {},
    val onOfflineAction: () -> Unit = {},
    /** Abre el editor de listas inteligentes (spec 0067); solo con capacidad smart. */
    val onCreateSmart: () -> Unit = {},
    /** Abre el editor smart de una lista existente (spec 0067). */
    val onEditSmart: (Long) -> Unit = {},
)

/** Índice «Listas»: Favoritos, Descargas y las listas personalizadas. */
@Composable
fun PodcastListsScreen(
    snackbar: SnackbarHostState,
    onOpenFavorites: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenList: (Long) -> Unit,
    onCreateSmartList: () -> Unit = {},
    onEditSmartList: (Long) -> Unit = {},
    viewModel: PodcastListsViewModel = hiltViewModel(),
) {
    val ui by viewModel.ui.collectAsState()
    val message by viewModel.message.collectAsState()
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }
    LaunchedEffect(Unit) { viewModel.retry() }
    PodcastListsContent(
        ui = ui,
        actions =
            PodcastListsActions(
                onOpenFavorites = onOpenFavorites,
                onOpenDownloads = onOpenDownloads,
                onOpenList = { onOpenList(it.id) },
                onRetry = viewModel::retry,
                onCreate = { name, description -> viewModel.create(name, description) },
                onEdit = { id, name, description -> viewModel.edit(id, name, description) },
                onDelete = viewModel::delete,
                onCreateSmart = onCreateSmartList,
                onEditSmart = onEditSmartList,
            ),
    )
}

@Suppress("CyclomaticComplexMethod")
@Composable
internal fun PodcastListsContent(
    ui: PodcastListsUi,
    actions: PodcastListsActions,
) {
    val context = LocalContext.current
    var dialog by remember { mutableStateOf<ListDialog?>(null) }
    var offlineHint by remember { mutableStateOf(false) }
    var chooser by remember { mutableStateOf(false) }
    val onNewList: () -> Unit =
        {
            when {
                ui.offline -> offlineHint = true
                ui.smartLists -> chooser = true
                else -> dialog = ListDialog.Create
            }
        }
    Column(Modifier.fillMaxSize().testTag(TolochaTestTags.LISTS_INDEX)) {
        SectionHeader(
            title = "Listas",
            subtitle = "Tus favoritos, descargas y listas de episodios.",
            actions = {
                IconButton(
                    onClick = onNewList,
                    modifier = Modifier.testTag(TolochaTestTags.LISTS_NEW),
                ) { Icon(Icons.Filled.Add, contentDescription = "Nueva lista") }
            },
        )
        if (ui.offline) {
            Text(
                if (offlineHint) OFFLINE_ACTION else OFFLINE_NOTICE,
                modifier =
                    Modifier.padding(horizontal = TolochaSpacing.large)
                        .testTag(TolochaTestTags.LISTS_OFFLINE_NOTICE),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(ui.fixed, key = { "fixed-${it.name}" }) { fixed ->
                val (icon, summary, open) =
                    when (fixed) {
                        FixedList.FAVORITES ->
                            Triple(Icons.Filled.Favorite, episodes(ui.favoritesCount), actions.onOpenFavorites)
                        FixedList.DOWNLOADS -> {
                            val size = Formatter.formatFileSize(context, ui.downloadsBytes)
                            val text = "${episodes(ui.downloadsCount)} · $size"
                            Triple(Icons.Filled.Download, text, actions.onOpenDownloads)
                        }
                    }
                ListItem(
                    modifier =
                        Modifier
                            .clickable(onClick = open)
                            .testTag("${TolochaTestTags.LISTS_FIXED_ROW}-${fixed.name}"),
                    headlineContent = { Text(fixed.title) },
                    supportingContent = { Text(summary) },
                    leadingContent = { Icon(icon, contentDescription = null) },
                )
            }
            item { HorizontalDivider(Modifier.padding(vertical = TolochaSpacing.small)) }
            when (ui.status) {
                PodcastListsStatus.LOADING ->
                    item { CircularProgressIndicator(Modifier.padding(TolochaSpacing.xxl)) }
                PodcastListsStatus.ERROR ->
                    item { ErrorBanner(message = ui.error.orEmpty(), onRetry = actions.onRetry) }
                PodcastListsStatus.READY ->
                    if (ui.lists.isEmpty()) {
                        item {
                            EmptyState(
                                title = "Crea tu primera lista",
                                actionLabel = "Nueva lista".takeUnless { ui.offline },
                                onAction = onNewList.takeUnless { ui.offline },
                            )
                        }
                    } else {
                        items(ui.lists, key = { "list-${it.id}" }) { list ->
                            CustomListRow(
                                list = list,
                                onOpen = { actions.onOpenList(list) },
                                onEdit = {
                                    when {
                                        ui.offline -> offlineHint = true
                                        list.isSmart -> actions.onEditSmart(list.id)
                                        else -> dialog = ListDialog.Edit(list)
                                    }
                                },
                                onDelete = { if (ui.offline) offlineHint = true else dialog = ListDialog.Delete(list) },
                            )
                        }
                    }
            }
        }
    }
    ListDialogHost(dialog = dialog, actions = actions, onDismiss = { dialog = null })
    if (chooser) {
        AlertDialog(
            onDismissRequest = { chooser = false },
            title = { Text("Nueva lista") },
            text = { Text("¿Manual o inteligente? Las inteligentes se actualizan según tus reglas.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        chooser = false
                        actions.onCreateSmart()
                    },
                ) { Text("Lista inteligente") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        chooser = false
                        dialog = ListDialog.Create
                    },
                ) { Text("Lista manual") }
            },
        )
    }
}

/** Diálogo abierto sobre el índice. */
private sealed interface ListDialog {
    data object Create : ListDialog

    data class Edit(val list: PodcastListSummary) : ListDialog

    data class Delete(val list: PodcastListSummary) : ListDialog
}

@Composable
private fun ListDialogHost(
    dialog: ListDialog?,
    actions: PodcastListsActions,
    onDismiss: () -> Unit,
) {
    when (dialog) {
        ListDialog.Create ->
            ListEditDialog(
                title = "Nueva lista",
                confirmLabel = "Crear",
                onSubmit = actions.onCreate,
                onDismiss = onDismiss,
            )
        is ListDialog.Edit ->
            ListEditDialog(
                title = "Editar lista",
                confirmLabel = "Guardar",
                initialName = dialog.list.name,
                initialDescription = dialog.list.description.orEmpty(),
                onSubmit = { name, description -> actions.onEdit(dialog.list.id, name, description) },
                onDismiss = onDismiss,
            )
        is ListDialog.Delete ->
            ConfirmDeleteListDialog(
                name = dialog.list.name,
                onConfirm = {
                    actions.onDelete(dialog.list.id)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        null -> Unit
    }
}

@Composable
private fun CustomListRow(
    list: PodcastListSummary,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    ListItem(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpen)
                .testTag("${TolochaTestTags.LISTS_CUSTOM_ROW}-${list.id}"),
        headlineContent = {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(
                    list.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (list.isSmart) {
                    AssistChip(onClick = onOpen, label = { Text("Inteligente") })
                }
            }
        },
        supportingContent = {
            val summary =
                SmartListRulesSummary.of(list.rules).joinToString(" · ").takeIf { it.isNotEmpty() }
            Text(
                listOfNotNull(
                    list.description?.takeIf { it.isNotBlank() },
                    PodcastActivityFormat.episodeCountLabel(list.episodeCount),
                    summary,
                ).joinToString(" · "),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingContent = { Icon(Icons.Filled.VideoLibrary, contentDescription = null) },
        trailingContent = {
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Más acciones")
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Editar") },
                        onClick = {
                            menu = false
                            onEdit()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Eliminar") },
                        onClick = {
                            menu = false
                            onDelete()
                        },
                    )
                }
            }
        },
    )
}

/** Confirmación de eliminar una lista; los episodios no se borran. */
@Composable
internal fun ConfirmDeleteListDialog(
    name: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("¿Eliminar la lista?") },
        text = { Text("Se eliminará «$name». Los episodios no se borran de tu biblioteca.") },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

private fun episodes(count: Int) = PodcastActivityFormat.episodeCountLabel(count).orEmpty()

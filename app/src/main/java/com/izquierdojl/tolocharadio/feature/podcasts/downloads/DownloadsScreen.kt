package com.izquierdojl.tolocharadio.feature.podcasts.downloads
import android.text.format.Formatter
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.hilt.navigation.compose.hiltViewModel
import com.izquierdojl.tolocharadio.core.ui.components.EmptyState
import com.izquierdojl.tolocharadio.core.ui.components.SectionHeader
import com.izquierdojl.tolocharadio.core.ui.components.TolochaTestTags
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaSpacing
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadStatus
import com.izquierdojl.tolocharadio.data.repo.DownloadKey
import com.izquierdojl.tolocharadio.data.repo.key
import com.izquierdojl.tolocharadio.domain.podcasts.DownloadItem
import com.izquierdojl.tolocharadio.domain.podcasts.toEpisode
import com.izquierdojl.tolocharadio.domain.podcasts.toPodcast
import com.izquierdojl.tolocharadio.feature.podcasts.EpisodePlayerViewModel

private const val PERCENT = 100

/** Acciones de la pantalla, agrupadas para probar el contenido sin Hilt. */
internal data class DownloadsActions(
    val onPlay: (DownloadItem) -> Unit,
    val onRetry: (DownloadItem) -> Unit,
    val onDelete: (DownloadKey) -> Unit,
    val onToggleSelection: (DownloadKey) -> Unit,
    val onDeleteSelected: () -> Unit,
    val onDeleteAll: () -> Unit,
    val onClearSelection: () -> Unit,
    val onConfirmDelete: () -> Unit,
    val onCancelDelete: () -> Unit,
)

/** Episodios descargados, en curso y fallidos (spec 0064). */
@Composable
fun DownloadsScreen(
    snackbar: SnackbarHostState,
    viewModel: DownloadsViewModel = hiltViewModel(),
    player: EpisodePlayerViewModel = hiltViewModel(LocalActivity.current as ComponentActivity),
) {
    val ui by viewModel.ui.collectAsState()
    val confirm by viewModel.confirm.collectAsState()
    val message by viewModel.message.collectAsState()
    val playerUi by player.ui.collectAsState()

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }
    LaunchedEffect(playerUi.message) {
        playerUi.message?.let {
            snackbar.showSnackbar(it)
            player.clearMessage()
        }
    }

    DownloadsContent(
        state = ui,
        confirm = confirm,
        playingId = playerUi.episode?.id?.takeIf { playerUi.playing },
        actions =
            DownloadsActions(
                onPlay = { item ->
                    if (playerUi.episode?.id == item.record.episodeId) {
                        player.toggle()
                    } else {
                        player.play(item.toEpisode(), item.toPodcast())
                    }
                },
                onRetry = viewModel::retry,
                onDelete = { viewModel.requestDelete(setOf(it)) },
                onToggleSelection = viewModel::toggleSelection,
                onDeleteSelected = viewModel::requestDeleteSelected,
                onDeleteAll = viewModel::requestDeleteAll,
                onClearSelection = viewModel::clearSelection,
                onConfirmDelete = viewModel::confirmDelete,
                onCancelDelete = viewModel::cancelDelete,
            ),
    )
}

@Composable
internal fun DownloadsContent(
    state: DownloadsUiState,
    confirm: DeleteRequest?,
    playingId: Long?,
    actions: DownloadsActions,
) {
    val content = state as? DownloadsUiState.Content
    val selection = content?.selection.orEmpty()

    BackHandler(enabled = selection.isNotEmpty(), onBack = actions.onClearSelection)

    Column(Modifier.fillMaxSize()) {
        DownloadsHeader(content, actions)
        when (state) {
            DownloadsUiState.Loading -> CircularProgressIndicator(Modifier.padding(TolochaSpacing.xxl))
            DownloadsUiState.Empty ->
                EmptyState(title = "No tienes descargas. Usa «Descargar» en el menú de un episodio.")
            is DownloadsUiState.Content ->
                LazyColumn(Modifier.fillMaxSize().testTag(TolochaTestTags.DOWNLOADS_LIST)) {
                    items(
                        state.library.items,
                        key = { "${it.record.serverId}/${it.record.episodeId}" },
                    ) { item ->
                        DownloadRow(
                            item = item,
                            selecting = selection.isNotEmpty(),
                            selected = item.record.key in selection,
                            playing = item.onActiveServer && item.record.episodeId == playingId,
                            actions = actions,
                        )
                    }
                }
        }
    }

    confirm?.let { DeleteDialog(it, actions) }
}

@Composable
private fun DownloadsHeader(
    content: DownloadsUiState.Content?,
    actions: DownloadsActions,
) {
    val context = LocalContext.current
    val selected = content?.selection?.size ?: 0
    if (selected > 0) {
        SectionHeader(title = "$selected seleccionadas") {
            IconButton(onClick = actions.onClearSelection) {
                Icon(Icons.Filled.Close, contentDescription = "Cancelar selección")
            }
            IconButton(onClick = actions.onDeleteSelected) {
                Icon(Icons.Filled.Delete, contentDescription = "Eliminar seleccionadas")
            }
        }
        return
    }
    val subtitle =
        content?.library?.let {
            val count = if (it.items.size == 1) "1 descarga" else "${it.items.size} descargas"
            "$count · ${Formatter.formatShortFileSize(context, it.totalBytes)}"
        }
    SectionHeader(title = "Descargas", subtitle = subtitle) {
        if (content != null) {
            IconButton(onClick = actions.onDeleteAll) {
                Icon(Icons.Filled.DeleteSweep, contentDescription = "Eliminar todas")
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DownloadRow(
    item: DownloadItem,
    selecting: Boolean,
    selected: Boolean,
    playing: Boolean,
    actions: DownloadsActions,
) {
    val key = item.record.key
    ListItem(
        modifier =
            Modifier.combinedClickable(
                onClick = { if (selecting) actions.onToggleSelection(key) },
                onLongClick = { actions.onToggleSelection(key) },
            ),
        leadingContent =
            if (selecting) {
                { Checkbox(checked = selected, onCheckedChange = { actions.onToggleSelection(key) }) }
            } else {
                null
            },
        headlineContent = { Text(item.title) },
        supportingContent = { DownloadDetails(item) },
        trailingContent =
            if (selecting) {
                null
            } else {
                { RowActions(item, playing, actions) }
            },
    )
}

@Composable
private fun DownloadDetails(item: DownloadItem) {
    val context = LocalContext.current
    val fraction = item.progress?.fraction
    val status =
        when (item.record.status) {
            DownloadStatus.RUNNING ->
                fraction?.let { "Descargando ${(it * PERCENT).toInt()} %" } ?: "Descargando…"
            DownloadStatus.COMPLETE -> "Descargada"
            DownloadStatus.FAILED -> "Fallida"
        }
    val size =
        item.record.sizeBytes
            ?.takeIf { item.record.status == DownloadStatus.COMPLETE }
            ?.let { Formatter.formatShortFileSize(context, it) }
    Column {
        item.record.podcastTitle?.let { Text(it) }
        Text(listOfNotNull(size, status).joinToString(" · "))
        if (!item.onActiveServer) Text("Servidor: ${item.serverName}")
        if (item.record.status == DownloadStatus.RUNNING) {
            val modifier = Modifier.fillMaxWidth().padding(top = TolochaSpacing.micro)
            if (fraction == null) {
                LinearProgressIndicator(modifier)
            } else {
                LinearProgressIndicator(progress = { fraction }, modifier = modifier)
            }
        }
    }
}

@Composable
private fun RowActions(
    item: DownloadItem,
    playing: Boolean,
    actions: DownloadsActions,
) {
    Row {
        if (item.onActiveServer && item.record.status == DownloadStatus.COMPLETE) {
            IconButton(onClick = { actions.onPlay(item) }) {
                Icon(
                    if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = "${if (playing) "Pausar" else "Reproducir"} ${item.title}",
                )
            }
        }
        if (item.onActiveServer && item.record.status == DownloadStatus.FAILED) {
            IconButton(onClick = { actions.onRetry(item) }) {
                Icon(Icons.Filled.Refresh, contentDescription = "Reintentar ${item.title}")
            }
        }
        IconButton(onClick = { actions.onDelete(item.record.key) }) {
            Icon(Icons.Filled.Delete, contentDescription = "Eliminar ${item.title}")
        }
    }
}

@Composable
private fun DeleteDialog(
    request: DeleteRequest,
    actions: DownloadsActions,
) {
    val size = Formatter.formatShortFileSize(LocalContext.current, request.bytes)
    val summary =
        if (request.count == 1) {
            "Se eliminará 1 descarga ($size)."
        } else {
            "Se eliminarán ${request.count} descargas ($size)."
        }
    val warning = if (request.stopsPlayback) "\nSe detendrá la reproducción." else ""
    AlertDialog(
        onDismissRequest = actions.onCancelDelete,
        title = { Text("Eliminar descargas") },
        text = { Text(summary + warning) },
        confirmButton = { TextButton(onClick = actions.onConfirmDelete) { Text("Eliminar") } },
        dismissButton = { TextButton(onClick = actions.onCancelDelete) { Text("Cancelar") } },
    )
}

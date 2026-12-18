package com.izquierdojl.tolocharadio.feature.podcasts.lists
import androidx.activity.ComponentActivity
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.izquierdojl.tolocharadio.core.ui.components.EmptyState
import com.izquierdojl.tolocharadio.core.ui.components.EpisodeRow
import com.izquierdojl.tolocharadio.core.ui.components.PullToRefreshContent
import com.izquierdojl.tolocharadio.core.ui.components.SectionHeader
import com.izquierdojl.tolocharadio.core.ui.components.TolochaTestTags
import com.izquierdojl.tolocharadio.core.ui.components.downloadUiState
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaSpacing
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastList
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.data.repo.QueuePosition
import com.izquierdojl.tolocharadio.domain.podcasts.PodcastActivityFormat
import com.izquierdojl.tolocharadio.domain.podcasts.SmartListRulesSummary
import com.izquierdojl.tolocharadio.feature.podcasts.EpisodeActionsViewModel
import com.izquierdojl.tolocharadio.feature.podcasts.EpisodePlayerViewModel
import com.izquierdojl.tolocharadio.feature.podcasts.sheet.EpisodeSheet
import com.izquierdojl.tolocharadio.feature.podcasts.subscriptions.ReorderDragCallbacks
import com.izquierdojl.tolocharadio.feature.podcasts.subscriptions.reorderDragHandle
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Detalle de una lista personalizada: reproducir, ordenar, quitar, editar y eliminar. */
@Composable
@Suppress("LongMethod", "CyclomaticComplexMethod")
fun PodcastListDetailScreen(
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onEditSmartList: (Long) -> Unit = {},
    viewModel: PodcastListDetailViewModel = hiltViewModel(),
    player: EpisodePlayerViewModel = hiltViewModel(LocalContext.current as ComponentActivity),
    actions: EpisodeActionsViewModel = hiltViewModel(LocalContext.current as ComponentActivity),
) {
    val ui by viewModel.ui.collectAsState()
    val message by viewModel.message.collectAsState()
    val playerUi by player.ui.collectAsState()
    val downloads by actions.downloadRecords.collectAsState()
    val downloadProgress by actions.downloadProgress.collectAsState()
    val downloadsEnabled by actions.downloadsEnabled.collectAsState()
    var sheet by remember { mutableStateOf<Pair<PodcastEpisode, PodcastSummary?>?>(null) }
    var editing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }
    LaunchedEffect(Unit) {
        actions.progressChanged.collect { viewModel.refreshSilently() }
    }
    LaunchedEffect(ui.status) { if (ui.status == PodcastListDetailStatus.GONE) onBack() }
    var refreshing by remember { mutableStateOf(false) }
    LaunchedEffect(ui.status) { if (ui.status == PodcastListDetailStatus.READY) refreshing = false }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) viewModel.load()
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(Modifier.fillMaxSize().testTag(TolochaTestTags.LIST_DETAIL)) {
        val list = ui.list
        SectionHeader(
            title = list?.name ?: "Lista",
            subtitle =
                listOfNotNull(
                    list?.description?.takeIf { it.isNotBlank() },
                    PodcastActivityFormat.episodeCountLabel(ui.items.size).takeIf { list != null },
                    smartSummaryLine(list),
                ).joinToString(" · ").ifEmpty { null },
            actions = {
                if (list != null && !ui.offline) {
                    IconButton(
                        onClick = { if (ui.smart) onEditSmartList(list.id) else editing = true },
                    ) { Icon(Icons.Filled.Edit, contentDescription = "Editar") }
                    IconButton(onClick = { deleting = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Eliminar")
                    }
                }
            },
        )
        when (ui.status) {
            PodcastListDetailStatus.LOADING, PodcastListDetailStatus.GONE ->
                CircularProgressIndicator(Modifier.padding(TolochaSpacing.xxl))
            PodcastListDetailStatus.ERROR ->
                Column {
                    Text(
                        ui.error.orEmpty(),
                        modifier = Modifier.padding(TolochaSpacing.large),
                        color = MaterialTheme.colorScheme.error,
                    )
                    TextButton(onClick = viewModel::load) { Text("Reintentar") }
                }
            PodcastListDetailStatus.READY ->
                PullToRefreshContent(
                    refreshing = refreshing,
                    onRefresh = {
                        refreshing = true
                        viewModel.load()
                    },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Column(Modifier.fillMaxSize()) {
                        if (ui.offline) {
                            Text(
                                "Sin conexión. Puede estar desactualizado.",
                                modifier = Modifier.padding(horizontal = TolochaSpacing.large),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (ui.items.isEmpty()) {
                            ListDetailEmptyState(smart = ui.smart)
                        } else {
                            TextButton(
                                onClick = viewModel::play,
                                enabled = !ui.offline,
                                modifier = Modifier.padding(horizontal = TolochaSpacing.small),
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Text("Reproducir lista")
                            }
                            EpisodeList(
                                items = ui.items,
                                editable = !ui.offline && !ui.smart,
                                onMove = viewModel::move,
                                onCommit = viewModel::commitOrder,
                                rowContent = { episode, handle ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (handle != null) {
                                            Icon(
                                                Icons.Filled.DragHandle,
                                                contentDescription = "Arrastrar para ordenar",
                                                modifier = handle.padding(start = TolochaSpacing.small),
                                            )
                                        }
                                        EpisodeRow(
                                            episode = episode,
                                            podcast = viewModel.podcastFor(episode),
                                            isPlaying = playerUi.episode?.id == episode.id && playerUi.playing,
                                            isDownloaded = downloads[episode.id]?.localUri != null,
                                            downloadState =
                                                downloadUiState(downloads[episode.id], downloadProgress[episode.id]),
                                            onDownload = { actions.download(episode) }.takeIf { downloadsEnabled },
                                            onPlayPause = {
                                                if (playerUi.episode?.id == episode.id) {
                                                    player.toggle()
                                                } else {
                                                    player.play(episode, viewModel.podcastFor(episode))
                                                }
                                            },
                                            onOpenDetail = { sheet = episode to viewModel.podcastFor(episode) },
                                            onToggleFavorite = { actions.toggleFavorite(episode) },
                                            onTogglePlayed = { actions.togglePlayed(episode) },
                                            onQueueNext = { actions.addToQueue(episode.id, QueuePosition.NEXT) },
                                            onQueueEnd = { actions.addToQueue(episode.id, QueuePosition.END) },
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (!ui.offline && !ui.smart) {
                                            IconButton(onClick = { viewModel.remove(episode.id) }) {
                                                Icon(Icons.Filled.Close, contentDescription = "Quitar de la lista")
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
        }
    }

    if (editing && !ui.smart) {
        val list = ui.list
        ListEditDialog(
            title = "Editar lista",
            confirmLabel = "Guardar",
            initialName = list?.name.orEmpty(),
            initialDescription = list?.description.orEmpty(),
            onSubmit = { name, description -> viewModel.edit(name, description) },
            onDismiss = { editing = false },
        )
    }
    if (deleting) {
        ConfirmDeleteListDialog(
            name = ui.list?.name.orEmpty(),
            onConfirm = {
                deleting = false
                viewModel.delete()
            },
            onDismiss = { deleting = false },
        )
    }
    sheet?.let { (episode, podcast) ->
        EpisodeSheet(
            episode = episode,
            podcast = podcast,
            downloadsEnabled = downloadsEnabled,
            onClose = { sheet = null },
        )
    }
}

/** Lista de episodios con asa de arrastre cuando se puede editar. */
@Composable
@Suppress("LongParameterList")
private fun EpisodeList(
    items: List<PodcastEpisode>,
    editable: Boolean,
    onMove: (Int, Int) -> Unit,
    onCommit: () -> Unit,
    rowContent: @Composable (PodcastEpisode, Modifier?) -> Unit,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var columnTop by remember { mutableFloatStateOf(Float.NaN) }
    var scrollJob by remember { mutableStateOf<Job?>(null) }
    var draggingId by remember { mutableStateOf<Long?>(null) }
    LazyColumn(
        state = listState,
        modifier = Modifier.onGloballyPositioned { columnTop = it.positionInWindow().y },
    ) {
        items(items, key = { it.id }) { episode ->
            val handle =
                if (editable) {
                    Modifier.reorderDragHandle(
                        key = episode.id,
                        listState = listState,
                        columnTop = { columnTop },
                        indexOf = { items.indexOfFirst { it.id == episode.id } },
                        callbacks =
                            ReorderDragCallbacks(
                                onMove = onMove,
                                onCommit = onCommit,
                                onAutoScroll = { dy ->
                                    if (scrollJob?.isActive != true) scrollJob = scope.launch { listState.scrollBy(dy) }
                                },
                                onDragStateChange = { active -> draggingId = if (active) episode.id else null },
                            ),
                    )
                } else {
                    null
                }
            Column(Modifier.zIndex(if (draggingId == episode.id) 1f else 0f)) { rowContent(episode, handle) }
        }
    }
}

/** Título del estado vacío del detalle (spec 0067): en smart el contenido está vivo. */
internal fun detailEmptyTitle(smart: Boolean): String =
    if (smart) {
        "Sin episodios ahora — ninguna regla coincide ahora mismo"
    } else {
        "La lista no tiene episodios"
    }

/** Estado vacío del detalle de lista, manual o inteligente. */
@Composable
internal fun ListDetailEmptyState(smart: Boolean) {
    EmptyState(title = detailEmptyTitle(smart))
}

/** Resumen de reglas para el subtítulo cuando la lista es inteligente; `null` en manual. */
internal fun smartSummaryLine(list: PodcastList?): String? {
    if (list == null || !list.isSmart) return null
    return SmartListRulesSummary.of(list.rules).joinToString(" · ").takeIf { it.isNotEmpty() }
}

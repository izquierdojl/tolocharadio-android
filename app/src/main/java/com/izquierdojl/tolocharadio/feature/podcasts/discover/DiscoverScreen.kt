package com.izquierdojl.tolocharadio.feature.podcasts.discover

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import com.izquierdojl.tolocharadio.feature.podcasts.DiscoverViewModel
import com.izquierdojl.tolocharadio.feature.podcasts.EpisodePlayerViewModel
import com.izquierdojl.tolocharadio.feature.podcasts.TopChartsViewModel
import com.izquierdojl.tolocharadio.feature.podcasts.preview.PodcastPreviewSheet
import com.izquierdojl.tolocharadio.feature.podcasts.preview.PodcastPreviewUi
import com.izquierdojl.tolocharadio.feature.podcasts.preview.PodcastPreviewViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Descubrir podcasts (US2): búsqueda en directorio, ranking «Populares»,
 * alta manual RSS e importación/exportación OPML (FR-006–FR-010).
 * Incluye la previsualización modal de podcasts (spec 0070).
 */
@Composable
@Suppress("LongParameterList")
fun DiscoverScreen(
    onBrowseSubscriptions: () -> Unit,
    onEditServer: () -> Unit,
    snackbar: SnackbarHostState,
    onOpenShow: (Long) -> Unit = {},
    viewModel: DiscoverViewModel = hiltViewModel(),
    topChartsViewModel: TopChartsViewModel = hiltViewModel(),
    previewViewModel: PodcastPreviewViewModel = hiltViewModel(),
    player: EpisodePlayerViewModel = hiltViewModel(LocalActivity.current as ComponentActivity),
) {
    val ui by viewModel.ui.collectAsState()
    val topChartsUi by topChartsViewModel.ui.collectAsState()
    val previewUi by previewViewModel.ui.collectAsState()
    val playerUi by player.ui.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var manualUrl by remember { mutableStateOf("") }
    var pendingExport by remember { mutableStateOf<String?>(null) }

    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                val xml = readText(context.contentResolver, uri)
                viewModel.importOpml(xml ?: "")
            }
        }
    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/xml")) { uri ->
            val text = pendingExport ?: return@rememberLauncherForActivityResult
            pendingExport = null
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                val ok =
                    withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(text) }
                        }.isSuccess
                    }
                if (!ok) viewModel.showMessage("No se pudo guardar el OPML.")
            }
        }

    LaunchedEffect(ui.message) {
        ui.message?.let {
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

    DiscoverContent(
        ui = ui,
        topChartsUi = topChartsUi,
        manualUrl = manualUrl,
        onQueryChange = viewModel::onQueryChange,
        onSearch = viewModel::search,
        onClearSearch = { viewModel.onQueryChange("") },
        onManualUrlChange = { manualUrl = it },
        onAddManual = {
            viewModel.resolveManual(manualUrl)
            manualUrl = ""
        },
        onImportOpml = { importLauncher.launch("*/*") },
        onExportOpml = {
            scope.launch {
                val text = viewModel.exportOpmlText() ?: return@launch
                pendingExport = text
                exportLauncher.launch("tolocharadio-suscripciones.opml")
            }
        },
        onBrowseSubscriptions = onBrowseSubscriptions,
        onToggleSubscribe = viewModel::toggleSubscribe,
        onOpenPreview = { result -> previewViewModel.open(result.feedUrl) },
        onCountryChange = topChartsViewModel::selectCountry,
        onGenreChange = topChartsViewModel::selectGenre,
        onRetryTopCharts = topChartsViewModel::retry,
        onEditServer = onEditServer,
    )

    if (previewUi !is PodcastPreviewUi.Closed) {
        val previewPodcast = (previewUi as? PodcastPreviewUi.Ready)?.podcast
        PodcastPreviewSheet(
            ui = previewUi,
            playerUi = playerUi,
            onDismiss = previewViewModel::close,
            onRetry = previewViewModel::retry,
            onSubscribe = previewViewModel::subscribe,
            onOpenShow = { id ->
                previewViewModel.close()
                onOpenShow(id)
            },
            onEpisodeAction = { episode ->
                if (playerUi.episode?.id == episode.id) {
                    player.toggle()
                } else {
                    player.play(episode, previewPodcast)
                }
            },
        )
    }
}

/** Lee un texto desde un `content://` URI en IO, o null si falla. */
private suspend fun readText(
    resolver: android.content.ContentResolver,
    uri: android.net.Uri,
): String? =
    withContext(Dispatchers.IO) {
        runCatching { resolver.openInputStream(uri)?.bufferedReader()?.readText() }.getOrNull()
    }

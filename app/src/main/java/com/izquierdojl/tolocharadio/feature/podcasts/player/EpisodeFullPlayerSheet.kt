package com.izquierdojl.tolocharadio.feature.podcasts.player

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.izquierdojl.tolocharadio.R
import com.izquierdojl.tolocharadio.core.ui.components.FavoriteButton
import com.izquierdojl.tolocharadio.core.ui.components.LocalAddToList
import com.izquierdojl.tolocharadio.core.ui.components.LocalShare
import com.izquierdojl.tolocharadio.core.ui.components.ShareTarget
import com.izquierdojl.tolocharadio.core.ui.components.formatEpisodeDuration
import com.izquierdojl.tolocharadio.core.ui.theme.LocalTolochaColors
import com.izquierdojl.tolocharadio.feature.player.EpisodePlayerControls
import com.izquierdojl.tolocharadio.feature.podcasts.EpisodeActionsViewModel
import com.izquierdojl.tolocharadio.feature.podcasts.EpisodePlayerViewModel
import com.izquierdojl.tolocharadio.feature.podcasts.FavoriteFailureBanner
import kotlinx.coroutines.delay

/** Cuánto permanece visible el indicador efímero de salto (spec 0068, FR-024). */
private const val SKIP_HINT_VISIBLE_MS = 800L

/**
 * Reproductor completo del episodio (US3, FR-014/FR-017): se abre como
 * "now playing" a pantalla completa, con carátula grande, pista con
 * tiempos, saltos ±15/30 s, velocidad y origen (local/online).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EpisodeFullPlayerSheet(
    viewModel: EpisodePlayerViewModel = hiltViewModel(LocalActivity.current as ComponentActivity),
    actions: EpisodeActionsViewModel = hiltViewModel(LocalActivity.current as ComponentActivity),
    onDismiss: () -> Unit,
) {
    val ui by viewModel.ui.collectAsState()
    val voiceBoost by viewModel.voiceBoostEnabled.collectAsState()
    val favoritesLoaded by actions.favoritesLoaded.collectAsState()
    val favoriteIds by actions.favoriteIds.collectAsState()
    val favoriteFailure by actions.favoriteFailure.collectAsState()
    val episode = ui.episode
    val closePlayer: () -> Unit = {
        actions.clearFavoriteFailure()
        onDismiss()
    }
    ModalBottomSheet(
        onDismissRequest = closePlayer,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        if (episode == null) return@ModalBottomSheet
        val isFavorite = if (favoritesLoaded) episode.id in favoriteIds else episode.isFavorite
        val cardColors = LocalTolochaColors.current
        // Indicador efímero de salto (spec 0068, FR-024): solo UI, no captura clics.
        var skipHint by remember { mutableStateOf<String?>(null) }
        var skipHintKey by remember { mutableIntStateOf(0) }
        LaunchedEffect(skipHintKey) {
            if (skipHintKey > 0) {
                delay(SKIP_HINT_VISIBLE_MS)
                skipHint = null
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(240.dp)) {
                AsyncImage(
                    model = episode.imageUrl ?: ui.podcast?.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier =
                        Modifier
                            .matchParentSize()
                            .shadow(12.dp, RoundedCornerShape(24.dp))
                            .clip(RoundedCornerShape(24.dp))
                            .background(cardColors.cardPlaceholder),
                    error = painterResource(R.drawable.sierra_emblem),
                    fallback = painterResource(R.drawable.sierra_emblem),
                )
                Box(Modifier.align(Alignment.Center)) {
                    AnimatedContent(
                        targetState = skipHint,
                        transitionSpec = { (fadeIn() + scaleIn()) togetherWith fadeOut() },
                        label = "episode-full-skip-hint",
                    ) { hint ->
                        if (hint != null) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            ) {
                                Text(
                                    hint,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                episode.title,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            ui.podcast?.let {
                Text(it.title, style = MaterialTheme.typography.bodyMedium)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (ui.downloaded) {
                    Icon(
                        Icons.Filled.OfflinePin,
                        contentDescription = "Episodio descargado",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    (if (ui.downloaded) "Reproduciendo descarga · " else "Online · ") +
                        formatEpisodeDuration(episode.durationSec),
                    style = MaterialTheme.typography.bodySmall,
                    color =
                        if (ui.downloaded) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                )
            }
            Spacer(Modifier.height(8.dp))
            Slider(
                value = ui.positionMs.toFloat(),
                onValueChange = { viewModel.seekTo(it.toLong()) },
                valueRange = 0f..(ui.durationMs.coerceAtLeast(1L).toFloat()),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth()) {
                Text(
                    formatPlaybackTime(ui.positionMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    formatPlaybackTime(ui.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            EpisodePlayerControls(
                playing = ui.playing,
                rate = ui.rate,
                casting = false,
                skipBackSeconds = ui.skipBackSeconds,
                skipForwardSeconds = ui.skipForwardSeconds,
                onToggle = viewModel::toggle,
                onSkipBack = {
                    skipHint = "−${ui.skipBackSeconds} s"
                    skipHintKey++
                    viewModel.skipBack()
                },
                onSkipForward = {
                    skipHint = "+${ui.skipForwardSeconds} s"
                    skipHintKey++
                    viewModel.skipForward()
                },
                onCycleRate = viewModel::cycleRate,
            )
            VoiceBoostToggle(
                enabled = voiceBoost,
                onToggle = viewModel::setVoiceBoost,
            )
            if (ui.recovering) {
                Text(
                    text = "Sin conexión. Reintentando…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ui.message?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { viewModel.clearMessage() }) {
                    Text("Cerrar aviso")
                }
            }
            FavoriteFailureBanner(
                message = favoriteFailure?.takeIf { it.episodeId == episode.id }?.message,
                onRetry = actions::retryFavorite,
            )
            EpisodeFullPlayerActions(
                isFavorite = isFavorite,
                onToggleFavorite = { actions.toggleFavorite(episode.id, isFavorite) },
                onAddToList = LocalAddToList.current?.let { open -> { open(episode) } },
                onShare = LocalShare.current?.let { share -> { share(ShareTarget.Episode(episode, ui.podcast)) } },
                onStop = {
                    viewModel.stop()
                    closePlayer()
                },
            )
        }
    }
}

/** Acciones secundarias del detalle: favorito y detener con icono. */
@Composable
internal fun EpisodeFullPlayerActions(
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onStop: () -> Unit,
    onAddToList: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FavoriteButton(
            isFavorite = isFavorite,
            onToggle = onToggleFavorite,
        )
        onAddToList?.let {
            IconButton(onClick = it) {
                Icon(Icons.Filled.VideoLibrary, contentDescription = "Añadir a lista", modifier = Modifier.size(22.dp))
            }
        }
        onShare?.let {
            IconButton(onClick = it) {
                Icon(Icons.Filled.Share, contentDescription = "Compartir", modifier = Modifier.size(22.dp))
            }
        }
        IconButton(
            onClick = onStop,
        ) {
            Icon(
                Icons.Filled.Close,
                contentDescription = "Detener",
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

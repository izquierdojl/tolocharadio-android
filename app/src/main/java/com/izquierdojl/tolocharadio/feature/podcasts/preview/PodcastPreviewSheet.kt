package com.izquierdojl.tolocharadio.feature.podcasts.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.izquierdojl.tolocharadio.core.ui.components.EpisodePlayedBadge
import com.izquierdojl.tolocharadio.core.ui.components.LocalShare
import com.izquierdojl.tolocharadio.core.ui.components.ShareTarget
import com.izquierdojl.tolocharadio.core.ui.components.TolochaTestTags
import com.izquierdojl.tolocharadio.core.ui.components.formatEpisodeDuration
import com.izquierdojl.tolocharadio.core.ui.theme.LocalTolochaColors
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaSpacing
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.feature.podcasts.EpisodePlayerUi
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Hoja modal de previsualización de podcast (spec 0070, D1/D6). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PodcastPreviewSheet(
    ui: PodcastPreviewUi,
    playerUi: EpisodePlayerUi,
    onDismiss: () -> Unit,
    onRetry: () -> Unit = {},
    onSubscribe: () -> Unit = {},
    onOpenShow: (Long) -> Unit = {},
    onEpisodeAction: (PodcastEpisode) -> Unit = {},
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        PodcastPreviewContent(
            ui = ui,
            playerUi = playerUi,
            onDismiss = onDismiss,
            onRetry = onRetry,
            onSubscribe = onSubscribe,
            onOpenShow = onOpenShow,
            onEpisodeAction = onEpisodeAction,
        )
    }
}

/** Contenido sin estado de la hoja; separado para los tests Compose. */
@Composable
@Suppress("LongParameterList")
internal fun PodcastPreviewContent(
    ui: PodcastPreviewUi,
    playerUi: EpisodePlayerUi,
    onDismiss: () -> Unit,
    onRetry: () -> Unit = {},
    onSubscribe: () -> Unit = {},
    onOpenShow: (Long) -> Unit = {},
    onEpisodeAction: (PodcastEpisode) -> Unit = {},
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(TolochaTestTags.PODCAST_PREVIEW_SHEET)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = TolochaSpacing.large, vertical = TolochaSpacing.small)
                .padding(bottom = TolochaSpacing.xl),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Previsualización",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = "Cerrar previsualización")
            }
        }
        when (ui) {
            PodcastPreviewUi.Closed -> Unit
            is PodcastPreviewUi.Loading -> LoadingContent()
            is PodcastPreviewUi.Error -> ErrorContent(message = ui.message, onRetry = onRetry, onDismiss = onDismiss)
            is PodcastPreviewUi.Ready -> ReadyContent(ui, playerUi, onSubscribe, onOpenShow, onEpisodeAction)
        }
    }
}

@Composable
private fun LoadingContent() {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(TolochaSpacing.xxl)
                .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.testTag(TolochaTestTags.PODCAST_PREVIEW_LOADING),
        )
        Spacer(Modifier.height(TolochaSpacing.small))
        Text(
            text = "Cargando podcast…",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ErrorContent(
    message: String,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(TolochaTestTags.PODCAST_PREVIEW_ERROR)
                .padding(vertical = TolochaSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "No se pudo cargar el podcast",
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(TolochaSpacing.small))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(TolochaSpacing.large))
        Row(horizontalArrangement = Arrangement.spacedBy(TolochaSpacing.small)) {
            Button(onClick = onRetry) { Text("Reintentar") }
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    }
}

@Composable
@Suppress("LongParameterList")
private fun ReadyContent(
    ui: PodcastPreviewUi.Ready,
    playerUi: EpisodePlayerUi,
    onSubscribe: () -> Unit,
    onOpenShow: (Long) -> Unit,
    onEpisodeAction: (PodcastEpisode) -> Unit,
) {
    val podcast = ui.podcast
    val episodes = ui.episodes.take(PREVIEW_EPISODE_LIMIT)
    val colors = LocalTolochaColors.current
    Column(verticalArrangement = Arrangement.spacedBy(TolochaSpacing.medium)) {
        Row(verticalAlignment = Alignment.Top) {
            AsyncImage(
                model = podcast.imageUrl,
                contentDescription = null,
                modifier =
                    Modifier
                        .size(96.dp)
                        .background(colors.cardPlaceholder, RoundedCornerShape(12.dp)),
            )
            Column(
                modifier = Modifier.padding(start = TolochaSpacing.medium).weight(1f),
                verticalArrangement = Arrangement.spacedBy(TolochaSpacing.micro),
            ) {
                Text(
                    text = podcast.title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                podcast.author?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                podcast.description?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TolochaSpacing.small),
        ) {
            Button(
                onClick = onSubscribe,
                enabled = !ui.subscribed && !ui.subscribing,
            ) {
                Text(
                    when {
                        ui.subscribed -> "Suscrito"
                        ui.subscribing -> "Suscribiendo…"
                        else -> "Suscribirse"
                    },
                )
            }
            TextButton(onClick = { onOpenShow(podcast.id) }) { Text("Ver todos") }
            LocalShare.current?.let { share ->
                IconButton(onClick = { share(ShareTarget.Podcast(podcast)) }) {
                    Icon(Icons.Filled.Share, contentDescription = "Compartir")
                }
            }
        }
        ui.feedback?.let { feedback ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color =
                    if (feedback.isError) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                contentColor =
                    if (feedback.isError) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                shape = MaterialTheme.shapes.small,
            ) {
                Text(
                    text = feedback.message,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(TolochaSpacing.medium),
                )
            }
        }
        Text(
            text = "Últimos episodios",
            style = MaterialTheme.typography.titleSmall,
        )
        if (episodes.isEmpty()) {
            Text(
                text = "Todavía no hay episodios disponibles.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(TolochaSpacing.small)) {
                episodes.forEach { episode ->
                    PreviewEpisodeRow(
                        episode = episode,
                        playerUi = playerUi,
                        onEpisodeAction = onEpisodeAction,
                    )
                }
            }
        }
    }
}

private data class PreviewEpisodeAction(
    val label: String,
    val icon: ImageVector,
)

private fun previewEpisodeAction(
    episode: PodcastEpisode,
    playerUi: EpisodePlayerUi,
): PreviewEpisodeAction {
    val isCurrent = playerUi.episode?.id == episode.id
    return when {
        isCurrent && playerUi.failed -> PreviewEpisodeAction("Reintentar", Icons.Filled.Refresh)
        isCurrent && playerUi.playing -> PreviewEpisodeAction("Pausar", Icons.Filled.Pause)
        else -> PreviewEpisodeAction("Reproducir", Icons.Filled.PlayArrow)
    }
}

private fun previewEpisodeProgressFraction(episode: PodcastEpisode): Float? {
    val progress = episode.progress ?: return null
    if (progress.completed || progress.positionSec <= 0) return null
    val total = progress.durationSec ?: episode.durationSec ?: 0L
    if (total <= 0) return null
    return (progress.positionSec.toFloat() / total.toFloat()).coerceIn(0f, 1f)
}

private fun previewEpisodeMeta(
    dateText: String?,
    episode: PodcastEpisode,
): String {
    val duration = formatEpisodeDuration(episode.durationSec ?: episode.progress?.durationSec)
    return listOfNotNull(
        dateText,
        duration,
    ).joinToString(" · ")
}

@Composable
private fun PreviewEpisodeRow(
    episode: PodcastEpisode,
    playerUi: EpisodePlayerUi,
    onEpisodeAction: (PodcastEpisode) -> Unit,
) {
    val action = previewEpisodeAction(episode, playerUi)
    val dateText =
        remember(episode.publishedAt) {
            episode.publishedAt?.let {
                SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(it))
            }
        }
    val meta = previewEpisodeMeta(dateText, episode)
    val progressFraction = previewEpisodeProgressFraction(episode)
    val colors = LocalTolochaColors.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(TolochaTestTags.PODCAST_PREVIEW_EPISODE)
                .background(colors.cardPlaceholder, RoundedCornerShape(12.dp))
                .padding(TolochaSpacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = episode.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (episode.progress?.completed == true) {
                    EpisodePlayedBadge(modifier = Modifier.padding(start = 4.dp))
                }
            }
            Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            progressFraction?.let { fraction ->
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(top = TolochaSpacing.micro)
                            .height(3.dp),
                )
            }
        }
        FilledIconButton(
            onClick = { onEpisodeAction(episode) },
            modifier = Modifier.size(48.dp),
            colors =
                IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
        ) {
            Icon(
                imageVector = action.icon,
                contentDescription = action.label,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

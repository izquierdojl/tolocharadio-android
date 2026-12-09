package com.izquierdojl.tolocharadio.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSearchResult
import com.izquierdojl.tolocharadio.domain.podcasts.PodcastActivityFormat

/**
 * Línea de actividad de un resultado de Descubrir (spec 0065, US4): fecha
 * del último episodio con su antigüedad, número de episodios, frecuencia
 * estimada y aviso de inactividad. Cada dato se omite si falta y, si no hay
 * ninguno, no dibuja nada. Pasa a varias líneas con letra grande.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PodcastActivityMeta(
    result: PodcastSearchResult,
    modifier: Modifier = Modifier,
    now: Long = System.currentTimeMillis(),
) {
    val date = PodcastActivityFormat.formatDate(result.latestEpisodeAt)
    val age = PodcastActivityFormat.relativeAge(result.latestEpisodeAt, now)
    val count = PodcastActivityFormat.episodeCountLabel(result.episodeCount)
    val frequency = PodcastActivityFormat.frequencyLabel(result.estimatedFrequency)
    val stale = PodcastActivityFormat.isStale(result.latestEpisodeAt, now)
    if (date == null && count == null && frequency == null) return

    val style = MaterialTheme.typography.labelSmall
    val normal = MaterialTheme.colorScheme.onSurfaceVariant
    val warning = MaterialTheme.colorScheme.tertiary
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (date != null) {
            Text(
                text = "Últ. episodio $date" + (age?.let { " ($it)" } ?: ""),
                style = style,
                color = if (stale) warning else normal,
            )
        }
        if (count != null) Text(text = count, style = style, color = normal)
        if (frequency != null) Text(text = frequency, style = style, color = MaterialTheme.colorScheme.primary)
        if (stale) Text(text = "Sin actividad reciente", style = style, color = warning)
    }
}

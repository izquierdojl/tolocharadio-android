package com.izquierdojl.tolocharadio.core.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaSpacing
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodeFilter

/** Etiqueta visible y accesible de cada estado de filtro de episodios. */
fun EpisodeFilter.label(): String =
    when (this) {
        EpisodeFilter.ALL -> "Todos"
        EpisodeFilter.UNPLAYED -> "Sin empezar"
        EpisodeFilter.IN_PROGRESS -> "En progreso"
        EpisodeFilter.COMPLETED -> "Completados"
    }

/**
 * Chips reutilizables para filtrar episodios por estado de escucha
 * (spec 0071). El contenedor recibe `EPISODE_FILTER_CHIPS` y cada opción
 * expone su estado de selección a accesibilidad.
 */
@Composable
fun EpisodeFilterChips(
    selected: EpisodeFilter,
    onSelect: (EpisodeFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag(TolochaTestTags.EPISODE_FILTER_CHIPS)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = TolochaSpacing.large, vertical = TolochaSpacing.micro),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EpisodeFilter.entries.forEach { filter ->
            FilterChip(
                selected = filter == selected,
                onClick = { onSelect(filter) },
                label = { Text(filter.label()) },
                modifier =
                    Modifier.semantics {
                        this.selected = filter == selected
                    },
            )
        }
    }
}

/**
 * Mensaje de vacío filtrado con acción directa para restablecer `Todos`
 * en la visita actual (spec 0071, FR-009).
 */
@Composable
fun EpisodeFilterEmptyState(
    onShowAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag(TolochaTestTags.EPISODE_FILTER_EMPTY)
                .padding(horizontal = TolochaSpacing.large, vertical = TolochaSpacing.large),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "No hay episodios para este filtro",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onShowAll) {
            Text("Ver todos")
        }
    }
}

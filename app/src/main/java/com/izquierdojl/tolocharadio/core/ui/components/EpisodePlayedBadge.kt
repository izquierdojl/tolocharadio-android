package com.izquierdojl.tolocharadio.core.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * Insignia visible y accesible de episodio reproducido/completado
 * (spec 0071). El contenedor decide mostrarla solo si `completed` es
 * verdadero; no intercepta clics para no alterar la fila o tarjeta.
 */
@Composable
fun EpisodePlayedBadge(modifier: Modifier = Modifier) {
    Icon(
        imageVector = Icons.Filled.CheckCircle,
        contentDescription = "Reproducido",
        tint = MaterialTheme.colorScheme.primary,
        modifier =
            modifier
                .size(18.dp)
                .testTag(TolochaTestTags.EPISODE_PLAYED_BADGE),
    )
}

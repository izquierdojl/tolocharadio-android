package com.izquierdojl.tolocharadio.feature.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.izquierdojl.tolocharadio.R
import com.izquierdojl.tolocharadio.core.ui.components.pressScale
import com.izquierdojl.tolocharadio.core.ui.components.rememberReducedMotion
import com.izquierdojl.tolocharadio.core.ui.components.rememberSeekHaptic
import com.izquierdojl.tolocharadio.feature.podcasts.EPISODE_RATES

/**
 * Controles VOD del episodio (US3 de la spec 0068): reproducir/pausar dominante,
 * saltos configurables con los segundos visibles en el propio botón y velocidad
 * en pastilla. Se conservan los `contentDescription` actuales de los saltos.
 * Háptica breve solo en play/pausa y saltos (FR-024, clarificación Q5).
 */
@Composable
@Suppress("LongParameterList")
fun EpisodePlayerControls(
    playing: Boolean,
    rate: Float,
    casting: Boolean,
    skipBackSeconds: Int,
    skipForwardSeconds: Int,
    onToggle: () -> Unit,
    onSkipBack: () -> Unit,
    onSkipForward: () -> Unit,
    onCycleRate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberSeekHaptic()
    val reducedMotion = rememberReducedMotion()
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SkipButton(
            seconds = skipBackSeconds,
            contentDescription = stringResource(R.string.media_seek_back_seconds, skipBackSeconds),
            icon = Icons.AutoMirrored.Filled.Undo,
            onClick = {
                haptic()
                onSkipBack()
            },
            reducedMotion = reducedMotion,
        )
        val playInteraction = remember { MutableInteractionSource() }
        FilledIconButton(
            onClick = {
                haptic()
                onToggle()
            },
            modifier =
                Modifier
                    .size(64.dp)
                    .pressScale(playInteraction, reducedMotion),
            interactionSource = playInteraction,
        ) {
            AnimatedContent(
                targetState = playing,
                transitionSpec = { (fadeIn() + scaleIn()) togetherWith fadeOut() },
                label = "episode-play-icon",
            ) { isPlaying ->
                Icon(
                    if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Pausar" else "Reproducir",
                    modifier = Modifier.size(36.dp),
                )
            }
        }
        SkipButton(
            seconds = skipForwardSeconds,
            contentDescription = stringResource(R.string.media_seek_forward_seconds, skipForwardSeconds),
            icon = Icons.AutoMirrored.Filled.Redo,
            onClick = {
                haptic()
                onSkipForward()
            },
            reducedMotion = reducedMotion,
        )
        TextButton(onClick = onCycleRate, enabled = !casting) {
            AnimatedContent(
                targetState = rateString(rate),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "episode-rate",
            ) { label ->
                Text(label + "x", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Botón de salto: icono y segundos configurados visibles; el nombre accesible no cambia. */
@Composable
private fun SkipButton(
    seconds: Int,
    contentDescription: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    reducedMotion: Boolean,
) {
    val interactionSource = remember { MutableInteractionSource() }
    IconButton(
        onClick = onClick,
        modifier =
            Modifier
                .size(56.dp)
                .pressScale(interactionSource, reducedMotion),
        interactionSource = interactionSource,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(24.dp),
            )
            Text(
                "${seconds}s",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun rateString(rate: Float): String {
    val current = EPISODE_RATES.minByOrNull { kotlin.math.abs(it - rate) } ?: 1f
    return if (current == current.toInt().toFloat()) {
        current.toInt().toString()
    } else {
        current.toString()
    }
}

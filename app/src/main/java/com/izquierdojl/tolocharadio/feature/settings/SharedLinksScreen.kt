package com.izquierdojl.tolocharadio.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import com.izquierdojl.tolocharadio.core.ui.components.SectionHeader
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaSpacing
import com.izquierdojl.tolocharadio.data.remote.dto.SharedLinkDto
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** «Enlaces compartidos»: enlaces vigentes y su retirada (spec 0076, US4). */
@Composable
fun SharedLinksScreen(
    onEditServer: () -> Unit = {},
    viewModel: SharedLinksViewModel = hiltViewModel(),
) {
    val ui by viewModel.ui.collectAsState()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbar.showSnackbar(it) }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SectionHeader(title = "Enlaces compartidos", subtitle = "Quien tenga un enlace puede escucharlo.")
            when (val state = ui.state) {
                SharedLinksState.Loading -> Centered { CircularProgressIndicator() }
                SharedLinksState.Empty -> Centered { Text("No tienes enlaces activos.") }
                is SharedLinksState.Error ->
                    ErrorContent(state = state, onRetry = viewModel::load, onEditServer = onEditServer)
                is SharedLinksState.Content -> LinkList(state.items, viewModel::askRevoke)
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    ui.pendingRevoke?.let { link ->
        RevokeDialog(link = link, onConfirm = viewModel::confirmRevoke, onDismiss = viewModel::cancelRevoke)
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(TolochaSpacing.large), contentAlignment = Alignment.Center) {
        content()
    }
}

@Composable
private fun ErrorContent(
    state: SharedLinksState.Error,
    onRetry: () -> Unit,
    onEditServer: () -> Unit,
) {
    Centered {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(state.message, textAlign = TextAlign.Center)
            TextButton(onClick = if (state.isAuth) onEditServer else onRetry) {
                Text(if (state.isAuth) "Revisar servidor" else "Reintentar")
            }
        }
    }
}

@Composable
private fun LinkList(
    items: List<SharedLinkDto>,
    onRevoke: (SharedLinkDto) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize()) {
        items(items, key = { it.id }) { link ->
            LinkRow(link, onRevoke)
            HorizontalDivider()
        }
    }
}

@Composable
private fun LinkRow(
    link: SharedLinkDto,
    onRevoke: (SharedLinkDto) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = TolochaSpacing.large, vertical = TolochaSpacing.small),
        horizontalArrangement = Arrangement.spacedBy(TolochaSpacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(link.episodeTitle ?: link.podcastTitle, style = MaterialTheme.typography.bodyLarge)
            if (link.episodeTitle != null) {
                Text(link.podcastTitle, style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                "Caduca el ${formatExpiry(link.expiresAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = { onRevoke(link) }) { Text("Retirar") }
    }
}

@Composable
private fun RevokeDialog(
    link: SharedLinkDto,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Retirar enlace") },
        text = { Text("El enlace de «${link.episodeTitle ?: link.podcastTitle}» dejará de funcionar.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Retirar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Fecha de caducidad en la zona del dispositivo, en español. */
private fun formatExpiry(epochMillis: Long): String =
    DateTimeFormatter
        .ofPattern("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es-ES"))
        .format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))

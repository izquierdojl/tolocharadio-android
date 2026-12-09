package com.izquierdojl.tolocharadio.feature.podcasts.lists

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.izquierdojl.tolocharadio.core.ui.components.LocalAddToList
import com.izquierdojl.tolocharadio.core.ui.components.TolochaTestTags
import com.izquierdojl.tolocharadio.domain.podcasts.PodcastActivityFormat

/**
 * Proveedor raíz de «Añadir a lista»: expone `LocalAddToList` a las filas,
 * fichas y reproductor, y dibuja la hoja cuando se pide (spec 0065, US3).
 */
@Composable
fun AddToListProvider(
    viewModel: AddToListViewModel = hiltViewModel(LocalContext.current as ComponentActivity),
    content: @Composable () -> Unit,
) {
    val ui by viewModel.ui.collectAsState()
    val message by viewModel.message.collectAsState()
    CompositionLocalProvider(LocalAddToList provides viewModel::open) { content() }
    if (ui.status != AddToListStatus.CLOSED) {
        AddToListSheet(
            ui = ui,
            message = message,
            onToggle = viewModel::toggle,
            onCreate = { name, description -> viewModel.create(name, description) },
            onRetry = viewModel::retry,
            onDismiss = {
                viewModel.clearMessage()
                viewModel.close()
            },
        )
    }
}

/** Hoja modal con las listas personalizadas marcables y «Nueva lista». */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("LongParameterList")
internal fun AddToListSheet(
    ui: AddToListUi,
    message: String?,
    onToggle: (Long) -> Unit,
    onCreate: suspend (String, String) -> ListFormResult,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    var creating by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = Modifier.testTag(TolochaTestTags.ADD_TO_LIST_SHEET),
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                "Añadir a lista",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.titleMedium,
            )
            ui.episode?.let {
                Text(
                    it.title,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (ui.offline) {
                Text(
                    "Sin conexión. Puede estar desactualizado.",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            message?.let {
                Text(
                    it,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            when (ui.status) {
                AddToListStatus.LOADING, AddToListStatus.CLOSED -> CircularProgressIndicator(Modifier.padding(24.dp))
                AddToListStatus.ERROR -> {
                    Text(
                        ui.error.orEmpty(),
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.error,
                    )
                    TextButton(onClick = onRetry, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text("Reintentar")
                    }
                }
                AddToListStatus.READY ->
                    ui.rows.forEach { row ->
                        ListItem(
                            modifier =
                                Modifier
                                    .clickable { onToggle(row.list.id) }
                                    .testTag("${TolochaTestTags.ADD_TO_LIST_ROW}-${row.list.id}"),
                            headlineContent = { Text(row.list.name) },
                            supportingContent = {
                                Text(PodcastActivityFormat.episodeCountLabel(row.list.episodeCount).orEmpty())
                            },
                            leadingContent = {
                                Icon(
                                    if (row.contains) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                                    contentDescription = if (row.contains) "Incluida" else "No incluida",
                                )
                            },
                        )
                    }
            }
            if (ui.status == AddToListStatus.READY) {
                ListItem(
                    modifier = Modifier.clickable(enabled = !ui.offline) { creating = true },
                    headlineContent = { Text("Nueva lista") },
                    leadingContent = { Icon(Icons.Filled.Add, contentDescription = null) },
                )
            }
        }
    }
    if (creating) {
        ListEditDialog(
            title = "Nueva lista",
            confirmLabel = "Crear y añadir",
            onSubmit = onCreate,
            onDismiss = { creating = false },
        )
    }
}

package com.izquierdojl.tolocharadio.feature.podcasts.lists

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private const val NAME_LIMIT = 100
private const val DESCRIPTION_LIMIT = 500

/**
 * Diálogo de crear o editar una lista (spec 0065). Las reglas viven en
 * `ValidatePodcastListUseCase`: aquí solo se muestran los errores por campo
 * que devuelve [onSubmit] y los contadores de caracteres.
 */
@Composable
fun ListEditDialog(
    title: String,
    confirmLabel: String,
    onSubmit: suspend (name: String, description: String) -> ListFormResult,
    onDismiss: () -> Unit,
    initialName: String = "",
    initialDescription: String = "",
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var description by rememberSaveable { mutableStateOf(initialDescription) }
    var result by remember { mutableStateOf<ListFormResult.Invalid?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        result = null
                    },
                    label = { Text("Nombre") },
                    singleLine = true,
                    isError = result?.nameError != null,
                    supportingText = { Text(result?.nameError ?: "${name.length}/$NAME_LIMIT") },
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = {
                        description = it
                        result = null
                    },
                    label = { Text("Descripción (opcional)") },
                    minLines = 2,
                    isError = result?.descriptionError != null,
                    supportingText = { Text(result?.descriptionError ?: "${description.length}/$DESCRIPTION_LIMIT") },
                )
                result?.message?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    busy = true
                    scope.launch {
                        when (val r = onSubmit(name, description)) {
                            ListFormResult.Done -> onDismiss()
                            is ListFormResult.Invalid -> result = r
                        }
                        busy = false
                    }
                },
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancelar") } },
    )
}

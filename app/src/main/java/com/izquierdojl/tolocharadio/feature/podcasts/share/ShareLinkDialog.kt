package com.izquierdojl.tolocharadio.feature.podcasts.share

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaSpacing
import com.izquierdojl.tolocharadio.domain.podcasts.SHARE_EXPIRY_DAYS
import com.izquierdojl.tolocharadio.domain.podcasts.formatStartTime

private const val WARNING =
    "Cualquiera con el enlace podrá escuchar este contenido sin cuenta, hasta que caduque o lo retires."
private const val PRIVATE_SERVER =
    "La dirección del servidor es local: el enlace no funcionará fuera de esa red."

/** Acciones del diálogo de enlace compartido. */
data class ShareLinkActions(
    val onSelectDays: (Int) -> Unit,
    val onSelectStart: (Boolean) -> Unit,
    val onConfirm: () -> Unit,
    val onShare: () -> Unit,
    val onCopy: (String) -> Unit,
    val onEditServer: () -> Unit,
    val onDismiss: () -> Unit,
)

/** Diálogo de creación de un enlace compartido (spec 0076). */
@Composable
fun ShareLinkDialog(
    ui: ShareLinkUi,
    actions: ShareLinkActions,
) {
    when (ui) {
        ShareLinkUi.Hidden -> Unit
        is ShareLinkUi.Choosing -> ChoosingDialog(ui, creating = false, actions = actions)
        is ShareLinkUi.Creating -> ChoosingDialog(ui.choice, creating = true, actions = actions)
        is ShareLinkUi.Created -> CreatedDialog(ui, actions)
    }
}

@Composable
private fun ChoosingDialog(
    choice: ShareLinkUi.Choosing,
    creating: Boolean,
    actions: ShareLinkActions,
) {
    AlertDialog(
        onDismissRequest = actions.onDismiss,
        title = { Text("Compartir enlace") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(TolochaSpacing.small),
            ) {
                Text(WARNING)
                if (choice.privateServer) ErrorText(PRIVATE_SERVER)
                ExpiryOptions(choice.days, enabled = !creating, onSelect = actions.onSelectDays)
                choice.startSec?.let {
                    StartOption(it, choice.startSelected, enabled = !creating, onSelect = actions.onSelectStart)
                }
                choice.error?.let { ErrorText(it) }
                if (choice.canEditServer) {
                    TextButton(onClick = actions.onEditServer) { Text("Revisar servidor") }
                }
                if (creating) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            }
        },
        confirmButton = {
            TextButton(onClick = actions.onConfirm, enabled = !creating) { Text("Crear enlace") }
        },
        dismissButton = {
            TextButton(onClick = actions.onDismiss, enabled = !creating) { Text("Cancelar") }
        },
    )
}

@Composable
private fun ExpiryOptions(
    selected: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
) {
    Column {
        Text("Caduca en", style = MaterialTheme.typography.titleSmall)
        SHARE_EXPIRY_DAYS.forEach { days ->
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = days == selected,
                            enabled = enabled,
                            role = Role.RadioButton,
                        ) { onSelect(days) }
                        .padding(vertical = TolochaSpacing.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = days == selected, onClick = null, enabled = enabled)
                Text(
                    if (days == 1) "1 día" else "$days días",
                    modifier = Modifier.padding(start = TolochaSpacing.small),
                )
            }
        }
    }
}

@Composable
private fun StartOption(
    startSec: Long,
    selected: Boolean,
    enabled: Boolean,
    onSelect: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .toggleable(value = selected, enabled = enabled, role = Role.Checkbox, onValueChange = onSelect)
                .padding(vertical = TolochaSpacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = selected, onCheckedChange = null, enabled = enabled)
        Text(
            "Empezar en ${formatStartTime(startSec)}",
            modifier = Modifier.padding(start = TolochaSpacing.small),
        )
    }
}

@Composable
private fun CreatedDialog(
    ui: ShareLinkUi.Created,
    actions: ShareLinkActions,
) {
    AlertDialog(
        onDismissRequest = actions.onDismiss,
        title = { Text("Enlace creado") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(TolochaSpacing.small)) {
                SelectionContainer { Text(ui.url) }
                if (ui.privateServer) ErrorText(PRIVATE_SERVER)
                Row {
                    TextButton(onClick = actions.onShare) { Text("Compartir") }
                    TextButton(onClick = { actions.onCopy(ui.url) }) { Text("Copiar enlace") }
                }
            }
        },
        confirmButton = { TextButton(onClick = actions.onDismiss) { Text("Cerrar") } },
    )
}

@Composable
private fun ErrorText(text: String) {
    Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
}

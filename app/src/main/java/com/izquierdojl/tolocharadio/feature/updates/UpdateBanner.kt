package com.izquierdojl.tolocharadio.feature.updates

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Banner no bloqueante de actualización y diálogo de descarga (spec 0066,
 * FR-004/FR-005). Se aloja en el shell sobre el mini-player; el diferido
 * durante full-player/Cast lo decide el llamante con [diferido].
 *
 * El diálogo de progreso solo se abre al pulsar «Actualizar» (como estado
 * derivado del controlador), nunca por iniciativa propia.
 */
@Composable
fun UpdateBannerHost(
    controller: AppUpdateController,
    diferido: Boolean,
    modifier: Modifier = Modifier,
) {
    val estado by controller.state.collectAsState()
    val descartada by controller.dismissedTag.collectAsState()
    val disponible = estado as? UpdateUiState.Available
    val mostrarBanner =
        disponible != null && disponible.release.tag != descartada && !diferido

    AnimatedVisibility(
        visible = mostrarBanner,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = modifier,
    ) {
        val release = disponible?.release ?: return@AnimatedVisibility
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Nueva versión ${release.version} disponible",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (release.sizeBytes > 0) {
                        Text(
                            text = "Tamaño de la descarga: ${formatearTamano(release.sizeBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Row {
                        TextButton(onClick = controller::descartarAhora) {
                            Text("Ahora no")
                        }
                        TextButton(onClick = controller::descartarVersion) {
                            Text("No avisar de esta versión")
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = controller::actualizar) {
                    Text("Actualizar")
                }
            }
        }
    }

    when (val actual = estado) {
        is UpdateUiState.Downloading -> DialogoDescarga(actual) { controller.cancelarDescarga() }
        UpdateUiState.Verifying ->
            DialogoDescarga({ Text("Verificando la descarga…") }, onCancelar = null)

        is UpdateUiState.ReadyToInstall ->
            DialogoDescarga({ Text("Abriendo el instalador…") }, onCancelar = null)

        is UpdateUiState.Error ->
            if (actual.desdeDescarga) {
                AlertDialog(
                    onDismissRequest = controller::cerrarError,
                    title = { Text("No se pudo actualizar") },
                    text = { Text(actual.mensaje) },
                    confirmButton = {
                        TextButton(onClick = controller::cerrarError) { Text("Aceptar") }
                    },
                )
            }
        else -> Unit
    }
}

@Composable
private fun DialogoDescarga(
    estado: UpdateUiState.Downloading,
    onCancelar: () -> Unit,
) {
    DialogoDescarga(
        texto = {
            Column {
                val total = estado.total
                if (total > 0) {
                    LinearProgressIndicator(
                        progress = { (estado.bytes.toFloat() / total).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Descargando… ${formatearTamano(estado.bytes)} de ${formatearTamano(total)}",
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Text("Descargando… ${formatearTamano(estado.bytes)}")
                }
            }
        },
        onCancelar = onCancelar,
    )
}

@Composable
private fun DialogoDescarga(
    texto: @Composable () -> Unit,
    onCancelar: (() -> Unit)?,
) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Actualizando TolochaRadio") },
        text = texto,
        confirmButton = {},
        dismissButton = {
            if (onCancelar != null) {
                TextButton(onClick = onCancelar) { Text("Cancelar") }
            }
        },
    )
}

private const val BYTES_POR_MB: Long = 1_000_000L
private const val BYTES_POR_KB: Long = 1_000L

/** Tamaño legible para el banner y el diálogo (`24 MB`, `512 KB`). */
private fun formatearTamano(bytes: Long): String =
    if (bytes >= BYTES_POR_MB) {
        "${bytes / BYTES_POR_MB} MB"
    } else {
        "${bytes / BYTES_POR_KB} KB"
    }

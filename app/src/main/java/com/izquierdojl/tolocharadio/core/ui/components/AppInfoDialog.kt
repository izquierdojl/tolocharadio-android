package com.izquierdojl.tolocharadio.core.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.izquierdojl.tolocharadio.feature.settings.AppInfo
import com.izquierdojl.tolocharadio.feature.settings.toClipboardText
import com.izquierdojl.tolocharadio.feature.updates.UpdateUiState

/** Opacidad del scrim que separa el diálogo del contenido de fondo. */
private const val SCRIM_ALPHA = 0.32f

/**
 * Sección de actualizaciones del diálogo «Acerca de» (spec 0066), agrupada
 * para no inflar la firma del diálogo: estado de la comprobación, acciones
 * «Comprobar ahora»/«Actualizar» y visibilidad (oculta en builds debug).
 */
data class ActualizacionSeccionUi(
    val estado: UpdateUiState = UpdateUiState.Idle,
    val onComprobarAhora: () -> Unit = {},
    val onActualizar: () -> Unit = {},
    val mostrar: Boolean = false,
    /** Error de la última comprobación manual, sin borrar el aviso conocido. */
    val manualError: String? = null,
)

/**
 * Diálogo modal con la información general de la aplicación.
 *
 * Muestra versión real, metadatos del build y configuración activa, permite
 * copiar todo el bloque al portapapeles y conserva el diálogo abierto tras
 * copiar (el aviso se muestra con el [snackbar]).
 *
 * @param info Datos de la aplicación a mostrar.
 * @param onDismiss Callback para cerrar el diálogo.
 * @param onCopyResult Resultado del copiado (true = éxito) para avisar al usuario.
 * @param snackbar Host del aviso de copiado, anclado a la parte inferior.
 * @param actualizaciones Sección de actualizaciones (spec 0066); oculta en
 * builds de depuración (FR-011) vía `ActualizacionSeccionUi.mostrar`.
 */
@Composable
fun AppInfoDialog(
    info: AppInfo,
    onDismiss: () -> Unit,
    onCopyResult: (Boolean) -> Unit,
    snackbar: SnackbarHostState,
    actualizaciones: ActualizacionSeccionUi = ActualizacionSeccionUi(),
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = SCRIM_ALPHA))
                        .clickable(onClick = onDismiss),
            )
            Surface(
                modifier =
                    Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(24.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                shape = MaterialTheme.shapes.extraLarge,
                tonalElevation = 6.dp,
            ) {
                Column(Modifier.padding(24.dp)) {
                    Text(
                        text = info.appName,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Spacer(Modifier.height(12.dp))
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        InfoLine("Versión", info.version)
                        InfoLine("Número de compilación", info.versionCode.toString())
                        InfoLine("Identificador", info.applicationId)
                        InfoLine("Tipo de build", info.buildType)
                        InfoLine("Tema", info.theme)
                        InfoLine("Pantalla de arranque", info.startScreen)
                        if (!info.activeServerAlias.isNullOrBlank()) {
                            InfoLine("Servidor activo", info.activeServerAlias)
                        }
                        InfoLine("Desarrollador", info.developer)
                        InfoLine("Licencia", info.license)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Ver repositorio",
                            style =
                                MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.primary,
                                    textDecoration = TextDecoration.Underline,
                                ),
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .semantics {
                                        contentDescription = "Enlace al repositorio del código fuente"
                                    }
                                    .clickable { openUrl(context, info.repositoryUrl) },
                        )
                        if (actualizaciones.mostrar) {
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "Actualizaciones",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text =
                                    "La app puede consultar GitHub Releases para avisar de una " +
                                        "versión nueva (como mucho una vez al día al abrirla). Es una " +
                                        "consulta pública, sin iniciar sesión, que no envía datos " +
                                        "personales. Puedes desactivarla en Ajustes.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Spacer(Modifier.height(4.dp))
                            if (actualizaciones.estado is UpdateUiState.CheckingManual) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(Modifier.size(16.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Comprobando…", style = MaterialTheme.typography.bodyMedium)
                                }
                            } else {
                                TextButton(onClick = actualizaciones.onComprobarAhora) {
                                    Text("Comprobar ahora")
                                }
                            }
                            when (val estado = actualizaciones.estado) {
                                UpdateUiState.UpToDate ->
                                    Text(
                                        "Ya estás en la última versión",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )

                                is UpdateUiState.Available -> {
                                    Text(
                                        "Versión ${estado.release.version} disponible",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    TextButton(onClick = actualizaciones.onActualizar) {
                                        Text("Actualizar")
                                    }
                                }

                                is UpdateUiState.Error ->
                                    if (!estado.desdeDescarga) {
                                        Text(
                                            estado.mensaje,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }

                                else -> Unit
                            }
                            val errorManual = actualizaciones.manualError
                            if (errorManual != null &&
                                actualizaciones.estado !is UpdateUiState.Error
                            ) {
                                Text(
                                    errorManual,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = {
                                val copied =
                                    runCatching {
                                        clipboard.setText(AnnotatedString(info.toClipboardText()))
                                    }.isSuccess
                                onCopyResult(copied)
                            },
                            modifier =
                                Modifier.semantics {
                                    contentDescription = "Copiar información de la aplicación"
                                },
                        ) {
                            Text("Copiar información")
                        }
                        TextButton(
                            onClick = onDismiss,
                            modifier =
                                Modifier.semantics {
                                    contentDescription = "Cerrar diálogo de información"
                                },
                        ) {
                            Text("Cerrar")
                        }
                    }
                }
            }
            SnackbarHost(
                hostState = snackbar,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp),
            )
        }
    }
}

@Composable
private fun InfoLine(
    label: String,
    value: String,
) {
    Text(
        text = "$label: $value",
        style = MaterialTheme.typography.bodyMedium,
    )
    Spacer(Modifier.height(4.dp))
}

private fun openUrl(
    context: Context,
    url: String,
) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    } catch (_: Exception) {
        // Dispositivo sin navegador instalado — fallo silencioso
    }
}

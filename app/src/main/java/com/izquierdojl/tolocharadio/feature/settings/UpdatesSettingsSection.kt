package com.izquierdojl.tolocharadio.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Sección «Actualizaciones» (spec 0066, FR-009): interruptor de la
 * comprobación automática al abrir. La consulta es a GitHub Releases,
 * como mucho una vez al día, sin enviar datos personales; también puede
 * desactivarse viendo que no se hace ninguna petición al arrancar.
 *
 * Vive en su propio fichero para no engordar `SettingsScreen.kt`
 * (límite de funciones de Detekt).
 */
@Composable
internal fun UpdatesSettingsSection(
    autoCheckEnabled: Boolean,
    onAutoCheckChange: (Boolean) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Text("Actualizaciones", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(4.dp))
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Comprobar actualizaciones al abrir la app" }
                    .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Comprobar actualizaciones al abrir la app",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    "Al abrirla en frío se consulta GitHub Releases (como mucho una vez " +
                        "al día) para avisar de una versión nueva. Sin conexión no pasa nada; " +
                        "la descarga solo empieza si pulsas «Actualizar».",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = autoCheckEnabled,
                onCheckedChange = onAutoCheckChange,
                modifier =
                    Modifier.semantics {
                        contentDescription = "Cambiar comprobación automática de actualizaciones"
                    },
            )
        }
    }
}

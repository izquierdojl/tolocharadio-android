package com.izquierdojl.tolocharadio.feature.podcasts.share

import android.content.ActivityNotFoundException
import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import com.izquierdojl.tolocharadio.core.ui.components.LocalShare
import com.izquierdojl.tolocharadio.domain.podcasts.ShareKind
import com.izquierdojl.tolocharadio.feature.podcasts.lists.AddToListProvider

private const val TAG = "ShareProvider"

/** Proveedores raíz de las acciones de episodio: «Compartir» y «Añadir a lista». */
@Composable
fun EpisodeActionProviders(content: @Composable () -> Unit) {
    ShareProvider { AddToListProvider(content = content) }
}

/**
 * Proveedor raíz de «Compartir»: expone `LocalShare` a listas, hojas y
 * reproductor, y abre el panel del sistema cuando el ViewModel emite contenido
 * (spec 0076).
 */
@Composable
fun ShareProvider(
    viewModel: ShareViewModel = hiltViewModel(LocalActivity.current as ComponentActivity),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    CompositionLocalProvider(LocalShare provides viewModel::share) { content() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { share ->
            val title =
                when (share.kind) {
                    ShareKind.EPISODE -> "Compartir episodio"
                    ShareKind.PODCAST -> "Compartir podcast"
                }
            val send =
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, share.text)
                    putExtra(Intent.EXTRA_SUBJECT, share.subject)
                }
            try {
                context.startActivity(Intent.createChooser(send, title))
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "No se pudo abrir el panel para compartir", e)
                Toast.makeText(
                    context,
                    "No se pudo abrir el panel para compartir",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }
}

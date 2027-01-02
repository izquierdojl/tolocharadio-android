package com.izquierdojl.tolocharadio.feature.podcasts.share

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.hilt.navigation.compose.hiltViewModel
import com.izquierdojl.tolocharadio.core.ui.components.LocalShare
import com.izquierdojl.tolocharadio.domain.podcasts.ShareContent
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
 * reproductor, muestra el diálogo de enlace compartido y abre el panel del
 * sistema cuando el ViewModel emite contenido (spec 0076).
 */
@Composable
fun ShareProvider(
    viewModel: ShareViewModel = hiltViewModel(LocalActivity.current as ComponentActivity),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val linkUi by viewModel.linkUi.collectAsState()
    CompositionLocalProvider(LocalShare provides viewModel::share) { content() }
    ShareLinkDialog(
        ui = linkUi,
        actions =
            ShareLinkActions(
                onSelectDays = viewModel::selectDays,
                onSelectStart = viewModel::selectStart,
                onConfirm = viewModel::confirm,
                onShare = viewModel::shareCreated,
                onCopy = { url ->
                    clipboard.setText(AnnotatedString(url))
                    confirmCopy(context)
                },
                onEditServer = viewModel::requestEditServer,
                onDismiss = viewModel::dismiss,
            ),
    )
    LaunchedEffect(viewModel) {
        viewModel.events.collect { openChooser(context, it) }
    }
}

/** Desde Android 13 el sistema ya avisa al copiar. */
private fun confirmCopy(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, "Enlace copiado", Toast.LENGTH_SHORT).show()
    }
}

private fun openChooser(
    context: Context,
    share: ShareContent,
) {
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
        Toast.makeText(context, "No se pudo abrir el panel para compartir", Toast.LENGTH_SHORT).show()
    }
}

package com.izquierdojl.tolocharadio.feature.podcasts.downloads

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import com.izquierdojl.tolocharadio.core.ui.components.TolochaTestTags
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaTheme
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadRecord
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadStatus
import com.izquierdojl.tolocharadio.data.repo.DownloadKey
import com.izquierdojl.tolocharadio.domain.podcasts.DownloadItem
import com.izquierdojl.tolocharadio.domain.podcasts.DownloadLibrary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Pantalla «Descargas»: lista, acciones, selección y confirmación (spec 0064). */
class DownloadsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val deleted = mutableListOf<DownloadKey>()
    private val selected = mutableListOf<DownloadKey>()
    private var played = 0
    private var retried = 0
    private var deletedAll = false
    private var confirmed = false
    private var cancelled = false

    private fun item(
        id: Long,
        status: DownloadStatus = DownloadStatus.COMPLETE,
        activeServer: Boolean = true,
    ) = DownloadItem(
        record =
            DownloadRecord(
                serverId = if (activeServer) "s1" else "s2",
                episodeId = id,
                downloadManagerId = -1,
                status = status,
                localUri = null,
                updatedAt = id,
                podcastTitle = "Programa $id",
                sizeBytes = 5_000_000,
            ),
        title = "Episodio $id",
        serverName = if (activeServer) "Casa" else "Trabajo",
        onActiveServer = activeServer,
        progress = null,
    )

    private fun show(
        vararg items: DownloadItem,
        confirm: DeleteRequest? = null,
    ) {
        val state =
            if (items.isEmpty()) {
                DownloadsUiState.Empty
            } else {
                DownloadsUiState.Content(
                    DownloadLibrary(items.toList(), items.size * 5_000_000L),
                    emptySet(),
                )
            }
        compose.setContent {
            TolochaTheme {
                DownloadsContent(
                    state = state,
                    confirm = confirm,
                    playingId = null,
                    actions =
                        DownloadsActions(
                            onPlay = { played++ },
                            onRetry = { retried++ },
                            onDelete = { deleted += it },
                            onToggleSelection = { selected += it },
                            onDeleteSelected = {},
                            onDeleteAll = { deletedAll = true },
                            onClearSelection = {},
                            onConfirmDelete = { confirmed = true },
                            onCancelDelete = { cancelled = true },
                        ),
                )
            }
        }
    }

    @Test
    fun muestraDatosEstadoYTotal() {
        show(item(1), item(2, DownloadStatus.FAILED))

        compose.onNodeWithText("Episodio 1").assertIsDisplayed()
        compose.onNodeWithText("Programa 1").assertIsDisplayed()
        compose.onNodeWithText("Descargada", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Fallida", substring = true).assertIsDisplayed()
        compose.onNodeWithText("2 descargas", substring = true).assertIsDisplayed()
    }

    @Test
    fun sinDescargasExplicaComoDescargar() {
        show()

        compose.onNodeWithText("No tienes descargas", substring = true).assertIsDisplayed()
    }

    @Test
    fun cienElementosAparecenEnMenosDeUnSegundo() {
        val start = System.currentTimeMillis()
        show(*Array(100) { item(it + 1L) })
        compose.onNodeWithText("Episodio 1").assertIsDisplayed()
        val elapsed = System.currentTimeMillis() - start

        assertTrue("Tardó $elapsed ms", elapsed < 1_000)
        compose.onNodeWithTag(TolochaTestTags.DOWNLOADS_LIST).performScrollToNode(hasText("Episodio 100"))
        compose.onNodeWithText("Episodio 100").assertIsDisplayed()
    }

    @Test
    fun cadaEstadoOfreceSuAccion() {
        show(item(1), item(2, DownloadStatus.FAILED), item(3, activeServer = false))

        compose.onNodeWithContentDescription("Reproducir Episodio 1").performClick()
        compose.onNodeWithContentDescription("Reintentar Episodio 2").performClick()
        compose.onNodeWithContentDescription("Reproducir Episodio 3").assertDoesNotExist()
        compose.onNodeWithText("Servidor: Trabajo").assertIsDisplayed()
        compose.onNodeWithContentDescription("Eliminar Episodio 3").performClick()

        assertEquals(1, played)
        assertEquals(1, retried)
        assertEquals(listOf(DownloadKey("s2", 3)), deleted)
    }

    @Test
    fun pulsacionLargaSeleccionaYHayEliminarTodas() {
        show(item(1))

        compose.onNodeWithText("Episodio 1").performTouchInput { longClick() }
        compose.onNodeWithContentDescription("Eliminar todas").performClick()

        assertEquals(listOf(DownloadKey("s1", 1)), selected)
        assertTrue(deletedAll)
    }

    @Test
    fun laConfirmacionAvisaYPermiteCancelar() {
        show(item(1), confirm = DeleteRequest(setOf(DownloadKey("s1", 1)), 1, 5_000_000, stopsPlayback = true))

        compose.onNodeWithText("Se detendrá la reproducción.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Cancelar").performClick()
        compose.onNodeWithText("Eliminar").performClick()

        assertTrue(cancelled)
        assertTrue(confirmed)
    }
}

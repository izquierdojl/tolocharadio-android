package com.izquierdojl.tolocharadio.feature.podcasts.lists

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaTheme
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastListSummary
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * Flujo crítico «Añadir a lista» (spec 0065, US3): marcar, desmarcar y
 * crear una lista nueva desde la hoja de un episodio.
 */
class AddToListSheetTest {
    @get:Rule
    val compose = createComposeRule()

    private fun row(
        id: Long,
        name: String,
        contains: Boolean,
    ): AddToListRow {
        val summary = PodcastListSummary(id = id, name = name, revision = 1, episodeCount = if (contains) 1 else 0)
        return AddToListRow(summary, contains)
    }

    private fun show(
        initial: AddToListUi,
        onToggle: (Long) -> Unit = {},
        onCreate: suspend (String, String) -> ListFormResult = { _, _ -> ListFormResult.Done },
        message: String? = null,
    ) {
        compose.setContent {
            var ui by remember { mutableStateOf(initial) }
            TolochaTheme {
                AddToListSheet(
                    ui = ui,
                    message = message,
                    onToggle = { id ->
                        onToggle(id)
                        val toggledRows = ui.rows.map { if (it.list.id == id) it.copy(contains = !it.contains) else it }
                        ui = ui.copy(rows = toggledRows)
                    },
                    onCreate = onCreate,
                    onRetry = {},
                    onDismiss = {},
                )
            }
        }
    }

    private val episode = PodcastEpisode(9, 7, "Episodio 9")

    private fun ready(vararg rows: AddToListRow) = AddToListUi(episode = episode, status = AddToListStatus.READY, rows = rows.toList())

    @Test
    fun marcaYDesmarcaUnaLista() {
        val toggled = mutableListOf<Long>()
        show(ready(row(1, "Para el coche", contains = false)), onToggle = { toggled += it })

        compose.onNodeWithText("Para el coche").assertIsDisplayed()
        compose.onNodeWithContentDescription("No incluida").assertIsDisplayed()

        compose.onNodeWithText("Para el coche").performClick()
        compose.onNodeWithContentDescription("Incluida").assertIsDisplayed()

        compose.onNodeWithText("Para el coche").performClick()
        compose.onNodeWithContentDescription("No incluida").assertIsDisplayed()
        assertEquals(listOf(1L, 1L), toggled)
    }

    @Test
    fun creaUnaListaNuevaDesdeLaHoja() {
        var created: Pair<String, String>? = null
        show(
            ready(row(1, "A", contains = false)),
            onCreate = { name, description ->
                created = name to description
                ListFormResult.Done
            },
        )

        compose.onNodeWithText("Nueva lista").performClick()
        compose.onNodeWithText("Nombre").performTextInput("Viajes")
        compose.onNodeWithText("Crear y añadir").performClick()

        compose.waitForIdle()
        assertEquals("Viajes" to "", created)
    }

    @Test
    fun sinConexionNoPermiteCrearYAvisa() {
        show(ready(row(1, "A", false)).copy(offline = true))

        compose.onNodeWithText("Sin conexión. Puede estar desactualizado.").assertIsDisplayed()
    }
}

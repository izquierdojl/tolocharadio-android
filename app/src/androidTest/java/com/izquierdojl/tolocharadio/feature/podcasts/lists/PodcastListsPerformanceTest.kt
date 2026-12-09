package com.izquierdojl.tolocharadio.feature.podcasts.lists

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.izquierdojl.tolocharadio.core.ui.components.TolochaTestTags
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaTheme
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastListSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val MANY_LISTS = 200
private const val RENDER_BUDGET_MS = 2_000L

/**
 * Rendimiento y pasos del índice «Listas» (spec 0065, SC-001, SC-002 y
 * SC-007): con muchas listas se muestra y se desplaza sin esperas, abrir una
 * lista es un toque y crear una exige dos.
 */
class PodcastListsPerformanceTest {
    @get:Rule
    val compose = createComposeRule()

    private fun ui(count: Int) =
        PodcastListsUi(
            status = PodcastListsStatus.READY,
            favoritesCount = 3,
            downloadsCount = 2,
            lists = (1..count).map { PodcastListSummary(it.toLong(), "Lista $it", revision = 1, episodeCount = it) },
        )

    private fun show(
        ui: PodcastListsUi,
        actions: PodcastListsActions,
    ) {
        compose.setContent { TolochaTheme { PodcastListsContent(ui = ui, actions = actions) } }
    }

    private fun actions(
        onOpenList: (PodcastListSummary) -> Unit = {},
        onCreate: suspend (String, String) -> ListFormResult = { _, _ -> ListFormResult.Done },
    ) = PodcastListsActions(
        onOpenFavorites = {},
        onOpenDownloads = {},
        onOpenList = onOpenList,
        onRetry = {},
        onCreate = onCreate,
    )

    @Test
    fun muchasListasSeMuestranYSeDesplazanSinEsperas() {
        val start = System.nanoTime()
        show(ui(MANY_LISTS), actions())
        compose.onNodeWithTag(TolochaTestTags.LISTS_INDEX).assertIsDisplayed()
        compose.onNodeWithText("Lista 1").assertIsDisplayed()
        val elapsedMs = (System.nanoTime() - start) / 1_000_000

        compose
            .onNode(hasScrollAction())
            .performScrollToNode(hasTestTag("${TolochaTestTags.LISTS_CUSTOM_ROW}-$MANY_LISTS"))
        compose.onNodeWithText("Lista $MANY_LISTS").assertIsDisplayed()
        assertTrue("Render de $elapsedMs ms", elapsedMs < RENDER_BUDGET_MS)
    }

    @Test
    fun abrirUnaListaEsUnSoloToque() {
        val opened = mutableListOf<Long>()
        show(ui(3), actions(onOpenList = { opened += it.id }))

        compose.onNodeWithText("Lista 2").performClick()

        assertEquals(listOf(2L), opened)
    }

    @Test
    fun crearUnaListaSonDosToquesYUnNombre() {
        var created: String? = null
        show(
            ui(1),
            actions(
                onCreate = { name, _ ->
                    created = name
                    ListFormResult.Done
                },
            ),
        )

        compose.onNodeWithContentDescription("Nueva lista").performClick()
        compose.onNodeWithText("Nombre").performTextInput("Viajes")
        compose.onNodeWithText("Crear").performClick()

        compose.waitForIdle()
        assertEquals("Viajes", created)
    }
}

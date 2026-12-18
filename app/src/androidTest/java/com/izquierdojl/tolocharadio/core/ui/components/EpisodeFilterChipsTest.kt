package com.izquierdojl.tolocharadio.core.ui.components

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaTheme
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodeFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class EpisodeFilterChipsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun muestraLasCuatroOpcionesYNotificaLaSeleccion() {
        var selected: EpisodeFilter? = null
        compose.setContent {
            TolochaTheme {
                EpisodeFilterChips(
                    selected = EpisodeFilter.ALL,
                    onSelect = { selected = it },
                )
            }
        }

        compose.onNodeWithTag(TolochaTestTags.EPISODE_FILTER_CHIPS, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Todos").assertIsSelected()
        compose.onNodeWithText("Sin empezar").assertIsDisplayed()
        compose.onNodeWithText("En progreso").assertIsDisplayed()
        compose.onNodeWithText("Completados").assertIsDisplayed()

        compose.onNodeWithText("Sin empezar").performClick()

        assertEquals(EpisodeFilter.UNPLAYED, selected)
    }

    @Test
    fun elVacioFiltradoMuestraMensajeYVerTodos() {
        var shownAll = false
        compose.setContent {
            TolochaTheme {
                EpisodeFilterEmptyState(onShowAll = { shownAll = true })
            }
        }

        compose.onNodeWithTag(TolochaTestTags.EPISODE_FILTER_EMPTY, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("No hay episodios para este filtro").assertIsDisplayed()
        compose.onAllNodesWithTag(TolochaTestTags.EPISODE_PLAYED_BADGE, useUnmergedTree = true).assertCountEquals(0)

        compose.onNodeWithText("Ver todos").performClick()

        assertTrue(shownAll)
    }
}

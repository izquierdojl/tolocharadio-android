package com.izquierdojl.tolocharadio.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.izquierdojl.tolocharadio.core.ui.components.TolochaTestTags
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaTheme
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodeFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Regresión del bug 0043: con poco alto disponible, el contenido de
 * Configuración debe poder desplazarse hasta "Acerca de"; «Gráficas» ya no
 * se ofrece aquí (FR-028).
 */
class SettingsContentTest {
    @get:Rule
    val compose = createComposeRule()

    private fun content(onAbout: () -> Unit = {}) {
        compose.setContent {
            TolochaTheme {
                Box(Modifier.fillMaxWidth().height(320.dp)) {
                    SettingsContent(
                        ui = SettingsUi(),
                        actions =
                            SettingsActions(
                                onAbout = onAbout,
                            ),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    @Test
    fun conPocoAltoSePuedeLlegarAAcercaDeYSinGraficas() {
        var about = false
        content(onAbout = { about = true })

        compose.onNodeWithText("Gráficas").assertDoesNotExist()
        compose.onNodeWithText("Acerca de").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(about)
    }

    @Test
    fun elSelectorDeFiltroPorDefectoMuestraOpcionesYSelecciona() {
        var selected: EpisodeFilter? = null
        compose.setContent {
            TolochaTheme {
                SettingsContent(
                    ui = SettingsUi(defaultEpisodeFilter = EpisodeFilter.UNPLAYED),
                    actions =
                        SettingsActions(
                            onDefaultEpisodeFilterChange = { selected = it },
                        ),
                )
            }
        }

        compose.onNodeWithTag(TolochaTestTags.DEFAULT_EPISODE_FILTER).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Filtro de episodios por defecto").assertIsDisplayed()
        compose.onNodeWithText("Se aplica al abrir Inicio y los episodios de tus suscripciones.").assertIsDisplayed()
        listOf("Todos", "Sin empezar", "En progreso", "Completados").forEach { label ->
            compose.onNodeWithText(label).assertExists()
        }
        compose.onNodeWithText("Sin empezar").assertIsSelected()

        compose.onNodeWithText("Completados").performClick()

        assertEquals(EpisodeFilter.COMPLETED, selected)
    }
}

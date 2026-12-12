package com.izquierdojl.tolocharadio.core.ui.navigation

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaTheme
import org.junit.Rule
import org.junit.Test

/** Barra de podcast con «Listas» (spec 0065, US1, FR-001 y FR-021). */
class PodcastBottomBarTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(
        route: String,
        fontScale: Float = 1f,
        dests: List<BottomDest> = PODCAST_DESTS,
    ) {
        compose.setContent {
            TolochaTheme {
                CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = fontScale)) {
                    TolochaNavigationBar(currentRoute = route, onNavigate = {}, dests = dests)
                }
            }
        }
    }

    @Test
    fun muestraListasYNoFavoritos() {
        show(Routes.PODCAST_HOME)

        compose.onNodeWithText("Listas").assertIsDisplayed()
        compose.onNodeWithText("Favoritos").assertDoesNotExist()
    }

    @Test
    fun listasQuedaSeleccionadaEnFavoritosYDescargas() {
        var route by mutableStateOf(Routes.PODCAST_FAVORITES)
        compose.setContent {
            TolochaTheme {
                TolochaNavigationBar(currentRoute = route, onNavigate = {}, dests = PODCAST_DESTS)
            }
        }
        listOf(Routes.PODCAST_FAVORITES, Routes.DOWNLOADS, Routes.PODCAST_LISTS).forEach {
            route = it
            compose.waitForIdle()
            compose.onNodeWithText("Listas").assertIsSelected()
        }
    }

    @Test
    fun cincoDestinosSinRecortesConLetraGrande() {
        show(Routes.PODCAST_HOME, fontScale = 2f)

        listOf("Inicio", "Descubrir", "Suscripciones", "Cola", "Listas").forEach {
            compose.onNodeWithText(it).assertExists()
        }
    }

    @Test
    fun laBarraDeRadioConservaFavoritos() {
        show(Routes.EXPLORE, dests = BOTTOM_DESTS)

        compose.onNodeWithText("Favoritos").assertIsDisplayed()
        compose.onNodeWithText("Listas").assertDoesNotExist()
    }
}

package com.izquierdojl.tolocharadio.core.ui.components

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaTheme
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSearchResult
import org.junit.Rule
import org.junit.Test

/** Línea de actividad de Descubrir (spec 0065, US4, FR-017 a FR-020). */
class PodcastActivityMetaTest {
    @get:Rule
    val compose = createComposeRule()

    private val day = 24L * 60 * 60 * 1000
    private val now = 1_800_000_000_000L

    private fun result(
        latest: Long? = null,
        count: Int? = null,
        frequency: String? = null,
    ) = PodcastSearchResult(
        title = "Programa",
        feedUrl = "https://example.org/feed.xml",
        latestEpisodeAt = latest,
        episodeCount = count,
        estimatedFrequency = frequency,
    )

    private fun show(
        result: PodcastSearchResult,
        fontScale: Float = 1f,
    ) {
        compose.setContent {
            TolochaTheme {
                CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = fontScale)) {
                    PodcastActivityMeta(result = result, now = now)
                }
            }
        }
    }

    @Test
    fun muestraFechaAntiguedadEpisodiosYFrecuencia() {
        show(result(latest = now - 6 * day, count = 120, frequency = "weekly"))

        compose.onNodeWithText("hace 6 días", substring = true).assertIsDisplayed()
        compose.onNodeWithText("120 episodios").assertIsDisplayed()
        compose.onNodeWithText("~semanal").assertIsDisplayed()
    }

    @Test
    fun omiteSoloElDatoQueFalta() {
        show(result(count = 1))

        compose.onNodeWithText("1 episodio").assertIsDisplayed()
        compose.onNodeWithText("Últ. episodio", substring = true).assertDoesNotExist()
        compose.onNodeWithText("~", substring = true).assertDoesNotExist()
    }

    @Test
    fun sinDatosNoDibujaNada() {
        show(result())

        compose.onNodeWithText("null", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Últ. episodio", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Sin actividad reciente").assertDoesNotExist()
    }

    @Test
    fun destacaLaInactividadTrasUnAnio() {
        show(result(latest = now - 400 * day, count = 10, frequency = "sporadic"))

        compose.onNodeWithText("Sin actividad reciente").assertIsDisplayed()
        compose.onNodeWithText("~esporádico").assertIsDisplayed()
    }

    @Test
    fun sinAvisoDeInactividadSiEsReciente() {
        show(result(latest = now - 30 * day, count = 10))

        compose.onNodeWithText("Sin actividad reciente").assertDoesNotExist()
    }

    @Test
    fun conLetraGrandeSigueVisible() {
        show(result(latest = now - 6 * day, count = 120, frequency = "several-per-week"), fontScale = 2f)

        compose.onNodeWithText("~varias veces por semana").assertIsDisplayed()
        compose.onNodeWithText("120 episodios").assertIsDisplayed()
    }
}

package com.izquierdojl.tolocharadio.feature.podcasts.queue

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import com.izquierdojl.tolocharadio.core.ui.components.TolochaTestTags
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaTheme
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisodeProgress
import com.izquierdojl.tolocharadio.feature.podcasts.EpisodePlayerUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class QueueScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val current =
        PodcastEpisode(
            id = 1L,
            podcastId = 7L,
            title = "Episodio en curso",
            durationSec = 1_800L,
            progress = PodcastEpisodeProgress(positionSec = 300L, durationSec = 1_800L),
        )
    private val pending =
        PodcastEpisode(
            id = 2L,
            podcastId = 7L,
            title = "Pendiente",
            durationSec = 1_200L,
        )

    private var played: PodcastEpisode? = null
    private var toggled = 0
    private var removed: Long? = null
    private var opened = false
    private var cleared = false

    private fun playerUi(
        playing: Boolean = true,
        positionMs: Long = 60_000L,
        durationMs: Long = 1_800_000L,
    ) = EpisodePlayerUi(
        episode = current,
        playing = playing,
        positionMs = positionMs,
        durationMs = durationMs,
    )

    private fun queue(
        items: List<PodcastEpisode> = listOf(pending),
        episode: PodcastEpisode? = current,
    ) = QueueUiState.Content(items = items, revision = 1L, limit = 200, current = episode)

    private fun content(
        state: QueueUiState,
        playerUi: EpisodePlayerUi = playerUi(),
    ) {
        compose.setContent {
            TolochaTheme {
                QueueScreenContent(
                    state = state,
                    playerUi = playerUi,
                    podcastFor = { null },
                    actions =
                        QueueActions(
                            onPlay = { played = it },
                            onToggle = { toggled++ },
                            onRemove = { removed = it },
                            onMove = { _, _ -> },
                            onCommit = {},
                            onClear = { cleared = true },
                            onRetry = {},
                            onOpenFullPlayer = { opened = true },
                        ),
                )
            }
        }
    }

    @Test
    fun muestraEnReproduccionYAContinuacionNumeradaSinDuplicar() {
        content(queue(items = listOf(pending, pending.copy(id = 3L, title = "Otro"))))

        compose.onNodeWithText("En reproducción").assertIsDisplayed()
        compose.onNodeWithText("A continuación").assertIsDisplayed()
        compose.onAllNodesWithText("Episodio en curso").assertCountEquals(1)
        compose.onAllNodesWithTag(TolochaTestTags.QUEUE_POSITION, useUnmergedTree = true).assertCountEquals(2)
        compose.onNodeWithText("1", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("2", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun laCabeceraNoTieneAsaDeArrastre() {
        content(queue(items = emptyList()))

        compose.onAllNodesWithContentDescription("Arrastrar para reordenar").assertCountEquals(0)
    }

    @Test
    fun soloConEpisodioEnReproduccionAvisaDeQueNoHayMas() {
        content(queue(items = emptyList()))

        compose.onNodeWithTag(TolochaTestTags.QUEUE_NOW_PLAYING).assertIsDisplayed()
        compose.onNodeWithText("No hay más episodios en cola").assertIsDisplayed()
        compose.onNodeWithText("Vaciar cola").assertDoesNotExist()
    }

    @Test
    fun sinEpisodioEnReproduccionSoloMuestraLaLista() {
        content(queue(episode = null))

        compose.onNodeWithTag(TolochaTestTags.QUEUE_NOW_PLAYING).assertDoesNotExist()
        compose.onNodeWithText("En reproducción").assertDoesNotExist()
        compose.onNodeWithText("Pendiente").assertIsDisplayed()
    }

    @Test
    fun colaVaciaMuestraSuAviso() {
        content(QueueUiState.Empty)

        compose.onNodeWithText("Cola vacía").assertIsDisplayed()
    }

    @Test
    fun pausadoSigueEnCabeceraConBotonDeReproducir() {
        content(queue(), playerUi = playerUi(playing = false, positionMs = 120_000L))

        compose.onNodeWithText("En reproducción").assertIsDisplayed()
        compose.onNodeWithText("2:00").assertIsDisplayed()
        compose.onNodeWithContentDescription("Reproducir").performClick()
        assertEquals(1, toggled)
    }

    @Test
    fun sinCargarMuestraLaPosicionGuardadaYSeReproduce() {
        content(queue(), playerUi = EpisodePlayerUi())

        compose.onNodeWithText("5:00").assertIsDisplayed()
        compose.onNodeWithContentDescription("Reproducir").performClick()
        assertEquals(1L, played?.id)
    }

    @Test
    fun quitarDesdeLaCabecera() {
        content(queue())

        compose.onNodeWithContentDescription("Quitar episodio en reproducción").performClick()
        assertEquals(1L, removed)
    }

    @Test
    fun vaciarLaCola() {
        content(queue())

        compose.onNodeWithText("Vaciar cola").performClick()
        assertTrue(cleared)
    }

    @Test
    fun duracionDesconocidaNoInventaTotalNiBarra() {
        content(queue(items = emptyList()), playerUi = playerUi(durationMs = 0L))

        compose.onNodeWithContentDescription("Avance del episodio").assertDoesNotExist()
        compose.onAllNodesWithText("30:00").assertCountEquals(0)
    }

    @Test
    fun tocarElBloqueCargadoAbreElReproductorCompleto() {
        content(queue(items = emptyList()))

        compose.onNodeWithTag(TolochaTestTags.QUEUE_NOW_PLAYING).performClick()
        assertTrue(opened)
    }

    @Test
    fun elBloqueSigueVisibleAlDesplazarLosPendientes() {
        val many = List(20) { index -> pending.copy(id = 100L + index, title = "Pendiente $index") }
        content(queue(items = many))

        compose.onNodeWithTag(TolochaTestTags.QUEUE_LIST).performScrollToIndex(19)
        compose.onNodeWithTag(TolochaTestTags.QUEUE_NOW_PLAYING).assertIsDisplayed()
    }

    @Test
    fun muestraDuracionYRestanteEnLaFila() {
        val inProgress =
            pending.copy(
                durationSec = 300L,
                progress = PodcastEpisodeProgress(positionSec = 120L, durationSec = 300L),
            )
        content(queue(items = listOf(inProgress)))

        compose.onNodeWithText("05:00", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Quedan 3 min", substring = true).assertIsDisplayed()
    }

    @Test
    fun noMuestraRestanteSiElEpisodioEstaCompletado() {
        val completed =
            pending.copy(
                durationSec = 300L,
                progress = PodcastEpisodeProgress(positionSec = 120L, durationSec = 300L, completed = true),
            )
        content(queue(items = listOf(completed)))

        compose.onNodeWithText("Quedan", substring = true).assertDoesNotExist()
    }

    @Test
    fun muestraInsigniaEnColaYEnReproduccionSoloSiEstanCompletados() {
        val completedCurrent =
            current.copy(
                progress =
                    PodcastEpisodeProgress(
                        positionSec = 1_800L,
                        durationSec = 1_800L,
                        completed = true,
                    ),
            )
        val completedPending =
            pending.copy(
                durationSec = 300L,
                progress =
                    PodcastEpisodeProgress(
                        positionSec = 300L,
                        durationSec = 300L,
                        completed = true,
                    ),
            )
        content(queue(items = listOf(completedPending), episode = completedCurrent))

        compose.onAllNodesWithTag(TolochaTestTags.EPISODE_PLAYED_BADGE, useUnmergedTree = true).assertCountEquals(2)
    }

    @Test
    fun noMuestraMetadatosSiLaDuracionEsDesconocida() {
        val unknown = pending.copy(durationSec = null, progress = null)
        content(queue(items = listOf(unknown)))

        compose.onNodeWithTag(TolochaTestTags.QUEUE_EPISODE_META).assertDoesNotExist()
    }

    @Test
    fun indicaMenosDeUnMinutoCuandoQuedaPoco() {
        val almostDone =
            pending.copy(
                durationSec = 301L,
                progress = PodcastEpisodeProgress(positionSec = 242L, durationSec = 301L),
            )
        content(queue(items = listOf(almostDone)))

        compose.onNodeWithText("Queda menos de 1 min", substring = true).assertIsDisplayed()
    }
}

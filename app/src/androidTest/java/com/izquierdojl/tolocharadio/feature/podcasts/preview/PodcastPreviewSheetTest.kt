package com.izquierdojl.tolocharadio.feature.podcasts.preview

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.izquierdojl.tolocharadio.core.ui.components.TolochaTestTags
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaTheme
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisodeProgress
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.feature.podcasts.EpisodePlayerUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PodcastPreviewSheetTest {
    @get:Rule
    val compose = createComposeRule()

    private val podcast =
        PodcastSummary(
            id = 7L,
            feedUrl = "https://feed.example/podcast.xml",
            title = "Podcast de prueba",
            author = "Autor de prueba",
            description = "Una descripción breve del podcast.",
        )

    private fun episode(
        id: Long,
        progress: PodcastEpisodeProgress? = null,
        publishedAt: Long? = null,
    ) = PodcastEpisode(
        id = id,
        podcastId = 7L,
        title = "Episodio $id",
        publishedAt = publishedAt,
        durationSec = 1_800L,
        progress = progress,
    )

    private fun ready(
        episodes: List<PodcastEpisode> = listOf(episode(1)),
        subscribed: Boolean = false,
        subscribing: Boolean = false,
        feedback: PreviewFeedback? = null,
    ) = PodcastPreviewUi.Ready(
        feedUrl = podcast.feedUrl,
        podcast = podcast.copy(isSubscribed = subscribed),
        episodes = episodes,
        subscribed = subscribed,
        subscribing = subscribing,
        feedback = feedback,
    )

    private fun content(
        ui: PodcastPreviewUi,
        playerUi: EpisodePlayerUi = EpisodePlayerUi(),
        onDismiss: () -> Unit = {},
        onRetry: () -> Unit = {},
        onSubscribe: () -> Unit = {},
        onOpenShow: (Long) -> Unit = {},
        onEpisodeAction: (PodcastEpisode) -> Unit = {},
    ) {
        compose.setContent {
            TolochaTheme {
                PodcastPreviewContent(
                    ui = ui,
                    playerUi = playerUi,
                    onDismiss = onDismiss,
                    onRetry = onRetry,
                    onSubscribe = onSubscribe,
                    onOpenShow = onOpenShow,
                    onEpisodeAction = onEpisodeAction,
                )
            }
        }
    }

    @Test
    fun loading_muestraIndicadorYCierreAccesible() {
        var closed = false
        content(PodcastPreviewUi.Loading(podcast.feedUrl), onDismiss = { closed = true })

        compose.onNodeWithTag(TolochaTestTags.PODCAST_PREVIEW_SHEET).assertIsDisplayed()
        compose.onNodeWithTag(TolochaTestTags.PODCAST_PREVIEW_LOADING).assertIsDisplayed()
        compose.onNodeWithText("Cargando podcast…").assertIsDisplayed()
        compose.onNodeWithContentDescription("Cerrar previsualización").performClick()
        assertTrue(closed)
    }

    @Test
    fun ready_muestraMetadatosYComoMaximoDiezEpisodios() {
        content(ready(episodes = (1..12L).map { episode(it) }))

        compose.onNodeWithText("Podcast de prueba").assertIsDisplayed()
        compose.onNodeWithText("Autor de prueba").assertIsDisplayed()
        compose.onNodeWithText("Una descripción breve del podcast.").assertIsDisplayed()
        compose.onNodeWithText("Últimos episodios").assertIsDisplayed()
        compose
            .onAllNodesWithTag(TolochaTestTags.PODCAST_PREVIEW_EPISODE)
            .assertCountEquals(10)
        compose.onNodeWithText("Episodio 10").assertExists()
        compose.onNodeWithText("Episodio 11").assertDoesNotExist()
    }

    @Test
    fun ready_listaVaciaMuestraEstadoVacio() {
        content(ready(episodes = emptyList()))

        compose.onNodeWithText("Todavía no hay episodios disponibles.").assertIsDisplayed()
        compose.onAllNodesWithTag(TolochaTestTags.PODCAST_PREVIEW_EPISODE).assertCountEquals(0)
    }

    @Test
    fun filaMuestraFechaDuracionProgresoYSoloLaAccionDeReproduccion() {
        val publishedAt = 1_760_000_000_000L
        val expectedDate = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(publishedAt))
        content(
            ready(
                episodes =
                    listOf(
                        episode(
                            1,
                            publishedAt = publishedAt,
                            progress = PodcastEpisodeProgress(positionSec = 300L, durationSec = 1_800L),
                        ),
                    ),
            ),
        )

        compose.onNodeWithText("Episodio 1").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(expectedDate, substring = true).assertIsDisplayed()
        compose.onNodeWithText("30:00", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Reproducir").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Añadir a favoritos").assertDoesNotExist()
        compose.onNodeWithContentDescription("Descargar").assertDoesNotExist()
        compose.onNodeWithContentDescription("Abrir ficha").assertDoesNotExist()
        compose.onNodeWithText("Añadir al final").assertDoesNotExist()
    }

    @Test
    fun filaConProgresoCompletadoMuestraInsigniaAccesible() {
        content(
            ready(
                episodes =
                    listOf(
                        episode(
                            1,
                            progress = PodcastEpisodeProgress(positionSec = 1_800L, durationSec = 1_800L, completed = true),
                        ),
                    ),
            ),
        )

        compose.onNodeWithTag(TolochaTestTags.EPISODE_PLAYED_BADGE, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Reproducido", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Completado").assertDoesNotExist()
    }

    @Test
    fun filaSinEmpezarOEnProgresoNoMuestraInsignia() {
        content(
            ready(
                episodes =
                    listOf(
                        episode(1),
                        episode(2, progress = PodcastEpisodeProgress(positionSec = 300L, durationSec = 1_800L)),
                    ),
            ),
        )

        compose.onAllNodesWithTag(TolochaTestTags.EPISODE_PLAYED_BADGE, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun accionDeFilaCambiaEntreReproducirPausarYReintentar() {
        val played = mutableListOf<Long>()
        val player = mutableStateOf(EpisodePlayerUi())
        compose.setContent {
            TolochaTheme {
                PodcastPreviewContent(
                    ui = ready(episodes = listOf(episode(1))),
                    playerUi = player.value,
                    onDismiss = {},
                    onEpisodeAction = { played += it.id },
                )
            }
        }

        compose.onNodeWithContentDescription("Reproducir").performScrollTo().performClick()
        assertEquals(listOf(1L), played)

        compose.runOnIdle {
            player.value = EpisodePlayerUi(episode = episode(1), playing = true)
        }
        compose.onNodeWithContentDescription("Pausar").performScrollTo().performClick()
        assertEquals(listOf(1L, 1L), played)

        compose.runOnIdle {
            player.value = EpisodePlayerUi(episode = episode(1), playing = false, failed = true)
        }
        compose.onNodeWithContentDescription("Reintentar").performScrollTo().performClick()
        assertEquals(listOf(1L, 1L, 1L), played)
    }

    @Test
    fun suscripcion_muestraEstadosYFeedbackYNoEjecutaBaja() {
        var subscribeCalls = 0
        val state = mutableStateOf<PodcastPreviewUi>(ready())
        compose.setContent {
            TolochaTheme {
                PodcastPreviewContent(
                    ui = state.value,
                    playerUi = EpisodePlayerUi(),
                    onDismiss = {},
                    onSubscribe = { subscribeCalls++ },
                )
            }
        }

        compose.onNodeWithText("Suscribirse").performScrollTo().assertIsEnabled().performClick()
        assertEquals(1, subscribeCalls)

        compose.runOnIdle {
            state.value =
                ready(
                    subscribing = true,
                    feedback = PreviewFeedback("Te has suscrito a Podcast de prueba.", false),
                )
        }
        compose.onNodeWithText("Suscribiendo…").assertIsNotEnabled()
        compose.onNodeWithText("Te has suscrito a Podcast de prueba.").assertIsDisplayed()

        compose.runOnIdle {
            state.value = ready(subscribed = true, feedback = PreviewFeedback("Sin conexión", true))
        }
        compose.onNodeWithText("Suscrito").assertIsNotEnabled()
        compose.onNodeWithText("Sin conexión").assertIsDisplayed()
        assertEquals(1, subscribeCalls)
    }

    @Test
    fun verTodos_apareceEnReadyYDevuelveElId() {
        var opened: Long? = null
        content(ready(), onOpenShow = { opened = it })

        compose.onNodeWithText("Ver todos").performScrollTo().performClick()
        assertEquals(7L, opened)
    }

    @Test
    fun verTodos_noApareceEnLoadingNiError() {
        val state = mutableStateOf<PodcastPreviewUi>(PodcastPreviewUi.Loading(podcast.feedUrl))
        compose.setContent {
            TolochaTheme {
                PodcastPreviewContent(
                    ui = state.value,
                    playerUi = EpisodePlayerUi(),
                    onDismiss = {},
                    onRetry = {},
                )
            }
        }
        compose.onNodeWithText("Ver todos").assertDoesNotExist()

        compose.runOnIdle {
            state.value = PodcastPreviewUi.Error(podcast.feedUrl, "Feed caído")
        }
        compose.onNodeWithText("Ver todos").assertDoesNotExist()
    }

    @Test
    fun error_muestraMensajeReintentarYCerrar() {
        var retried = 0
        var dismissed = 0
        content(
            PodcastPreviewUi.Error(podcast.feedUrl, "Feed caído"),
            onRetry = { retried++ },
            onDismiss = { dismissed++ },
        )

        compose.onNodeWithTag(TolochaTestTags.PODCAST_PREVIEW_ERROR).assertIsDisplayed()
        compose.onNodeWithText("No se pudo cargar el podcast").assertIsDisplayed()
        compose.onNodeWithText("Feed caído").assertIsDisplayed()
        compose.onNodeWithText("Reintentar").performClick()
        assertEquals(1, retried)
        compose.onNodeWithText("Cerrar").performClick()
        assertEquals(1, dismissed)
        compose.onNodeWithContentDescription("Cerrar previsualización").performClick()
        assertEquals(2, dismissed)
    }
}

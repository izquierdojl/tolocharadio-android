package com.izquierdojl.tolocharadio.feature.podcasts.preview

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.izquierdojl.tolocharadio.core.ui.components.TolochaTestTags
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaTheme
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSearchResult
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.feature.podcasts.DiscoverUi
import com.izquierdojl.tolocharadio.feature.podcasts.EpisodePlayerUi
import com.izquierdojl.tolocharadio.feature.podcasts.TopChartsUi
import com.izquierdojl.tolocharadio.feature.podcasts.discover.DiscoverContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PodcastPreviewFlowTest {
    @get:Rule
    val compose = createComposeRule()

    private val result =
        PodcastSearchResult(
            title = "Podcast tarjeta",
            author = "Autor tarjeta",
            feedUrl = "https://feed.example/podcast.xml",
        )
    private val podcast =
        PodcastSummary(
            id = 7L,
            feedUrl = result.feedUrl,
            title = "Podcast en previsualización",
        )
    private val episode = PodcastEpisode(id = 1L, podcastId = 7L, title = "Episodio 1", durationSec = 1_800L)

    @Test
    fun flujoDeDescubrirAPrevisualizacionYCierreConservaLaTarjetaYLaReproduccion() {
        val preview = mutableStateOf<PodcastPreviewUi>(PodcastPreviewUi.Closed)
        val player = mutableStateOf(EpisodePlayerUi(episode = episode, playing = true))
        var subscribeCalls = 0
        var episodeActions = 0
        var openedShow: Long? = null

        compose.setContent {
            TolochaTheme {
                Box(Modifier.fillMaxSize()) {
                    DiscoverContent(
                        ui =
                            DiscoverUi(
                                query = "jazz",
                                submittedQuery = "jazz",
                                results = listOf(result),
                            ),
                        topChartsUi = TopChartsUi(visible = false),
                        manualUrl = "",
                        onQueryChange = {},
                        onSearch = {},
                        onManualUrlChange = {},
                        onAddManual = {},
                        onImportOpml = {},
                        onExportOpml = {},
                        onBrowseSubscriptions = {},
                        onToggleSubscribe = { subscribeCalls++ },
                        onOpenPreview = {
                            preview.value =
                                PodcastPreviewUi.Ready(
                                    feedUrl = result.feedUrl,
                                    podcast = podcast,
                                    episodes = listOf(episode),
                                    subscribed = false,
                                )
                        },
                        onCountryChange = {},
                        onGenreChange = {},
                        onRetryTopCharts = {},
                        onEditServer = {},
                    )
                    if (preview.value !is PodcastPreviewUi.Closed) {
                        PodcastPreviewContent(
                            ui = preview.value,
                            playerUi = player.value,
                            onDismiss = { preview.value = PodcastPreviewUi.Closed },
                            onSubscribe = { subscribeCalls++ },
                            onOpenShow = { id ->
                                preview.value = PodcastPreviewUi.Closed
                                openedShow = id
                            },
                            onEpisodeAction = { episodeActions++ },
                        )
                    }
                }
            }
        }

        compose.onNodeWithContentDescription("Suscribirse a Podcast tarjeta").performClick()
        assertEquals(1, subscribeCalls)
        assertTrue(preview.value is PodcastPreviewUi.Closed)
        compose.onNodeWithTag(TolochaTestTags.PODCAST_PREVIEW_SHEET).assertDoesNotExist()

        compose.onNodeWithTag(TolochaTestTags.PODCAST_SEARCH_ROW).performClick()
        compose.onNodeWithText("Podcast en previsualización").assertIsDisplayed()
        compose.onNodeWithContentDescription("Pausar").performScrollTo().assertIsDisplayed()
        assertEquals(0, episodeActions)

        compose.onNodeWithContentDescription("Cerrar previsualización").performClick()
        compose.onNodeWithTag(TolochaTestTags.PODCAST_PREVIEW_SHEET).assertDoesNotExist()
        compose.onNodeWithText("Podcast tarjeta").assertIsDisplayed()
        assertEquals(0, episodeActions)

        compose.onNodeWithTag(TolochaTestTags.PODCAST_SEARCH_ROW).performClick()
        compose.onNodeWithText("Ver todos").performScrollTo().performClick()
        assertEquals(7L, openedShow)
        compose.onNodeWithTag(TolochaTestTags.PODCAST_PREVIEW_SHEET).assertDoesNotExist()
    }
}

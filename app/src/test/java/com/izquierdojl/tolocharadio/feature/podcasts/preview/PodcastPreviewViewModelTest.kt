package com.izquierdojl.tolocharadio.feature.podcasts.preview

import app.cash.turbine.test
import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.remote.api.PodcastResolveResult
import com.izquierdojl.tolocharadio.data.remote.dto.PaginationDto
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisodePage
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.data.repo.EpisodesRepo
import com.izquierdojl.tolocharadio.data.repo.PodcastSubscriptionsRepo
import com.izquierdojl.tolocharadio.domain.podcasts.SubscribePodcastUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PodcastPreviewViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val subscriptions: PodcastSubscriptionsRepo = mockk()
    private val subscribePodcast: SubscribePodcastUseCase = mockk()
    private val episodesRepo: EpisodesRepo = mockk(relaxed = true)
    private val feed = "https://feed.example/podcast.xml"
    private val podcast =
        PodcastSummary(
            id = 7L,
            feedUrl = feed,
            title = "Podcast de prueba",
            author = "Autor",
            description = "Descripción breve",
        )

    private fun episode(id: Long) =
        PodcastEpisode(
            id = id,
            podcastId = 7L,
            title = "Episodio $id",
            durationSec = 1_800L,
        )

    private fun resolved(
        episodes: List<PodcastEpisode>,
        summary: PodcastSummary = podcast,
    ) = PodcastResolveResult(
        podcast = summary,
        episodes = PodcastEpisodePage(episodes, PaginationDto(0, 20, false)),
    )

    private fun vm() = PodcastPreviewViewModel(subscriptions, subscribePodcast, episodesRepo)

    @Test
    fun `open publica loading y ready con maximo diez episodios en orden`() =
        runTest {
            val gate = CompletableDeferred<ApiResult<PodcastResolveResult>>()
            coEvery { subscriptions.resolveFeed(feed) } coAnswers { gate.await() }
            val viewModel = vm()

            viewModel.ui.test {
                assertEquals(PodcastPreviewUi.Closed, awaitItem())
                viewModel.open(feed)
                val loading = awaitItem() as PodcastPreviewUi.Loading
                assertEquals(feed, loading.feedUrl)

                gate.complete(ApiResult.Ok(resolved((1L..20L).map(::episode))))
                val ready = awaitItem() as PodcastPreviewUi.Ready

                assertEquals(podcast, ready.podcast)
                assertEquals((1L..10L).toList(), ready.episodes.map { it.id })
                assertFalse(ready.subscribed)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `open con podcast ya suscrito inicializa subscribed y lista vacia`() =
        runTest {
            coEvery { subscriptions.resolveFeed(feed) } returns
                ApiResult.Ok(resolved(emptyList(), podcast.copy(isSubscribed = true)))
            val viewModel = vm()

            viewModel.open(feed)
            advanceUntilIdle()

            val ready = viewModel.ui.value as PodcastPreviewUi.Ready
            assertTrue(ready.subscribed)
            assertTrue(ready.episodes.isEmpty())
        }

    @Test
    fun `error de resolucion muestra mensaje y retry reintenta el mismo feed`() =
        runTest {
            coEvery { subscriptions.resolveFeed(feed) } returnsMany
                listOf(
                    ApiResult.Err(DomainError.Unavailable("Feed caído")),
                    ApiResult.Ok(resolved(listOf(episode(1)))),
                )
            val viewModel = vm()

            viewModel.open(feed)
            advanceUntilIdle()
            val error = viewModel.ui.value as PodcastPreviewUi.Error
            assertEquals(feed, error.feedUrl)
            assertEquals("Feed caído", error.message)

            viewModel.retry()
            advanceUntilIdle()

            val ready = viewModel.ui.value as PodcastPreviewUi.Ready
            assertEquals(listOf(1L), ready.episodes.map { it.id })
            coVerify(exactly = 2) { subscriptions.resolveFeed(feed) }
        }

    @Test
    fun `close durante carga deja closed y descarta la respuesta tardia`() =
        runTest {
            val gate = CompletableDeferred<ApiResult<PodcastResolveResult>>()
            coEvery { subscriptions.resolveFeed(feed) } coAnswers { gate.await() }
            val viewModel = vm()
            viewModel.open(feed)
            assertTrue(viewModel.ui.value is PodcastPreviewUi.Loading)

            viewModel.close()
            assertEquals(PodcastPreviewUi.Closed, viewModel.ui.value)

            gate.complete(ApiResult.Ok(resolved(listOf(episode(1)))))
            advanceUntilIdle()
            assertEquals(PodcastPreviewUi.Closed, viewModel.ui.value)
        }

    @Test
    fun `subscribe exitoso actualiza estado confirma e invalida el inicio`() =
        runTest {
            coEvery { subscriptions.resolveFeed(feed) } returns ApiResult.Ok(resolved(listOf(episode(1))))
            coEvery { subscribePodcast(7L) } returns ApiResult.Ok(podcast.copy(isSubscribed = true))
            val viewModel = vm()
            viewModel.open(feed)
            advanceUntilIdle()

            viewModel.subscribe()
            advanceUntilIdle()

            val ready = viewModel.ui.value as PodcastPreviewUi.Ready
            assertTrue(ready.subscribed)
            assertFalse(ready.subscribing)
            assertFalse(ready.feedback?.isError ?: true)
            assertTrue(ready.feedback?.message?.contains("Podcast de prueba") == true)
            coVerify(exactly = 1) { subscribePodcast(7L) }
            verify(exactly = 1) { episodesRepo.invalidateHome() }
        }

    @Test
    fun `subscribe fallido conserva estado y muestra error sin invalidar el inicio`() =
        runTest {
            coEvery { subscriptions.resolveFeed(feed) } returns ApiResult.Ok(resolved(listOf(episode(1))))
            coEvery { subscribePodcast(7L) } returns ApiResult.Err(DomainError.Unavailable("Sin red"))
            val viewModel = vm()
            viewModel.open(feed)
            advanceUntilIdle()

            viewModel.subscribe()
            advanceUntilIdle()

            val ready = viewModel.ui.value as PodcastPreviewUi.Ready
            assertFalse(ready.subscribed)
            assertFalse(ready.subscribing)
            assertTrue(ready.feedback?.isError == true)
            assertEquals("Sin red", ready.feedback?.message)
            verify(exactly = 0) { episodesRepo.invalidateHome() }
        }

    @Test
    fun `subscribe duplicado y podcast ya suscrito no llaman a red`() =
        runTest {
            val gate = CompletableDeferred<ApiResult<PodcastSummary>>()
            coEvery { subscriptions.resolveFeed(feed) } returns ApiResult.Ok(resolved(listOf(episode(1))))
            coEvery { subscribePodcast(7L) } coAnswers { gate.await() }
            val viewModel = vm()
            viewModel.open(feed)
            advanceUntilIdle()

            viewModel.subscribe()
            assertTrue((viewModel.ui.value as PodcastPreviewUi.Ready).subscribing)
            viewModel.subscribe()
            coVerify(exactly = 1) { subscribePodcast(7L) }

            gate.complete(ApiResult.Ok(podcast.copy(isSubscribed = true)))
            advanceUntilIdle()
            viewModel.subscribe()
            coVerify(exactly = 1) { subscribePodcast(7L) }
        }

    @Test
    fun `close durante suscripcion deja closed y no aplica estado ni invalida`() =
        runTest {
            val gate = CompletableDeferred<ApiResult<PodcastSummary>>()
            coEvery { subscriptions.resolveFeed(feed) } returns ApiResult.Ok(resolved(listOf(episode(1))))
            coEvery { subscribePodcast(7L) } coAnswers { gate.await() }
            val viewModel = vm()
            viewModel.open(feed)
            advanceUntilIdle()

            viewModel.subscribe()
            assertTrue((viewModel.ui.value as PodcastPreviewUi.Ready).subscribing)
            viewModel.close()
            assertEquals(PodcastPreviewUi.Closed, viewModel.ui.value)

            gate.complete(ApiResult.Ok(podcast.copy(isSubscribed = true)))
            advanceUntilIdle()

            assertEquals(PodcastPreviewUi.Closed, viewModel.ui.value)
            verify(exactly = 0) { episodesRepo.invalidateHome() }
        }
}

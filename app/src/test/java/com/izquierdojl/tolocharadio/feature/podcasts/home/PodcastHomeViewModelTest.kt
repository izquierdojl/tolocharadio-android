package com.izquierdojl.tolocharadio.feature.podcasts.home

import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.local.InstancePrefs
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisodeProgress
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastHome
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastQueueSummary
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.data.repo.EpisodesRepo
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodeFilter
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PodcastHomeViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val invalidated = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val repo: EpisodesRepo = mockk()
    private val prefs: InstancePrefs = mockk()

    init {
        every { repo.homeInvalidated } returns invalidated
        every { prefs.defaultEpisodeFilter } returns flowOf(EpisodeFilter.ALL)
    }

    private fun podcast(id: Long) =
        PodcastSummary(
            id = id,
            feedUrl = "https://feed.example/$id",
            title = "Podcast $id",
        )

    private fun episode(
        id: Long,
        progress: PodcastEpisodeProgress? = null,
    ) = PodcastEpisode(
        id = id,
        podcastId = 1L,
        title = "Episodio $id",
        progress = progress,
    )

    private fun home(vararg ids: Long) =
        PodcastHome(
            subscriptions = ids.map(::podcast),
            queue = PodcastQueueSummary(count = ids.size),
        )

    @Test
    fun `la recarga manual mantiene el contenido y lo sustituye al terminar`() =
        runTest {
            coEvery { repo.home() } returns ApiResult.Ok(home(1))
            val viewModel = PodcastHomeViewModel(repo, prefs)

            coEvery { repo.home() } returns ApiResult.Ok(home(1, 2))
            viewModel.refreshManually()

            val content = viewModel.ui.value as PodcastHomeUi.Content
            assertEquals(2, content.home.subscriptions.size)
            assertFalse(viewModel.refreshing.value)
        }

    @Test
    fun `un error de recarga conserva el contenido y publica el mensaje`() =
        runTest {
            coEvery { repo.home() } returns ApiResult.Ok(home(1))
            val viewModel = PodcastHomeViewModel(repo, prefs)

            coEvery { repo.home() } returns ApiResult.Err(DomainError.Unavailable("Sin conexión"))
            viewModel.refreshManually()

            assertTrue(viewModel.ui.value is PodcastHomeUi.Content)
            assertEquals("Sin conexión", viewModel.message.value)
            assertFalse(viewModel.refreshing.value)
        }

    @Test
    fun `sin contenido previo la recarga no cambia el estado de error`() =
        runTest {
            coEvery { repo.home() } returns ApiResult.Err(DomainError.Unavailable("Sin conexión"))
            val viewModel = PodcastHomeViewModel(repo, prefs)

            viewModel.refreshManually()

            assertTrue(viewModel.ui.value is PodcastHomeUi.Error)
            assertFalse(viewModel.refreshing.value)
            coVerify(exactly = 1) { repo.home() }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `una segunda recarga se ignora mientras la primera esta en vuelo`() =
        runTest {
            coEvery { repo.home() } returns ApiResult.Ok(home(1))
            val viewModel = PodcastHomeViewModel(repo, prefs)
            val gate = CompletableDeferred<ApiResult<PodcastHome>>()
            var calls = 0
            coEvery { repo.home() } coAnswers {
                calls++
                gate.await()
            }

            viewModel.refreshManually()
            assertTrue(viewModel.refreshing.value)
            viewModel.refreshManually()

            assertEquals(1, calls)

            gate.complete(ApiResult.Ok(home(1, 2)))
            advanceUntilIdle()

            assertFalse(viewModel.refreshing.value)
            assertEquals(2, (viewModel.ui.value as PodcastHomeUi.Content).home.subscriptions.size)
        }

    @Test
    fun `una recarga sin datos pasa al estado vacio`() =
        runTest {
            coEvery { repo.home() } returns ApiResult.Ok(home(1))
            val viewModel = PodcastHomeViewModel(repo, prefs)

            coEvery { repo.home() } returns ApiResult.Ok(PodcastHome())
            viewModel.refreshManually()

            assertTrue(viewModel.ui.value is PodcastHomeUi.Empty)
            assertFalse(viewModel.refreshing.value)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `la invalidacion del inicio provoca una recarga silenciosa`() =
        runTest {
            coEvery { repo.home() } returnsMany
                listOf(
                    ApiResult.Ok(home(1)),
                    ApiResult.Ok(home(1, 2)),
                )
            val viewModel = PodcastHomeViewModel(repo, prefs)
            advanceUntilIdle()
            assertEquals(1, (viewModel.ui.value as PodcastHomeUi.Content).home.subscriptions.size)

            invalidated.emit(Unit)
            advanceUntilIdle()

            val content = viewModel.ui.value as PodcastHomeUi.Content
            assertEquals(2, content.home.subscriptions.size)
            coVerify(exactly = 2) { repo.home() }
        }

    @Test
    fun `filtro inicial de preferencia filtra ambas secciones y conserva resto`() =
        runTest {
            every { prefs.defaultEpisodeFilter } returns flowOf(EpisodeFilter.UNPLAYED)
            val unplayed = episode(1, PodcastEpisodeProgress(positionSec = 0L, completed = false))
            val inProgress = episode(2, PodcastEpisodeProgress(positionSec = 30L, completed = false))
            val completed = episode(3, PodcastEpisodeProgress(positionSec = 60L, completed = true))
            coEvery { repo.home() } returns
                ApiResult.Ok(
                    PodcastHome(
                        continueListening = listOf(inProgress),
                        latestEpisodes = listOf(unplayed, completed),
                        subscriptions = listOf(podcast(1)),
                        queue = PodcastQueueSummary(count = 2, limit = 200),
                    ),
                )
            val viewModel = PodcastHomeViewModel(repo, prefs)
            val content = viewModel.ui.first { it is PodcastHomeUi.Content } as PodcastHomeUi.Content

            assertEquals(EpisodeFilter.UNPLAYED, content.filter)
            assertTrue(content.continueListeningVisible.isEmpty())
            assertEquals(listOf(1L), content.latestEpisodesVisible.map { it.id })
            assertEquals(listOf(2L), content.home.continueListening.map { it.id })
            assertEquals(listOf(1L), content.home.subscriptions.map { it.id })
            assertEquals(2, content.home.queue.count)
            coVerify(exactly = 0) { prefs.setDefaultEpisodeFilter(any()) }
        }

    @Test
    fun `cambiar filtro es temporal y no persiste la preferencia`() =
        runTest {
            val inProgress = episode(1, PodcastEpisodeProgress(positionSec = 30L, completed = false))
            val completed = episode(2, PodcastEpisodeProgress(positionSec = 60L, completed = true))
            coEvery { repo.home() } returns
                ApiResult.Ok(PodcastHome(latestEpisodes = listOf(inProgress, completed)))
            val viewModel = PodcastHomeViewModel(repo, prefs)
            advanceUntilIdle()

            viewModel.setFilter(EpisodeFilter.COMPLETED)

            val content = viewModel.ui.value as PodcastHomeUi.Content
            assertEquals(EpisodeFilter.COMPLETED, content.filter)
            assertEquals(listOf(2L), content.latestEpisodesVisible.map { it.id })
            assertEquals(2, content.home.latestEpisodes.size)
            coVerify(exactly = 0) { prefs.setDefaultEpisodeFilter(any()) }
        }
}

package com.izquierdojl.tolocharadio.feature.podcasts

import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadRecord
import com.izquierdojl.tolocharadio.data.repo.DownloadProgress
import com.izquierdojl.tolocharadio.data.repo.DownloadsRepo
import com.izquierdojl.tolocharadio.data.repo.EpisodeFavoritesRepo
import com.izquierdojl.tolocharadio.data.repo.PodcastCapabilities
import com.izquierdojl.tolocharadio.data.repo.ProgressRepo
import com.izquierdojl.tolocharadio.data.repo.QueuePosition
import com.izquierdojl.tolocharadio.data.repo.QueueRepo
import com.izquierdojl.tolocharadio.data.repo.QueueState
import com.izquierdojl.tolocharadio.data.repo.SystemRepo
import com.izquierdojl.tolocharadio.domain.podcasts.CleanupDownloadsUseCase
import com.izquierdojl.tolocharadio.support.testEpisode
import com.izquierdojl.tolocharadio.support.testProgress
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class EpisodeActionsViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val favorites = mockk<EpisodeFavoritesRepo>(relaxed = true)
    private val queue = mockk<QueueRepo>(relaxed = true)
    private val downloads = mockk<DownloadsRepo>(relaxed = true)
    private val progress = mockk<ProgressRepo>(relaxed = true)
    private val system = mockk<SystemRepo>(relaxed = true)
    private val cleanup = mockk<CleanupDownloadsUseCase>(relaxed = true)
    private val progressEvents = MutableSharedFlow<Long>(extraBufferCapacity = 1)

    private fun vm(
        loaded: Boolean = true,
        ids: Set<Long> = emptySet(),
    ): EpisodeActionsViewModel {
        every { favorites.favoriteIds } returns MutableStateFlow(ids)
        every { favorites.loaded } returns MutableStateFlow(loaded)
        coEvery { favorites.list() } returns ApiResult.Ok(emptyList())
        coEvery { favorites.toggle(any(), any()) } returns ApiResult.Ok(Unit)
        every { downloads.records } returns MutableStateFlow(emptyMap<Long, DownloadRecord>())
        every { downloads.progress } returns MutableStateFlow(emptyMap<Long, DownloadProgress>())
        every { progress.progressChanged } returns progressEvents
        coEvery { downloads.refresh() } just Runs
        coEvery { cleanup(any()) } just Runs
        coEvery { system.podcastCapabilities() } returns ApiResult.Ok(PodcastCapabilities())
        return EpisodeActionsViewModel(favorites, queue, downloads, progress, system, cleanup)
    }

    @Test
    fun `expone favoritos cargados`() {
        val viewModel = vm(loaded = true)

        assertTrue(viewModel.favoritesLoaded.value)
    }

    @Test
    fun `toggle con estado explicito usa el booleano mostrado`() =
        runTest {
            val viewModel = vm(ids = setOf(1L))

            viewModel.toggleFavorite(episodeId = 1L, isFavorite = true)
            advanceUntilIdle()

            coVerify { favorites.toggle(1L, true) }
        }

    @Test
    fun `toggleFavorite de episodio usa el conjunto vivo`() =
        runTest {
            val viewModel = vm(ids = setOf(1L))
            val episode = testEpisode(id = 1L, isFavorite = false)

            viewModel.toggleFavorite(episode)
            advanceUntilIdle()

            coVerify { favorites.toggle(1L, true) }
        }

    @Test
    fun `un fallo de favorito expone el reintento y conserva el estado`() =
        runTest {
            val viewModel = vm(ids = setOf(1L))
            coEvery { favorites.toggle(any(), any()) } returns
                ApiResult.Err(DomainError.Unavailable("offline"))

            viewModel.toggleFavorite(episodeId = 1L, isFavorite = true)
            advanceUntilIdle()

            val failure = viewModel.favoriteFailure.value
            assertNotNull(failure)
            assertEquals(1L, failure?.episodeId)
            assertTrue(failure?.isFavorite == true)
            assertTrue(viewModel.favoriteIds.value.contains(1L))
        }

    @Test
    fun `reintentar el favorito repite la operacion y limpia el aviso`() =
        runTest {
            val viewModel = vm(ids = setOf(1L))
            coEvery { favorites.toggle(any(), any()) } returns
                ApiResult.Err(DomainError.Unavailable("offline"))

            viewModel.toggleFavorite(episodeId = 1L, isFavorite = true)
            advanceUntilIdle()
            assertNotNull(viewModel.favoriteFailure.value)

            coEvery { favorites.toggle(1L, true) } returns ApiResult.Ok(Unit)
            viewModel.retryFavorite()
            advanceUntilIdle()

            assertNull(viewModel.favoriteFailure.value)
            coVerify(exactly = 2) { favorites.toggle(1L, true) }
        }

    @Test
    fun `encolar el episodio en reproduccion avisa en lugar de confirmar`() =
        runTest {
            val viewModel = vm()
            coEvery { queue.add(1L, any()) } returns
                ApiResult.Ok(QueueState(current = testEpisode(id = 1L)))

            viewModel.addToQueue(1L, QueuePosition.NEXT)
            advanceUntilIdle()
            assertEquals("Ya está en reproducción", viewModel.message.value)

            viewModel.addToQueue(1L, QueuePosition.END)
            advanceUntilIdle()
            assertEquals("Ya está en reproducción", viewModel.message.value)
        }

    @Test
    fun `encolar otro episodio se confirma`() =
        runTest {
            val viewModel = vm()
            coEvery { queue.add(2L, any()) } returns
                ApiResult.Ok(QueueState(current = testEpisode(id = 1L)))

            viewModel.addToQueue(2L, QueuePosition.END)
            advanceUntilIdle()

            assertEquals("Añadido al final de la cola.", viewModel.message.value)
        }

    @Test
    fun `marcar reproducido recarga la cola`() =
        runTest {
            val viewModel = vm()
            coEvery { progress.report(any(), any(), any(), any(), any(), any(), any()) } returns
                ApiResult.Ok(testProgress(1_800L, completed = true))

            viewModel.togglePlayed(testEpisode(id = 1L))
            advanceUntilIdle()

            coVerify(exactly = 1) { queue.load() }
        }

    @Test
    fun `progressChanged reenvia eventos del repositorio de progreso`() =
        runTest {
            val viewModel = vm()
            val received =
                async(UnconfinedTestDispatcher(testScheduler), start = CoroutineStart.UNDISPATCHED) {
                    viewModel.progressChanged.first()
                }

            progressEvents.emit(33L)
            advanceUntilIdle()

            assertEquals(33L, received.await())
        }

    @Test
    fun `clearFavoriteFailure descarta el aviso`() =
        runTest {
            val viewModel = vm()
            coEvery { favorites.toggle(any(), any()) } returns
                ApiResult.Err(DomainError.Unavailable("offline"))
            viewModel.toggleFavorite(episodeId = 1L, isFavorite = false)
            advanceUntilIdle()

            viewModel.clearFavoriteFailure()

            assertNull(viewModel.favoriteFailure.value)
        }
}

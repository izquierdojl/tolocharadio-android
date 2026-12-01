package com.izquierdojl.tolocharadio.feature.podcasts.queue

import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.repo.PodcastSubscriptionsRepo
import com.izquierdojl.tolocharadio.data.repo.QueuePosition
import com.izquierdojl.tolocharadio.data.repo.QueueRepo
import com.izquierdojl.tolocharadio.data.repo.QueueState
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodeSessionCoordinator
import com.izquierdojl.tolocharadio.support.testEpisode
import com.izquierdojl.tolocharadio.support.testProgress
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Cola con «En reproducción» y «A continuación» (spec 0063, FR-026–FR-032). */
class QueueViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val current = testEpisode(id = 1L, title = "En curso")
    private val second = testEpisode(id = 2L, title = "Pendiente")
    private val third = testEpisode(id = 3L, title = "Otro")
    private val state =
        MutableStateFlow(
            QueueState(
                revision = 1L,
                items = listOf(second, third),
                limit = 200,
                current = current,
            ),
        )
    private val repo = mockk<QueueRepo>(relaxed = true)
    private val subscriptions = mockk<PodcastSubscriptionsRepo>(relaxed = true)
    private val coordinator = mockk<EpisodeSessionCoordinator>(relaxed = true)
    private val ok = ApiResult.Ok(QueueState())

    init {
        every { repo.queue } returns state
        coEvery { repo.load() } returns ApiResult.Ok(state.value)
        coEvery { repo.clear() } returns ok
        coEvery { repo.reorder(any()) } returns ok
        coEvery { coordinator.removeFromQueue(any()) } returns ok
    }

    private fun vm() = QueueViewModel(repo, subscriptions, coordinator)

    private fun QueueViewModel.content() = ui.value as QueueUiState.Content

    @Test
    fun `muestra el actual aparte y todos los siguientes`() =
        runTest {
            val viewModel = vm()
            advanceUntilIdle()

            assertEquals(1L, viewModel.content().current?.id)
            assertEquals(listOf(2L, 3L), viewModel.content().items.map { it.id })
        }

    @Test
    fun `con solo el actual no esta vacia`() =
        runTest {
            val viewModel = vm()
            advanceUntilIdle()

            state.value = state.value.copy(items = emptyList())
            advanceUntilIdle()

            assertTrue(viewModel.content().items.isEmpty())
        }

    @Test
    fun `sin actual ni siguientes esta vacia`() =
        runTest {
            val viewModel = vm()
            advanceUntilIdle()

            state.value = QueueState(revision = 2L)
            advanceUntilIdle()

            assertEquals(QueueUiState.Empty, viewModel.ui.value)
        }

    @Test
    fun `sin actual muestra solo la lista`() =
        runTest {
            val viewModel = vm()
            advanceUntilIdle()

            state.value = state.value.copy(current = null, items = listOf(current, second))
            advanceUntilIdle()

            assertNull(viewModel.content().current)
            assertEquals(listOf(1L, 2L), viewModel.content().items.map { it.id })
        }

    @Test
    fun `refreshSilently conserva el contenido y recarga`() =
        runTest {
            val viewModel = vm()
            advanceUntilIdle()

            state.value =
                state.value.copy(items = listOf(second.copy(progress = testProgress(120L, 300L))))
            viewModel.refreshSilently()
            advanceUntilIdle()

            assertEquals(120L, viewModel.content().items.single().progress?.positionSec)
            coVerify(exactly = 2) { repo.load() }
        }

    @Test
    fun `quitar pasa por el reproductor para descargarlo`() =
        runTest {
            val viewModel = vm()

            viewModel.remove(1L)
            advanceUntilIdle()

            coVerify(exactly = 1) { coordinator.removeFromQueue(1L) }
        }

    @Test
    fun `un fallo al quitar se avisa`() =
        runTest {
            coEvery { coordinator.removeFromQueue(2L) } returns
                ApiResult.Err(DomainError.Unavailable("Sin red"))
            val viewModel = vm()

            viewModel.remove(2L)
            advanceUntilIdle()

            assertEquals("Sin red", viewModel.message.value)
        }

    @Test
    fun `vaciar conserva el actual`() =
        runTest {
            val viewModel = vm()
            coEvery { repo.clear() } answers {
                state.value = state.value.copy(items = emptyList())
                ApiResult.Ok(state.value)
            }

            viewModel.clear()
            advanceUntilIdle()

            assertEquals(1L, viewModel.content().current?.id)
            assertTrue(viewModel.content().items.isEmpty())
        }

    @Test
    fun `arrastrar reordena solo los siguientes`() =
        runTest {
            val viewModel = vm()
            advanceUntilIdle()

            viewModel.moveItem(1, 0)
            assertEquals(listOf(3L, 2L), viewModel.content().items.map { it.id })
            viewModel.commitOrder()
            advanceUntilIdle()

            coVerify { repo.reorder(listOf(3L, 2L)) }
        }

    @Test
    fun `encolar el actual avisa de que ya esta en reproduccion`() =
        runTest {
            coEvery { repo.add(1L, QueuePosition.END) } returns ApiResult.Ok(state.value)
            val viewModel = vm()

            viewModel.addToQueue(1L, QueuePosition.END)
            advanceUntilIdle()

            assertEquals("Ya está en reproducción", viewModel.message.value)
        }
}

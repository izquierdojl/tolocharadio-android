package com.izquierdojl.tolocharadio.feature.podcasts

import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.local.HeadsetControlSettingsCache
import com.izquierdojl.tolocharadio.domain.playback.HeadsetControlSettings
import com.izquierdojl.tolocharadio.domain.playback.SkipSource
import com.izquierdojl.tolocharadio.domain.podcasts.DismissEpisodeUseCase
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodePlaybackController.State
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodeSessionCoordinator
import com.izquierdojl.tolocharadio.domain.podcasts.LoadedEpisode
import com.izquierdojl.tolocharadio.feature.player.HeadsetControlsController
import com.izquierdojl.tolocharadio.feature.player.VoiceBoostController
import com.izquierdojl.tolocharadio.support.FakeEpisodeController
import com.izquierdojl.tolocharadio.support.testEpisode
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Estado de la tarjeta del episodio y órdenes de la persona (spec 0063). */
@OptIn(ExperimentalCoroutinesApi::class)
class EpisodePlayerViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val controller = FakeEpisodeController()
    private val loaded = MutableStateFlow<LoadedEpisode?>(null)
    private val rate = MutableStateFlow(1f)
    private val coordinator = mockk<EpisodeSessionCoordinator>(relaxed = true)
    private val dismiss = mockk<DismissEpisodeUseCase>()
    private val voiceBoost = mockk<VoiceBoostController>(relaxed = true)
    private val headsetControls = mockk<HeadsetControlsController>(relaxed = true)
    private val headsetSettings = MutableStateFlow(HeadsetControlSettings.DEFAULT)
    private val headsetSettingsCache =
        mockk<HeadsetControlSettingsCache> {
            every { settings } returns headsetSettings
        }
    private val episode = testEpisode(id = 1L)

    init {
        every { coordinator.loaded } returns loaded
        every { coordinator.rate } returns rate
        every { voiceBoost.enabled } returns MutableStateFlow(false)
        every { headsetControls.canSkip(any()) } returns true
    }

    private val viewModel by lazy {
        EpisodePlayerViewModel(
            controller = controller.mock,
            coordinator = coordinator,
            dismiss = dismiss,
            voiceBoost = voiceBoost,
            headsetControls = headsetControls,
            headsetSettingsCache = headsetSettingsCache,
        )
    }

    private fun cued(positionMs: Long) = State.Cued(episode, null, positionMs, 1_800_000L, 1.5f)

    @Test
    fun `un episodio restaurado se muestra en pausa en su posicion`() =
        runTest {
            loaded.value = LoadedEpisode(episode, null)
            controller.state.value = cued(720_000L)

            val ui = viewModel.ui.value

            assertEquals(1L, ui.episode?.id)
            assertFalse(ui.playing)
            assertFalse(ui.loading)
            assertEquals(720_000L, ui.positionMs)
            assertEquals(1_800_000L, ui.durationMs)
            assertEquals(1.5f, ui.rate)
        }

    @Test
    fun `sin episodio cargado la tarjeta queda vacia`() =
        runTest {
            loaded.value = LoadedEpisode(episode, null)
            controller.state.value = cued(720_000L)
            val model = viewModel

            loaded.value = null
            controller.state.value = State.Idle
            runCurrent()

            assertNull(model.ui.value.episode)
            assertEquals(0L, model.ui.value.positionMs)
        }

    @Test
    fun `mientras resuelve otro episodio no muestra el avance del anterior`() =
        runTest {
            controller.state.value = controller.active(episode, positionMs = 60_000L)
            val next = testEpisode(id = 2L)
            loaded.value = LoadedEpisode(next, null, resolving = true)

            val ui = viewModel.ui.value

            assertEquals(2L, ui.episode?.id)
            assertTrue(ui.loading)
            assertEquals(0L, ui.positionMs)
        }

    @Test
    fun `la espera de red marca recovering y conserva la duracion`() =
        runTest {
            loaded.value = LoadedEpisode(episode, null)
            controller.state.value = controller.active(episode, positionMs = 1_000L)
            val model = viewModel

            controller.state.value = State.WaitingForNetwork(episode, null, 42_000L)
            runCurrent()

            assertTrue(model.ui.value.recovering)
            assertEquals(42_000L, model.ui.value.positionMs)
            assertEquals(1_800_000L, model.ui.value.durationMs)
        }

    @Test
    fun `el error muestra su mensaje`() =
        runTest {
            loaded.value = LoadedEpisode(episode, null)
            controller.state.value = State.Error(episode, null, 5_000L, 1f, "Sin conexion")

            assertEquals("Sin conexion", viewModel.ui.value.message)
        }

    @Test
    fun `el error marca failed y un estado activo lo limpia`() =
        runTest {
            loaded.value = LoadedEpisode(episode, null)
            controller.state.value = State.Error(episode, null, 5_000L, 1f, "Sin conexion")

            assertTrue(viewModel.ui.value.failed)

            controller.state.value = controller.active(episode, positionMs = 5_000L)
            assertFalse(viewModel.ui.value.failed)
        }

    @Test
    fun `un fallo de resolucion sin episodio actual marca failed`() =
        runTest {
            loaded.value = LoadedEpisode(episode, null, message = "Sin red")
            controller.state.value = State.Idle

            assertTrue(viewModel.ui.value.failed)
            assertEquals(1L, viewModel.ui.value.episode?.id)
        }

    @Test
    fun `toggle en error mantiene el reintento existente`() =
        runTest {
            loaded.value = LoadedEpisode(episode, null)
            controller.state.value = State.Error(episode, null, 5_000L, 1f, "Sin conexion")

            viewModel.toggle()

            verify(exactly = 1) { coordinator.toggle() }
        }

    @Test
    fun `los saltos usan los segundos configurados`() =
        runTest {
            loaded.value = LoadedEpisode(episode, null)
            controller.state.value = controller.active(episode, positionMs = 100_000L)
            val model = viewModel
            headsetSettings.value = HeadsetControlSettings(skipBackSeconds = 5, skipForwardSeconds = 60)
            runCurrent()

            assertEquals(5, model.ui.value.skipBackSeconds)
            model.skipForward()
            model.skipBack()

            verify { coordinator.seekTo(160_000L) }
            verify { coordinator.seekTo(95_000L) }
        }

    @Test
    fun `en pausa sin fuente se puede saltar sin consultar al player`() =
        runTest {
            every { headsetControls.canSkip(SkipSource.ExplicitControl) } returns false
            loaded.value = LoadedEpisode(episode, null)
            controller.state.value = cued(5_000L)

            viewModel.skipBack()

            verify { coordinator.seekTo(0L) }
        }

    @Test
    fun `sin gating explicito no se mueve la posicion`() =
        runTest {
            every { headsetControls.canSkip(SkipSource.ExplicitControl) } returns false
            loaded.value = LoadedEpisode(episode, null)
            controller.state.value = controller.active(episode, positionMs = 100_000L)

            viewModel.skipForward()
            viewModel.skipBack()

            verify(exactly = 0) { coordinator.seekTo(any()) }
        }

    @Test
    fun `cerrar es un cierre explicito`() =
        runTest {
            viewModel.stop()

            verify(exactly = 1) { coordinator.dismiss() }
        }

    @Test
    fun `la velocidad avanza en el ciclo`() =
        runTest {
            viewModel.cycleRate()

            verify { coordinator.setRate(1.25f) }
        }

    @Test
    fun `los avisos del ciclo de vida llegan al coordinador`() =
        runTest {
            viewModel.onForeground()
            viewModel.onResume()
            viewModel.onBackground()

            verify { coordinator.onForeground() }
            verify { coordinator.onResume() }
            verify { coordinator.onBackground() }
        }

    @Test
    fun `descartar informa del resultado`() =
        runTest {
            coEvery { dismiss(1L) } returns ApiResult.Err(DomainError.Unavailable("Sin red"))

            viewModel.dismissFromContinue(1L)
            runCurrent()

            assertEquals("Sin red", viewModel.ui.value.message)
            viewModel.clearMessage()
            runCurrent()
            assertNull(viewModel.ui.value.message)
        }
}

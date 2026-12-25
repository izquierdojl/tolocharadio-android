package com.izquierdojl.tolocharadio.cast

import androidx.media3.exoplayer.ExoPlayer
import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.data.remote.dto.PlaybackStatusDto
import com.izquierdojl.tolocharadio.data.remote.dto.StationDto
import com.izquierdojl.tolocharadio.data.repo.PlaybackRepo
import com.izquierdojl.tolocharadio.domain.playback.ResolvePlaybackSourceUseCase
import com.izquierdojl.tolocharadio.feature.player.ActiveStationHolder
import com.izquierdojl.tolocharadio.feature.player.PlaybackEngine
import com.izquierdojl.tolocharadio.feature.player.PlaybackRecoveryManager
import com.izquierdojl.tolocharadio.feature.player.PlayerStateType
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

/** Transferencia de la radio en curso al conectar a Cast (bug 0073). */
class CastHandoffControllerTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val station = StationDto(id = "u1", name = "Tolocha")
    private val handoffs = MutableSharedFlow<StationDto>(extraBufferCapacity = 1)
    private val cast =
        mockk<CastPlayerManager>(relaxed = true) {
            every { handoffs } returns this@CastHandoffControllerTest.handoffs
            every { isCastConnected } returns true
        }
    private val holder = ActiveStationHolder().also { it.update(station, PlayerStateType.PLAYING) }
    private val playback = mockk<PlaybackRepo>()
    private val localPlayer = mockk<ExoPlayer>(relaxed = true)
    private val engine = mockk<PlaybackEngine> { every { player } returns localPlayer }
    private val recovery = mockk<PlaybackRecoveryManager>(relaxed = true)

    private fun TestScope.started() =
        CastHandoffController(
            cast,
            holder,
            playback,
            ResolvePlaybackSourceUseCase(),
            engine,
            recovery,
            backgroundScope,
        ).apply { start() }

    private fun playable(
        value: Boolean,
        reason: String? = null,
    ) {
        coEvery { playback.status("u1") } returns ApiResult.Ok(PlaybackStatusDto("u1", value, reason))
    }

    @Test
    fun `la emisora en curso se envia una vez y el motor local se detiene antes`() =
        runTest {
            playable(true)
            started().start()

            handoffs.emit(station)
            advanceUntilIdle()

            verifyOrder {
                localPlayer.stop()
                cast.connectToStation(station, any())
            }
            verify(exactly = 1) { cast.connectToStation(any(), any()) }
        }

    @Test
    fun `una emisora no reproducible muestra el error y no se envia`() =
        runTest {
            playable(false, "offline")
            started()

            handoffs.emit(station)
            advanceUntilIdle()

            verify(exactly = 1) { cast.reportLoadError(any()) }
            verify(exactly = 0) { cast.connectToStation(any(), any()) }
        }

    @Test
    fun `sin respuesta del precheck se envia igualmente`() =
        runTest {
            coEvery { playback.status("u1") } coAnswers { awaitCancellation() }
            started()

            handoffs.emit(station)
            testScheduler.advanceTimeBy(3_000L)
            testScheduler.runCurrent()

            verify(exactly = 1) { cast.connectToStation(station, any()) }
        }

    @Test
    fun `parar durante el precheck cancela la transferencia`() =
        runTest {
            val status = CompletableDeferred<ApiResult<PlaybackStatusDto>>()
            coEvery { playback.status("u1") } coAnswers { status.await() }
            started()
            handoffs.emit(station)

            holder.clear()
            status.complete(ApiResult.Ok(PlaybackStatusDto("u1", true, null)))
            advanceUntilIdle()

            verify(exactly = 0) { cast.connectToStation(any(), any()) }
        }
}

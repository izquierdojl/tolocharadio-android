package com.izquierdojl.tolocharadio.feature.player

import android.content.Context
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.cast.CastConnectionState
import com.izquierdojl.tolocharadio.cast.CastNotice
import com.izquierdojl.tolocharadio.cast.CastPlayerManager
import com.izquierdojl.tolocharadio.cast.CastPlayerState
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.remote.dto.PlaybackStatusDto
import com.izquierdojl.tolocharadio.data.remote.dto.StationDto
import com.izquierdojl.tolocharadio.data.repo.PlaybackRepo
import com.izquierdojl.tolocharadio.domain.playback.InterruptionCause
import com.izquierdojl.tolocharadio.domain.playback.PlaybackStatusReason
import com.izquierdojl.tolocharadio.domain.playback.PlayerErrorAction
import com.izquierdojl.tolocharadio.domain.playback.RecoveryState
import com.izquierdojl.tolocharadio.domain.playback.ResolvePlaybackSourceUseCase
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodePlaybackController
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodeSessionCoordinator
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Tests base del reproductor (spec 004, T003). La conexión al
 * `MediaController` es best-effort: el estado lo gobierna el listener
 * del `ExoPlayer` compartido, así que el VM debe nacer en `Idle`
 * incluso sin controlador de sesión disponible (tests JVM).
 */
class PlayerViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val context: Context = mockk(relaxed = true)
    private val playback: PlaybackRepo = mockk()
    private val activeStationHolder: ActiveStationHolder = mockk(relaxed = true)
    private val exoPlayer: ExoPlayer = mockk(relaxed = true)
    private val castExoPlayer: ExoPlayer = mockk(relaxed = true)
    private val engine: PlaybackEngine =
        mockk {
            every { player } returns exoPlayer
            every { playerFlow } returns MutableStateFlow(exoPlayer)
        }
    private val recoveryStatus = MutableStateFlow<RecoveryState>(RecoveryState.Idle)
    private val recoveryManager: PlaybackRecoveryManager =
        mockk(relaxed = true) {
            every { status } returns recoveryStatus
        }
    private val profileApplying = MutableStateFlow(false)
    private val profileController: PlaybackProfileController =
        mockk(relaxed = true) {
            every { applying } returns profileApplying
        }
    private val localPlaybackStarter: LocalPlaybackStarter = mockk(relaxed = true)
    private val castNotices = MutableSharedFlow<CastNotice>(extraBufferCapacity = 1)
    private val castConnectionState = MutableStateFlow(CastConnectionState.DISCONNECTED)
    private val castPlayerManager: CastPlayerManager =
        mockk(relaxed = true) {
            every { exoPlayer } returns castExoPlayer
            every { castState } returns mockk(relaxed = true)
            every { notices } returns castNotices
            every { connectionState } returns castConnectionState
        }
    private val volumeController = PlaybackVolumeController(engine)
    private val resolveSource = ResolvePlaybackSourceUseCase()
    private val episodes: EpisodePlaybackController = mockk(relaxed = true)
    private val episodeOwnsPlayer = MutableStateFlow(false)
    private val episodeSession: EpisodeSessionCoordinator =
        mockk(relaxed = true) {
            every { ownsPlayer } returns episodeOwnsPlayer
        }
    private val station = StationDto(id = "u1", name = "Tolocha")

    private fun vm() =
        PlayerViewModel(
            context,
            playback,
            activeStationHolder,
            engine,
            castPlayerManager,
            volumeController,
            resolveSource,
            localPlaybackStarter,
            recoveryManager,
            profileController,
            episodes,
            episodeSession,
        )

    @Before
    fun setup() {
        coEvery { playback.status(any()) } coAnswers { awaitCancellation() }
    }

    @Test
    fun `reproducir una emisora entrega el reproductor sin liberar el episodio`() {
        vm().play(station)

        verify(exactly = 1) { episodeSession.handOverToRadio() }
        verify(exactly = 0) { episodeSession.dismiss() }
    }

    @Test
    fun `parar o dormirse interrumpe el episodio sin cerrarlo`() {
        vm().stop()

        verify(exactly = 1) { episodeSession.interrupt() }
        verify(exactly = 0) { episodeSession.dismiss() }
    }

    @Test
    fun `un episodio que toma el reproductor deja la radio sin emisora`() {
        val viewModel = vm()
        viewModel.play(station)

        episodeOwnsPlayer.value = true

        assertTrue(viewModel.state.value is PlayerState.Idle)
        verify { recoveryManager.cancel() }
        verify { activeStationHolder.clear() }
    }

    @Test
    fun `estado inicial es Idle`() {
        assertTrue(vm().state.value is PlayerState.Idle)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `play con status no playable mapea el motivo a mensaje`() =
        runTest {
            coEvery { playback.status("u1") } returns
                ApiResult.Ok(PlaybackStatusDto("u1", false, PlaybackStatusReason.PLAYLIST_EMPTY))
            val viewModel = vm()
            viewModel.play(station)
            advanceUntilIdle()
            val state = viewModel.state.value
            assertTrue(state is PlayerState.Error)
            assertEquals(station, (state as PlayerState.Error).station)
            assertEquals(PlaybackStatusReason.reasonToMessage(PlaybackStatusReason.PLAYLIST_EMPTY), state.message)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `play con error de red intenta la reproduccion`() =
        runTest {
            coEvery { playback.status("u1") } returns
                ApiResult.Err(DomainError.Unavailable("Servicio no disponible"))
            val viewModel = vm()
            viewModel.play(station)
            advanceUntilIdle()
            assertTrue(viewModel.state.value is PlayerState.Buffering)
            coVerify(exactly = 1) { localPlaybackStarter.start(station, true, true) }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `play con emisora playable arranca la reproduccion`() =
        runTest {
            coEvery { playback.status("u1") } returns
                ApiResult.Ok(PlaybackStatusDto("u1", true, null))
            val viewModel = vm()
            viewModel.play(station)
            advanceUntilIdle()
            coVerify(exactly = 1) { playback.status("u1") }
            assertTrue(viewModel.state.value is PlayerState.Buffering)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `play playable local registra la escucha en el historial`() =
        runTest {
            coEvery { playback.status("u1") } returns
                ApiResult.Ok(PlaybackStatusDto("u1", true, null))
            val viewModel = vm()
            viewModel.play(station)
            advanceUntilIdle()
            coVerify(exactly = 1) { localPlaybackStarter.start(station, true, true) }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `play no playable no registra historial`() =
        runTest {
            coEvery { playback.status("u1") } returns
                ApiResult.Ok(PlaybackStatusDto("u1", false, PlaybackStatusReason.STREAM_UNAVAILABLE))
            val viewModel = vm()
            viewModel.play(station)
            advanceUntilIdle()
            coVerify(exactly = 0) { localPlaybackStarter.start(any<StationDto>(), any<Boolean>(), any<Boolean>()) }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `reproduccion en Cast no registra historial local`() =
        runTest {
            every { castPlayerManager.isCastConnected } returns true
            coEvery { playback.status("u1") } returns
                ApiResult.Ok(PlaybackStatusDto("u1", true, null))
            val viewModel = vm()
            viewModel.play(station)
            advanceUntilIdle()
            coVerify(exactly = 0) { localPlaybackStarter.start(any<StationDto>(), any<Boolean>(), any<Boolean>()) }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `emisora hls tambien pasa por el precheck`() =
        runTest {
            val hls = StationDto(id = "h1", name = "HLS", url = "https://host/live.m3u8")
            coEvery { playback.status("h1") } returns
                ApiResult.Ok(PlaybackStatusDto("h1", true, null))
            val viewModel = vm()
            viewModel.play(hls)
            advanceUntilIdle()
            coVerify(exactly = 1) { playback.status("h1") }
            assertTrue(viewModel.state.value is PlayerState.Buffering)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `checkAvailability publica el resultado y play lo reutiliza`() =
        runTest {
            coEvery { playback.status("u1") } returns
                ApiResult.Ok(PlaybackStatusDto("u1", true, null))
            val viewModel = vm()
            viewModel.checkAvailability(station)
            advanceUntilIdle()
            assertEquals(true, viewModel.availability.value?.playable)

            viewModel.play(station)
            advanceUntilIdle()

            coVerify(exactly = 1) { playback.status("u1") }
            coVerify(exactly = 1) { localPlaybackStarter.start(station, true, true) }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `checkAvailability no playable bloquea el play sin segunda consulta`() =
        runTest {
            coEvery { playback.status("u1") } returns
                ApiResult.Ok(PlaybackStatusDto("u1", false, PlaybackStatusReason.STREAM_UNAVAILABLE))
            val viewModel = vm()
            viewModel.checkAvailability(station)
            advanceUntilIdle()

            viewModel.play(station)
            advanceUntilIdle()

            assertTrue(viewModel.state.value is PlayerState.Error)
            coVerify(exactly = 1) { playback.status("u1") }
            coVerify(exactly = 0) { localPlaybackStarter.start(any<StationDto>(), any<Boolean>(), any<Boolean>()) }
        }

    @Test
    fun `cancelAvailability cancela la consulta y limpia el estado`() {
        val viewModel = vm()
        viewModel.checkAvailability(station)
        viewModel.cancelAvailability()
        assertNull(viewModel.availability.value)
    }

    @Test
    fun `toggleMute silencia y restaura el volumen`() {
        val viewModel = vm()
        viewModel.toggleMute()
        assertTrue(viewModel.isMuted.value)
        verify { exoPlayer.volume = 0f }
        viewModel.toggleMute()
        assertTrue(!viewModel.isMuted.value)
        verify { exoPlayer.volume = 1f }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `mute se resetea al reproducir otra emisora`() =
        runTest {
            coEvery { playback.status("u1") } returns
                ApiResult.Ok(PlaybackStatusDto("u1", false, PlaybackStatusReason.STREAM_UNAVAILABLE))
            val viewModel = vm()
            viewModel.toggleMute()
            viewModel.play(station)
            advanceUntilIdle()
            assertTrue(!viewModel.isMuted.value)
        }

    @Test
    fun `mute se resetea al detener`() {
        val viewModel = vm()
        viewModel.toggleMute()
        viewModel.stop()
        assertTrue(!viewModel.isMuted.value)
        assertTrue(viewModel.state.value is PlayerState.Idle)
    }

    @Test
    fun `isMuted refleja el controlador de volumen`() {
        val viewModel = vm()
        volumeController.setMuted(true)
        assertTrue(viewModel.isMuted.value)
        volumeController.setMuted(false)
        assertTrue(!viewModel.isMuted.value)
    }

    @Test
    fun `cancelLoad sin carga queda en Idle`() {
        val viewModel = vm()
        viewModel.cancelLoad()
        assertTrue(viewModel.state.value is PlayerState.Idle)
    }

    @Test
    fun `cancelLoad durante la carga cancela y queda en Idle`() {
        coEvery { playback.status("u1") } coAnswers {
            delay(500)
            ApiResult.Ok(PlaybackStatusDto("u1", false, "tarde"))
        }
        val viewModel = vm()
        viewModel.play(station)
        assertTrue(viewModel.state.value is PlayerState.Buffering)
        viewModel.cancelLoad()
        assertTrue(viewModel.state.value is PlayerState.Idle)
        Thread.sleep(700)
        assertTrue(viewModel.state.value is PlayerState.Idle)
    }

    private fun captureListener(): Player.Listener {
        val listenerSlot = slot<Player.Listener>()
        verify { exoPlayer.addListener(capture(listenerSlot)) }
        return listenerSlot.captured
    }

    @Test
    fun `onPlayerError durante Buffering no fija Error, lo hace el manager`() {
        val viewModel = vm()
        val listener = captureListener()
        viewModel.play(station)
        assertTrue(viewModel.state.value is PlayerState.Buffering)
        listener.onPlayerError(mockk<PlaybackException>(relaxed = true))
        assertTrue(viewModel.state.value is PlayerState.Buffering)
    }

    @Test
    fun `onPlayerError durante Playing no fija Error, lo hace el manager`() {
        val viewModel = vm()
        val listener = captureListener()
        viewModel.play(station)
        listener.onPlaybackStateChanged(Player.STATE_READY)
        every { castPlayerManager.activePlayer } returns mockk { every { playWhenReady } returns true }
        listener.onIsPlayingChanged(true)
        assertTrue(viewModel.state.value is PlayerState.Playing)
        listener.onPlayerError(mockk<PlaybackException>(relaxed = true))
        assertTrue(viewModel.state.value is PlayerState.Playing)
    }

    @Test
    fun `onPlayerError en Idle no cambia estado`() {
        val viewModel = vm()
        val listener = captureListener()
        assertTrue(viewModel.state.value is PlayerState.Idle)
        listener.onPlayerError(mockk<PlaybackException>(relaxed = true))
        assertTrue(viewModel.state.value is PlayerState.Idle)
    }

    @Test
    fun `full player visible se abre y cierra`() {
        val viewModel = vm()
        assertTrue(!viewModel.fullPlayerVisible.value)
        viewModel.openFullPlayer()
        assertTrue(viewModel.fullPlayerVisible.value)
        viewModel.closeFullPlayer()
        assertTrue(!viewModel.fullPlayerVisible.value)
    }

    @Test
    fun `stop oculta el reproductor completo`() {
        val viewModel = vm()
        viewModel.openFullPlayer()
        viewModel.stop()
        assertTrue(!viewModel.fullPlayerVisible.value)
    }

    @Test
    fun `parar descarta el envio pendiente al receptor`() {
        vm().stop()

        verify(exactly = 1) { castPlayerManager.cancelPendingLoad() }
    }

    @Test
    fun `toggle pausa el CastPlayer cuando el estado efectivo es Playing`() {
        every { castPlayerManager.castState } returns
            MutableStateFlow<CastPlayerState>(
                CastPlayerState.Cast(PlayerState.Playing(station), "TV", CastConnectionState.CONNECTED),
            )
        every { castPlayerManager.isCastConnected } returns true
        val castPlayer = mockk<Player>(relaxed = true)
        every { castPlayerManager.activePlayer } returns castPlayer

        vm().toggle()

        verify { castPlayer.playWhenReady = false }
    }

    @Test
    fun `toggle reanuda el CastPlayer cuando el estado efectivo es Paused`() {
        every { castPlayerManager.castState } returns
            MutableStateFlow<CastPlayerState>(
                CastPlayerState.Cast(PlayerState.Paused(station), "TV", CastConnectionState.CONNECTED),
            )
        every { castPlayerManager.isCastConnected } returns true
        val castPlayer = mockk<Player>(relaxed = true)
        every { castPlayerManager.activePlayer } returns castPlayer

        vm().toggle()

        verify { castPlayer.playWhenReady = true }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `retry reintenta la emisora del error de Cast`() =
        runTest {
            every { castPlayerManager.castState } returns
                MutableStateFlow<CastPlayerState>(
                    CastPlayerState.Cast(PlayerState.Error(station, "boom"), "TV", CastConnectionState.CONNECTED),
                )
            every { castPlayerManager.isCastConnected } returns true
            coEvery { playback.status("u1") } returns ApiResult.Ok(PlaybackStatusDto("u1", true, null))

            val viewModel = vm()
            viewModel.retry()
            advanceUntilIdle()

            coVerify(exactly = 1) { playback.status("u1") }
        }

    @Test
    fun `sesion Cast perdida muestra aviso accionable sin arrancar el player local`() {
        val viewModel = vm()
        viewModel.play(station)
        assertTrue(viewModel.state.value is PlayerState.Buffering)

        castNotices.tryEmit(CastNotice.SessionLost("TV"))

        val state = viewModel.state.value
        assertTrue(state is PlayerState.Error)
        assertEquals(station, (state as PlayerState.Error).station)
        assertTrue(state.message.contains("TV"))
        verify(exactly = 0) { castExoPlayer.setMediaSource(any()) }
        verify(exactly = 0) { castPlayerManager.connectToStation(any(), any()) }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `retry tras perdida de sesion arranca la reproduccion local`() =
        runTest {
            coEvery { playback.status("u1") } returns ApiResult.Ok(PlaybackStatusDto("u1", true, null))
            val viewModel = vm()
            viewModel.play(station)
            advanceUntilIdle()
            castNotices.tryEmit(CastNotice.SessionLost("TV"))
            assertTrue(viewModel.state.value is PlayerState.Error)

            viewModel.retry()
            advanceUntilIdle()

            assertTrue(viewModel.state.value is PlayerState.Buffering)
            coVerify(exactly = 1) { playback.status("u1") }
            verify(exactly = 0) { castPlayerManager.connectToStation(any(), any()) }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `sesion Cast perdida reenvia la emisora al reconectar`() =
        runTest {
            every { castPlayerManager.isCastConnected } returns true
            coEvery { playback.status("u1") } returns ApiResult.Ok(PlaybackStatusDto("u1", true, null))
            val viewModel = vm()
            viewModel.play(station)
            advanceUntilIdle()
            castNotices.tryEmit(CastNotice.SessionLost("Dormitorio"))
            advanceUntilIdle()
            assertTrue(viewModel.state.value is PlayerState.Error)

            castConnectionState.value = CastConnectionState.CONNECTED
            advanceUntilIdle()

            assertTrue(viewModel.state.value is PlayerState.Buffering)
            coVerify(exactly = 1) { playback.status("u1") }
            verify(exactly = 2) { castPlayerManager.connectToStation(station, any()) }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `retry con Cast conectado en idle reenvia la emisora`() =
        runTest {
            every { castPlayerManager.isCastConnected } returns true
            every { castPlayerManager.castState } returns
                MutableStateFlow<CastPlayerState>(
                    CastPlayerState.Cast(PlayerState.Idle, "TV", CastConnectionState.CONNECTED),
                )
            coEvery { playback.status("u1") } returns ApiResult.Ok(PlaybackStatusDto("u1", true, null))
            val viewModel = vm()
            viewModel.play(station)
            advanceUntilIdle()
            castNotices.tryEmit(CastNotice.SessionLost("TV"))
            advanceUntilIdle()

            viewModel.retry()
            advanceUntilIdle()

            coVerify(exactly = 1) { playback.status("u1") }
            verify(exactly = 2) { castPlayerManager.connectToStation(station, any()) }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `sesion Cast perdida no reenvia a un dispositivo distinto`() =
        runTest {
            every { castPlayerManager.isCastConnected } returns true
            every { castPlayerManager.castState } returns
                MutableStateFlow<CastPlayerState>(
                    CastPlayerState.Cast(PlayerState.Idle, "TV LG", CastConnectionState.CONNECTED),
                )
            coEvery { playback.status("u1") } returns ApiResult.Ok(PlaybackStatusDto("u1", true, null))
            val viewModel = vm()
            viewModel.play(station)
            advanceUntilIdle()
            castNotices.tryEmit(CastNotice.SessionLost("Dormitorio"))
            advanceUntilIdle()

            castConnectionState.value = CastConnectionState.CONNECTED
            advanceUntilIdle()

            assertTrue(viewModel.state.value is PlayerState.Error)
            coVerify(exactly = 1) { playback.status("u1") }
            verify(exactly = 1) { castPlayerManager.connectToStation(station, any()) }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `recovery Reconnecting se refleja en el estado`() =
        runTest {
            every { activeStationHolder.station } returns station
            recoveryStatus.value = RecoveryState.Reconnecting("u1", 2, 5, InterruptionCause.STALL)
            val viewModel = vm()
            advanceUntilIdle()
            val state = viewModel.state.value
            assertTrue(state is PlayerState.Reconnecting)
            assertEquals(2, (state as PlayerState.Reconnecting).attempt)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `recovery inicial se muestra como Buffering retrying`() =
        runTest {
            every { activeStationHolder.station } returns station
            recoveryStatus.value =
                RecoveryState.Reconnecting(
                    "u1",
                    1,
                    6,
                    InterruptionCause.NETWORK_ERROR,
                    initial = true,
                )
            val viewModel = vm()
            advanceUntilIdle()
            val state = viewModel.state.value
            assertTrue(state is PlayerState.Buffering)
            assertTrue((state as PlayerState.Buffering).retrying)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `recovery WaitingForNetwork se refleja como espera de red`() =
        runTest {
            every { activeStationHolder.station } returns station
            recoveryStatus.value = RecoveryState.WaitingForNetwork("u1", InterruptionCause.NO_CONNECTIVITY)
            val viewModel = vm()
            advanceUntilIdle()
            val state = viewModel.state.value
            assertTrue(state is PlayerState.Reconnecting)
            assertTrue((state as PlayerState.Reconnecting).waitingForNetwork)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `recovery Failed de credenciales expone EDIT_SERVER`() =
        runTest {
            every { activeStationHolder.station } returns station
            recoveryStatus.value =
                RecoveryState.Failed(
                    "u1",
                    InterruptionCause.AUTH_ERROR,
                    "La sesión del servidor ha caducado.",
                    PlayerErrorAction.EDIT_SERVER,
                )
            val viewModel = vm()
            advanceUntilIdle()
            val state = viewModel.state.value
            assertTrue(state is PlayerState.Error)
            assertEquals(PlayerErrorAction.EDIT_SERVER, (state as PlayerState.Error).action)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `profile applying se muestra como ajuste en curso`() =
        runTest {
            every { activeStationHolder.station } returns station
            profileApplying.value = true
            val viewModel = vm()
            advanceUntilIdle()
            val state = viewModel.state.value
            assertTrue(state is PlayerState.Reconnecting)
            assertTrue((state as PlayerState.Reconnecting).applying)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `syncFromHolder restaura un error persistido`() {
        every { activeStationHolder.station } returns station
        every { activeStationHolder.playerState } returns PlayerStateType.ERROR
        val viewModel = vm()
        assertTrue(viewModel.state.value is PlayerState.Error)
    }
}

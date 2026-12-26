package com.izquierdojl.tolocharadio.domain.podcasts

import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.ExoPlayer
import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.cast.CastConnectionState
import com.izquierdojl.tolocharadio.cast.CastPlayerManager
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.core.network.FakeConnectivityMonitor
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.feature.player.EpisodeMediaSourceFactory
import com.izquierdojl.tolocharadio.feature.player.PlaybackClock
import com.izquierdojl.tolocharadio.feature.player.PlaybackEngine
import com.izquierdojl.tolocharadio.feature.player.VoiceBoostController
import com.izquierdojl.tolocharadio.support.testEpisode
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Propagación de la posición al Cast (bug 0056) y recuperación de red (bug 0057). */
class EpisodePlaybackControllerTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val cast = mockk<CastPlayerManager>(relaxed = true)
    private val localPlayer = mockk<ExoPlayer>(relaxed = true)
    private val engine = mockk<PlaybackEngine>(relaxed = true)
    private val episodeSources = mockk<EpisodeMediaSourceFactory>(relaxed = true)
    private val episodePrefetch = mockk<EpisodePrefetch>(relaxed = true)
    private val voiceBoost = mockk<VoiceBoostController>(relaxed = true)
    private val connectionState = MutableStateFlow(CastConnectionState.DISCONNECTED)
    private val remotePlayer = mockk<Player>(relaxed = true)
    private val resolve = mockk<ResolveEpisodePlaybackUseCase>(relaxed = true)
    private val connectivity = FakeConnectivityMonitor(initialOnline = true)

    private val episode = testEpisode(id = 3L)
    private val podcast = PodcastSummary(id = 7L, feedUrl = "https://feeds/7", title = "Programa")
    private val source = EpisodePlaybackSource("https://cdn/e.mp3", local = false, expiresAt = 0L)

    private fun TestScope.controller(): EpisodePlaybackController {
        every { engine.player } returns localPlayer
        every { cast.isCastConnected } returns false
        every { cast.isCastActive } returns false
        every { cast.activePlayer } returns localPlayer
        every { cast.connectionState } returns connectionState
        every { localPlayer.playbackState } returns Player.STATE_READY
        every { localPlayer.playerError } returns null
        return EpisodePlaybackController(
            engine = engine,
            cast = cast,
            episodeSources = episodeSources,
            episodePrefetch = episodePrefetch,
            voiceBoost = voiceBoost,
            connectivity = connectivity,
            resolve = resolve,
            clock = PlaybackClock { testScheduler.currentTime },
            scope = backgroundScope,
        )
    }

    private fun listenerOf(): Player.Listener {
        val listener = slot<Player.Listener>()
        verify { localPlayer.addListener(capture(listener)) }
        return listener.captured
    }

    private fun networkError(): PlaybackException {
        val code = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
        return PlaybackException("net", null, code)
    }

    private fun parserError(): PlaybackException {
        val code = PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED
        return PlaybackException("parser", null, code)
    }

    @Test
    fun `play en Cast propaga la posicion de reanudacion`() =
        runTest {
            every { cast.isCastConnected } returns true
            every { cast.isCastActive } returns true
            every { cast.activePlayer } returns localPlayer
            every { cast.connectionState } returns MutableStateFlow(CastConnectionState.CONNECTED)
            val controller =
                EpisodePlaybackController(
                    engine = engine,
                    cast = cast,
                    episodeSources = episodeSources,
                    episodePrefetch = episodePrefetch,
                    voiceBoost = voiceBoost,
                    connectivity = connectivity,
                    resolve = resolve,
                    clock = PlaybackClock { testScheduler.currentTime },
                    scope = backgroundScope,
                )

            controller.play(source, episode, podcast, startMs = 120_000L, rate = 1f)

            verify(exactly = 1) {
                cast.connectToEpisode(source.uri, episode.title, podcast.title, 120_000L)
            }
            val state = controller.state.value as EpisodePlaybackController.State.Active
            assertEquals(120_000L, state.positionMs)
            assertEquals(true, state.casting)
        }

    @Test
    fun `sin red espera y reanuda en la ultima posicion`() =
        runTest {
            val controller = controller()
            controller.play(source, episode, podcast, startMs = 0L, rate = 1f)
            controller.seekTo(90_000L)
            connectivity.setOnline(false)

            listenerOf().onPlayerError(networkError())
            advanceUntilIdle()

            val waiting = controller.state.value as EpisodePlaybackController.State.WaitingForNetwork
            assertEquals(90_000L, waiting.positionMs)

            connectivity.setOnline(true)
            advanceUntilIdle()

            val active = controller.state.value as EpisodePlaybackController.State.Active
            assertTrue(active.playing)
            assertEquals(90_000L, active.positionMs)
            verify(exactly = 2) { episodeSources.create(any(), any(), any()) }
        }

    @Test
    fun `la pausa cancela la espera de red y no recarga`() =
        runTest {
            val controller = controller()
            controller.play(source, episode, podcast, startMs = 0L, rate = 1f)
            controller.seekTo(60_000L)
            connectivity.setOnline(false)
            listenerOf().onPlayerError(networkError())
            advanceUntilIdle()

            controller.pause()
            connectivity.setOnline(true)
            advanceUntilIdle()

            val paused = controller.state.value as EpisodePlaybackController.State.Active
            assertFalse(paused.playing)
            assertEquals(60_000L, paused.positionMs)
            verify(exactly = 1) { episodeSources.create(any(), any(), any()) }
        }

    @Test
    fun `un error de formato no se reintenta`() =
        runTest {
            val controller = controller()
            controller.play(source, episode, podcast, startMs = 0L, rate = 1f)

            listenerOf().onPlayerError(parserError())
            advanceUntilIdle()

            assertTrue(controller.state.value is EpisodePlaybackController.State.Error)
            verify(exactly = 1) { episodeSources.create(any(), any(), any()) }
        }

    @Test
    fun `resume desde error reintenta en la posicion guardada`() =
        runTest {
            val controller = controller()
            controller.play(source, episode, podcast, startMs = 0L, rate = 1f)
            controller.seekTo(30_000L)
            listenerOf().onPlayerError(parserError())
            advanceUntilIdle()

            controller.resume()
            advanceUntilIdle()

            val active = controller.state.value as EpisodePlaybackController.State.Active
            assertTrue(active.playing)
            assertEquals(30_000L, active.positionMs)
            verify(exactly = 2) { episodeSources.create(any(), any(), any()) }
        }

    private fun TestScope.eventsOf(controller: EpisodePlaybackController): List<EpisodePlayerEvent> {
        val events = mutableListOf<EpisodePlayerEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            controller.events.collect { events += it }
        }
        return events
    }

    private fun EpisodePlaybackController.playingNow(): Boolean? {
        val active = state.value as? EpisodePlaybackController.State.Active
        return active?.playing
    }

    @Test
    fun `cue desde Idle carga en pausa sin tocar el player`() =
        runTest {
            val controller = controller()

            controller.cue(episode, podcast, positionMs = 720_000L, rate = 1.5f)

            val cued = controller.state.value as EpisodePlaybackController.State.Cued
            assertEquals(720_000L, cued.positionMs)
            assertEquals(1_800_000L, cued.durationMs)
            assertEquals(1.5f, cued.rate)
            assertEquals(720_000L, controller.positionMs())
            assertFalse(controller.isEpisodeActive())
            verify(exactly = 0) { localPlayer.stop() }
            verify(exactly = 0) { episodeSources.create(any(), any(), any()) }
        }

    @Test
    fun `cue suelta la fuente anterior para que nadie pueda reanudarla`() =
        runTest {
            val controller = controller()
            controller.play(source, episode, podcast, startMs = 0L, rate = 1f)

            controller.cue(testEpisode(id = 4L), podcast, positionMs = 5_000L, rate = 1f)

            verify { localPlayer.removeListener(any()) }
            verify { localPlayer.stop() }
            verify { localPlayer.clearMediaItems() }
        }

    @Test
    fun `en Cued buscar, saltar y la velocidad solo cambian el estado`() =
        runTest {
            val controller = controller()
            controller.cue(episode, podcast, positionMs = 100_000L, rate = 1f)

            controller.seekTo(200_000L)
            controller.skip(-250_000L)
            controller.skip(5_000_000L)
            controller.setRate(2f)
            controller.pause()
            controller.resume()

            val cued = controller.state.value as EpisodePlaybackController.State.Cued
            assertEquals(1_800_000L, cued.positionMs)
            assertEquals(2f, cued.rate)
            verify(exactly = 0) { localPlayer.seekTo(any()) }
            verify(exactly = 0) { localPlayer.playWhenReady = any() }
        }

    @Test
    fun `stop desde Cued no toca el player`() =
        runTest {
            val controller = controller()
            controller.cue(episode, podcast, positionMs = 100_000L, rate = 1f)

            assertEquals(100_000L, controller.stop())

            assertEquals(EpisodePlaybackController.State.Idle, controller.state.value)
            verify(exactly = 0) { localPlayer.stop() }
        }

    @Test
    fun `pausar y reanudar desde fuera actualiza el estado`() =
        runTest {
            val controller = controller()
            controller.play(source, episode, podcast, startMs = 0L, rate = 1f)
            val listener = listenerOf()

            listener.onPlayWhenReadyChanged(false, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            assertEquals(false, controller.playingNow())

            listener.onPlayWhenReadyChanged(true, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            assertEquals(true, controller.playingNow())
        }

    @Test
    fun `desconectar los auriculares marca pausa`() =
        runTest {
            val controller = controller()
            controller.play(source, episode, podcast, startMs = 0L, rate = 1f)

            listenerOf().onPlayWhenReadyChanged(
                false,
                Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY,
            )

            assertEquals(false, controller.playingNow())
        }

    @Test
    fun `una parada externa del player se notifica con la posicion`() =
        runTest {
            val controller = controller()
            val events = eventsOf(controller)
            controller.play(source, episode, podcast, startMs = 0L, rate = 1f)
            controller.seekTo(45_000L)

            listenerOf().onPlaybackStateChanged(Player.STATE_IDLE)

            assertEquals(listOf(EpisodePlayerEvent.StoppedExternally(episode.id, 45_000L)), events)
        }

    @Test
    fun `quedar en reposo por un error no es una parada externa`() =
        runTest {
            val controller = controller()
            val events = eventsOf(controller)
            controller.play(source, episode, podcast, startMs = 0L, rate = 1f)
            every { localPlayer.playerError } returns mockk<ExoPlaybackException>()

            listenerOf().onPlaybackStateChanged(Player.STATE_IDLE)

            assertTrue(events.isEmpty())
        }

    @Test
    fun `volver a sonar desde el error recupera el estado`() =
        runTest {
            val controller = controller()
            controller.play(source, episode, podcast, startMs = 0L, rate = 1f)
            val listener = listenerOf()
            listener.onPlayerError(parserError())
            advanceUntilIdle()

            listener.onIsPlayingChanged(true)

            assertEquals(true, controller.playingNow())
        }

    private fun connectCast() {
        every { cast.isCastConnected } returns true
        every { cast.isCastActive } returns true
        every { cast.activePlayer } returns remotePlayer
        connectionState.value = CastConnectionState.CONNECTED
    }

    @Test
    fun `conectar a mitad de episodio lo envia a Cast con su posicion`() =
        runTest {
            val controller = controller()
            controller.play(source, episode, podcast, startMs = 0L, rate = 1f)
            every { localPlayer.currentPosition } returns 95_000L

            connectCast()

            verify(exactly = 1) { cast.connectToEpisode(source.uri, episode.title, podcast.title, 95_000L) }
            verify { localPlayer.stop() }
            val active = controller.state.value as EpisodePlaybackController.State.Active
            assertTrue(active.casting)
            assertTrue(active.playing)
            assertEquals(95_000L, active.positionMs)
        }

    @Test
    fun `conectar con el episodio en pausa lo carga sin reproducir`() =
        runTest {
            val controller = controller()
            controller.play(source, episode, podcast, startMs = 40_000L, rate = 1f)
            controller.pause()

            connectCast()

            verify(exactly = 1) {
                cast.connectToEpisode(source.uri, episode.title, podcast.title, 40_000L, playWhenReady = false)
            }
            assertEquals(false, controller.playingNow())
        }

    @Test
    fun `una descarga se envia a Cast con su url firmada`() =
        runTest {
            val download = EpisodePlaybackSource("content://descargas/3", local = true, expiresAt = Long.MAX_VALUE)
            coEvery { resolve(episode) } returns ApiResult.Ok(source)
            val controller = controller()
            controller.play(download, episode, podcast, startMs = 10_000L, rate = 1f)

            connectCast()

            verify(exactly = 1) { cast.connectToEpisode(source.uri, episode.title, podcast.title, 10_000L) }
            verify(exactly = 0) { cast.connectToEpisode(download.uri, any(), any(), any(), any()) }
        }

    @Test
    fun `sin url firmada la descarga acaba en error y no en silencio`() =
        runTest {
            val download = EpisodePlaybackSource("content://descargas/3", local = true, expiresAt = Long.MAX_VALUE)
            coEvery { resolve(episode) } returns ApiResult.Err(DomainError.NotFound("x"))
            val controller = controller()
            controller.play(download, episode, podcast, startMs = 10_000L, rate = 1f)

            connectCast()

            assertTrue(controller.state.value is EpisodePlaybackController.State.Error)
            verify(exactly = 0) { cast.connectToEpisode(any(), any(), any(), any(), any()) }
        }

    @Test
    fun `reconectar con el episodio ya en el receptor no lo recarga`() =
        runTest {
            every { cast.isRemoteMedia(source.uri) } returns true
            val controller = controller()
            controller.play(source, episode, podcast, startMs = 0L, rate = 1f)

            connectCast()

            verify(exactly = 0) { cast.connectToEpisode(any(), any(), any(), any(), any()) }
            assertTrue((controller.state.value as EpisodePlaybackController.State.Active).casting)
        }

    private fun suspendCast() {
        every { cast.isCastConnected } returns false
        connectionState.value = CastConnectionState.RECONNECTING
    }

    private fun endCast(byUser: Boolean) {
        every { cast.isCastConnected } returns false
        every { cast.isCastActive } returns false
        every { cast.activePlayer } returns localPlayer
        every { cast.endedByUser } returns byUser
        connectionState.value = CastConnectionState.DISCONNECTED
    }

    private fun remoteListener(): Player.Listener {
        val listener = slot<Player.Listener>()
        verify { remotePlayer.addListener(capture(listener)) }
        return listener.captured
    }

    private fun active(controller: EpisodePlaybackController): EpisodePlaybackController.State.Active {
        return controller.state.value as EpisodePlaybackController.State.Active
    }

    @Test
    fun `una suspension de Cast no arranca el movil ni recarga al volver`() =
        runTest {
            val controller = controller()
            controller.play(source, episode, podcast, startMs = 0L, rate = 1f)
            connectCast()

            suspendCast()
            assertTrue(active(controller).casting)
            assertTrue(active(controller).playing)
            connectCast()

            verify(exactly = 1) { episodeSources.create(any(), any(), any()) }
            verify(exactly = 1) { cast.connectToEpisode(any(), any(), any(), any(), any()) }
        }

    @Test
    fun `perder el receptor deja el episodio en pausa en el movil`() =
        runTest {
            val controller = controller()
            controller.play(source, episode, podcast, startMs = 70_000L, rate = 1f)
            connectCast()
            suspendCast()

            endCast(byUser = false)

            assertFalse(active(controller).playing)
            assertFalse(active(controller).casting)
            assertEquals(70_000L, active(controller).positionMs)
            verify { localPlayer.playWhenReady = false }
            verify(exactly = 1) { localPlayer.playWhenReady = true }
        }

    @Test
    fun `al volver al movil se renueva la url firmada vencida`() =
        runTest {
            val fresh = source.copy(uri = "https://cdn/e.mp3?nueva")
            val controller = controller()
            controller.play(source, episode, podcast, startMs = 0L, rate = 1f)
            connectCast()
            every { resolve.needsRefresh(source, any(), any()) } returns true
            coEvery { resolve(episode) } returns ApiResult.Ok(fresh)

            endCast(byUser = false)
            connectCast()

            verify(exactly = 2) { episodeSources.create(any(), any(), any()) }
            verify(exactly = 1) { cast.connectToEpisode(fresh.uri, any(), any(), any(), any()) }
        }

    @Test
    fun `reconectar tras una perdida continua sonando en el receptor`() =
        runTest {
            val controller = controller()
            controller.play(source, episode, podcast, startMs = 0L, rate = 1f)
            connectCast()
            endCast(byUser = false)

            connectCast()

            assertTrue(active(controller).playing)
            verify(exactly = 0) {
                cast.connectToEpisode(any(), any(), any(), any(), playWhenReady = false)
            }
        }

    @Test
    fun `parar Cast a proposito continua sonando en el movil`() =
        runTest {
            val controller = controller()
            controller.play(source, episode, podcast, startMs = 0L, rate = 1f)
            connectCast()

            endCast(byUser = true)

            assertTrue(active(controller).playing)
            verify(exactly = 2) { localPlayer.playWhenReady = true }
        }

    @Test
    fun `el final en el receptor avanza la cola con la duracion conocida`() =
        runTest {
            every { remotePlayer.duration } returns -9_223_372_036_854_775_807L
            val controller = controller()
            val events = eventsOf(controller)
            controller.play(source, episode, podcast, startMs = 0L, rate = 1f)
            connectCast()
            val listener = remoteListener()
            listener.onPlaybackStateChanged(Player.STATE_READY)

            every { cast.hasRemoteFinished() } returns true
            listener.onPlaybackStateChanged(Player.STATE_IDLE)

            assertEquals(listOf(EpisodePlayerEvent.Ended(episode.id, 1_800L)), events)
        }

    @Test
    fun `un reposo del receptor sin final no avanza la cola`() =
        runTest {
            val controller = controller()
            val events = eventsOf(controller)
            controller.play(source, episode, podcast, startMs = 0L, rate = 1f)
            connectCast()
            val listener = remoteListener()
            listener.onPlaybackStateChanged(Player.STATE_READY)

            listener.onPlaybackStateChanged(Player.STATE_IDLE)

            assertTrue(events.isEmpty())
        }

    @Test
    fun `el final del episodio anterior no salta el que aun no ha cargado`() =
        runTest {
            val controller = controller()
            val events = eventsOf(controller)
            connectCast()
            every { cast.hasRemoteFinished() } returns true

            controller.play(source, episode, podcast, startMs = 0L, rate = 1f)
            testScheduler.advanceTimeBy(5_000)

            assertTrue(events.isEmpty())
        }

    @Test
    fun `si termino durante la suspension la cola avanza al volver`() =
        runTest {
            val controller = controller()
            val events = eventsOf(controller)
            controller.play(source, episode, podcast, startMs = 0L, rate = 1f)
            connectCast()
            remoteListener().onPlaybackStateChanged(Player.STATE_READY)
            suspendCast()
            every { cast.hasRemoteFinished() } returns true
            testScheduler.advanceTimeBy(3_000)
            assertTrue(events.isEmpty())

            connectCast()
            testScheduler.advanceTimeBy(3_000)

            assertEquals(1, events.size)
        }

    @Test
    fun `un episodio elegido durante la suspension se envia al volver`() =
        runTest {
            val controller = controller()
            controller.play(source, episode, podcast, startMs = 0L, rate = 1f)
            connectCast()
            suspendCast()
            every { remotePlayer.currentPosition } returns 900_000L
            val other = testEpisode(id = 4L)
            val otherSource = source.copy(uri = "https://cdn/f.mp3")

            controller.play(otherSource, other, podcast, startMs = 20_000L, rate = 1f)
            testScheduler.advanceTimeBy(3_000)
            verify(exactly = 0) { cast.connectToEpisode(otherSource.uri, any(), any(), any(), any()) }
            connectCast()

            verify(exactly = 1) {
                cast.connectToEpisode(otherSource.uri, other.title, podcast.title, 20_000L)
            }
        }

    @Test
    fun `pausar durante la suspension se recuerda para el receptor`() =
        runTest {
            val controller = controller()
            controller.play(source, episode, podcast, startMs = 0L, rate = 1f)
            connectCast()
            suspendCast()

            controller.pause()

            verify { cast.deferPlayWhenReady(false) }
            assertFalse(active(controller).playing)
        }
}

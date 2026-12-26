package com.izquierdojl.tolocharadio.cast

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.PowerManager
import androidx.media3.cast.CastPlayer
import androidx.media3.common.Player
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastReasonCodes
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManager
import com.google.android.gms.cast.framework.SessionManagerListener
import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.core.util.CastPermissions
import com.izquierdojl.tolocharadio.data.remote.dto.StationDto
import com.izquierdojl.tolocharadio.domain.playback.PlaybackSource
import com.izquierdojl.tolocharadio.feature.player.ActiveStationHolder
import com.izquierdojl.tolocharadio.feature.player.PlaybackEngine
import com.izquierdojl.tolocharadio.feature.player.PlayerStateType
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkAll
import io.mockk.verify
import io.mockk.verifyOrder
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Ciclo de vida de la sesión Cast: suspensión, vuelta y pérdida (bug 0074). */
class CastPlayerManagerTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val sessions = mockk<SessionManager>(relaxed = true)
    private val castContext = mockk<CastContext>(relaxed = true) { every { sessionManager } returns sessions }
    private val session = mockk<CastSession>(relaxed = true)
    private val castPlayer = mockk<CastPlayer>(relaxed = true)
    private val wakeLock = mockk<PowerManager.WakeLock>(relaxed = true)
    private val power = mockk<PowerManager> { every { newWakeLock(any(), any()) } returns wakeLock }
    private val context =
        mockk<Context>(relaxed = true) {
            every { getSystemService(Context.AUDIO_SERVICE) } returns mockk<AudioManager>(relaxed = true)
            every { getSystemService(Context.POWER_SERVICE) } returns power
        }
    private val engine = mockk<PlaybackEngine>(relaxed = true)
    private val station = StationDto(id = "u1", name = "Tolocha")
    private val holder = ActiveStationHolder()

    @Before
    fun setUp() {
        mockkStatic(CastContext::class)
        every { CastContext.getSharedInstance(any<Context>()) } returns castContext
        mockkObject(CastPermissions)
        every { CastPermissions.areGranted(any()) } returns true
        mockkConstructor(AudioAttributes.Builder::class, AudioFocusRequest.Builder::class)
        every { anyConstructed<AudioAttributes.Builder>().setUsage(any()) } answers { self as AudioAttributes.Builder }
        every { anyConstructed<AudioAttributes.Builder>().setContentType(any()) } answers
            { self as AudioAttributes.Builder }
        every { anyConstructed<AudioAttributes.Builder>().build() } returns mockk()
        every { anyConstructed<AudioFocusRequest.Builder>().setAudioAttributes(any()) } answers
            { self as AudioFocusRequest.Builder }
        every { anyConstructed<AudioFocusRequest.Builder>().setOnAudioFocusChangeListener(any()) } answers
            { self as AudioFocusRequest.Builder }
        every { anyConstructed<AudioFocusRequest.Builder>().setAcceptsDelayedFocusGain(any()) } answers
            { self as AudioFocusRequest.Builder }
        every { anyConstructed<AudioFocusRequest.Builder>().build() } returns mockk()
        every { castPlayer.playWhenReady } returns true
        every { castPlayer.playbackState } returns Player.STATE_READY
        every { castPlayer.isPlaying } returns true
        every { castPlayer.mediaItemCount } returns 1
    }

    @After
    fun tearDown() = unmockkAll()

    private fun TestScope.manager() =
        CastPlayerManager(
            context = context,
            activeStationHolder = holder,
            prefs = mockk(relaxed = true),
            engine = engine,
            mediaItemFactory = mockk(relaxed = true),
            volume = mockk(relaxed = true),
            sessionState = mockk(relaxed = true),
            localSessionPlayer = mockk(relaxed = true),
            scope = backgroundScope,
        ).apply { createPlayer = { castPlayer } }

    private fun sdk(): SessionManagerListener<CastSession> {
        val listener = slot<SessionManagerListener<CastSession>>()
        verify { sessions.addSessionManagerListener(capture(listener), CastSession::class.java) }
        return listener.captured
    }

    private fun TestScope.noticesOf(manager: CastPlayerManager): List<CastNotice> {
        val notices = mutableListOf<CastNotice>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { manager.notices.collect { notices += it } }
        return notices
    }

    @Test
    fun `la suspension conserva el receptor como player activo`() =
        runTest {
            val manager = manager()
            sdk().onSessionStarted(session, "s")

            sdk().onSessionSuspended(session, 1)

            assertFalse(manager.isCastConnected)
            assertTrue(manager.isCastActive)
            assertSame(castPlayer, manager.activePlayer)
            verify(exactly = 0) { castPlayer.release() }
        }

    @Test
    fun `sin player previo reanudar una sesion no retiene la salida local`() =
        runTest {
            val manager = manager()

            sdk().onSessionResuming(session, "s")

            assertFalse(manager.isCastActive)
        }

    @Test
    fun `la pausa dada en suspension se envia al volver`() =
        runTest {
            val manager = manager()
            sdk().onSessionStarted(session, "s")
            sdk().onSessionSuspended(session, 1)

            manager.deferPlayWhenReady(false)
            verify(exactly = 0) { castPlayer.playWhenReady = false }
            sdk().onSessionResumed(session, true)
            testScheduler.runCurrent()

            assertTrue(manager.isCastConnected)
            verify(exactly = 1) { castPlayer.playWhenReady = false }
        }

    @Test
    fun `la emisora elegida en suspension se entrega al volver`() =
        runTest {
            val manager = manager()
            val handoffs = mutableListOf<StationDto>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                manager.handoffs.collect { handoffs += it }
            }
            sdk().onSessionStarted(session, "s")
            sdk().onSessionSuspended(session, 1)
            holder.update(station, PlayerStateType.BUFFERING)

            manager.connectToStation(station, PlaybackSource(station.id, false))
            assertTrue(handoffs.isEmpty())
            sdk().onSessionResumed(session, true)
            testScheduler.runCurrent()

            assertEquals(listOf(station), handoffs)
        }

    @Test
    fun `parar en suspension detiene el receptor al volver`() =
        runTest {
            val manager = manager()
            sdk().onSessionStarted(session, "s")
            sdk().onSessionSuspended(session, 1)

            manager.deferStop()
            sdk().onSessionResumed(session, true)
            testScheduler.runCurrent()

            verifyOrder {
                castPlayer.stop()
                castPlayer.clearMediaItems()
            }
        }

    @Test
    fun `una suspension sin recuperar acaba en un unico aviso de perdida`() =
        runTest {
            val manager = manager()
            val notices = noticesOf(manager)
            sdk().onSessionStarted(session, "s")
            every { castPlayer.release() } answers { sdk().onSessionEnded(session, 0) }
            sdk().onSessionSuspended(session, 1)
            testScheduler.advanceTimeBy(299_000)
            assertTrue(manager.isCastActive)

            testScheduler.advanceTimeBy(2_000)

            assertEquals(CastConnectionState.DISCONNECTED, manager.connectionState.value)
            assertFalse(manager.endedByUser)
            assertEquals(1, notices.size)
        }

    @Test
    fun `volver a tiempo cancela el limite de la suspension`() =
        runTest {
            val manager = manager()
            sdk().onSessionStarted(session, "s")
            sdk().onSessionSuspended(session, 1)
            sdk().onSessionResumed(session, true)

            testScheduler.advanceTimeBy(600_000)

            assertTrue(manager.isCastConnected)
        }

    @Test
    fun `parar desde el dispositivo cuenta como final del usuario`() =
        runTest {
            every { castContext.getCastReasonCodeForCastStatusCode(any()) } returns CastReasonCodes.CASTING_STOPPED
            val manager = manager()
            sdk().onSessionStarted(session, "s")

            sdk().onSessionEnded(session, 0)

            assertTrue(manager.endedByUser)
        }

    @Test
    fun `el movil sigue despierto entre episodios y se suelta al terminar`() =
        runTest {
            manager()
            sdk().onSessionStarted(session, "s")
            val listener = slot<Player.Listener>()
            verify { castPlayer.addListener(capture(listener)) }
            verify(exactly = 1) { wakeLock.acquire() }

            every { castPlayer.playbackState } returns Player.STATE_IDLE
            listener.captured.onPlaybackStateChanged(Player.STATE_IDLE)
            testScheduler.advanceTimeBy(10_000)
            verify(exactly = 0) { wakeLock.release() }
            every { castPlayer.playbackState } returns Player.STATE_READY
            listener.captured.onPlaybackStateChanged(Player.STATE_READY)
            testScheduler.advanceTimeBy(60_000)
            verify(exactly = 0) { wakeLock.release() }

            sdk().onSessionEnded(session, 0)
            verify(exactly = 1) { wakeLock.release() }
        }
}

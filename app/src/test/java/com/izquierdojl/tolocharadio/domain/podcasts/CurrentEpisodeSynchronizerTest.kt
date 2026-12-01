package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.core.session.SessionManager
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisodeProgress
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastQueueCurrent
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.data.repo.EpisodesRepo
import com.izquierdojl.tolocharadio.data.repo.PodcastCapabilities
import com.izquierdojl.tolocharadio.data.repo.QueueRepo
import com.izquierdojl.tolocharadio.data.repo.QueueState
import com.izquierdojl.tolocharadio.data.repo.SystemRepo
import com.izquierdojl.tolocharadio.support.testEpisode
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Sincronización del reproductor parado (spec 0063, FR-007–FR-013 y FR-033). */
@OptIn(ExperimentalCoroutinesApi::class)
class CurrentEpisodeSynchronizerTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val queue = mockk<QueueRepo>(relaxed = true)
    private val episodes = mockk<EpisodesRepo>()
    private val system = mockk<SystemRepo>()
    private val publisher = mockk<CurrentEpisodePublisher>(relaxed = true)
    private val session = SessionManager().apply { setAccess("token") }
    private val queueState = MutableStateFlow(QueueState(revision = 3))
    private val podcast = PodcastSummary(id = 7L, feedUrl = "https://feeds/7", title = "Programa")
    private val remote = episode(id = 5, positionSec = 720, updatedAt = 100)

    private class FakeTarget : SyncTarget {
        var player =
            PlayerSnapshot(
                episodeId = null,
                positionSec = 0,
                audioActive = false,
                radioLoaded = false,
                pendingWrites = false,
                actions = 0,
                knownProgressUpdatedAt = 0,
            )
        var loaded: PodcastSummary? = null
        val restored = mutableListOf<Pair<PodcastEpisode, PodcastSummary?>>()
        var cleared = 0
        override var syncSuspended = false

        override fun snapshot() = player

        override fun loadedPodcast(podcastId: Long) = loaded?.takeIf { it.id == podcastId }

        override fun restore(
            episode: PodcastEpisode,
            podcast: PodcastSummary?,
        ) {
            restored += episode to podcast
        }

        override fun clearFromServer() {
            cleared++
        }
    }

    private val target = FakeTarget()

    init {
        every { queue.queue } returns queueState
        coEvery { queue.load() } returns ApiResult.Ok(queueState.value)
        coEvery { system.podcastCapabilities(any()) } returns
            ApiResult.Ok(PodcastCapabilities(podcasts = true))
        coEvery { episodes.detail(7L) } returns ApiResult.Ok(podcast)
        serverHas(remote)
    }

    private fun episode(
        id: Long,
        positionSec: Long,
        updatedAt: Long,
    ) = testEpisode(
        id = id,
        progress = PodcastEpisodeProgress(positionSec = positionSec, durationSec = 1_800, updatedAt = updatedAt),
    )

    private fun serverHas(
        current: PodcastEpisode?,
        revision: Long = 3,
    ) {
        coEvery { queue.loadCurrent() } returns ApiResult.Ok(PodcastQueueCurrent(revision, current))
    }

    private fun TestScope.synchronizer(): CurrentEpisodeSynchronizer {
        return CurrentEpisodeSynchronizer(queue, episodes, system, session, publisher, backgroundScope)
    }

    private fun TestScope.foreground(): CurrentEpisodeSynchronizer {
        val sync = synchronizer()
        sync.onForeground(target)
        runCurrent()
        return sync
    }

    @Test
    fun `al pasar a primer plano con el reproductor vacio carga el actual`() =
        runTest {
            foreground()

            assertEquals(listOf(remote to podcast), target.restored)
        }

    @Test
    fun `consulta cada 30 s en primer plano y nunca en segundo plano`() =
        runTest {
            val sync = foreground()
            advanceTimeBy(30_000L)
            runCurrent()
            coVerify(exactly = 2) { queue.loadCurrent() }

            sync.onBackground()
            advanceTimeBy(120_000L)
            runCurrent()
            coVerify(exactly = 2) { queue.loadCurrent() }
        }

    @Test
    fun `espera a que la sesion este lista`() =
        runTest {
            session.clear()
            val sync = foreground()
            sync.onResume(target)
            runCurrent()
            coVerify(exactly = 0) { queue.loadCurrent() }

            session.setAccess("token")
            runCurrent()
            coVerify(exactly = 1) { queue.loadCurrent() }
        }

    @Test
    fun `al reanudar consulta sin esperar al siguiente ciclo`() =
        runTest {
            val sync = foreground()

            sync.onResume(target)
            runCurrent()

            coVerify(exactly = 2) { queue.loadCurrent() }
        }

    @Test
    fun `no consulta con audio activo, emisora cargada o envios pendientes`() =
        runTest {
            val idle = target.player
            val busy =
                listOf(
                    idle.copy(audioActive = true),
                    idle.copy(radioLoaded = true),
                    idle.copy(pendingWrites = true),
                )
            val sync = synchronizer()
            busy.forEach {
                target.player = it
                sync.onForeground(target)
                runCurrent()
            }

            coVerify(exactly = 0) { queue.loadCurrent() }
        }

    @Test
    fun `descarta la respuesta si el reproductor cambio mientras llegaba`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            coEvery { queue.loadCurrent() } coAnswers {
                gate.await()
                ApiResult.Ok(PodcastQueueCurrent(3, remote))
            }
            foreground()
            target.player = target.player.copy(actions = 1)
            gate.complete(Unit)
            runCurrent()

            assertEquals(0, target.restored.size)
        }

    @Test
    fun `descarta si aparece un envio propio mientras carga el programa`() =
        runTest {
            coEvery { episodes.detail(7L) } coAnswers {
                target.player = target.player.copy(pendingWrites = true)
                ApiResult.Ok(podcast)
            }

            foreground()

            assertEquals(0, target.restored.size)
        }

    @Test
    fun `mismo episodio mas reciente actualiza la posicion reutilizando el programa`() =
        runTest {
            target.player = target.player.copy(episodeId = 5, positionSec = 600, knownProgressUpdatedAt = 50)
            target.loaded = podcast

            foreground()

            assertEquals(listOf(remote to podcast), target.restored)
            coVerify(exactly = 0) { episodes.detail(any()) }
        }

    @Test
    fun `no rebobina si nadie mas ha escrito`() =
        runTest {
            target.player = target.player.copy(episodeId = 5, positionSec = 900, knownProgressUpdatedAt = 100)

            foreground()

            assertEquals(0, target.restored.size)
            assertEquals(0, target.cleared)
        }

    @Test
    fun `otro episodio en el servidor sustituye al cargado`() =
        runTest {
            target.player = target.player.copy(episodeId = 1, positionSec = 60)

            foreground()

            assertEquals(5L, target.restored.single().first.id)
        }

    @Test
    fun `sin actual en el servidor vacia el reproductor`() =
        runTest {
            target.player = target.player.copy(episodeId = 5)
            serverHas(null)

            foreground()

            assertEquals(1, target.cleared)
        }

    @Test
    fun `un fallo de red no cambia nada`() =
        runTest {
            target.player = target.player.copy(episodeId = 5)
            coEvery { queue.loadCurrent() } returns ApiResult.Err(DomainError.Unavailable("offline"))

            foreground()

            assertEquals(0, target.cleared)
            assertEquals(0, target.restored.size)
        }

    @Test
    fun `si fallan los datos del programa no cambia nada`() =
        runTest {
            coEvery { episodes.detail(7L) } returns ApiResult.Err(DomainError.Unavailable("offline"))

            foreground()

            assertEquals(0, target.restored.size)
        }

    @Test
    fun `un servidor antiguo se marca sin soporte y se recupera al responder`() =
        runTest {
            coEvery { queue.loadCurrent() } returns ApiResult.Err(DomainError.NotFound("NOT_FOUND"))
            foreground()
            coVerify { publisher.markUnsupported() }
            assertEquals(0, target.cleared)

            serverHas(remote)
            advanceTimeBy(30_000L)
            runCurrent()

            coVerify { publisher.markSupported() }
            assertEquals(1, target.restored.size)
        }

    @Test
    fun `sin podcasts en el servidor no consulta`() =
        runTest {
            coEvery { system.podcastCapabilities(any()) } returns
                ApiResult.Ok(PodcastCapabilities(podcasts = false))

            foreground()

            coVerify(exactly = 0) { queue.loadCurrent() }
        }

    @Test
    fun `suspendido no consulta`() =
        runTest {
            target.syncSuspended = true

            foreground()

            coVerify(exactly = 0) { queue.loadCurrent() }
        }

    @Test
    fun `recarga la cola solo si cambia la revision`() =
        runTest {
            foreground()
            coVerify(exactly = 0) { queue.load() }

            serverHas(remote, revision = 9)
            advanceTimeBy(30_000L)
            runCurrent()

            coVerify(exactly = 1) { queue.load() }
        }
}

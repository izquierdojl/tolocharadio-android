package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisodeProgress
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.data.repo.EpisodesRepo
import com.izquierdojl.tolocharadio.data.repo.ProgressRepo
import com.izquierdojl.tolocharadio.data.repo.QueueRepo
import com.izquierdojl.tolocharadio.data.repo.QueueState
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodePlaybackController.State
import com.izquierdojl.tolocharadio.domain.servers.AccountChangeOutcome
import com.izquierdojl.tolocharadio.support.FakeEpisodeController
import com.izquierdojl.tolocharadio.support.testEpisode
import com.izquierdojl.tolocharadio.support.testProgress
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Episodio cargado: restauración, publicación, progreso, cierre y avance (spec 0063). */
@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("LargeClass")
class EpisodeSessionCoordinatorTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val controller = FakeEpisodeController()
    private val progress = mockk<ProgressRepo>()
    private val queue = mockk<QueueRepo>(relaxed = true)
    private val episodes = mockk<EpisodesRepo>()
    private val resolve = mockk<ResolveEpisodePlaybackUseCase>()
    private val loadProgress = mockk<LoadEpisodeProgressUseCase>()
    private val synchronizer = mockk<CurrentEpisodeSynchronizer>(relaxed = true)
    private val radio = mockk<RadioOccupancy>(relaxed = true)

    private val podcast = PodcastSummary(id = 7L, feedUrl = "https://feeds/7", title = "Programa")
    private val first = testEpisode(id = 1L)
    private val second = testEpisode(id = 2L)
    private val ok = ApiResult.Ok(QueueState())
    private val offline = ApiResult.Err(DomainError.Unavailable("offline"))

    private lateinit var writes: EpisodeWriteQueue
    private lateinit var publisher: CurrentEpisodePublisher

    init {
        coEvery { resolve(any()) } returns
            ApiResult.Ok(EpisodePlaybackSource("https://cdn/e.mp3", local = false, expiresAt = 0L))
        coEvery { loadProgress(any()) } returns ApiResult.Ok(null)
        answerReports(ApiResult.Ok(saved(updatedAt = 500)))
        coEvery { queue.setCurrent(any()) } returns ok
        coEvery { queue.releaseCurrent(any()) } returns ok
        coEvery { queue.remove(any()) } returns ok
    }

    private fun saved(updatedAt: Long) = PodcastEpisodeProgress(positionSec = 0, updatedAt = updatedAt)

    private fun answerReports(result: ApiResult<PodcastEpisodeProgress>) {
        coEvery { progress.report(any(), any(), any(), any(), any(), any(), any()) } returns result
        coEvery { progress.keepalive(any(), any(), any(), any(), any(), any()) } returns result
    }

    private fun TestScope.coordinator(): EpisodeSessionCoordinator {
        writes = EpisodeWriteQueue(backgroundScope)
        publisher = CurrentEpisodePublisher(queue, writes)
        return EpisodeSessionCoordinator(
            controller = controller.mock,
            progress = progress,
            queue = queue,
            episodes = episodes,
            resolve = resolve,
            loadProgress = loadProgress,
            writes = writes,
            publisher = publisher,
            synchronizer = synchronizer,
            radio = radio,
            scope = backgroundScope,
        )
    }

    private fun TestScope.playing(episode: PodcastEpisode = first): EpisodeSessionCoordinator {
        val coordinator = coordinator()
        coordinator.play(episode, podcast)
        runCurrent()
        return coordinator
    }

    private fun TestScope.restored(
        positionSec: Long = 720,
        updatedAt: Long = 100,
    ): EpisodeSessionCoordinator {
        val coordinator = coordinator()
        val remote =
            first.copy(
                progress =
                    PodcastEpisodeProgress(
                        positionSec = positionSec,
                        durationSec = 1_800,
                        updatedAt = updatedAt,
                    ),
            )
        coordinator.restore(remote, podcast)
        runCurrent()
        return coordinator
    }

    /** Avance continuo de la reproducción en pasos de 1 s. */
    private fun TestScope.listen(
        fromSec: Long,
        toSec: Long,
    ) {
        (fromSec..toSec).forEach {
            controller.moveTo(it * 1_000)
            runCurrent()
        }
    }

    private fun verifyReports(exactly: Int) {
        coVerify(exactly = exactly) { progress.report(any(), any(), any(), any(), any(), any(), any()) }
    }

    private fun verifyKeepalives(exactly: Int) {
        coVerify(exactly = exactly) { progress.keepalive(any(), any(), any(), any(), any(), any()) }
    }

    private fun cuedPosition(): Long = (controller.state.value as State.Cued).positionMs

    // Restauración

    @Test
    fun `restaurar carga en pausa sin pedir URL, publicar ni informar progreso`() =
        runTest {
            val coordinator = restored()
            advanceTimeBy(120_000L)
            runCurrent()

            assertEquals(720_000L, cuedPosition())
            assertEquals(1L, coordinator.loaded.value?.episode?.id)
            coVerify(exactly = 0) { resolve(any()) }
            coVerify(exactly = 0) { queue.setCurrent(any()) }
            verifyReports(exactly = 0)
            verify(exactly = 0) { radio.release() }
        }

    @Test
    fun `un restaurado que pasa a segundo plano no envia nada`() =
        runTest {
            val coordinator = restored()

            coordinator.onBackground()
            runCurrent()

            verifyKeepalives(exactly = 0)
            verifyReports(exactly = 0)
        }

    @Test
    fun `al reproducir un restaurado resuelve la fuente y continua en la posicion exacta`() =
        runTest {
            val coordinator = restored(positionSec = 3)

            coordinator.toggle()
            runCurrent()

            coVerify(exactly = 1) { resolve(any()) }
            coVerify(exactly = 0) { loadProgress(any()) }
            verify { controller.mock.play(any(), any(), podcast, 3_000L, 1f) }
            verify { radio.release() }
            coVerify(exactly = 1) { queue.setCurrent(1L) }
        }

    @Test
    fun `si no se resuelve la fuente el restaurado sigue en pausa con aviso`() =
        runTest {
            val coordinator = restored()
            coEvery { resolve(any()) } returns offline

            coordinator.toggle()
            runCurrent()

            assertEquals(720_000L, cuedPosition())
            assertFalse(coordinator.loaded.value!!.resolving)
            assertNotNull(coordinator.loaded.value?.message)
            coVerify(exactly = 0) { queue.setCurrent(any()) }
        }

    @Test
    fun `buscar en un restaurado guarda la posicion y se reproduce desde ella`() =
        runTest {
            val coordinator = restored()

            coordinator.seekTo(750_000L)
            runCurrent()

            coVerify(exactly = 1) {
                progress.report(1L, any(), 1L, 750L, 0L, 1_800L, null)
            }
            coordinator.toggle()
            runCurrent()
            verify { controller.mock.play(any(), any(), any(), 750_000L, any()) }
        }

    @Test
    fun `tocar en una lista el episodio cargado lo reanuda donde estaba`() =
        runTest {
            val coordinator = restored(positionSec = 1_790)

            coordinator.play(first, podcast)
            runCurrent()

            verify { controller.mock.play(any(), any(), any(), 1_790_000L, any()) }
        }

    @Test
    fun `desde una lista se aplican las reglas de reanudacion`() =
        runTest {
            val completed = testEpisode(id = 3L, progress = testProgress(1_000L, completed = true))

            playing(completed)

            verify { controller.mock.play(any(), completed, podcast, 0L, any()) }
        }

    @Test
    fun `desde una lista manda el progreso remoto`() =
        runTest {
            coEvery { loadProgress(1L) } returns ApiResult.Ok(testProgress(200L))

            playing(testEpisode(id = 1L, progress = testProgress(120L)))

            verify { controller.mock.play(any(), any(), any(), 200_000L, any()) }
        }

    @Test
    fun `un fallo al resolver otro episodio conserva el que suena`() =
        runTest {
            val coordinator = playing()
            coEvery { resolve(second) } returns offline

            coordinator.play(second, podcast)
            runCurrent()

            assertEquals(1L, coordinator.loaded.value?.episode?.id)
            assertNotNull(coordinator.loaded.value?.message)
        }

    // Publicación

    @Test
    fun `registra el episodio al iniciarlo`() =
        runTest {
            playing()

            coVerify(exactly = 1) { queue.setCurrent(1L) }
        }

    @Test
    fun `pausar no registra y reanudar desde un mando externo si`() =
        runTest {
            playing()

            controller.setPlaying(false)
            runCurrent()
            coVerify(exactly = 1) { queue.setCurrent(1L) }

            controller.setPlaying(true)
            runCurrent()
            coVerify(exactly = 2) { queue.setCurrent(1L) }
        }

    @Test
    fun `una reconexion no vuelve a registrar`() =
        runTest {
            playing()

            controller.state.value = State.Reconnecting(first, podcast, 10_000L, 1, 5)
            runCurrent()
            controller.state.value = controller.active(first, podcast, 10_000L)
            runCurrent()

            coVerify(exactly = 1) { queue.setCurrent(1L) }
        }

    @Test
    fun `reintenta un registro fallido solo mientras suena`() =
        runTest {
            coEvery { queue.setCurrent(1L) } returns offline
            playing()

            advanceTimeBy(30_000L)
            runCurrent()
            coVerify(exactly = 2) { queue.setCurrent(1L) }

            controller.setPlaying(false)
            runCurrent()
            advanceTimeBy(90_000L)
            runCurrent()
            coVerify(exactly = 2) { queue.setCurrent(1L) }
        }

    @Test
    fun `guarda el anterior antes de registrar el nuevo`() =
        runTest {
            val coordinator = playing()
            listen(0, 5)

            coordinator.play(second, podcast)
            runCurrent()

            coVerifyOrder {
                queue.setCurrent(1L)
                progress.report(1L, any(), any(), 5L, 5_000L, any(), null)
                queue.setCurrent(2L)
            }
        }

    // Progreso solo con cambios

    @Test
    fun `informa cada 30 s mientras suena`() =
        runTest {
            playing()
            listen(0, 10)

            advanceTimeBy(30_000L)
            runCurrent()

            coVerify { progress.report(1L, any(), 1L, 10L, 10_000L, 1_800L, null) }
        }

    @Test
    fun `al pausar guarda y en segundo plano ya no reenvia`() =
        runTest {
            val coordinator = playing()
            listen(0, 10)

            coordinator.toggle()
            runCurrent()
            coordinator.onBackground()
            runCurrent()
            coordinator.onBackground()
            runCurrent()

            verifyReports(exactly = 1)
            verifyKeepalives(exactly = 0)
        }

    @Test
    fun `sonando en segundo plano envia un keepalive`() =
        runTest {
            val coordinator = playing()
            listen(0, 3)

            coordinator.onBackground()
            runCurrent()

            coVerify { progress.keepalive(1L, any(), 1L, 3L, 3_000L, 1_800L) }
            verify { synchronizer.onBackground() }
        }

    @Test
    fun `un envio fallido se reintenta en la siguiente ocasion`() =
        runTest {
            val coordinator = playing()
            listen(0, 10)
            answerReports(offline)
            coordinator.toggle()
            runCurrent()

            coordinator.onBackground()
            runCurrent()

            coVerify { progress.keepalive(1L, any(), 2L, 10L, 10_000L, 1_800L) }
        }

    @Test
    fun `una pausa y un salto externos guardan la posicion`() =
        runTest {
            playing()
            listen(0, 10)

            controller.setPlaying(false)
            runCurrent()
            controller.moveTo(40_000L)
            runCurrent()

            coVerifyOrder {
                progress.report(1L, any(), 1L, 10L, 10_000L, 1_800L, null)
                progress.report(1L, any(), 2L, 40L, 10_000L, 1_800L, null)
            }
        }

    @Test
    fun `un salto no infla el tiempo escuchado`() =
        runTest {
            val coordinator = playing()
            listen(0, 3)

            coordinator.seekTo(600_000L)
            runCurrent()

            coVerify { progress.report(1L, any(), 1L, 600L, 3_000L, 1_800L, null) }
        }

    @Test
    fun `recuerda la fecha del progreso confirmado`() =
        runTest {
            val coordinator = restored(updatedAt = 100)
            assertEquals(100L, coordinator.snapshot().knownProgressUpdatedAt)

            coordinator.seekTo(750_000L)
            runCurrent()

            assertEquals(500L, coordinator.snapshot().knownProgressUpdatedAt)
        }

    // Cerrar frente a parar

    @Test
    fun `cerrar guarda la posicion, vacia y libera el episodio`() =
        runTest {
            val coordinator = playing()
            listen(0, 10)

            coordinator.dismiss()
            runCurrent()

            assertNull(coordinator.loaded.value)
            assertEquals(State.Idle, controller.state.value)
            coVerifyOrder {
                progress.report(1L, any(), any(), 10L, 10_000L, any(), null)
                queue.releaseCurrent(1L)
            }
        }

    @Test
    fun `cerrar un restaurado libera sin informar progreso`() =
        runTest {
            val coordinator = restored()

            coordinator.dismiss()
            runCurrent()

            verifyReports(exactly = 0)
            coVerify(exactly = 1) { queue.releaseCurrent(1L) }
        }

    @Test
    fun `cerrar contra un servidor antiguo no libera`() =
        runTest {
            val coordinator = restored()
            publisher.markUnsupported()

            coordinator.dismiss()
            runCurrent()

            coVerify(exactly = 0) { queue.releaseCurrent(any()) }
        }

    @Test
    fun `parar con el episodio autocompletado no lo quita de la cola`() =
        runTest {
            answerReports(ApiResult.Ok(testProgress(1_764L, completed = true)))
            val coordinator = playing()
            controller.moveTo(1_764_000L)
            runCurrent()

            coordinator.dismiss()
            runCurrent()

            coVerify(exactly = 0) { queue.remove(any()) }
        }

    @Test
    fun `pasar a la radio guarda sin liberar`() =
        runTest {
            val coordinator = playing()
            listen(0, 10)

            coordinator.handOverToRadio()
            runCurrent()

            assertNull(coordinator.loaded.value)
            assertFalse(coordinator.ownsPlayer.value)
            verifyReports(exactly = 1)
            coVerify(exactly = 0) { queue.releaseCurrent(any()) }
        }

    @Test
    fun `una interrupcion deja el episodio en pausa sin liberarlo`() =
        runTest {
            val coordinator = playing()
            listen(0, 10)

            coordinator.interrupt()
            runCurrent()

            assertEquals(10_000L, cuedPosition())
            assertEquals(1L, coordinator.loaded.value?.episode?.id)
            assertFalse(coordinator.ownsPlayer.value)
            verifyReports(exactly = 1)
            coVerify(exactly = 0) { queue.releaseCurrent(any()) }
        }

    @Test
    fun `una parada externa del player deja el episodio en pausa`() =
        runTest {
            val coordinator = playing()
            listen(0, 10)

            controller.events.tryEmit(EpisodePlayerEvent.StoppedExternally(1L, 10_000L))
            runCurrent()

            assertEquals(10_000L, cuedPosition())
            assertNotNull(coordinator.loaded.value)
            coVerify(exactly = 0) { queue.releaseCurrent(any()) }
        }

    @Test
    fun `quitar de la cola el cargado lo guarda, lo descarga y lo retira`() =
        runTest {
            val coordinator = playing()
            listen(0, 10)

            coordinator.removeFromQueue(1L)
            runCurrent()

            assertNull(coordinator.loaded.value)
            coVerifyOrder {
                progress.report(1L, any(), any(), 10L, any(), any(), null)
                queue.remove(1L)
            }
        }

    @Test
    fun `quitar otro episodio no afecta al cargado y devuelve el error`() =
        runTest {
            coEvery { queue.remove(2L) } returns offline
            val coordinator = playing()

            val result = coordinator.removeFromQueue(2L)

            assertEquals(offline, result)
            assertEquals(1L, coordinator.loaded.value?.episode?.id)
        }

    // Cambio de cuenta

    @Test
    fun `cambiar de cuenta guarda antes, vacia y no libera`() =
        runTest {
            val coordinator = playing()
            listen(0, 10)

            coordinator.beforeAccountChange()
            verifyReports(exactly = 1)
            coordinator.afterAccountChange(AccountChangeOutcome.CHANGED)
            runCurrent()

            assertNull(coordinator.loaded.value)
            coVerify { queue.reset() }
            coVerify(exactly = 0) { queue.releaseCurrent(any()) }
            assertFalse(coordinator.syncSuspended)
        }

    @Test
    fun `durante el cambio de cuenta no se envia nada y si falla no vacia`() =
        runTest {
            val coordinator = playing()
            listen(0, 10)
            coordinator.beforeAccountChange()

            controller.setPlaying(false)
            runCurrent()
            verifyReports(exactly = 1)

            coordinator.afterAccountChange(AccountChangeOutcome.UNCHANGED)
            runCurrent()
            assertEquals(1L, coordinator.loaded.value?.episode?.id)
            assertFalse(coordinator.syncSuspended)
        }

    @Test
    fun `eliminar el servidor activo suspende sincronizacion y publicacion`() =
        runTest {
            val coordinator = playing()

            coordinator.beforeAccountChange()
            coordinator.afterAccountChange(AccountChangeOutcome.ACTIVE_REMOVED)
            coordinator.play(second, podcast)
            runCurrent()

            assertTrue(coordinator.syncSuspended)
            coVerify(exactly = 0) { queue.setCurrent(2L) }
        }

    // Fin de episodio

    @Test
    fun `al terminar completa, quita y sigue con la cola que devuelve el servidor`() =
        runTest {
            val next = testEpisode(id = 9L, progress = testProgress(480L))
            coEvery { queue.remove(1L) } returns ApiResult.Ok(QueueState(items = listOf(next)))
            val coordinator = playing()
            listen(0, 3)

            controller.end(1L)
            runCurrent()

            coVerifyOrder {
                progress.report(1L, any(), any(), 1_800L, 3_000L, 1_800L, true)
                queue.remove(1L)
                queue.setCurrent(9L)
            }
            verify { controller.mock.play(any(), next, podcast, 480_000L, any()) }
            assertEquals(9L, coordinator.loaded.value?.episode?.id)
        }

    @Test
    fun `el siguiente de otro programa carga sus datos`() =
        runTest {
            val other = PodcastSummary(id = 8L, feedUrl = "https://feeds/8", title = "Otro")
            val next = testEpisode(id = 9L, podcastId = 8L)
            coEvery { queue.remove(1L) } returns ApiResult.Ok(QueueState(items = listOf(next)))
            coEvery { episodes.detail(8L) } returns ApiResult.Ok(other)
            playing()

            controller.end(1L)
            runCurrent()

            verify { controller.mock.play(any(), next, other, 0L, any()) }
        }

    @Test
    fun `sin siguiente el reproductor queda vacio`() =
        runTest {
            val coordinator = playing()

            controller.end(1L)
            runCurrent()

            assertNull(coordinator.loaded.value)
            coVerify(exactly = 1) { queue.remove(1L) }
        }

    @Test
    fun `si no se obtiene la cola no avanza con datos antiguos`() =
        runTest {
            coEvery { queue.remove(1L) } returns offline
            val coordinator = playing()

            controller.end(1L)
            runCurrent()

            assertNull(coordinator.loaded.value)
            verify(exactly = 1) { controller.mock.play(any(), any(), any(), any(), any()) }
        }

    @Test
    fun `una accion del usuario durante el avance lo cancela`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            coEvery { queue.remove(1L) } coAnswers {
                gate.await()
                ApiResult.Ok(QueueState(items = listOf(testEpisode(id = 9L))))
            }
            val coordinator = playing()
            controller.end(1L)
            runCurrent()
            assertTrue(coordinator.snapshot().audioActive)

            coordinator.play(second, podcast)
            gate.complete(Unit)
            runCurrent()

            assertEquals(2L, coordinator.loaded.value?.episode?.id)
            coVerify(exactly = 0) { queue.setCurrent(9L) }
        }

    // Instantánea para la sincronización

    @Test
    fun `la instantanea refleja audio activo, posicion y radio`() =
        runTest {
            io.mockk.every { radio.isStationLoaded() } returns true
            val coordinator = coordinator()
            assertTrue(coordinator.snapshot().radioLoaded)

            coordinator.play(first, podcast)
            runCurrent()
            assertTrue(coordinator.snapshot().audioActive)
            assertFalse(coordinator.snapshot().radioLoaded)

            listen(0, 4)
            coordinator.pause()
            runCurrent()
            assertFalse(coordinator.snapshot().audioActive)
            assertEquals(4L, coordinator.snapshot().positionSec)
        }

    @Test
    fun `lo que llega del servidor vacia sin informar progreso`() =
        runTest {
            val coordinator = playing()
            listen(0, 5)

            coordinator.clearFromServer()
            runCurrent()

            assertNull(coordinator.loaded.value)
            verifyReports(exactly = 0)
        }

    // Reproducción local sin posición conocida (spec 0064, FR-015)

    private fun localSource() {
        coEvery { resolve(any()) } returns
            ApiResult.Ok(EpisodePlaybackSource("file:///kept/s1-1", local = true, expiresAt = Long.MAX_VALUE))
    }

    private fun TestScope.listenPauseAndLeave(coordinator: EpisodeSessionCoordinator) {
        listen(1, 5)
        advanceTimeBy(60_000L)
        coordinator.seekTo(90_000L)
        coordinator.pause()
        runCurrent()
        coordinator.onBackground()
        runCurrent()
    }

    @Test
    fun `local sin posicion conocida no envia ningun progreso`() =
        runTest {
            localSource()
            coEvery { loadProgress(any()) } returns offline
            val coordinator = playing()

            listenPauseAndLeave(coordinator)
            coordinator.resume()
            controller.end(first.id)
            runCurrent()

            verifyReports(exactly = 0)
            verifyKeepalives(exactly = 0)
        }

    @Test
    fun `local sin progreso en el servidor informa como siempre`() =
        runTest {
            localSource()
            val coordinator = playing()

            listenPauseAndLeave(coordinator)

            coVerify(atLeast = 1) { progress.report(any(), any(), any(), any(), any(), any(), any()) }
        }

    @Test
    fun `local sin progreso en el servidor informa la finalizacion`() =
        runTest {
            localSource()
            val coordinator = playing()
            listen(1, 5)

            controller.end(first.id)
            runCurrent()

            coVerify(exactly = 1) {
                progress.report(first.id, any(), any(), any(), any(), any(), true)
            }
        }

    @Test
    fun `local con progreso embebido informa aunque falle la consulta`() =
        runTest {
            localSource()
            coEvery { loadProgress(any()) } returns offline
            val coordinator = playing(first.copy(progress = testProgress(positionSec = 3)))

            listenPauseAndLeave(coordinator)

            coVerify(atLeast = 1) { progress.report(any(), any(), any(), any(), any(), any(), any()) }
        }

    @Test
    fun `en linea sin posicion conocida informa como antes`() =
        runTest {
            coEvery { loadProgress(any()) } returns offline
            val coordinator = playing()

            listenPauseAndLeave(coordinator)

            coVerify(atLeast = 1) { progress.report(any(), any(), any(), any(), any(), any(), any()) }
        }

    @Test
    fun `cargar otro episodio restablece el envio`() =
        runTest {
            localSource()
            coEvery { loadProgress(first.id) } returns offline
            val coordinator = playing()
            listen(1, 5)

            coordinator.play(second, podcast)
            runCurrent()
            listen(1, 5)
            coordinator.pause()
            runCurrent()

            coVerify(exactly = 0) { progress.report(first.id, any(), any(), any(), any(), any(), any()) }
            coVerify(atLeast = 1) { progress.report(second.id, any(), any(), any(), any(), any(), any()) }
        }

    @Test
    fun `positionSecOf sonando da la posicion actual en segundos enteros`() =
        runTest {
            val coordinator = playing()
            controller.moveTo(90_700)
            runCurrent()

            assertEquals(90L, coordinator.positionSecOf(first.id))
        }

    @Test
    fun `positionSecOf restaurado en pausa da la posicion restaurada`() =
        runTest {
            val coordinator = restored(positionSec = 720)

            assertEquals(720L, coordinator.positionSecOf(first.id))
        }

    @Test
    fun `positionSecOf con la radio en el reproductor da la ultima de la sesion`() =
        runTest {
            val coordinator = playing()
            listen(fromSec = 40, toSec = 45)
            coordinator.interrupt()
            controller.state.value = State.Idle
            runCurrent()

            assertEquals(45L, coordinator.positionSecOf(first.id))
        }

    @Test
    fun `positionSecOf de otro episodio o al principio es null`() =
        runTest {
            val coordinator = playing()

            assertNull(coordinator.positionSecOf(first.id))
            controller.moveTo(30_000)
            runCurrent()
            assertNull(coordinator.positionSecOf(second.id))
        }
}

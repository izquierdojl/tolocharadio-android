package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadRecord
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadStatus
import com.izquierdojl.tolocharadio.data.local.servers.SavedServerEntity
import com.izquierdojl.tolocharadio.data.repo.DownloadKey
import com.izquierdojl.tolocharadio.data.repo.DownloadProgress
import com.izquierdojl.tolocharadio.data.repo.DownloadsRepo
import com.izquierdojl.tolocharadio.data.repo.servers.ServerRepository
import com.izquierdojl.tolocharadio.support.FakeEpisodeController
import com.izquierdojl.tolocharadio.support.testEpisode
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** Biblioteca de descargas: presentación, borrado y reproducción (spec 0064). */
class DownloadLibraryUseCasesTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val stored = MutableStateFlow<List<DownloadRecord>>(emptyList())
    private val transfers = MutableStateFlow<Map<DownloadKey, DownloadProgress>>(emptyMap())
    private val active = SavedServerEntity(id = "s1", url = "https://a", alias = "Casa", isActive = true)
    private val other = SavedServerEntity(id = "s2", url = "https://b", alias = "Trabajo")
    private val repo: DownloadsRepo =
        mockk(relaxUnitFun = true) {
            every { all } returns stored
            every { allProgress } returns transfers
        }
    private val servers: ServerRepository =
        mockk {
            every { servers } returns MutableStateFlow(listOf(active, other))
            coEvery { getActive() } returns active
        }
    private val controller = FakeEpisodeController()
    private val coordinator: EpisodeSessionCoordinator = mockk(relaxUnitFun = true)

    private val observe = ObserveDownloadLibraryUseCase(repo, servers)
    private val delete = DeleteDownloadsUseCase(repo, servers, controller.mock, coordinator)

    private fun record(
        episodeId: Long,
        serverId: String = "s1",
        status: DownloadStatus = DownloadStatus.COMPLETE,
        updatedAt: Long = episodeId,
        size: Long? = 100,
        title: String? = "Episodio $episodeId",
    ) = DownloadRecord(
        serverId = serverId,
        episodeId = episodeId,
        downloadManagerId = -1,
        status = status,
        localUri = null,
        updatedAt = updatedAt,
        title = title,
        sizeBytes = size,
    )

    @Test
    fun `ordena por fecha y suma solo lo completado`() =
        runTest {
            stored.value =
                listOf(record(1), record(3, status = DownloadStatus.FAILED), record(2, serverId = "s2"))

            val library = observe().first()

            assertEquals(listOf(3L, 2L, 1L), library.items.map { it.record.episodeId })
            assertEquals(200L, library.totalBytes)
        }

    @Test
    fun `describe titulo, servidor y progreso`() =
        runTest {
            stored.value =
                listOf(
                    record(3, title = null, status = DownloadStatus.RUNNING),
                    record(2, serverId = "s2"),
                    record(1, serverId = "borrado"),
                )
            transfers.value = mapOf(DownloadKey("s1", 3) to DownloadProgress(3, 5, 10))

            val (running, work, gone) = observe().first().items

            assertEquals("Episodio descargado", running.title)
            assertEquals(true, running.onActiveServer)
            assertEquals(0.5f, running.progress?.fraction)
            assertEquals("Trabajo", work.serverName)
            assertEquals(false, work.onActiveServer)
            assertEquals("Servidor eliminado", gone.serverName)
        }

    @Test
    fun `eliminar borra solo las claves pedidas`() =
        runTest {
            delete(setOf(DownloadKey("s1", 1), DownloadKey("s2", 2)))

            coVerify { repo.delete(DownloadKey("s1", 1)) }
            coVerify { repo.delete(DownloadKey("s2", 2)) }
            verify(exactly = 0) { coordinator.interrupt() }
        }

    @Test
    fun `detiene la reproduccion antes de borrar el archivo cargado, aun en pausa`() =
        runTest {
            controller.state.value = controller.active(testEpisode(id = 1L), local = true, playing = false)

            delete(setOf(DownloadKey("s1", 1)))

            coVerifyOrder {
                coordinator.interrupt()
                repo.delete(DownloadKey("s1", 1))
            }
        }

    @Test
    fun `no detiene si suena en linea o es de otro servidor`() =
        runTest {
            controller.state.value = controller.active(testEpisode(id = 1L), local = false)
            delete(setOf(DownloadKey("s1", 1)))
            controller.state.value = controller.active(testEpisode(id = 1L), local = true)
            delete(setOf(DownloadKey("s2", 1)))

            verify(exactly = 0) { coordinator.interrupt() }
        }

    @Test
    fun `convierte una descarga en episodio y programa`() {
        val full = record(1).copy(podcastId = 7, podcastTitle = "Programa", durationSec = 60)
        val item = DownloadItem(full, "Episodio 1", "Casa", true, null)

        assertEquals(7L, item.toEpisode().podcastId)
        assertEquals(60L, item.toEpisode().durationSec)
        assertEquals("Programa", item.toPodcast()?.title)

        val legacy = DownloadItem(record(2, title = null), "Episodio descargado", "Casa", true, null)

        assertEquals(0L, legacy.toEpisode().podcastId)
        assertEquals("Episodio descargado", legacy.toEpisode().title)
        assertNull(legacy.toPodcast())
    }
}

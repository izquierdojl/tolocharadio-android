package com.izquierdojl.tolocharadio.data.repo

import android.app.DownloadManager
import android.content.Context
import android.database.Cursor
import android.net.Uri
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.local.InstancePrefs
import com.izquierdojl.tolocharadio.data.local.TolochaDb
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadFiles
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadStatus
import com.izquierdojl.tolocharadio.data.local.podcasts.EpisodeDownloadDao
import com.izquierdojl.tolocharadio.data.local.podcasts.EpisodeDownloadEntity
import com.izquierdojl.tolocharadio.data.local.servers.SavedServerEntity
import com.izquierdojl.tolocharadio.data.local.servers.ServerDao
import com.izquierdojl.tolocharadio.data.remote.api.PodcastsApi
import com.izquierdojl.tolocharadio.data.remote.dto.IssuedToken
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.unmockkConstructor
import io.mockk.verify
import io.mockk.verifyOrder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

private const val DAY_MS = 24L * 60L * 60L * 1_000L

/** DAO en memoria cuyos `Flow` emiten como los de Room. */
private class FakeDownloadDao : EpisodeDownloadDao() {
    val rows = MutableStateFlow<List<EpisodeDownloadEntity>>(emptyList())

    fun seed(vararg items: EpisodeDownloadEntity) {
        rows.value = items.toList()
    }

    fun row(
        episodeId: Long,
        serverId: String = "s1",
    ) = rows.value.firstOrNull { it.serverId == serverId && it.episodeId == episodeId }

    override suspend fun byEpisode(
        serverId: String,
        episodeId: Long,
    ) = row(episodeId, serverId)

    override suspend fun loadAll() = rows.value

    override fun observeAll(): Flow<List<EpisodeDownloadEntity>> = rows.map { it }

    override suspend fun upsert(item: EpisodeDownloadEntity) {
        rows.update { current ->
            current.filterNot { it.serverId == item.serverId && it.episodeId == item.episodeId } + item
        }
    }

    override suspend fun deleteByEpisode(
        serverId: String,
        episodeId: Long,
    ) {
        rows.update { current -> current.filterNot { it.serverId == serverId && it.episodeId == episodeId } }
    }

    override suspend fun clear() {
        rows.value = emptyList()
    }
}

/** Fila del DownloadManager simulado. */
private data class SystemRow(
    val id: Long,
    val status: Int,
    val bytes: Long = 0,
    val total: Long = 0,
    val title: String? = null,
    val localUri: String? = null,
)

private fun cursorOf(rows: List<SystemRow>): Cursor {
    var index = -1
    val columns =
        listOf(
            DownloadManager.COLUMN_ID,
            DownloadManager.COLUMN_STATUS,
            DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR,
            DownloadManager.COLUMN_TOTAL_SIZE_BYTES,
            DownloadManager.COLUMN_TITLE,
            DownloadManager.COLUMN_LOCAL_URI,
        )
    return mockk(relaxed = true) {
        every { moveToNext() } answers { ++index < rows.size }
        every { getColumnIndex(any()) } answers { columns.indexOf(firstArg<String>()) }
        every { getLong(any()) } answers {
            val row = rows[index]
            when (firstArg<Int>()) {
                0 -> row.id
                2 -> row.bytes
                else -> row.total
            }
        }
        every { getInt(any()) } answers { rows[index].status }
        every { getString(any()) } answers {
            if (firstArg<Int>() == 4) rows[index].title else rows[index].localUri
        }
    }
}

/** Descargas: servidor, metadatos, destino, reconciliación y retención. */
class DownloadsRepoTest {
    private val context: Context = mockk(relaxed = true)
    private val manager: DownloadManager = mockk(relaxed = true)
    private val dao = FakeDownloadDao()
    private val db: TolochaDb = mockk { every { episodeDownloads() } returns dao }
    private val api: PodcastsApi = mockk()
    private val prefs: InstancePrefs =
        mockk { every { baseUrl } returns MutableStateFlow("https://srv.example") }
    private val servers = MutableStateFlow(listOf(server("s1", active = true), server("s2")))
    private val serverDao: ServerDao =
        mockk {
            every { getAll() } returns servers
            coEvery { getActive() } answers { servers.value.firstOrNull { it.isActive } }
        }
    private val episodes: EpisodesRepo =
        mockk {
            coEvery { detail(7L) } returns
                ApiResult.Ok(PodcastSummary(id = 7L, feedUrl = "https://feed.example", title = "Programa"))
        }
    private val episode = PodcastEpisode(11L, 7L, "Episodio", durationSec = 60L)
    private var systemRows: List<SystemRow>? = emptyList()

    /** Sin archivos a salvo salvo que el test lo diga. */
    private val files: DownloadFiles =
        mockk(relaxed = true) {
            every { keptUri(any()) } returns null
            every { keep(any(), any(), any()) } returns null
            every { size(any()) } returns null
        }

    private fun server(
        id: String,
        active: Boolean = false,
    ) = SavedServerEntity(id = id, url = "https://$id.example", alias = id, isActive = active)

    private fun row(
        episodeId: Long,
        status: DownloadStatus = DownloadStatus.COMPLETE,
        serverId: String = "s1",
        updatedAt: Long = 1L,
        title: String? = "Guardado",
    ) = EpisodeDownloadEntity(
        serverId = serverId,
        episodeId = episodeId,
        downloadManagerId = episodeId + 100,
        status = status,
        localUri = if (status == DownloadStatus.COMPLETE) "content://d/$episodeId" else null,
        updatedAt = updatedAt,
        title = title,
    )

    private fun TestScope.repo(): DownloadsRepo {
        every { manager.query(any()) } answers { systemRows?.let(::cursorOf) }
        every { manager.getUriForDownloadedFile(any()) } answers {
            val id = firstArg<Long>() - 100
            mockk<Uri> { every { this@mockk.toString() } returns "content://d/$id" }
        }
        return DownloadsRepo(
            context,
            manager,
            api,
            db,
            prefs,
            serverDao,
            episodes,
            files,
            CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
        )
    }

    private fun issueOk(episodeId: Long = 11L) {
        coEvery { api.issueDownload(episodeId) } returns
            Response.success(IssuedToken("/api/v1/podcasts/episodes/$episodeId/download?sig=x", 9))
    }

    @Test
    fun `download guarda servidor y metadatos`() =
        runTest {
            issueOk()
            every { manager.enqueue(any()) } returns 42L

            val r = repo().download(episode)

            assertEquals(ApiResult.Ok(42L), r)
            val saved = dao.row(11L)!!
            assertEquals(42L, saved.downloadManagerId)
            assertEquals(DownloadStatus.RUNNING, saved.status)
            assertEquals("Episodio", saved.title)
            assertEquals("Programa", saved.podcastTitle)
            assertEquals(7L, saved.podcastId)
            assertEquals(60L, saved.durationSec)
        }

    @Test
    fun `download sigue si no se puede leer el programa`() =
        runTest {
            issueOk()
            coEvery { episodes.detail(7L) } returns ApiResult.Err(DomainError.Unavailable(""))
            every { manager.enqueue(any()) } returns 42L

            val r = repo().download(episode)

            assertTrue(r is ApiResult.Ok)
            assertNull(dao.row(11L)!!.podcastTitle)
        }

    @Test
    fun `download guarda en el directorio de la app`() =
        runTest {
            mockkConstructor(DownloadManager.Request::class)
            try {
                every {
                    anyConstructed<DownloadManager.Request>().setDestinationInExternalFilesDir(any(), any(), any())
                } returns mockk()
                issueOk()

                repo().download(episode)

                verify {
                    anyConstructed<DownloadManager.Request>()
                        .setDestinationInExternalFilesDir(context, any(), "s1-11")
                }
            } finally {
                unmockkConstructor(DownloadManager.Request::class)
            }
        }

    @Test
    fun `download traduce el fallo al encolar`() =
        runTest {
            issueOk()
            every { manager.enqueue(any()) } throws IllegalStateException("sin almacenamiento")

            val r = repo().download(episode)

            assertTrue(r is ApiResult.Err)
            assertNull(dao.row(11L))
        }

    @Test
    fun `download no duplica una transferencia running`() =
        runTest {
            dao.seed(row(11L, DownloadStatus.RUNNING))
            systemRows = listOf(SystemRow(111L, DownloadManager.STATUS_RUNNING))

            val r = repo().download(episode)

            assertEquals(ApiResult.Ok(111L), r)
            coVerify(exactly = 0) { api.issueDownload(11L) }
        }

    @Test
    fun `localUriFor ignora la descarga de otro servidor`() =
        runTest {
            dao.seed(row(11L, serverId = "s2"))
            systemRows = listOf(SystemRow(111L, DownloadManager.STATUS_SUCCESSFUL))

            assertNull(repo().localUriFor(11L))
        }

    @Test
    fun `localUriFor prefiere el fichero completo`() =
        runTest {
            dao.seed(row(11L, DownloadStatus.RUNNING))
            systemRows = listOf(SystemRow(111L, DownloadManager.STATUS_SUCCESSFUL))

            assertEquals("content://d/11", repo().localUriFor(11L))
            assertEquals(DownloadStatus.COMPLETE, dao.row(11L)!!.status)
        }

    @Test
    fun `records solo muestra el servidor activo y sigue sus cambios`() =
        runTest {
            dao.seed(row(11L), row(12L, serverId = "s2"))
            val repo = repo()

            assertEquals(setOf(11L), repo.records.value.keys)
            assertEquals(2, repo.all.value.size)

            servers.value = listOf(server("s1"), server("s2", active = true))

            assertEquals(setOf(12L), repo.records.value.keys)
        }

    @Test
    fun `progress se publica por clave y se filtra al activo`() =
        runTest {
            dao.seed(
                row(11L, DownloadStatus.RUNNING),
                row(12L, DownloadStatus.RUNNING, serverId = "s2"),
            )
            systemRows =
                listOf(
                    SystemRow(111L, DownloadManager.STATUS_RUNNING, bytes = 10, total = 100),
                    SystemRow(112L, DownloadManager.STATUS_RUNNING, bytes = 20, total = 100),
                )
            val repo = repo()

            repo.refresh()

            assertEquals(10L, repo.progress.value[11L]?.bytesDownloaded)
            assertEquals(setOf(11L), repo.progress.value.keys)
            assertEquals(20L, repo.allProgress.value[DownloadKey("s2", 12L)]?.bytesDownloaded)
        }

    @Test
    fun `refresh completa las descargas terminadas con la app cerrada`() =
        runTest {
            dao.seed(row(11L, DownloadStatus.RUNNING))
            systemRows = listOf(SystemRow(111L, DownloadManager.STATUS_SUCCESSFUL, total = 500))

            repo().refresh()

            val saved = dao.row(11L)!!
            assertEquals(DownloadStatus.COMPLETE, saved.status)
            assertEquals("content://d/11", saved.localUri)
            assertEquals(500L, saved.sizeBytes)
            assertTrue(saved.updatedAt > 1L)
        }

    @Test
    fun `refresh marca fallidas las que el sistema ya no conoce`() =
        runTest {
            dao.seed(row(11L), row(12L, DownloadStatus.RUNNING))
            systemRows = emptyList()

            repo().refresh()

            assertEquals(listOf(DownloadStatus.FAILED, DownloadStatus.FAILED), dao.rows.value.map { it.status })
            assertEquals(listOf(null, null), dao.rows.value.map { it.localUri })
        }

    @Test
    fun `refresh marca fallida la que no se puede abrir`() =
        runTest {
            dao.seed(row(11L))
            systemRows = listOf(SystemRow(111L, DownloadManager.STATUS_SUCCESSFUL))
            every { context.contentResolver.openAssetFileDescriptor(any(), "r") } throws
                java.io.FileNotFoundException()

            repo().refresh()

            assertEquals(DownloadStatus.FAILED, dao.row(11L)!!.status)
            assertNull(dao.row(11L)!!.localUri)
            assertEquals(1L, dao.row(11L)!!.updatedAt)
        }

    @Test
    fun `refresh no cambia nada si el sistema no responde`() =
        runTest {
            dao.seed(row(11L))
            systemRows = null

            repo().refresh()

            assertEquals(DownloadStatus.COMPLETE, dao.row(11L)!!.status)
        }

    @Test
    fun `refresh completa datos antiguos sin cambiar la fecha`() =
        runTest {
            dao.seed(row(11L, title = null))
            systemRows =
                listOf(SystemRow(111L, DownloadManager.STATUS_SUCCESSFUL, total = 900, title = "Del sistema"))

            repo().refresh()

            val saved = dao.row(11L)!!
            assertEquals("Del sistema", saved.title)
            assertEquals(900L, saved.sizeBytes)
            assertEquals(1L, saved.updatedAt)
        }

    @Test
    fun `delete retira la transferencia y solo la fila indicada`() =
        runTest {
            dao.seed(row(11L), row(11L, serverId = "s2").copy(downloadManagerId = 222L))

            repo().delete(DownloadKey("s2", 11L))

            verify { manager.remove(222L) }
            assertEquals(listOf("s1"), dao.rows.value.map { it.serverId })
        }

    @Test
    fun `cleanupExpired borra solo las descargas antiguas`() =
        runTest {
            val now = System.currentTimeMillis()
            dao.seed(row(11L, updatedAt = now - 31 * DAY_MS), row(12L, updatedAt = now))

            repo().cleanupExpired(30)

            assertEquals(listOf(12L), dao.rows.value.map { it.episodeId })
            verify { manager.remove(111L) }
        }

    @Test
    fun `cleanupExpired conserva el episodio en curso solo del servidor activo`() =
        runTest {
            val old = System.currentTimeMillis() - 31 * DAY_MS
            dao.seed(row(11L, updatedAt = old), row(11L, serverId = "s2", updatedAt = old))
            val repo = repo()

            repo.cleanupExpired(30, keepEpisodeId = 11L)
            repo.cleanupExpired(0)

            assertEquals(listOf("s1"), dao.rows.value.map { it.serverId })
        }

    @Test
    fun `mapDownloadStatus traduce estados del sistema`() {
        assertEquals(DownloadStatus.COMPLETE, mapDownloadStatus(DownloadManager.STATUS_SUCCESSFUL))
        assertEquals(DownloadStatus.FAILED, mapDownloadStatus(DownloadManager.STATUS_FAILED))
        assertEquals(DownloadStatus.RUNNING, mapDownloadStatus(DownloadManager.STATUS_RUNNING))
    }

    @Test
    fun `downloadProgress calcula la fraccion y tolera total desconocido`() {
        assertEquals(0.25f, DownloadProgress(11L, 50L, 200L).fraction)
        assertNull(DownloadProgress(11L, 50L, null).fraction)
        assertNull(DownloadProgress(11L, 50L, 0L).fraction)
    }

    @Test
    fun `reintentar retira la transferencia anterior tras emitir la url`() =
        runTest {
            dao.seed(row(11L, DownloadStatus.FAILED))
            issueOk()
            every { manager.enqueue(any()) } returns 55L

            repo().download(episode)

            verifyOrder {
                manager.remove(111L)
                manager.enqueue(any())
            }
            assertEquals(55L, dao.row(11L)!!.downloadManagerId)
        }

    @Test
    fun `reintento sin conexion conserva la fila`() =
        runTest {
            dao.seed(row(11L, DownloadStatus.FAILED))
            coEvery { api.issueDownload(11L) } throws java.io.IOException()

            val r = repo().download(episode)

            assertTrue(r is ApiResult.Err)
            assertEquals(111L, dao.row(11L)!!.downloadManagerId)
            verify(exactly = 0) { manager.remove(111L) }
        }

    @Test
    fun `al completarse pone el archivo a salvo y retira la transferencia`() =
        runTest {
            dao.seed(row(11L, DownloadStatus.RUNNING))
            systemRows =
                listOf(SystemRow(111L, DownloadManager.STATUS_SUCCESSFUL, localUri = "file:///apps/Podcasts/s1-11"))
            every { files.keep(DownloadKey("s1", 11L), "/apps/Podcasts/s1-11", "content://d/11") } returns
                "file:///apps/Podcasts/kept/s1-11"
            every { files.size(DownloadKey("s1", 11L)) } returns 700L

            repo().onTransferFinished(111L)

            val saved = dao.row(11L)!!
            assertEquals(NO_TRANSFER, saved.downloadManagerId)
            assertEquals(DownloadStatus.COMPLETE, saved.status)
            assertEquals("file:///apps/Podcasts/kept/s1-11", saved.localUri)
            assertEquals(700L, saved.sizeBytes)
            verify { manager.remove(111L) }
        }

    @Test
    fun `si no se puede mover conserva la transferencia`() =
        runTest {
            dao.seed(row(11L))
            systemRows = listOf(SystemRow(111L, DownloadManager.STATUS_SUCCESSFUL))

            repo().refresh()

            assertEquals(111L, dao.row(11L)!!.downloadManagerId)
            assertEquals("content://d/11", dao.row(11L)!!.localUri)
            verify(exactly = 0) { manager.remove(111L) }
        }

    @Test
    fun `una fila a salvo no depende del sistema`() =
        runTest {
            dao.seed(row(11L).copy(downloadManagerId = NO_TRANSFER, localUri = "file:///kept/s1-11"))
            every { files.keptUri(DownloadKey("s1", 11L)) } returns "file:///kept/s1-11"
            systemRows = null
            val repo = repo()

            repo.refresh()

            assertEquals("file:///kept/s1-11", repo.localUriFor(11L))
            assertEquals(DownloadStatus.COMPLETE, dao.row(11L)!!.status)
            assertEquals(1L, dao.row(11L)!!.updatedAt)
        }

    @Test
    fun `una fila a salvo sin archivo queda fallida`() =
        runTest {
            dao.seed(row(11L).copy(downloadManagerId = NO_TRANSFER, localUri = "file:///kept/s1-11"))

            repo().refresh()

            assertEquals(DownloadStatus.FAILED, dao.row(11L)!!.status)
            assertNull(dao.row(11L)!!.localUri)
        }

    @Test
    fun `eliminar una fila a salvo borra el archivo sin tocar el gestor`() =
        runTest {
            dao.seed(row(11L).copy(downloadManagerId = NO_TRANSFER))

            repo().delete(DownloadKey("s1", 11L))

            verify { files.delete(DownloadKey("s1", 11L)) }
            verify(exactly = 0) { manager.remove(any()) }
        }
}

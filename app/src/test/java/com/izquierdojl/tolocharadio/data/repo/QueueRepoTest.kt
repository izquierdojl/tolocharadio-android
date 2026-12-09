package com.izquierdojl.tolocharadio.data.repo

import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.data.remote.api.PodcastQueueWrapper
import com.izquierdojl.tolocharadio.data.remote.api.PodcastsApi
import com.izquierdojl.tolocharadio.data.remote.dto.AddToQueueBody
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastQueue
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastQueueCurrent
import com.izquierdojl.tolocharadio.data.remote.dto.ReorderQueueBody
import com.izquierdojl.tolocharadio.data.remote.dto.SetCurrentEpisodeBody
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

/** Cuerpo de error 409 para el conflicto de revisión de cola. */
private const val REVISION_CONFLICT_JSON =
    """{"error":{"code":"QUEUE_REVISION_MISMATCH","message":"obsoleta","status":409}}"""

class QueueRepoTest {
    private val api: PodcastsApi = mockk()
    private val repo = QueueRepo(api)

    private fun ep(id: Long) = PodcastEpisode(id, 7L, "E$id")

    private fun queueOf(
        revision: Long,
        vararg ids: Long,
    ) = PodcastQueue(revision = revision, limit = 200, items = ids.map { ep(it) })

    @Test
    fun `load publica revision e items`() =
        runTest {
            coEvery { api.queue() } returns Response.success(PodcastQueueWrapper(queueOf(4, 1, 2)))
            val r = repo.load()
            assertTrue(r is ApiResult.Ok)
            assertEquals(4L, repo.queue.value.revision)
            assertEquals(listOf(1L, 2L), repo.queue.value.items.map { it.id })
        }

    @Test
    fun `add delega posicion`() =
        runTest {
            coEvery { api.addToQueue(AddToQueueBody(9, "next")) } returns
                Response.success(PodcastQueueWrapper(queueOf(5, 9)))
            val r = repo.add(9, QueuePosition.NEXT)
            assertTrue(r is ApiResult.Ok)
            assertEquals(5L, (r as ApiResult.Ok).value.revision)
        }

    @Test
    fun `reorder envia revision base y orden total`() =
        runTest {
            coEvery { api.queue() } returns Response.success(PodcastQueueWrapper(queueOf(4, 1, 2, 3)))
            coEvery { api.reorderQueue(ReorderQueueBody(4, listOf(3L, 2L, 1L))) } returns
                Response.success(PodcastQueueWrapper(queueOf(5, 3, 2, 1)))
            repo.load()
            val r = repo.reorder(listOf(3L, 2L, 1L))
            assertTrue(r is ApiResult.Ok)
            assertEquals(5L, (r as ApiResult.Ok).value.revision)
        }

    @Test
    fun `409 recarga y devuelve conflicto`() =
        runTest {
            coEvery { api.queue() } returns Response.success(PodcastQueueWrapper(queueOf(4, 1, 2)))
            coEvery { api.reorderQueue(any()) } returns
                Response.error(409, REVISION_CONFLICT_JSON.toResponseBody())
            repo.load()
            val r = repo.reorder(listOf(2L, 1L))
            assertTrue(r is ApiResult.Err)
            assertTrue(
                (r as ApiResult.Err).error is com.izquierdojl.tolocharadio.core.network.DomainError.Conflict,
            )
        }

    @Test
    fun `load publica el episodio en reproduccion aparte de los siguientes`() =
        runTest {
            val queue = queueOf(4, 1, 2).copy(current = ep(9))
            coEvery { api.queue() } returns Response.success(PodcastQueueWrapper(queue))
            repo.load()
            assertEquals(9L, repo.queue.value.current?.id)
            assertEquals(listOf(1L, 2L), repo.queue.value.items.map { it.id })
        }

    @Test
    fun `loadCurrent consulta solo el actual sin alterar la cola`() =
        runTest {
            coEvery { api.queueCurrent() } returns Response.success(PodcastQueueCurrent(8, ep(9)))
            val r = repo.loadCurrent()
            assertEquals(9L, (r as ApiResult.Ok).value.current?.id)
            assertEquals(0L, repo.queue.value.revision)
        }

    @Test
    fun `setCurrent publica la cola devuelta`() =
        runTest {
            coEvery { api.setCurrentEpisode(SetCurrentEpisodeBody(9)) } returns
                Response.success(PodcastQueueWrapper(queueOf(5, 1).copy(current = ep(9))))
            repo.setCurrent(9)
            assertEquals(9L, repo.queue.value.current?.id)
            assertEquals(listOf(1L), repo.queue.value.items.map { it.id })
        }

    @Test
    fun `releaseCurrent envia el episodio y publica la cola`() =
        runTest {
            coEvery { api.releaseCurrentEpisode(9) } returns
                Response.success(PodcastQueueWrapper(queueOf(6, 9, 1)))
            repo.releaseCurrent(9)
            assertNull(repo.queue.value.current)
            assertEquals(listOf(9L, 1L), repo.queue.value.items.map { it.id })
        }

    @Test
    fun `clear vacia los siguientes y conserva el actual`() =
        runTest {
            coEvery { api.clearQueue() } returns
                Response.success(PodcastQueueWrapper(queueOf(7).copy(current = ep(9))))
            repo.clear()
            assertEquals(9L, repo.queue.value.current?.id)
            assertTrue(repo.queue.value.items.isEmpty())
        }

    @Test
    fun `reset descarta la cola de la cuenta anterior`() =
        runTest {
            coEvery { api.queue() } returns
                Response.success(PodcastQueueWrapper(queueOf(4, 1).copy(current = ep(9))))
            repo.load()
            repo.reset()
            assertEquals(QueueState(), repo.queue.value)
        }

    @Test
    fun `applyQueue publica la cola recibida sin llamar a la red`() {
        val received = queueOf(8, 1, 2, 3).copy(current = ep(5))

        val state = repo.applyQueue(received)

        assertEquals(8L, repo.queue.value.revision)
        assertEquals(5L, repo.queue.value.current?.id)
        assertEquals(listOf(1L, 2L, 3L), repo.queue.value.items.map { it.id })
        assertEquals(repo.queue.value, state)
        io.mockk.confirmVerified(api)
    }
}

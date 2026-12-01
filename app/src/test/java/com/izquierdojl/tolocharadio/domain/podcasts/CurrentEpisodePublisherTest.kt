package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.repo.QueueRepo
import com.izquierdojl.tolocharadio.data.repo.QueueState
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Publicación y liberación del episodio en reproducción (spec 0063, FR-014/FR-015/FR-033). */
@OptIn(ExperimentalCoroutinesApi::class)
class CurrentEpisodePublisherTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val queue = mockk<QueueRepo>(relaxed = true)
    private val ok = ApiResult.Ok(QueueState())
    private val offline = ApiResult.Err(DomainError.Unavailable("offline"))

    init {
        coEvery { queue.setCurrent(any()) } returns ok
        coEvery { queue.releaseCurrent(any()) } returns ok
    }

    private fun TestScope.publisher() = CurrentEpisodePublisher(queue, EpisodeWriteQueue(backgroundScope))

    @Test
    fun `encadena las llamadas en el orden pedido`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            coEvery { queue.setCurrent(1) } coAnswers {
                gate.await()
                ok
            }
            val publisher = publisher()

            publisher.publish(1) { true }
            publisher.publish(2) { true }
            publisher.release(2)
            runCurrent()
            coVerify(exactly = 0) { queue.setCurrent(2) }

            gate.complete(Unit)
            runCurrent()

            coVerifyOrder {
                queue.setCurrent(1)
                queue.setCurrent(2)
                queue.releaseCurrent(2)
            }
        }

    @Test
    fun `un fallo transitorio se reintenta mientras siga sonando`() =
        runTest {
            coEvery { queue.setCurrent(1) } returnsMany listOf(offline, ok)
            val publisher = publisher()

            publisher.publish(1) { true }
            runCurrent()
            publisher.retry(1) { true }
            runCurrent()
            publisher.retry(1) { true }
            runCurrent()

            coVerify(exactly = 2) { queue.setCurrent(1) }
        }

    @Test
    fun `no reintenta una vez en pausa`() =
        runTest {
            coEvery { queue.setCurrent(1) } returns offline
            val publisher = publisher()

            publisher.publish(1) { true }
            runCurrent()
            publisher.cancelRetry()
            publisher.retry(1) { true }
            runCurrent()

            coVerify(exactly = 1) { queue.setCurrent(1) }
        }

    @Test
    fun `un fallo que llega ya en pausa no deja reintento`() =
        runTest {
            coEvery { queue.setCurrent(1) } returns offline
            val publisher = publisher()

            publisher.publish(1) { false }
            runCurrent()
            publisher.retry(1) { true }
            runCurrent()

            coVerify(exactly = 1) { queue.setCurrent(1) }
        }

    @Test
    fun `un episodio inexistente se ignora sin reintento ni cambio de soporte`() =
        runTest {
            coEvery { queue.setCurrent(1) } returns ApiResult.Err(DomainError.NotFound("EPISODE_NOT_FOUND"))
            val publisher = publisher()

            publisher.publish(1) { true }
            runCurrent()
            publisher.retry(1) { true }
            runCurrent()

            coVerify(exactly = 1) { queue.setCurrent(1) }
            assertEquals(CurrentEpisodeSupport.UNKNOWN, publisher.support)
        }

    @Test
    fun `un servidor antiguo deja de recibir publicaciones y liberaciones`() =
        runTest {
            coEvery { queue.setCurrent(1) } returns ApiResult.Err(DomainError.NotFound("NOT_FOUND"))
            val publisher = publisher()

            publisher.publish(1) { true }
            runCurrent()
            publisher.publish(2) { true }
            publisher.release(2)
            runCurrent()

            assertEquals(CurrentEpisodeSupport.UNSUPPORTED, publisher.support)
            coVerify(exactly = 0) { queue.setCurrent(2) }
            coVerify(exactly = 0) { queue.releaseCurrent(any()) }
        }

    @Test
    fun `vuelve a publicar cuando el servidor lo ofrece`() =
        runTest {
            val publisher = publisher()
            publisher.markUnsupported()
            publisher.markSupported()

            publisher.publish(1) { true }
            runCurrent()

            coVerify(exactly = 1) { queue.setCurrent(1) }
        }

    @Test
    fun `suspendido no envia nada y reset lo recupera`() =
        runTest {
            val publisher = publisher()
            publisher.suspended = true
            publisher.publish(1) { true }
            publisher.release(1)
            runCurrent()
            coVerify(exactly = 0) { queue.setCurrent(any()) }
            coVerify(exactly = 0) { queue.releaseCurrent(any()) }

            publisher.reset()
            publisher.publish(1) { true }
            runCurrent()
            coVerify(exactly = 1) { queue.setCurrent(1) }
        }
}

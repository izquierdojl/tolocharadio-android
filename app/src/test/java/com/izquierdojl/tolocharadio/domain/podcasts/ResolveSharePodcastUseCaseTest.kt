package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.data.repo.EpisodesRepo
import com.izquierdojl.tolocharadio.data.repo.PodcastSubscriptionsRepo
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Resolución del programa para compartir (spec 0076, T005 Red→Green). */
class ResolveSharePodcastUseCaseTest {
    private val subscriptions: PodcastSubscriptionsRepo = mockk()
    private val episodes: EpisodesRepo = mockk()
    private val useCase = ResolveSharePodcastUseCase(subscriptions, episodes)

    private val completo = PodcastSummary(7L, "https://feed.example/7.xml", "Programa")
    private val minimo = PodcastSummary(7L, "", "Programa")

    private fun suscripciones(vararg lista: PodcastSummary) {
        every { subscriptions.subscriptions } returns MutableStateFlow(lista.toList())
    }

    @Test
    fun `un resumen con feedUrl se devuelve sin consultar`() =
        runTest {
            val result = useCase(7L, completo)

            assertEquals(completo, result)
            coVerify(exactly = 0) { episodes.detail(any()) }
        }

    @Test
    fun `sin resumen usa la suscripcion en memoria`() =
        runTest {
            suscripciones(completo)

            val result = useCase(7L, null)

            assertEquals(completo, result)
            coVerify(exactly = 0) { episodes.detail(any()) }
        }

    @Test
    fun `con feedUrl vacio usa la suscripcion en memoria`() =
        runTest {
            suscripciones(completo)

            val result = useCase(7L, minimo)

            assertEquals(completo, result)
            coVerify(exactly = 0) { episodes.detail(any()) }
        }

    @Test
    fun `si no esta suscrito pide el detalle del episodio`() =
        runTest {
            suscripciones()
            coEvery { episodes.detail(7L) } returns ApiResult.Ok(completo)

            val result = useCase(7L, minimo)

            assertEquals(completo, result)
            coVerify(exactly = 1) { episodes.detail(7L) }
        }

    @Test
    fun `un error de detalle devuelve el resumen recibido`() =
        runTest {
            suscripciones()
            coEvery { episodes.detail(7L) } returns
                ApiResult.Err(DomainError.Unavailable("sin red"))

            val result = useCase(7L, minimo)

            assertEquals(minimo, result)
        }

    @Test
    fun `un error de detalle sin resumen devuelve null`() =
        runTest {
            suscripciones()
            coEvery { episodes.detail(7L) } returns
                ApiResult.Err(DomainError.Unavailable("sin red"))

            val result = useCase(7L, null)

            assertNull(result)
        }

    @Test
    fun `mas de dos segundos devuelve el resumen recibido`() =
        runTest {
            suscripciones()
            coEvery { episodes.detail(7L) } coAnswers {
                delay(2_001)
                ApiResult.Ok(completo)
            }

            val result = useCase(7L, minimo)

            assertEquals(minimo, result)
        }

    @Test
    fun `mas de dos segundos sin resumen devuelve null`() =
        runTest {
            suscripciones()
            coEvery { episodes.detail(7L) } coAnswers {
                delay(2_001)
                ApiResult.Ok(completo)
            }

            val result = useCase(7L, null)

            assertNull(result)
        }

    @Test
    fun `la cancelacion se propaga`() =
        runTest {
            suscripciones()
            coEvery { episodes.detail(7L) } coAnswers { awaitCancellation() }
            var cancelado = false
            val job =
                launch {
                    try {
                        useCase(7L, null)
                    } catch (e: CancellationException) {
                        cancelado = true
                        throw e
                    }
                }

            runCurrent()
            job.cancelAndJoin()

            assertTrue(job.isCancelled)
            assertTrue(cancelado)
        }
}

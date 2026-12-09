package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastList
import com.izquierdojl.tolocharadio.data.repo.PodcastListsRepo
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Alternar un episodio en una lista (spec 0065, US3, FR-011 y FR-012). */
class ToggleEpisodeInListUseCaseTest {
    private val repo: PodcastListsRepo = mockk()
    private val toggle = ToggleEpisodeInListUseCase(repo)

    private fun list(vararg ids: Long) =
        PodcastList(1, "L", revision = 2, episodeCount = ids.size, items = ids.map { PodcastEpisode(it, 7, "E$it") })

    @Test
    fun `si no estaba lo anade`() =
        runTest {
            coEvery { repo.addItem(1, 9) } returns ApiResult.Ok(list(9))

            val r = toggle(1, 9, contains = false)

            assertEquals(true, (r as ToggleOutcome.Changed).contains)
            coVerify(exactly = 1) { repo.addItem(1, 9) }
            coVerify(exactly = 0) { repo.removeItem(any(), any()) }
        }

    @Test
    fun `si estaba lo quita`() =
        runTest {
            coEvery { repo.removeItem(1, 9) } returns ApiResult.Ok(list())

            val r = toggle(1, 9, contains = true)

            assertEquals(false, (r as ToggleOutcome.Changed).contains)
            coVerify(exactly = 0) { repo.addItem(any(), any()) }
        }

    @Test
    fun `anadir uno ya presente no duplica`() =
        runTest {
            // El servidor es idempotente: responde con la lista y un solo ejemplar.
            coEvery { repo.addItem(1, 9) } returns ApiResult.Ok(list(9))

            val r = toggle(1, 9, contains = false) as ToggleOutcome.Changed

            assertEquals(1, r.list.items.count { it.id == 9L })
        }

    @Test
    fun `traduce los errores del servidor`() =
        runTest {
            coEvery { repo.addItem(1, 9) } returns ApiResult.Err(DomainError.Rejected("LIST_ITEMS_LIMIT_REACHED", "x"))
            assertEquals("Esta lista está llena", (toggle(1, 9, false) as ToggleOutcome.Failed).message)

            coEvery { repo.addItem(1, 9) } returns ApiResult.Err(DomainError.NotFound("EPISODE_NOT_FOUND"))
            assertEquals("Ese episodio ya no existe", (toggle(1, 9, false) as ToggleOutcome.Failed).message)

            coEvery { repo.removeItem(1, 9) } returns ApiResult.Err(DomainError.NotFound("LIST_NOT_FOUND"))
            assertEquals("Esa lista ya no existe", (toggle(1, 9, true) as ToggleOutcome.Failed).message)
        }

    @Test
    fun `sin conexion falla con el aviso de red`() =
        runTest {
            coEvery { repo.addItem(1, 9) } returns ApiResult.Err(DomainError.Unavailable(""))

            val r = toggle(1, 9, false)

            assertTrue(r is ToggleOutcome.Failed)
        }
}

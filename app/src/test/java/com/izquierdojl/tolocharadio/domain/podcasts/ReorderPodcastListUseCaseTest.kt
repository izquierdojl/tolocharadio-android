package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastList
import com.izquierdojl.tolocharadio.data.repo.PodcastListDetail
import com.izquierdojl.tolocharadio.data.repo.PodcastListsRepo
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reordenación de una lista con revisión optimista (spec 0065, research D6). */
class ReorderPodcastListUseCaseTest {
    private val repo: PodcastListsRepo = mockk()
    private val useCase = ReorderPodcastListUseCase(repo)

    private fun list(
        revision: Int,
        vararg ids: Long,
    ) = PodcastList(
        id = 1,
        name = "L",
        revision = revision,
        episodeCount = ids.size,
        items = ids.map { PodcastEpisode(it, 7, "E$it") },
    )

    @Test
    fun `mover produce la permutacion completa`() {
        assertEquals(listOf(2L, 3L, 1L), useCase.move(listOf(1, 2, 3), from = 0, to = 2))
        assertEquals(listOf(3L, 1L, 2L), useCase.move(listOf(1, 2, 3), from = 2, to = 0))
    }

    @Test
    fun `mover con indices invalidos o iguales no cambia nada`() {
        val order = listOf(1L, 2L, 3L)
        assertEquals(order, useCase.move(order, from = 1, to = 1))
        assertEquals(order, useCase.move(order, from = -1, to = 1))
        assertEquals(order, useCase.move(order, from = 0, to = 3))
    }

    @Test
    fun `guardar envia la revision base y devuelve la lista guardada`() =
        runTest {
            coEvery { repo.reorder(1, 4, listOf(2L, 1L)) } returns ApiResult.Ok(list(5, 2, 1))

            val r = useCase.save(1, 4, previous = listOf(1, 2), order = listOf(2, 1))

            assertTrue(r is ReorderOutcome.Saved)
            assertEquals(5, (r as ReorderOutcome.Saved).list.revision)
        }

    @Test
    fun `error de red restaura el orden anterior`() =
        runTest {
            coEvery { repo.reorder(1, 4, any()) } returns ApiResult.Err(DomainError.Unavailable(""))

            val r = useCase.save(1, 4, previous = listOf(1, 2), order = listOf(2, 1))

            assertTrue(r is ReorderOutcome.Restored)
            r as ReorderOutcome.Restored
            assertEquals(listOf(1L, 2L), r.order)
            assertEquals("Servicio no disponible. Comprueba tu conexión e inténtalo de nuevo.", r.message)
        }

    @Test
    fun `conflicto recarga la lista y avisa`() =
        runTest {
            coEvery { repo.reorder(1, 4, any()) } returns ApiResult.Err(DomainError.Conflict("LIST_CONFLICT", "x"))
            coEvery { repo.detail(1) } returns ApiResult.Ok(PodcastListDetail(list(9, 3, 4)))

            val r = useCase.save(1, 4, previous = listOf(1, 2), order = listOf(2, 1))

            assertTrue(r is ReorderOutcome.Reloaded)
            r as ReorderOutcome.Reloaded
            assertEquals(listOf(3L, 4L), r.list.items.map { it.id })
            assertEquals("La lista cambió en otro dispositivo; se ha recargado", r.message)
            coVerify(exactly = 1) { repo.detail(1) }
        }

    @Test
    fun `conflicto con recarga fallida restaura y avisa`() =
        runTest {
            coEvery { repo.reorder(1, 4, any()) } returns ApiResult.Err(DomainError.Conflict("LIST_CONFLICT", "x"))
            coEvery { repo.detail(1) } returns ApiResult.Err(DomainError.Unavailable(""))

            val r = useCase.save(1, 4, previous = listOf(1, 2), order = listOf(2, 1))

            assertTrue(r is ReorderOutcome.Restored)
        }
}

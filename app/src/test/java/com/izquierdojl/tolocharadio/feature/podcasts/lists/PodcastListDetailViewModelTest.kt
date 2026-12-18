package com.izquierdojl.tolocharadio.feature.podcasts.lists

import androidx.lifecycle.SavedStateHandle
import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisodeProgress
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastList
import com.izquierdojl.tolocharadio.data.repo.PodcastListDetail
import com.izquierdojl.tolocharadio.data.repo.PodcastListsRepo
import com.izquierdojl.tolocharadio.data.repo.PodcastSubscriptionsRepo
import com.izquierdojl.tolocharadio.data.repo.QueueState
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodeSessionCoordinator
import com.izquierdojl.tolocharadio.domain.podcasts.ReorderOutcome
import com.izquierdojl.tolocharadio.domain.podcasts.ReorderPodcastListUseCase
import com.izquierdojl.tolocharadio.domain.podcasts.ValidatePodcastListUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Detalle de una lista personalizada (spec 0065, US2, contracts/ui-listas.md). */
class PodcastListDetailViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val repo: PodcastListsRepo = mockk()
    private val player: EpisodeSessionCoordinator = mockk(relaxed = true)
    private val subscriptions: PodcastSubscriptionsRepo =
        mockk { every { this@mockk.subscriptions } returns MutableStateFlow(emptyList()) }
    private val reorder = spyk(ReorderPodcastListUseCase(repo))

    private fun ep(id: Long) = PodcastEpisode(id, 7, "E$id")

    private fun list(
        revision: Int = 3,
        vararg ids: Long,
        name: String = "Coche",
    ) = PodcastList(1, name, "Viajes", revision, ids.size, items = ids.map { ep(it) })

    private fun viewModel(): PodcastListDetailViewModel {
        return PodcastListDetailViewModel(
            SavedStateHandle(mapOf("listId" to 1L)),
            repo,
            subscriptions,
            player,
            reorder,
            ValidatePodcastListUseCase(),
        )
    }

    @Test
    fun `carga el detalle con los episodios en orden`() =
        runTest {
            coEvery { repo.detail(1) } returns ApiResult.Ok(PodcastListDetail(list(3, 11, 12)))

            val ui = viewModel().ui.value

            assertEquals(PodcastListDetailStatus.READY, ui.status)
            assertEquals("Coche", ui.list?.name)
            assertEquals(listOf(11L, 12L), ui.items.map { it.id })
            assertFalse(ui.offline)
        }

    @Test
    fun `sin conexion usa los episodios guardados en solo lectura`() =
        runTest {
            coEvery { repo.detail(1) } returns ApiResult.Ok(PodcastListDetail(list(3, 11), stale = true))

            val ui = viewModel().ui.value

            assertTrue(ui.offline)
            assertEquals(PodcastListDetailStatus.READY, ui.status)
        }

    @Test
    fun `lista inexistente sale del detalle`() =
        runTest {
            coEvery { repo.detail(1) } returns ApiResult.Err(DomainError.NotFound("LIST_NOT_FOUND"))

            val ui = viewModel().ui.value

            assertEquals(PodcastListDetailStatus.GONE, ui.status)
        }

    @Test
    fun `refresco silencioso conserva los elementos y aplica el progreso actualizado`() =
        runTest {
            val pending = ep(11)
            val completed =
                pending.copy(progress = PodcastEpisodeProgress(positionSec = 1_800L, completed = true))
            val initialList = PodcastList(1, "Coche", "Viajes", 3, 1, items = listOf(pending))
            val updatedList = initialList.copy(items = listOf(completed))
            coEvery { repo.detail(1) } returnsMany
                listOf(
                    ApiResult.Ok(PodcastListDetail(initialList)),
                    ApiResult.Ok(PodcastListDetail(updatedList)),
                )
            val vm = viewModel()
            assertEquals(PodcastListDetailStatus.READY, vm.ui.value.status)

            vm.refreshSilently()

            assertEquals(PodcastListDetailStatus.READY, vm.ui.value.status)
            assertEquals(true, vm.ui.value.items.single().progress?.completed)
            coVerify(exactly = 2) { repo.detail(1) }
        }

    @Test
    fun `error de carga ofrece reintento`() =
        runTest {
            coEvery { repo.detail(1) } returns ApiResult.Err(DomainError.Unavailable(""))
            val vm = viewModel()
            assertEquals(PodcastListDetailStatus.ERROR, vm.ui.value.status)

            coEvery { repo.detail(1) } returns ApiResult.Ok(PodcastListDetail(list(3, 11)))
            vm.load()

            assertEquals(PodcastListDetailStatus.READY, vm.ui.value.status)
        }

    @Test
    fun `quitar un episodio solo toca la lista`() =
        runTest {
            coEvery { repo.detail(1) } returns ApiResult.Ok(PodcastListDetail(list(3, 11, 12)))
            coEvery { repo.removeItem(1, 11) } returns ApiResult.Ok(list(4, 12))
            val vm = viewModel()

            vm.remove(11)

            assertEquals(listOf(12L), vm.ui.value.items.map { it.id })
            assertEquals(4, vm.ui.value.list?.revision)
            coVerify(exactly = 1) { repo.removeItem(1, 11) }
            // FR-013: ni favoritos, ni descargas, ni cola.
            coVerify(exactly = 0) { player.removeFromQueue(any()) }
            confirmVerified(player)
        }

    @Test
    fun `reproducir inserta la cola y empieza por el episodio actual`() =
        runTest {
            coEvery { repo.detail(1) } returns ApiResult.Ok(PodcastListDetail(list(3, 11, 12)))
            val queue = QueueState(revision = 9, items = listOf(ep(12)), current = ep(11))
            coEvery { repo.play(1) } returns ApiResult.Ok(queue)

            viewModel().play()

            verify { player.play(match { it.id == 11L }, any()) }
        }

    @Test
    fun `reproducir una lista vacia avisa y no toca la cola`() =
        runTest {
            coEvery { repo.detail(1) } returns ApiResult.Ok(PodcastListDetail(list(3)))
            coEvery { repo.play(1) } returns ApiResult.Err(DomainError.Rejected("LIST_EMPTY", "x"))
            val vm = viewModel()

            vm.play()

            assertEquals("La lista no tiene episodios", vm.message.value)
            verify(exactly = 0) { player.play(any(), any()) }
        }

    @Test
    fun `arrastrar y soltar guarda el orden con la revision`() =
        runTest {
            coEvery { repo.detail(1) } returns ApiResult.Ok(PodcastListDetail(list(3, 11, 12, 13)))
            coEvery { reorder.save(1, 3, listOf(11, 12, 13), listOf(12, 13, 11)) } returns
                ReorderOutcome.Saved(list(4, 12, 13, 11))
            val vm = viewModel()

            vm.move(0, 2)
            assertEquals(listOf(12L, 13L, 11L), vm.ui.value.items.map { it.id })
            vm.commitOrder()

            assertEquals(4, vm.ui.value.list?.revision)
            assertNull(vm.message.value)
        }

    @Test
    fun `un fallo al guardar el orden lo restaura y avisa`() =
        runTest {
            coEvery { repo.detail(1) } returns ApiResult.Ok(PodcastListDetail(list(3, 11, 12)))
            coEvery { reorder.save(1, 3, any(), any()) } returns ReorderOutcome.Restored(listOf(11, 12), "Sin red")
            val vm = viewModel()

            vm.move(0, 1)
            vm.commitOrder()

            assertEquals(listOf(11L, 12L), vm.ui.value.items.map { it.id })
            assertEquals("Sin red", vm.message.value)
        }

    @Test
    fun `un conflicto recarga la lista del servidor y avisa`() =
        runTest {
            coEvery { repo.detail(1) } returns ApiResult.Ok(PodcastListDetail(list(3, 11, 12)))
            coEvery { reorder.save(1, 3, any(), any()) } returns
                ReorderOutcome.Reloaded(list(9, 21, 22), "La lista cambió en otro dispositivo; se ha recargado")
            val vm = viewModel()

            vm.move(0, 1)
            vm.commitOrder()

            assertEquals(listOf(21L, 22L), vm.ui.value.items.map { it.id })
            assertEquals(9, vm.ui.value.list?.revision)
        }

    @Test
    fun `editar valida y actualiza el titulo`() =
        runTest {
            coEvery { repo.detail(1) } returns ApiResult.Ok(PodcastListDetail(list(3, 11)))
            coEvery { repo.update(1, "Nueva", null) } returns ApiResult.Ok(list(4, 11, name = "Nueva"))
            val vm = viewModel()

            val r = vm.edit("  Nueva ", "")

            assertTrue(r is ListFormResult.Done)
            assertEquals("Nueva", vm.ui.value.list?.name)
        }

    @Test
    fun `editar con nombre repetido devuelve el error junto al campo`() =
        runTest {
            coEvery { repo.detail(1) } returns ApiResult.Ok(PodcastListDetail(list(3, 11)))
            coEvery { repo.update(1, "Otra", null) } returns ApiResult.Err(DomainError.Conflict("LIST_NAME_TAKEN", "x"))
            val vm = viewModel()

            val r = vm.edit("Otra", null)

            assertEquals("Ya tienes una lista con ese nombre", (r as ListFormResult.Invalid).nameError)
            assertEquals("Coche", vm.ui.value.list?.name)
        }

    @Test
    fun `eliminar vuelve al indice`() =
        runTest {
            coEvery { repo.detail(1) } returns ApiResult.Ok(PodcastListDetail(list(3, 11)))
            coEvery { repo.delete(1) } returns ApiResult.Ok(Unit)
            val vm = viewModel()

            vm.delete()

            assertEquals(PodcastListDetailStatus.GONE, vm.ui.value.status)
        }

    @Test
    fun `eliminar sin conexion avisa y mantiene la lista`() =
        runTest {
            coEvery { repo.detail(1) } returns ApiResult.Ok(PodcastListDetail(list(3, 11)))
            coEvery { repo.delete(1) } returns ApiResult.Err(DomainError.Unavailable(""))
            val vm = viewModel()

            vm.delete()

            assertEquals(PodcastListDetailStatus.READY, vm.ui.value.status)
            assertTrue(vm.message.value != null)
        }

    // -- Listas inteligentes (spec 0067, US2) --

    private fun smartList(
        revision: Int = 3,
        vararg ids: Long,
    ) = PodcastList(
        id = 1,
        name = "Smart",
        revision = revision,
        episodeCount = ids.size,
        items = ids.map { ep(it) },
        kind = "smart",
        rules = com.izquierdojl.tolocharadio.data.remote.dto.SmartListRules(),
    )

    @Test
    fun `smart carga en solo lectura sin quitar ni reordenar`() =
        runTest {
            coEvery { repo.detail(1) } returns ApiResult.Ok(PodcastListDetail(smartList(3, 11, 12)))
            val vm = viewModel()

            assertTrue(vm.ui.value.smart)
            assertEquals(listOf(11L, 12L), vm.ui.value.items.map { it.id })

            vm.remove(11)
            vm.move(0, 1)
            vm.commitOrder()

            assertEquals(listOf(11L, 12L), vm.ui.value.items.map { it.id })
            coVerify(exactly = 0) { repo.removeItem(any(), any()) }
            coVerify(exactly = 0) { repo.reorder(any(), any(), any()) }
        }

    @Test
    fun `smart editar nombre no delega en el repositorio`() =
        runTest {
            coEvery { repo.detail(1) } returns ApiResult.Ok(PodcastListDetail(smartList(3, 11)))
            val vm = viewModel()

            val r = vm.edit("Otro", null)

            assertTrue(r is ListFormResult.Invalid)
            coVerify(exactly = 0) { repo.update(any(), any(), any()) }
        }

    @Test
    fun `smart reproducir arranca por el primer pendiente y no toca la lista`() =
        runTest {
            coEvery { repo.detail(1) } returns ApiResult.Ok(PodcastListDetail(smartList(3, 11, 12)))
            val queue = QueueState(revision = 9, items = listOf(ep(11), ep(12)), current = ep(11))
            coEvery { repo.play(1) } returns ApiResult.Ok(queue)
            val vm = viewModel()

            vm.play()

            coVerify { player.play(ep(11), null) }
            assertEquals(3, vm.ui.value.list?.revision)
            assertEquals(listOf(11L, 12L), vm.ui.value.items.map { it.id })
        }

    @Test
    fun `smart vacia se muestra sin episodios y no reproduce`() =
        runTest {
            coEvery { repo.detail(1) } returns ApiResult.Ok(PodcastListDetail(smartList(3)))
            val vm = viewModel()

            assertTrue(vm.ui.value.items.isEmpty())
            assertTrue(vm.ui.value.smart)
            // La UI deshabilita Reproducir sin items (T027); aqui solo se verifica
            // que el estado refleja la lista vacia evaluada por el servidor.
            assertEquals("smart", vm.ui.value.list?.kind)
        }

    @Test
    fun `smart el contenido puede cambiar sin cambiar la revision`() =
        runTest {
            coEvery { repo.detail(1) } returns ApiResult.Ok(PodcastListDetail(smartList(3, 11)))
            val vm = viewModel()
            assertEquals(listOf(11L), vm.ui.value.items.map { it.id })

            coEvery { repo.detail(1) } returns ApiResult.Ok(PodcastListDetail(smartList(3, 21, 22)))
            vm.load()

            assertEquals(3, vm.ui.value.list?.revision)
            assertEquals(listOf(21L, 22L), vm.ui.value.items.map { it.id })
        }
}

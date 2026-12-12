package com.izquierdojl.tolocharadio.feature.podcasts.lists

import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastList
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastListSummary
import com.izquierdojl.tolocharadio.data.repo.PodcastListsForEpisode
import com.izquierdojl.tolocharadio.data.repo.PodcastListsRepo
import com.izquierdojl.tolocharadio.domain.podcasts.ToggleEpisodeInListUseCase
import com.izquierdojl.tolocharadio.domain.podcasts.ValidatePodcastListUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Hoja «Añadir a lista» (spec 0065, US3, contracts/ui-listas.md). */
class AddToListViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val repo: PodcastListsRepo = mockk()
    private val episode = PodcastEpisode(9, 7, "E9")

    private fun summary(
        id: Long,
        name: String,
        contains: Boolean? = false,
        count: Int = 0,
    ) = PodcastListSummary(id = id, name = name, revision = 1, episodeCount = count, containsEpisode = contains)

    private fun list(
        id: Long,
        name: String,
        vararg ids: Long,
    ) = PodcastList(id, name, revision = 2, episodeCount = ids.size, items = ids.map { PodcastEpisode(it, 7, "E$it") })

    private fun viewModel(
        rows: List<PodcastListSummary>,
        stale: Boolean = false,
    ): AddToListViewModel {
        coEvery { repo.listsFor(9) } returns ApiResult.Ok(PodcastListsForEpisode(rows, stale))
        return AddToListViewModel(repo, ToggleEpisodeInListUseCase(repo), ValidatePodcastListUseCase())
    }

    @Test
    fun `abrir carga las listas con su marca de pertenencia`() =
        runTest {
            val vm = viewModel(listOf(summary(1, "A", contains = true), summary(2, "B", contains = false)))

            vm.open(episode)

            assertEquals(9L, vm.ui.value.episode?.id)
            assertEquals(AddToListStatus.READY, vm.ui.value.status)
            assertEquals(listOf(true, false), vm.ui.value.rows.map { it.contains })
        }

    @Test
    fun `tocar alterna sin cerrar la hoja`() =
        runTest {
            val vm = viewModel(listOf(summary(1, "A", contains = false, count = 0)))
            coEvery { repo.addItem(1, 9) } returns ApiResult.Ok(list(1, "A", 9))
            coEvery { repo.removeItem(1, 9) } returns ApiResult.Ok(list(1, "A"))
            vm.open(episode)

            vm.toggle(1)
            assertTrue(vm.ui.value.rows.single().contains)
            assertEquals(1, vm.ui.value.rows.single().list.episodeCount)
            assertEquals(9L, vm.ui.value.episode?.id)

            vm.toggle(1)
            assertFalse(vm.ui.value.rows.single().contains)
            assertEquals(9L, vm.ui.value.episode?.id)
        }

    @Test
    fun `un fallo al alternar deja la marca como estaba y avisa`() =
        runTest {
            val vm = viewModel(listOf(summary(1, "A", contains = false)))
            coEvery { repo.addItem(1, 9) } returns ApiResult.Err(DomainError.Rejected("LIST_ITEMS_LIMIT_REACHED", "x"))
            vm.open(episode)

            vm.toggle(1)

            assertFalse(vm.ui.value.rows.single().contains)
            assertEquals("Esta lista está llena", vm.message.value)
        }

    @Test
    fun `nueva lista crea y anade el episodio`() =
        runTest {
            val vm = viewModel(listOf(summary(1, "A")))
            coEvery { repo.create("Coche", null) } returns ApiResult.Ok(list(5, "Coche"))
            coEvery { repo.addItem(5, 9) } returns ApiResult.Ok(list(5, "Coche", 9))
            vm.open(episode)

            val r = vm.create("Coche", "")

            assertEquals(ListFormResult.Done, r)
            val created = vm.ui.value.rows.first { it.list.id == 5L }
            assertTrue(created.contains)
            coVerify { repo.addItem(5, 9) }
        }

    @Test
    fun `nueva lista con nombre vacio no llama al servidor`() =
        runTest {
            val vm = viewModel(emptyList())
            vm.open(episode)

            val r = vm.create("  ", null)

            assertEquals("Escribe un nombre", (r as ListFormResult.Invalid).nameError)
            coVerify(exactly = 0) { repo.create(any(), any()) }
        }

    @Test
    fun `sin conexion muestra la cache en solo lectura y avisa en las acciones`() =
        runTest {
            val vm = viewModel(listOf(summary(1, "A", contains = null)), stale = true)
            vm.open(episode)

            assertTrue(vm.ui.value.offline)
            vm.toggle(1)

            assertEquals("Sin conexión: no se pueden modificar las listas.", vm.message.value)
            coVerify(exactly = 0) { repo.addItem(any(), any()) }
            val r = vm.create("Nueva", null) as ListFormResult.Invalid
            assertEquals("Sin conexión: no se pueden modificar las listas.", r.message)
        }

    @Test
    fun `error de carga ofrece reintento y cerrar limpia el estado`() =
        runTest {
            coEvery { repo.listsFor(9) } returns ApiResult.Err(DomainError.Unavailable(""))
            val vm = AddToListViewModel(repo, ToggleEpisodeInListUseCase(repo), ValidatePodcastListUseCase())

            vm.open(episode)
            assertEquals(AddToListStatus.ERROR, vm.ui.value.status)

            vm.close()
            assertNull(vm.ui.value.episode)
            assertEquals(AddToListStatus.CLOSED, vm.ui.value.status)
        }

    @Test
    fun `las listas inteligentes no aparecen en la hoja`() =
        runTest {
            val smart =
                summary(7, "Smart", contains = true).copy(kind = "smart")
            val vm = viewModel(listOf(summary(1, "Manual", contains = false), smart))

            vm.open(episode)

            assertEquals(listOf(1L), vm.ui.value.rows.map { it.list.id })
            assertEquals("manual", vm.ui.value.rows.single().list.kind)
            assertEquals(false, vm.ui.value.rows.single().contains)
        }

    @Test
    fun `sin conexion las inteligentes tampoco aparecen`() =
        runTest {
            val smart =
                summary(7, "Smart", contains = null).copy(kind = "smart")
            val vm = viewModel(listOf(smart, summary(2, "Manual", contains = null)), stale = true)

            vm.open(episode)

            assertEquals(listOf(2L), vm.ui.value.rows.map { it.list.id })
        }
}

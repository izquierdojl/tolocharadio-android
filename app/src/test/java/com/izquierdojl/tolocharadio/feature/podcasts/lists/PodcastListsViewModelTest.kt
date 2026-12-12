package com.izquierdojl.tolocharadio.feature.podcasts.lists

import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadRecord
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadStatus
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastList
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastListSummary
import com.izquierdojl.tolocharadio.data.repo.EpisodeFavoritesRepo
import com.izquierdojl.tolocharadio.data.repo.PodcastCapabilities
import com.izquierdojl.tolocharadio.data.repo.PodcastListsRepo
import com.izquierdojl.tolocharadio.data.repo.PodcastListsState
import com.izquierdojl.tolocharadio.data.repo.SystemRepo
import com.izquierdojl.tolocharadio.domain.podcasts.DownloadItem
import com.izquierdojl.tolocharadio.domain.podcasts.DownloadLibrary
import com.izquierdojl.tolocharadio.domain.podcasts.ObserveDownloadLibraryUseCase
import com.izquierdojl.tolocharadio.domain.podcasts.ValidatePodcastListUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Índice «Listas» (spec 0065, US1, contracts/ui-listas.md). */
class PodcastListsViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val listsState = MutableStateFlow(PodcastListsState())
    private val repo: PodcastListsRepo =
        mockk {
            every { state } returns listsState
            coEvery { load() } coAnswers { ApiResult.Ok(listsState.value) }
        }
    private val favoriteIds = MutableStateFlow<Set<Long>>(emptySet())
    private val favorites: EpisodeFavoritesRepo =
        mockk {
            every { this@mockk.favoriteIds } returns this@PodcastListsViewModelTest.favoriteIds
            coEvery { list() } returns ApiResult.Ok(emptyList())
        }
    private val library = MutableStateFlow(DownloadLibrary(emptyList(), 0))
    private val observe: ObserveDownloadLibraryUseCase = mockk { every { this@mockk.invoke() } returns library }

    private fun summary(
        id: Long,
        name: String,
        count: Int = 0,
        description: String? = null,
    ) = PodcastListSummary(id = id, name = name, description = description, revision = 1, episodeCount = count)

    private fun download(id: Long) =
        DownloadItem(
            record = DownloadRecord("s1", id, -1, DownloadStatus.COMPLETE, null, id, title = "E$id", sizeBytes = 100),
            title = "E$id",
            serverName = "Casa",
            onActiveServer = true,
            progress = null,
        )

    private val system: SystemRepo =
        mockk { coEvery { podcastCapabilities(any()) } returns ApiResult.Ok(PodcastCapabilities(podcasts = true)) }

    private fun viewModel() = PodcastListsViewModel(repo, favorites, observe, ValidatePodcastListUseCase(), system)

    @Test
    fun `mientras carga el estado es Cargando`() =
        runTest {
            coEvery { repo.load() } coAnswers { kotlinx.coroutines.awaitCancellation() }
            assertEquals(PodcastListsStatus.LOADING, viewModel().ui.value.status)
        }

    @Test
    fun `las fijas van primero con sus contadores y espacio`() =
        runTest {
            favoriteIds.value = setOf(1, 2, 3)
            library.value = DownloadLibrary(listOf(download(5), download(6)), 200)
            listsState.value = PodcastListsState(listOf(summary(9, "Coche", 4, "Viajes")), loaded = true)

            val ui = viewModel().ui.value

            assertEquals(PodcastListsStatus.READY, ui.status)
            assertEquals(3, ui.favoritesCount)
            assertEquals(2, ui.downloadsCount)
            assertEquals(200L, ui.downloadsBytes)
            val custom = ui.lists.single()
            assertEquals("Coche", custom.name)
            assertEquals("Viajes", custom.description)
            assertEquals(4, custom.episodeCount)
            assertFalse(ui.offline)
        }

    @Test
    fun `sin listas personalizadas el estado es contenido vacio`() =
        runTest {
            listsState.value = PodcastListsState(emptyList(), loaded = true)

            val ui = viewModel().ui.value

            assertEquals(PodcastListsStatus.READY, ui.status)
            assertTrue(ui.lists.isEmpty())
        }

    @Test
    fun `error de carga sin cache ofrece reintento y conserva las fijas`() =
        runTest {
            coEvery { repo.load() } returns ApiResult.Err(DomainError.Unknown("x"))
            favoriteIds.value = setOf(1)

            val vm = viewModel()

            assertEquals(PodcastListsStatus.ERROR, vm.ui.value.status)
            assertEquals("Algo ha fallado. Inténtalo de nuevo.", vm.ui.value.error)
            assertEquals(1, vm.ui.value.favoritesCount)

            coEvery { repo.load() } coAnswers {
                listsState.value = PodcastListsState(listOf(summary(1, "A")), loaded = true)
                ApiResult.Ok(listsState.value)
            }
            vm.retry()

            assertEquals(PodcastListsStatus.READY, vm.ui.value.status)
            assertNull(vm.ui.value.error)
            coVerify(exactly = 2) { repo.load() }
        }

    @Test
    fun `sin conexion muestra la cache en solo lectura y avisa`() =
        runTest {
            coEvery { repo.load() } coAnswers {
                listsState.value = PodcastListsState(listOf(summary(1, "Guardada", 2)), stale = true, loaded = true)
                ApiResult.Err(DomainError.Unavailable(""))
            }

            val ui = viewModel().ui.value

            assertEquals(PodcastListsStatus.READY, ui.status)
            assertTrue(ui.offline)
            assertEquals("Guardada", ui.lists.single().name)
        }

    @Test
    fun `sin conexion ni cache es un error de red`() =
        runTest {
            coEvery { repo.load() } returns ApiResult.Err(DomainError.Unavailable(""))

            val ui = viewModel().ui.value

            assertEquals(PodcastListsStatus.ERROR, ui.status)
            assertEquals("Servicio no disponible. Comprueba tu conexión e inténtalo de nuevo.", ui.error)
        }

    @Test
    fun `las filas fijas no se pueden editar ni eliminar`() =
        runTest {
            val ui = viewModel().ui.value

            assertEquals(listOf(FixedList.FAVORITES, FixedList.DOWNLOADS), ui.fixed)
            assertFalse(ui.fixed.any { it.editable })
        }

    @Test
    fun `crear valida y delega en el repositorio`() =
        runTest {
            coEvery { repo.create("Coche", null) } returns ApiResult.Ok(PodcastList(1, "Coche"))
            val vm = viewModel()

            val r = vm.create("  Coche ", "")

            assertEquals(ListFormResult.Done, r)
            coVerify { repo.create("Coche", null) }
        }

    @Test
    fun `crear con nombre vacio no llama al servidor`() =
        runTest {
            val vm = viewModel()

            val r = vm.create("   ", null)

            assertEquals("Escribe un nombre", (r as ListFormResult.Invalid).nameError)
            coVerify(exactly = 0) { repo.create(any(), any()) }
        }

    @Test
    fun `crear con el limite alcanzado devuelve el aviso general`() =
        runTest {
            val limit = DomainError.Rejected("LISTS_LIMIT_REACHED", "x")
            coEvery { repo.create(any(), any()) } returns ApiResult.Err(limit)

            val r = viewModel().create("Otra", null) as ListFormResult.Invalid

            assertEquals("Has llegado al máximo de listas", r.message)
        }

    @Test
    fun `editar y eliminar delegan en el repositorio`() =
        runTest {
            coEvery { repo.update(3, "Nueva", "d") } returns ApiResult.Ok(PodcastList(3, "Nueva", "d"))
            coEvery { repo.delete(3) } returns ApiResult.Ok(Unit)
            val vm = viewModel()

            assertEquals(ListFormResult.Done, vm.edit(3, "Nueva", "d"))
            vm.delete(3)

            coVerify { repo.update(3, "Nueva", "d") }
            coVerify { repo.delete(3) }
        }

    @Test
    fun `sin conexion las acciones devuelven error de red y no cambian el estado`() =
        runTest {
            listsState.value = PodcastListsState(listOf(summary(1, "Guardada")), stale = true, loaded = true)
            coEvery { repo.create(any(), any()) } returns ApiResult.Err(DomainError.Unavailable(""))
            coEvery { repo.delete(1) } returns ApiResult.Err(DomainError.Unavailable(""))
            val vm = viewModel()

            val r = vm.create("Nueva", null) as ListFormResult.Invalid
            vm.delete(1)

            assertEquals("Servicio no disponible. Comprueba tu conexión e inténtalo de nuevo.", r.message)
            assertEquals("Servicio no disponible. Comprueba tu conexión e inténtalo de nuevo.", vm.message.value)
            assertEquals(listOf("Guardada"), vm.ui.value.lists.map { it.name })
        }

    @Test
    fun `con smartLists el indice marca las inteligentes con su resumen`() =
        runTest {
            val smartSystem: SystemRepo =
                mockk {
                    coEvery { podcastCapabilities(any()) } returns
                        ApiResult.Ok(PodcastCapabilities(podcasts = true, smartLists = true))
                }
            val smart =
                PodcastListSummary(
                    id = 7,
                    name = "Novedades",
                    revision = 1,
                    episodeCount = 12,
                    kind = "smart",
                    rules =
                        com.izquierdojl.tolocharadio.data.remote.dto.SmartListRules(
                            publishedWithinDays = 7,
                        ),
                )
            listsState.value = PodcastListsState(listOf(smart), loaded = true)

            val ui = PodcastListsViewModel(repo, favorites, observe, ValidatePodcastListUseCase(), smartSystem).ui.value

            assertTrue(ui.smartLists)
            assertEquals("smart", ui.lists.single().kind)
            assertEquals(12, ui.lists.single().episodeCount)
        }

    @Test
    fun `sin smartLists no se ofrece crear inteligentes y manual sigue igual`() =
        runTest {
            listsState.value = PodcastListsState(listOf(summary(1, "Manual", 2)), loaded = true)

            val ui = viewModel().ui.value

            assertFalse(ui.smartLists)
            assertEquals("manual", ui.lists.single().kind)
        }
}

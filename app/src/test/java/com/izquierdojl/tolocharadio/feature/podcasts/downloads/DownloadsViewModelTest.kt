package com.izquierdojl.tolocharadio.feature.podcasts.downloads

import app.cash.turbine.test
import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadRecord
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadStatus
import com.izquierdojl.tolocharadio.data.repo.DownloadKey
import com.izquierdojl.tolocharadio.data.repo.DownloadsRepo
import com.izquierdojl.tolocharadio.domain.podcasts.DeleteDownloadsUseCase
import com.izquierdojl.tolocharadio.domain.podcasts.DownloadItem
import com.izquierdojl.tolocharadio.domain.podcasts.DownloadLibrary
import com.izquierdojl.tolocharadio.domain.podcasts.ObserveDownloadLibraryUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Estado de la pantalla de descargas (spec 0064). */
class DownloadsViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val library = MutableSharedFlow<DownloadLibrary>(replay = 1)
    private val observe: ObserveDownloadLibraryUseCase = mockk { every { this@mockk.invoke() } returns library }
    private val delete: DeleteDownloadsUseCase =
        mockk(relaxUnitFun = true) { coEvery { stopsPlayback(any()) } returns false }
    private val repo: DownloadsRepo = mockk(relaxUnitFun = true)

    private fun item(
        id: Long,
        status: DownloadStatus = DownloadStatus.COMPLETE,
        size: Long = 100,
    ) = DownloadItem(
        record = DownloadRecord("s1", id, -1, status, null, id, title = "E$id", sizeBytes = size),
        title = "E$id",
        serverName = "Casa",
        onActiveServer = true,
        progress = null,
    )

    private fun library(vararg items: DownloadItem): DownloadLibrary {
        val total = items.sumOf { it.record.sizeBytes ?: 0 }
        return DownloadLibrary(items.toList(), total)
    }

    private fun viewModel() = DownloadsViewModel(observe, delete, repo)

    private fun DownloadsViewModel.content() = ui.value as DownloadsUiState.Content

    @Test
    fun `pasa de cargando a vacio y a contenido, y reconcilia al iniciar`() =
        runTest {
            val vm = viewModel()

            vm.ui.test {
                assertEquals(DownloadsUiState.Loading, awaitItem())
                library.emit(library())
                assertEquals(DownloadsUiState.Empty, awaitItem())
                library.emit(library(item(1)))
                assertTrue(awaitItem() is DownloadsUiState.Content)
            }
            coVerify { repo.refresh() }
        }

    @Test
    fun `refleja los cambios con la pantalla abierta`() =
        runTest {
            library.emit(library(item(1), item(2)))
            val vm = viewModel()

            library.emit(library(item(2)))

            assertEquals(listOf(2L), vm.content().library.items.map { it.record.episodeId })
        }

    @Test
    fun `confirmar borra la seleccion indicando numero y bytes`() =
        runTest {
            library.emit(library(item(1), item(2, size = 300), item(3)))
            val vm = viewModel()
            vm.toggleSelection(DownloadKey("s1", 1))
            vm.toggleSelection(DownloadKey("s1", 2))

            vm.requestDeleteSelected()

            assertEquals(2, vm.confirm.value?.count)
            assertEquals(400L, vm.confirm.value?.bytes)
            assertEquals(false, vm.confirm.value?.stopsPlayback)

            vm.confirmDelete()

            coVerify { delete(setOf(DownloadKey("s1", 1), DownloadKey("s1", 2))) }
            assertNull(vm.confirm.value)
            assertEquals("2 descargas eliminadas.", vm.message.value)
            assertTrue(vm.content().selection.isEmpty())
        }

    @Test
    fun `cancelar no borra nada`() =
        runTest {
            library.emit(library(item(1)))
            val vm = viewModel()
            vm.requestDelete(setOf(DownloadKey("s1", 1)))

            vm.cancelDelete()

            assertNull(vm.confirm.value)
            coVerify(exactly = 0) { delete(any()) }
        }

    @Test
    fun `eliminar todas avisa si detiene la reproduccion`() =
        runTest {
            coEvery { delete.stopsPlayback(any()) } returns true
            library.emit(library(item(1), item(2)))
            val vm = viewModel()

            vm.requestDeleteAll()

            assertEquals(2, vm.confirm.value?.count)
            assertEquals(true, vm.confirm.value?.stopsPlayback)
        }

    @Test
    fun `eliminar una usa el mensaje en singular`() =
        runTest {
            library.emit(library(item(1)))
            val vm = viewModel()
            vm.requestDelete(setOf(DownloadKey("s1", 1)))

            vm.confirmDelete()

            assertEquals("Descarga eliminada.", vm.message.value)
        }

    @Test
    fun `la seleccion se limpia cuando desaparece un elemento`() =
        runTest {
            library.emit(library(item(1), item(2)))
            val vm = viewModel()
            vm.toggleSelection(DownloadKey("s1", 1))

            library.emit(library(item(2)))

            assertTrue(vm.content().selection.isEmpty())
        }

    @Test
    fun `reintentar informa del inicio o del error`() =
        runTest {
            library.emit(library(item(1, DownloadStatus.FAILED)))
            val vm = viewModel()
            coEvery { repo.download(any()) } returns ApiResult.Ok(5L)

            vm.retry(item(1, DownloadStatus.FAILED))

            assertEquals("Descarga iniciada.", vm.message.value)

            coEvery { repo.download(any()) } returns ApiResult.Err(DomainError.Unavailable("Sin conexión a internet."))
            vm.retry(item(1, DownloadStatus.FAILED))

            assertEquals("Sin conexión a internet.", vm.message.value)
        }

    @Test
    fun `avisa cuando una descarga en curso falla`() =
        runTest {
            library.emit(library(item(1, DownloadStatus.RUNNING)))
            val vm = viewModel()

            library.emit(library(item(1, DownloadStatus.FAILED)))

            assertEquals("No se pudo completar la descarga. Puedes reintentarla.", vm.message.value)
        }
}

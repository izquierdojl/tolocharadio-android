package com.izquierdojl.tolocharadio.feature.settings

import app.cash.turbine.test
import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.remote.dto.SharedLinkDto
import com.izquierdojl.tolocharadio.data.repo.SharesRepo
import com.izquierdojl.tolocharadio.feature.podcasts.share.ShareErrorLogger
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** «Enlaces compartidos»: lista y retirada (T037, spec 0076). */
class SharedLinksViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val repo: SharesRepo = mockk()
    private val logger: ShareErrorLogger = mockk(relaxed = true)
    private val link = SharedLinkDto(3, "podcast", 7, "Programa", null, null, 1000, 2000)
    private val offline = DomainError.Unavailable("Sin conexión a internet.")

    private fun vm(first: ApiResult<List<SharedLinkDto>> = ApiResult.Ok(listOf(link))): SharedLinksViewModel {
        coEvery { repo.list() } returns first
        return SharedLinksViewModel(repo, logger)
    }

    @Test
    fun `carga los enlaces en el orden recibido`() =
        runTest {
            assertEquals(SharedLinksState.Content(listOf(link)), vm().ui.value.state)
        }

    @Test
    fun `sin enlaces queda vacio`() =
        runTest {
            assertEquals(SharedLinksState.Empty, vm(ApiResult.Ok(emptyList())).ui.value.state)
        }

    @Test
    fun `error de red se registra y permite reintentar`() =
        runTest {
            val v = vm(ApiResult.Err(offline))

            assertFalse((v.ui.value.state as SharedLinksState.Error).isAuth)
            verify { logger.log("list", offline) }

            coEvery { repo.list() } returns ApiResult.Ok(listOf(link))
            v.load()

            assertEquals(SharedLinksState.Content(listOf(link)), v.ui.value.state)
        }

    @Test
    fun `error de credenciales queda marcado`() =
        runTest {
            val v = vm(ApiResult.Err(DomainError.Unauthorized("UNAUTHORIZED")))

            assertTrue((v.ui.value.state as SharedLinksState.Error).isAuth)
        }

    @Test
    fun `un 422 usa el texto generico`() =
        runTest {
            val v = vm(ApiResult.Err(DomainError.Validation(emptyList())))

            val state = v.ui.value.state as SharedLinksState.Error
            assertEquals("No se pudo completar la petición. Inténtalo de nuevo.", state.message)
        }

    @Test
    fun `cancelar la confirmacion no retira`() =
        runTest {
            val v = vm()

            v.askRevoke(link)
            assertEquals(link, v.ui.value.pendingRevoke)
            v.cancelRevoke()

            assertNull(v.ui.value.pendingRevoke)
            coVerify(exactly = 0) { repo.revoke(any()) }
        }

    @Test
    fun `confirmar retira y recarga`() =
        runTest {
            val v = vm()
            coEvery { repo.revoke(3) } returns ApiResult.Ok(Unit)
            coEvery { repo.list() } returns ApiResult.Ok(emptyList())

            v.askRevoke(link)
            v.confirmRevoke()

            assertEquals(SharedLinksState.Empty, v.ui.value.state)
            assertNull(v.ui.value.pendingRevoke)
            coVerify(exactly = 1) { repo.revoke(3) }
        }

    @Test
    fun `enlace inexistente muestra el mensaje y recarga`() =
        runTest {
            val v = vm()
            val gone = DomainError.Rejected("SHARE_NOT_FOUND", "Ya no existe")
            coEvery { repo.revoke(3) } returns ApiResult.Err(gone)
            coEvery { repo.list() } returns ApiResult.Ok(emptyList())

            v.messages.test {
                v.askRevoke(link)
                v.confirmRevoke()

                assertEquals("Ya no existe", awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(SharedLinksState.Empty, v.ui.value.state)
            verify { logger.log("revoke", gone) }
        }

    @Test
    fun `fallo de red al retirar conserva la lista`() =
        runTest {
            val v = vm()
            coEvery { repo.revoke(3) } returns ApiResult.Err(offline)

            v.messages.test {
                v.askRevoke(link)
                v.confirmRevoke()

                assertEquals("Sin conexión a internet.", awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(SharedLinksState.Content(listOf(link)), v.ui.value.state)
        }
}

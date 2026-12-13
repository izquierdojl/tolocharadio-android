package com.izquierdojl.tolocharadio.feature.updates

import com.izquierdojl.tolocharadio.core.util.AppBuildInfo
import com.izquierdojl.tolocharadio.data.local.InstancePrefs
import com.izquierdojl.tolocharadio.data.updates.GithubReleasesSource
import com.izquierdojl.tolocharadio.data.updates.ProgresoDescarga
import com.izquierdojl.tolocharadio.data.updates.UpdateDownloader
import com.izquierdojl.tolocharadio.data.updates.UpdateInstaller
import com.izquierdojl.tolocharadio.domain.updates.UpdateCheckDecider
import com.izquierdojl.tolocharadio.domain.updates.VersionRelease
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Controlador de actualizaciones (spec 0066, US1: FR-001/FR-005/FR-006/FR-007/FR-011). */
class AppUpdateControllerTest {
    @get:Rule
    val tmp: TemporaryFolder = TemporaryFolder()

    private class FakeSource(var release: VersionRelease?) : GithubReleasesSource {
        var calls: Int = 0

        override suspend fun ultimaReleaseEstable(): VersionRelease? {
            calls++
            return release
        }
    }

    private class FakeDownloader(var flujo: Flow<ProgresoDescarga>) : UpdateDownloader {
        var calls: Int = 0

        override fun descargar(url: String): Flow<ProgresoDescarga> {
            calls++
            return flujo
        }
    }

    private class FakeInstaller(var canInstall: Boolean = true) : UpdateInstaller {
        var pedirPermisoCalls: Int = 0
        val abiertos = mutableListOf<File>()

        override fun puedeInstalar(): Boolean = canInstall

        override fun pedirPermiso() {
            pedirPermisoCalls++
        }

        override fun abrirInstalador(apk: File) {
            abiertos += apk
        }
    }

    private val release =
        VersionRelease(
            tag = "v1.31.0",
            version = "1.31.0",
            apkUrl = "https://example.com/tolocharadio.apk",
            sizeBytes = 24_000_000L,
            digestSha256 = "abc123",
        )

    private fun buildInfo(
        versionName: String = "1.30.0",
        isDebug: Boolean = false,
    ) = AppBuildInfo(
        appName = "Tolocha Radio",
        versionName = versionName,
        versionCode = 42,
        applicationId = "com.izquierdojl.tolocharadio",
        buildType = "Publicación",
        repositoryUrl = "https://github.com/izquierdojl/tolocharadio-android",
        developer = "izquierdojl",
        license = "MIT",
        isDebug = isDebug,
    )

    private fun prefs(
        auto: MutableStateFlow<Boolean> = MutableStateFlow(true),
        lastCheck: MutableStateFlow<Long> = MutableStateFlow(0L),
        dismissed: MutableStateFlow<String?> = MutableStateFlow(null),
    ): InstancePrefs {
        val prefs: InstancePrefs = mockk(relaxed = true)
        every { prefs.autoCheckUpdates } returns auto
        every { prefs.lastUpdateCheckMs } returns lastCheck
        every { prefs.dismissedUpdateVersion } returns dismissed
        return prefs
    }

    private fun controller(
        scope: CoroutineScope,
        source: FakeSource = FakeSource(release),
        downloader: FakeDownloader = FakeDownloader(flowOf()),
        installer: FakeInstaller = FakeInstaller(),
        prefs: InstancePrefs = prefs(),
        info: AppBuildInfo = buildInfo(),
    ) = AppUpdateController(source, downloader, installer, prefs, info, scope) { AHORA }

    // Scope independiente con el mismo scheduler: drena sus tareas con su
    // propio advanceUntilIdle (backgroundScope del TestScope no avanza asi)
    // y su colecta infinita de dismissedTag no bloquea el fin de runTest.
    private var ultimoScope: TestScope? = null

    private fun TestScope.controllerCon(
        source: FakeSource,
        downloader: FakeDownloader = FakeDownloader(flowOf()),
        installer: FakeInstaller = FakeInstaller(),
        prefs: InstancePrefs = prefs(),
        info: AppBuildInfo = buildInfo(),
    ): AppUpdateController {
        val scope = TestScope(testScheduler)
        ultimoScope = scope
        return controller(scope, source, downloader, installer, prefs, info)
    }

    private fun avanzar() {
        ultimoScope?.advanceUntilIdle()
    }

    @Test
    fun `comprobacion automatica sin respuesta es silenciosa y no sella la fecha`() =
        runTest {
            val source = FakeSource(null)
            val prefs = prefs()
            val controller = controllerCon(source, prefs = prefs)

            controller.checkAutomatic()

            assertEquals(UpdateUiState.Idle, controller.state.value)
            coVerify(exactly = 0) { prefs.setLastUpdateCheckMs(any()) }
        }

    @Test
    fun `comprobacion automatica con version nueva avisa y sella la fecha`() =
        runTest {
            val prefs = prefs()
            val controller = controllerCon(FakeSource(release), prefs = prefs)

            controller.checkAutomatic()

            val estado = controller.state.value
            assertTrue(estado is UpdateUiState.Available)
            assertEquals(release, (estado as UpdateUiState.Available).release)
            coVerify(exactly = 1) { prefs.setLastUpdateCheckMs(AHORA) }
        }

    @Test
    fun `el disparador de aplicacion publica el aviso`() =
        runTest {
            val controller = controllerCon(FakeSource(release))

            controller.lanzarComprobacionAutomatica()
            avanzar()

            assertTrue(controller.state.value is UpdateUiState.Available)
        }

    @Test
    fun `cancelar tras publicar el aviso no deja la fecha sellada sin banner`() =
        runTest {
            val prefs = prefs()
            coEvery { prefs.setLastUpdateCheckMs(any()) } coAnswers { awaitCancellation() }
            val controller = controllerCon(FakeSource(release), prefs = prefs)

            val job = launch { controller.checkAutomatic() }
            advanceUntilIdle()

            assertTrue(controller.state.value is UpdateUiState.Available)
            job.cancel()
            advanceUntilIdle()
        }

    @Test
    fun `la comprobacion automatica no interrumpe una descarga en curso`() =
        runTest {
            val flujo =
                flow<ProgresoDescarga> {
                    emit(ProgresoDescarga.Bytes(1L, 10L))
                    awaitCancellation()
                }
            val controller = controllerCon(FakeSource(release), FakeDownloader(flujo))
            controller.checkAutomatic()
            controller.actualizar()
            avanzar()
            assertTrue(controller.state.value is UpdateUiState.Downloading)

            controller.checkAutomatic()

            assertTrue(controller.state.value is UpdateUiState.Downloading)
            controller.cancelarDescarga()
        }

    @Test
    fun `throttle y preferencia desactivada evitan la consulta`() =
        runTest {
            val haceUnaHora = MutableStateFlow(AHORA - 3_600_000L)
            val source1 = FakeSource(release)
            controllerCon(source1, prefs = prefs(lastCheck = haceUnaHora)).checkAutomatic()
            assertEquals(0, source1.calls)

            val source2 = FakeSource(release)
            val apagado = prefs(auto = MutableStateFlow(false))
            controllerCon(source2, prefs = apagado).checkAutomatic()
            assertEquals(0, source2.calls)
        }

    @Test
    fun `actualizar con huella coincidente abre el instalador y borra el estado de descarga`() =
        runTest {
            val apk = tmp.newFile("update.apk")
            val downloader =
                FakeDownloader(
                    flowOf(
                        ProgresoDescarga.Bytes(3L, 10L),
                        ProgresoDescarga.Terminado(apk, "ABC123"),
                    ),
                )
            val installer = FakeInstaller()
            val controller = controllerCon(FakeSource(release), downloader, installer)
            controller.checkAutomatic()

            controller.actualizar()
            avanzar()

            assertEquals(listOf(apk), installer.abiertos)
            assertTrue(controller.state.value is UpdateUiState.Available)
        }

    @Test
    fun `huella distinta o ausente borra el archivo y nunca abre el instalador`() =
        runTest {
            val apk = tmp.newFile("update.apk")
            val downloader =
                FakeDownloader(flowOf(ProgresoDescarga.Terminado(apk, "otra-huella")))
            val installer = FakeInstaller()
            val controller = controllerCon(FakeSource(release), downloader, installer)
            controller.checkAutomatic()

            controller.actualizar()
            avanzar()

            assertFalse(apk.exists())
            assertTrue(installer.abiertos.isEmpty())
            val error = controller.state.value as UpdateUiState.Error
            assertTrue(error.desdeDescarga)
        }

    @Test
    fun `sin permiso deriva a ajustes sin descargar y sin reanudar al volver`() =
        runTest {
            val downloader = FakeDownloader(flowOf())
            val installer = FakeInstaller(canInstall = false)
            val controller = controllerCon(FakeSource(release), downloader, installer)
            controller.checkAutomatic()

            controller.actualizar()
            avanzar()

            assertEquals(1, installer.pedirPermisoCalls)
            assertEquals(0, downloader.calls)
            assertTrue(controller.state.value is UpdateUiState.Available)
        }

    @Test
    fun `cancelar la descarga vuelve al aviso sin abrir el instalador`() =
        runTest {
            val flujo =
                flow<ProgresoDescarga> {
                    emit(ProgresoDescarga.Bytes(1L, 10L))
                    awaitCancellation()
                }
            val downloader = FakeDownloader(flujo)
            val installer = FakeInstaller()
            val controller = controllerCon(FakeSource(release), downloader, installer)
            controller.checkAutomatic()

            controller.actualizar()
            avanzar()
            assertTrue(controller.state.value is UpdateUiState.Downloading)

            controller.cancelarDescarga()
            avanzar()

            assertTrue(controller.state.value is UpdateUiState.Available)
            assertTrue(installer.abiertos.isEmpty())
        }

    @Test
    fun `build de depuracion nunca comprueba ni ofrece`() =
        runTest {
            val source = FakeSource(release)
            val controller = controllerCon(source, info = buildInfo(isDebug = true))

            controller.checkAutomatic()
            avanzar()

            assertEquals(0, source.calls)
            assertEquals(UpdateUiState.Idle, controller.state.value)
        }

    @Test
    fun `comprobacion manual encuentra version aunque el throttle este vigente`() =
        runTest {
            val vigente = prefs(lastCheck = MutableStateFlow(AHORA))
            val controller = controllerCon(FakeSource(release), prefs = vigente)

            controller.checkManual()

            val estado = controller.state.value as UpdateUiState.Available
            assertEquals(release, estado.release)
            assertTrue(estado.desdeManual)
            // bug 0069: la comprobación manual no consume el plazo automático.
            coVerify(exactly = 0) { vigente.setLastUpdateCheckMs(any()) }
        }

    @Test
    fun `la comprobacion manual no consume el plazo automatico`() =
        runTest {
            val prefs = prefs(lastCheck = MutableStateFlow(0L))
            val source = FakeSource(release)
            val controller = controllerCon(source, prefs = prefs)

            controller.checkManual()
            controller.checkAutomatic()

            assertEquals(2, source.calls)
            coVerify(exactly = 1) { prefs.setLastUpdateCheckMs(AHORA) }
        }

    @Test
    fun `comprobacion manual sin red conserva el aviso ya conocido`() =
        runTest {
            val source = FakeSource(release)
            val controller = controllerCon(source)
            controller.checkAutomatic()
            assertTrue(controller.state.value is UpdateUiState.Available)

            source.release = null
            controller.checkManual()

            assertTrue(controller.state.value is UpdateUiState.Available)
            assertNotNull(controller.manualError.value)
        }

    @Test
    fun `comprobacion manual funciona con la preferencia desactivada`() =
        runTest {
            val apagado = prefs(auto = MutableStateFlow(false))
            val controller = controllerCon(FakeSource(release), prefs = apagado)

            controller.checkManual()

            assertTrue(controller.state.value is UpdateUiState.Available)
        }

    @Test
    fun `comprobacion manual estando al dia muestra UpToDate`() =
        runTest {
            val alDia = release.copy(tag = "v1.30.0", version = "1.30.0")
            val controller = controllerCon(FakeSource(alDia))

            controller.checkManual()

            assertEquals(UpdateUiState.UpToDate, controller.state.value)
        }

    @Test
    fun `comprobacion manual sin respuesta muestra error visible y no sella la fecha`() =
        runTest {
            val prefs = prefs()
            val controller = controllerCon(FakeSource(null), prefs = prefs)

            controller.checkManual()

            val error = controller.state.value as UpdateUiState.Error
            assertFalse(error.desdeDescarga)
            assertNotNull(controller.manualError.value)
            coVerify(exactly = 0) { prefs.setLastUpdateCheckMs(any()) }
        }

    @Test
    fun `comprobacion manual correcta limpia el error anterior`() =
        runTest {
            val source = FakeSource(null)
            val controller = controllerCon(source)
            controller.checkManual()
            assertNotNull(controller.manualError.value)

            source.release = release
            controller.checkManual()

            assertNull(controller.manualError.value)
        }

    @Test
    fun `comprobacion manual muestra la version descartada en Acerca de`() =
        runTest {
            val descartada = prefs(dismissed = MutableStateFlow("v1.31.0"))
            val controller = controllerCon(FakeSource(release), prefs = descartada)

            controller.checkManual()

            val estado = controller.state.value as UpdateUiState.Available
            assertTrue(estado.desdeManual)
        }

    @Test
    fun `descartar ahora oculta el aviso solo en la sesion sin persistir`() =
        runTest {
            val prefs = prefs()
            val controller = controllerCon(FakeSource(release), prefs = prefs)
            controller.checkAutomatic()

            controller.descartarAhora()

            assertEquals(UpdateUiState.Idle, controller.state.value)
            coVerify(exactly = 0) { prefs.setDismissedUpdateVersion(any()) }
        }

    @Test
    fun `no avisar de esta version persiste la etiqueta y no reanuncia esa version`() =
        runTest {
            val prefs = prefs()
            val controller = controllerCon(FakeSource(release), prefs = prefs)
            controller.checkAutomatic()

            controller.descartarVersion()
            avanzar()

            coVerify(exactly = 1) { prefs.setDismissedUpdateVersion("v1.31.0") }
            assertEquals(UpdateUiState.Idle, controller.state.value)
            assertEquals("v1.31.0", controller.dismissedTag.value)

            // Un arranque posterior con la misma release ya descartada no avisa.
            val descartado = prefs(dismissed = MutableStateFlow("v1.31.0"))
            val controller2 = controllerCon(FakeSource(release), prefs = descartado)
            controller2.checkAutomatic()
            assertEquals(UpdateUiState.Idle, controller2.state.value)
        }

    @Test
    fun `cambiar la preferencia persiste el interruptor`() =
        runTest {
            val prefs = prefs()
            val controller = controllerCon(FakeSource(release), prefs = prefs)

            controller.setAutoCheckUpdates(false)
            avanzar()

            coVerify(exactly = 1) { prefs.setAutoCheckUpdates(false) }
        }

    @Suppress("unused")
    private companion object {
        const val AHORA: Long = 10 * UpdateCheckDecider.INTERVALO_MS
    }
    // El campo AHORA se referencia desde los helpers de instancia: se
    // materializa como constante de clase para el reloj fijo de los tests.
}

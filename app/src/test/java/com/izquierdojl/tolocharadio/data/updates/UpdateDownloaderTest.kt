package com.izquierdojl.tolocharadio.data.updates

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest

/** Descarga con progreso, cancelación y SHA-256 (spec 0066, FR-005/FR-006). */
class UpdateDownloaderTest {
    @get:Rule
    val tmp: TemporaryFolder = TemporaryFolder()

    private fun sha256(bytes: ByteArray): String =
        MessageDigest
            .getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }

    private fun fakeCall(
        code: Int,
        body: ByteArray?,
    ): Call {
        val call: Call = mockk(relaxed = true)
        val response =
            Response
                .Builder()
                .request(Request.Builder().url("https://example.com/update.apk").build())
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(if (code in 200..299) "OK" else "Error")
                .body(body?.toResponseBody()).build()
        every { call.execute() } returns response
        return call
    }

    private fun downloader(
        call: Call,
        dir: File,
        dispatcher: CoroutineDispatcher = Dispatchers.Unconfined,
    ): UpdateDownloaderImpl {
        val client: OkHttpClient =
            mockk {
                every { newCall(any()) } returns call
            }
        return UpdateDownloaderImpl(client, dispatcher, dir)
    }

    @Test
    fun `descarga completa emite progreso y termina con la huella correcta`() =
        runTest {
            val contenido = "apk-de-prueba".repeat(300).toByteArray()
            val dir = tmp.newFolder()
            val eventos = downloader(fakeCall(200, contenido), dir).descargar("https://example.com/update.apk").toList()

            val ultimo =
                requireNotNull(eventos.last() as? ProgresoDescarga.Terminado) { "eventos=$eventos" }
            assertEquals(sha256(contenido), ultimo.sha256Hex)
            assertEquals(contenido.toList(), ultimo.file.readBytes().toList())
            val bytes = eventos.filterIsInstance<ProgresoDescarga.Bytes>()
            assertTrue(bytes.isNotEmpty())
            assertEquals(contenido.size.toLong(), bytes.last().bytes)
            assertEquals(contenido.size.toLong(), bytes.last().total)
        }

    @Test
    fun `respuesta HTTP de error no deja archivo y emite Fallo`() =
        runTest {
            val dir = tmp.newFolder()
            val eventos =
                downloader(fakeCall(500, "error".toByteArray()), dir)
                    .descargar("https://example.com/update.apk")
                    .toList()

            assertTrue(eventos.single() is ProgresoDescarga.Fallo)
            assertFalse(File(dir, "update.apk").exists())
        }

    @Test
    fun `cancelar a mitad borra el parcial y cancela la llamada`() =
        runTest {
            // Contenido mayor que el buffer del canal de flowOn: el productor
            // queda suspendido a mitad y take(1) lo cancela de verdad (con
            // Unconfined terminaria antes de la cancelación: seria una carrera).
            val contenido = "apk".repeat(200_000).toByteArray()
            val dir = tmp.newFolder()
            val call = fakeCall(200, contenido)
            val descargador = downloader(call, dir, StandardTestDispatcher(testScheduler))

            descargador.descargar("https://example.com/update.apk").first()

            assertFalse(File(dir, "update.apk").exists())
            verify { call.cancel() }
        }
}

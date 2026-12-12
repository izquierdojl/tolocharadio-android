package com.izquierdojl.tolocharadio.data.updates

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject

/**
 * Evento del progreso de descarga del APK de actualización (spec 0066).
 * El campo `total` usa `-1` cuando el servidor no declara el tamaño.
 */
sealed interface ProgresoDescarga {
    /** Bytes acumulados y total esperado (`-1` si se desconoce). */
    data class Bytes(
        val bytes: Long,
        val total: Long,
    ) : ProgresoDescarga

    /** Descarga completa: fichero en caché y su SHA-256 hex calculado. */
    data class Terminado(
        val file: File,
        val sha256Hex: String,
    ) : ProgresoDescarga

    /** Fallo de red/HTTP: el parcial ya se ha borrado. `causa` es solo diagnóstico. */
    data class Fallo(
        val causa: String,
    ) : ProgresoDescarga
}

/**
 * Descarga del APK de actualización dentro de la app (spec 0066, FR-005).
 *
 * Escribe en la caché de la app (`actualizacion/update.apk`), calcula el
 * SHA-256 sobre el mismo stream que escribe (sin releer el fichero) y borra
 * el parcial si se cancela o falla. No lleva autenticación: la URL es la
 * pública del asset de la release y no debe viajar credencial alguna.
 */
interface UpdateDownloader {
    fun descargar(url: String): Flow<ProgresoDescarga>
}

/**
 * Implementación con OkHttp en streaming (research D1). El [Flow] se
 * colecta en [dispatcher]; cancelar la colecta cancela la llamada OkHttp
 * (`Call.cancel()`) y borra el parcial antes de propagar la cancelación.
 */
class UpdateDownloaderImpl
    internal constructor(
        private val client: OkHttpClient,
        private val dispatcher: CoroutineDispatcher,
        private val directorio: File,
    ) : UpdateDownloader {
        @Inject
        constructor(
            @ApplicationContext context: Context,
        ) : this(OkHttpClient(), Dispatchers.IO, File(context.cacheDir, "actualizacion"))

        override fun descargar(url: String): Flow<ProgresoDescarga> =
            flow {
                val destino = File(directorio, "update.apk")
                val call =
                    client.newCall(
                        Request
                            .Builder()
                            .url(url)
                            .header("User-Agent", "TolochaRadio")
                            .build(),
                    )
                // Al cancelarse la colecta, cancelar la llamada para desbloquear la lectura.
                currentCoroutineContext()[Job]?.invokeOnCompletion { call.cancel() }
                var completado = false
                try {
                    val resultado = ejecutar(call, destino)
                    completado = resultado is ProgresoDescarga.Terminado
                    emit(resultado)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: IOException) {
                    emit(ProgresoDescarga.Fallo(error.javaClass.simpleName))
                } catch (error: IllegalArgumentException) {
                    emit(ProgresoDescarga.Fallo(error.javaClass.simpleName))
                } finally {
                    // Sin descarga completada no debe quedar parcial (FR-005),
                    // también si la cancelación llega por un operador intermedio.
                    if (!completado) destino.delete()
                }
            }.flowOn(dispatcher)

        /**
         * Ejecuta la llamada y copia el cuerpo emitiendo progreso; devuelve
         * el evento final **sin emitirlo**, para emitirlo tras cerrar la
         * respuesta (un fallo al cerrar nunca debe seguir a un Terminado).
         */
        private suspend fun FlowCollector<ProgresoDescarga>.ejecutar(
            call: Call,
            destino: File,
        ): ProgresoDescarga {
            val response = call.execute()
            var resultado: ProgresoDescarga? = null
            response.use { resp ->
                if (!resp.isSuccessful) {
                    resultado = ProgresoDescarga.Fallo("HTTP ${resp.code}")
                    return@use
                }
                val body = resp.body
                if (body == null) {
                    resultado = ProgresoDescarga.Fallo("sin cuerpo")
                    return@use
                }
                val resumen = MessageDigest.getInstance("SHA-256")
                copiarConProgreso(body, resumen, destino)
                resultado = ProgresoDescarga.Terminado(destino, resumen.digest().aHex())
            }
            return resultado ?: ProgresoDescarga.Fallo("sin respuesta")
        }

        /**
         * Copia el cuerpo a [destino] alimentando [resumen] en el mismo
         * stream y emitiendo el progreso. Crea el directorio si falta.
         */
        @Suppress("NestedBlockDepth") // streaming use/use/while idiomático: cerrados en orden inverso
        private suspend fun FlowCollector<ProgresoDescarga>.copiarConProgreso(
            body: ResponseBody,
            resumen: MessageDigest,
            destino: File,
        ) {
            directorio.mkdirs()
            val total = body.contentLength()
            var escritos = 0L
            destino.outputStream().use { salida ->
                body.source().use { entrada ->
                    val buffer = ByteArray(TAMANO_BUFFER)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val leidos = entrada.read(buffer)
                        if (leidos < 0) break
                        salida.write(buffer, 0, leidos)
                        resumen.update(buffer, 0, leidos)
                        escritos += leidos
                        emit(ProgresoDescarga.Bytes(escritos, total))
                    }
                }
            }
            currentCoroutineContext().ensureActive()
        }

        private companion object {
            const val TAMANO_BUFFER: Int = 8192
        }
    }

/** Hex en minúsculas del resumen, sin separadores. */
private fun ByteArray.aHex(): String = joinToString("") { "%02x".format(it) }

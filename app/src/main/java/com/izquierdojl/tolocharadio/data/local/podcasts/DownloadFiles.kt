package com.izquierdojl.tolocharadio.data.local.podcasts

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.util.Log
import com.izquierdojl.tolocharadio.data.repo.DownloadKey
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "DownloadFiles"

/**
 * Archivos de episodios a salvo (spec 0064, research D10).
 *
 * El sistema borra a los 7 días lo que sigue registrado en su gestor de
 * descargas, así que cada archivo completado se traslada a `Podcasts/kept`.
 * Un archivo en esa carpeta siempre está completo.
 *
 * Las operaciones son de disco: llamar fuera del hilo principal. No lanzan.
 */
@Singleton
class DownloadFiles
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        /** `file://` del archivo a salvo, o null si no lo hay. */
        fun keptUri(key: DownloadKey): String? = existing(key)?.let(::uriOf)

        /** Bytes del archivo a salvo, o null si no lo hay. */
        fun size(key: DownloadKey): Long? = existing(key)?.length()

        /**
         * Traslada un archivo completado: lo renombra si está en el directorio
         * de la app y, si no (descargas anteriores), lo copia.
         *
         * @param sourcePath ruta que declara el gestor, si la hay.
         * @param contentUri URI del gestor para poder copiarlo.
         * @return `file://` del archivo a salvo, o null si no se pudo.
         */
        fun keep(
            key: DownloadKey,
            sourcePath: String?,
            contentUri: String,
        ): String? {
            val target = target(key) ?: return null
            target.parentFile?.mkdirs()
            val root = root() ?: return null
            val source = sourcePath?.let(::File)?.takeIf { it.isFile && it.startsWith(root) }
            if (source != null && source.renameTo(target)) return uriOf(target)
            return copy(contentUri, target)
        }

        /** Borra el archivo a salvo, si existe. */
        fun delete(key: DownloadKey) {
            target(key)?.delete()
        }

        private fun copy(
            contentUri: String,
            target: File,
        ): String? {
            val partial = File("${target.path}.part")
            return try {
                context.contentResolver.openInputStream(Uri.parse(contentUri))?.use { input ->
                    partial.outputStream().use { input.copyTo(it) }
                }
                if (partial.length() > 0L && partial.renameTo(target)) uriOf(target) else null
            } catch (e: IOException) {
                logCopyError(e)
            } catch (e: SecurityException) {
                logCopyError(e)
            } finally {
                partial.delete()
            }
        }

        private fun logCopyError(error: Exception): String? {
            Log.w(TAG, "op=keep error=${error.javaClass.simpleName}")
            return null
        }

        private fun root(): File? = context.getExternalFilesDir(Environment.DIRECTORY_PODCASTS)

        private fun target(key: DownloadKey): File? {
            val kept = root()?.let { File(it, "kept") } ?: return null
            return File(kept, "${key.serverId}-${key.episodeId}")
        }

        private fun existing(key: DownloadKey): File? = target(key)?.takeIf { it.isFile && it.length() > 0L }

        private fun uriOf(file: File): String = "file://${file.absolutePath}"
    }

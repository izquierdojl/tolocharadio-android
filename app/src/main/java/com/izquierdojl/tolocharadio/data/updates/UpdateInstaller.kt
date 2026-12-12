package com.izquierdojl.tolocharadio.data.updates

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

/**
 * Instalación de la actualización con el instalador del sistema (spec 0066,
 * FR-007). La confirmación final es siempre del sistema Android; nunca se
 * instala de forma silenciosa o desatendida.
 */
interface UpdateInstaller {
    /** `true` si Android permite a esta app pedir la instalación de APKs. */
    fun puedeInstalar(): Boolean

    /** Abre los ajustes de Android para conceder «Permitir instalar» una vez. */
    fun pedirPermiso()

    /** Abre el instalador del sistema sobre el APK ya verificado. */
    fun abrirInstalador(apk: File)
}

/**
 * Implementación con intents estándar y `FileProvider` sobre la caché
 * (research D4). Usa el contexto de aplicación porque el `Context` de
 * Activity no puede llegar al ViewModel (constitución I); las acciones
 * nacen de un toque del usuario en primer plano.
 */
class UpdateInstallerImpl
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) : UpdateInstaller {
        override fun puedeInstalar(): Boolean = context.packageManager.canRequestPackageInstalls()

        override fun pedirPermiso() {
            val intent =
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            ejecutar(intent, "op=pedirPermiso")
        }

        override fun abrirInstalador(apk: File) {
            val uri =
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    apk,
                )
            val intent =
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            ejecutar(intent, "op=abrirInstalador")
        }

        /** Lanza el intent sin tumbar la app si no hay pantalla que lo resuelva. */
        private fun ejecutar(
            intent: Intent,
            operacion: String,
        ) {
            try {
                context.startActivity(intent)
            } catch (error: ActivityNotFoundException) {
                Log.w(TAG, "$operacion error=${error.javaClass.simpleName}")
            } catch (error: SecurityException) {
                Log.w(TAG, "$operacion error=${error.javaClass.simpleName}")
            }
        }

        private companion object {
            const val TAG: String = "Actualizaciones"
        }
    }

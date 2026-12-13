package com.izquierdojl.tolocharadio.feature.updates

import android.util.Log
import com.izquierdojl.tolocharadio.core.util.AppBuildInfo
import com.izquierdojl.tolocharadio.data.local.InstancePrefs
import com.izquierdojl.tolocharadio.data.updates.GithubReleasesSource
import com.izquierdojl.tolocharadio.data.updates.ProgresoDescarga
import com.izquierdojl.tolocharadio.data.updates.UpdateDownloader
import com.izquierdojl.tolocharadio.data.updates.UpdateInstaller
import com.izquierdojl.tolocharadio.di.ApplicationScope
import com.izquierdojl.tolocharadio.domain.updates.UpdateCheckDecider
import com.izquierdojl.tolocharadio.domain.updates.VersionComparison
import com.izquierdojl.tolocharadio.domain.updates.VersionRelease
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Estado observable de la actualización (spec 0066, data-model.md).
 *
 * La comprobación automática nunca produce estados visibles de error ni de
 * «al día»: ante cualquier fallo vuelve a [Idle] en silencio (FR-001).
 */
sealed interface UpdateUiState {
    /** Sin comprobar en esta sesión o todo en orden. */
    data object Idle : UpdateUiState

    /** Comprobación manual en curso (solo «Acerca de»). */
    data object CheckingManual : UpdateUiState

    /** Comprobación manual sin versión más nueva. */
    data object UpToDate : UpdateUiState

    /** Hay una versión más nueva; [desdeManual] si procede de «Comprobar ahora». */
    data class Available(
        val release: VersionRelease,
        val desdeManual: Boolean = false,
    ) : UpdateUiState

    /** Descarga en curso; `total = -1` si el servidor no declara el tamaño. */
    data class Downloading(
        val bytes: Long,
        val total: Long,
    ) : UpdateUiState

    /** Descarga terminada; se está comparando la huella. */
    data object Verifying : UpdateUiState

    /** Descarga verificada; se abre el instalador del sistema. */
    data class ReadyToInstall(
        val release: VersionRelease,
        val file: File,
    ) : UpdateUiState

    /** Error visible en español; [desdeDescarga] si nace del flujo de descarga. */
    data class Error(
        val mensaje: String,
        val desdeDescarga: Boolean = false,
    ) : UpdateUiState
}

/**
 * Dueño único del estado de actualización (spec 0066, research D5).
 *
 * Singleton a ámbito de aplicación, inyectado en el shell (banner), en
 * `SettingsViewModel` (Ajustes y «Acerca de») y disparado desde
 * `MainActivity` al arrancar o volver a primer plano (bug 0069). Patrón de la
 * casa: `PlaybackProfileController`.
 *
 * Las operaciones suspenden en el dispatcher del llamante salvo
 * [lanzarComprobacionAutomatica] y [actualizar], que usan el [scope] de
 * aplicación para sobrevivir a cambios de configuración mientras el diálogo
 * siga visible.
 * Ningún método lanza excepciones hacia la UI (los fallos se mapean a
 * estado o a silencio según FR-001/FR-002).
 */
@Singleton
@Suppress("LongParameterList", "TooManyFunctions")
class AppUpdateController
    internal constructor(
        private val source: GithubReleasesSource,
        private val downloader: UpdateDownloader,
        private val installer: UpdateInstaller,
        private val prefs: InstancePrefs,
        private val buildInfo: AppBuildInfo,
        private val scope: CoroutineScope,
        private val ahoraMs: () -> Long,
    ) {
        @Inject
        constructor(
            source: GithubReleasesSource,
            downloader: UpdateDownloader,
            installer: UpdateInstaller,
            prefs: InstancePrefs,
            buildInfo: AppBuildInfo,
            @ApplicationScope scope: CoroutineScope,
        ) : this(source, downloader, installer, prefs, buildInfo, scope, System::currentTimeMillis)

        private val _state = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)

        /** Estado único de la feature para shell y Ajustes. */
        val state: StateFlow<UpdateUiState> = _state.asStateFlow()

        private val _dismissedTag = MutableStateFlow<String?>(null)

        /** Última etiqueta descartada con «No avisar de esta versión». */
        val dismissedTag: StateFlow<String?> = _dismissedTag.asStateFlow()

        private val _manualError = MutableStateFlow<String?>(null)

        /**
         * Error de la última comprobación manual (bug 0069), visible solo en
         * «Acerca de»: un fallo manual no debe borrar el banner de una release
         * ya conocida.
         */
        val manualError: StateFlow<String?> = _manualError.asStateFlow()

        // La comprobación automática corre en el scope de aplicación (Default)
        // y los consumidores viven en el hilo principal: visibilidad explícita.
        @Volatile private var ultimaRelease: VersionRelease? = null

        @Volatile private var descargaJob: Job? = null

        init {
            scope.launch {
                prefs.dismissedUpdateVersion.collect { _dismissedTag.value = it }
            }
        }

        /**
         * Comprobación automática al arrancar o volver a primer plano
         * (FR-001 revisado por el bug 0069): solo si la preferencia está
         * activa y vence el throttle; silenciosa ante cualquier fallo y sin
         * sellar la fecha si no hubo respuesta.
         *
         * El aviso se publica **antes** de sellar el plazo: si la app muere
         * entre ambas operaciones, el siguiente arranque vuelve a consultar
         * en vez de quedarse 6 h sin banner.
         */
        suspend fun checkAutomatic() {
            if (buildInfo.isDebug) {
                Log.d(TAG, "op=autoCheck skip=debug")
                return
            }
            if (descargaJob?.isActive == true) {
                Log.d(TAG, "op=autoCheck skip=descarga")
                return
            }
            if (_state.value is UpdateUiState.CheckingManual) {
                Log.d(TAG, "op=autoCheck skip=manual")
                return
            }
            val ahora = ahoraMs()
            val automatico = prefs.autoCheckUpdates.first()
            val ultimo = prefs.lastUpdateCheckMs.first()
            if (!UpdateCheckDecider.debeComprobar(ahora, ultimo, automatico)) {
                val motivo = if (automatico) "throttle" else "pref"
                Log.d(TAG, "op=autoCheck skip=$motivo")
                return
            }
            val release = source.ultimaReleaseEstable() ?: return
            ultimaRelease = release
            val descartada = prefs.dismissedUpdateVersion.first()
            val disponible = release.tag != descartada && esNueva(release)
            _state.value =
                if (disponible) {
                    UpdateUiState.Available(release)
                } else {
                    UpdateUiState.Idle
                }
            prefs.setLastUpdateCheckMs(ahora)
            val resultado = if (disponible) "disponible" else "sinCambios"
            Log.d(TAG, "op=autoCheck resultado=$resultado")
        }

        /**
         * Dispara [checkAutomatic] en el scope de aplicación (bug 0069).
         *
         * No depende del ciclo de vida de la Activity: una rotación o
         * recreación no cancela la comprobación a medias ni deja la fecha
         * sellada sin publicar el aviso.
         */
        fun lanzarComprobacionAutomatica() {
            scope.launch { runCatching { checkAutomatic() } }
        }

        /**
         * Comprobación manual desde «Acerca de» (FR-002): consulta siempre,
         * sea cual sea la preferencia o el throttle, y muestra el resultado
         * —incluida una versión descartada para el banner—. No sella el plazo
         * automático (bug 0069): una acción explícita del usuario no debe
         * silenciar el próximo arranque. Ante falta de respuesta deja el error
         * en «Acerca de» y conserva el aviso ya conocido, si lo había.
         * No-op en builds de depuración (FR-011) o si ya hay una manual o una
         * descarga en curso.
         */
        suspend fun checkManual() {
            if (buildInfo.isDebug || descargaJob?.isActive == true) return
            if (_state.value is UpdateUiState.CheckingManual) return
            _state.value = UpdateUiState.CheckingManual
            _manualError.value = null
            val release = source.ultimaReleaseEstable()
            if (release == null) {
                _manualError.value = MSG_FALLO_CONSULTA
                val conocida = ultimaRelease?.takeIf { esNueva(it) }
                _state.value =
                    if (conocida != null) {
                        UpdateUiState.Available(conocida, desdeManual = true)
                    } else {
                        UpdateUiState.Error(MSG_FALLO_CONSULTA)
                    }
                return
            }
            ultimaRelease = release
            _state.value =
                if (esNueva(release)) {
                    UpdateUiState.Available(release, desdeManual = true)
                } else {
                    UpdateUiState.UpToDate
                }
        }

        /**
         * Inicia la descarga de la última release conocida tras la acción
         * explícita del usuario (FR-005). Si falta el permiso de instalación,
         * abre los ajustes de Android y **no** descarga ni reanuda nada al
         * volver (clarification 2026-12-12): habrá que pulsar de nuevo.
         * No-op si ya hay una descarga en curso (guarda de reentrada).
         */
        fun actualizar() {
            if (descargaJob?.isActive == true || buildInfo.isDebug) return
            val release = ultimaRelease ?: return
            if (!installer.puedeInstalar()) {
                installer.pedirPermiso()
                _state.value = UpdateUiState.Available(release)
                return
            }
            descargaJob =
                scope.launch {
                    downloader.descargar(release.apkUrl).collect { evento ->
                        procesarEvento(release, evento)
                    }
                }
        }

        /** Cancela la descarga en curso; el parcial lo borra el descargador. */
        fun cancelarDescarga() {
            descargaJob?.cancel()
            descargaJob = null
            val release = ultimaRelease
            _state.value = release?.let(UpdateUiState::Available) ?: UpdateUiState.Idle
        }

        /**
         * «Ahora no» (FR-004): oculta el aviso solo en la sesión actual.
         * La release se conserva para «Acerca de» y para una comprobación
         * posterior; no se persiste nada.
         */
        fun descartarAhora() {
            if (_state.value is UpdateUiState.Available) {
                _state.value = UpdateUiState.Idle
            }
        }

        /**
         * «No avisar de esta versión» (FR-004): persiste la etiqueta para
         * que esa versión no vuelva a anunciarse como banner (la
         * comprobación manual sigue mostrándola en «Acerca de»). Una
         * versión posterior sí se anunciará.
         */
        fun descartarVersion() {
            val release = ultimaRelease ?: return
            _state.value = UpdateUiState.Idle
            scope.launch {
                prefs.setDismissedUpdateVersion(release.tag)
                _dismissedTag.value = release.tag
            }
        }

        /** Persiste la preferencia de comprobación automática (FR-009). */
        fun setAutoCheckUpdates(enabled: Boolean) {
            scope.launch { prefs.setAutoCheckUpdates(enabled) }
        }

        /** Cierra un error visible volviendo al aviso si se conoce una release. */
        fun cerrarError() {
            val release = ultimaRelease
            _state.value =
                if (release != null && esNueva(release)) {
                    UpdateUiState.Available(release)
                } else {
                    UpdateUiState.Idle
                }
        }

        private suspend fun procesarEvento(
            release: VersionRelease,
            evento: ProgresoDescarga,
        ) {
            when (evento) {
                is ProgresoDescarga.Bytes ->
                    _state.value = UpdateUiState.Downloading(evento.bytes, evento.total)

                is ProgresoDescarga.Fallo -> {
                    Log.w(TAG, "op=descarga error=${evento.causa}")
                    _state.value = UpdateUiState.Error(MSG_FALLO_DESCARGA, desdeDescarga = true)
                }

                is ProgresoDescarga.Terminado -> {
                    _state.value = UpdateUiState.Verifying
                    val esperada = release.digestSha256
                    if (esperada == null || !esperada.equals(evento.sha256Hex, ignoreCase = true)) {
                        // Falla seguro (FR-006): sin huella coincidente no se instala.
                        evento.file.delete()
                        _state.value = UpdateUiState.Error(MSG_DESCARGA_NO_VALIDA, desdeDescarga = true)
                    } else {
                        _state.value = UpdateUiState.ReadyToInstall(release, evento.file)
                        installer.abrirInstalador(evento.file)
                        _state.value = UpdateUiState.Available(release)
                    }
                }
            }
        }

        private fun esNueva(release: VersionRelease): Boolean {
            val instalada = buildInfo.versionName
            return VersionComparison.esMayor(release.version, instalada)
        }

        private companion object {
            const val TAG: String = "Actualizaciones"
            const val MSG_FALLO_CONSULTA: String =
                "No se pudo comprobar si hay una versión nueva. Revisa tu conexión e inténtalo de nuevo."
            const val MSG_FALLO_DESCARGA: String =
                "La descarga falló. Revisa tu conexión e inténtalo de nuevo."
            const val MSG_DESCARGA_NO_VALIDA: String =
                "La descarga no es válida. Inténtalo de nuevo."
        }
    }

package com.izquierdojl.tolocharadio.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.ui.navigation.ContentMode
import com.izquierdojl.tolocharadio.core.ui.navigation.PodcastStartScreen
import com.izquierdojl.tolocharadio.core.ui.navigation.StartScreen
import com.izquierdojl.tolocharadio.core.ui.theme.ThemeMode
import com.izquierdojl.tolocharadio.core.util.AppBuildInfo
import com.izquierdojl.tolocharadio.data.local.HeadsetControlSettingsCache
import com.izquierdojl.tolocharadio.data.local.InstancePrefs
import com.izquierdojl.tolocharadio.data.repo.SystemRepo
import com.izquierdojl.tolocharadio.domain.playback.BufferProfile
import com.izquierdojl.tolocharadio.domain.playback.HeadsetControlSettings
import com.izquierdojl.tolocharadio.domain.podcasts.CleanupDownloadsUseCase
import com.izquierdojl.tolocharadio.domain.podcasts.DownloadRetention
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodeCache
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodeCachePolicy
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodeFilter
import com.izquierdojl.tolocharadio.domain.servers.GetServersUseCase
import com.izquierdojl.tolocharadio.feature.player.PlaybackProfileController
import com.izquierdojl.tolocharadio.feature.updates.AppUpdateController
import com.izquierdojl.tolocharadio.feature.updates.UpdateUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** UI de Configuración (sustituye a Perfil, FR-011). */
data class SettingsUi(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val startScreen: StartScreen = StartScreen.EXPLORE,
    val podcastStartScreen: PodcastStartScreen = PodcastStartScreen.HOME,
    val defaultEpisodeFilter: EpisodeFilter = EpisodeFilter.ALL,
    val defaultSection: ContentMode = ContentMode.RADIO,
    val bufferProfile: BufferProfile = BufferProfile.DEFAULT,
    val resumeOnConnectivity: Boolean = true,
    val downloadRetentionDays: Int = DownloadRetention.DEFAULT_DAYS,
    val cacheSizeBytes: Long = 0L,
    val cacheLimitUnmeteredBytes: Long = EpisodeCachePolicy.LIMIT_UNMETERED_BYTES,
    val cacheLimitMeteredBytes: Long = EpisodeCachePolicy.LIMIT_METERED_BYTES,
    val headsetSkipBackSeconds: Int = HeadsetControlSettings.DEFAULT_SKIP_BACK_SECONDS,
    val headsetSkipForwardSeconds: Int = HeadsetControlSettings.DEFAULT_SKIP_FORWARD_SECONDS,
    val headsetSkipGesturesEnabled: Boolean = true,
    /** Comprobación automática de actualizaciones al abrir (spec 0066, FR-009). */
    val autoCheckUpdates: Boolean = true,
    val activeServerAlias: String? = null,
    val message: String? = null,
    /** El servidor activo admite enlaces compartidos (spec 0076). */
    val sharing: Boolean = false,
)

/** Información general de la aplicación para el diálogo "Acerca de". */
data class AppInfo(
    val appName: String,
    val version: String,
    val versionCode: Long,
    val applicationId: String,
    val buildType: String,
    val developer: String,
    val license: String,
    val repositoryUrl: String,
    val theme: String,
    val startScreen: String,
    val activeServerAlias: String? = null,
)

/** Estado de la UI del diálogo de información de la aplicación. */
sealed interface AppInfoUiState {
    data object Hidden : AppInfoUiState

    data class Showing(val info: AppInfo) : AppInfoUiState
}

/** Configuración: tema claro/oscuro y pantalla de arranque (todo local, sin sesión). */
@HiltViewModel
@Suppress("TooManyFunctions", "LongParameterList")
class SettingsViewModel
    @Inject
    constructor(
        private val prefs: InstancePrefs,
        private val getServers: GetServersUseCase,
        private val buildInfo: AppBuildInfo,
        private val profileController: PlaybackProfileController,
        private val cleanupDownloads: CleanupDownloadsUseCase,
        private val episodeCache: EpisodeCache,
        private val headsetSettingsCache: HeadsetControlSettingsCache,
        private val updateController: AppUpdateController,
        private val system: SystemRepo,
    ) : ViewModel() {
        private val _ui = MutableStateFlow(SettingsUi())
        val ui: StateFlow<SettingsUi> = _ui.asStateFlow()

        private val _appInfoUiState = MutableStateFlow<AppInfoUiState>(AppInfoUiState.Hidden)
        val appInfoUiState: StateFlow<AppInfoUiState> = _appInfoUiState.asStateFlow()

        private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 1)
        val messages: SharedFlow<String> = _messages.asSharedFlow()

        init {
            viewModelScope.launch {
                val capabilities = system.podcastCapabilities() as? ApiResult.Ok
                _ui.value = _ui.value.copy(sharing = capabilities?.value?.sharing == true)
            }
            viewModelScope.launch {
                prefs.themeMode.collect { mode ->
                    _ui.value = _ui.value.copy(themeMode = mode)
                }
            }
            viewModelScope.launch {
                prefs.startScreen.collect { screen ->
                    _ui.value = _ui.value.copy(startScreen = screen)
                }
            }
            viewModelScope.launch {
                prefs.podcastStartScreen.collect { screen ->
                    _ui.value = _ui.value.copy(podcastStartScreen = screen)
                }
            }
            viewModelScope.launch {
                prefs.defaultEpisodeFilter.collect { filter ->
                    _ui.value = _ui.value.copy(defaultEpisodeFilter = filter)
                }
            }
            viewModelScope.launch {
                prefs.defaultSection.collect { section ->
                    _ui.value = _ui.value.copy(defaultSection = section)
                }
            }
            viewModelScope.launch {
                getServers().collect { servers ->
                    _ui.value =
                        _ui.value.copy(activeServerAlias = servers.firstOrNull { it.isActive }?.alias)
                }
            }
            viewModelScope.launch {
                prefs.bufferProfile.collect { profile ->
                    _ui.value = _ui.value.copy(bufferProfile = profile)
                }
            }
            viewModelScope.launch {
                prefs.resumeOnConnectivity.collect { enabled ->
                    _ui.value = _ui.value.copy(resumeOnConnectivity = enabled)
                }
            }
            viewModelScope.launch {
                prefs.downloadRetentionDays.collect { days ->
                    _ui.value = _ui.value.copy(downloadRetentionDays = days)
                }
            }
            viewModelScope.launch {
                episodeCache.stats.collect { stats ->
                    _ui.value = _ui.value.copy(cacheSizeBytes = stats.sizeBytes)
                }
            }
            viewModelScope.launch {
                prefs.autoCheckUpdates.collect { enabled ->
                    _ui.value = _ui.value.copy(autoCheckUpdates = enabled)
                }
            }
            viewModelScope.launch {
                headsetSettingsCache.settings.collect { settings ->
                    _ui.value =
                        _ui.value.copy(
                            headsetSkipBackSeconds = settings.skipBackSeconds,
                            headsetSkipForwardSeconds = settings.skipForwardSeconds,
                            headsetSkipGesturesEnabled = settings.gesturesEnabled,
                        )
                }
            }
        }

        /** Selector Sistema/Claro/Oscuro (spec 002, FR-010). SYSTEM es solo local. */
        fun onThemeModeChange(mode: ThemeMode) {
            _ui.value = _ui.value.copy(themeMode = mode)
            viewModelScope.launch { prefs.setThemeMode(mode) }
        }

        /** Pantalla de arranque con servidor configurado (FR-005). */
        fun onStartScreenChange(screen: StartScreen) {
            _ui.value = _ui.value.copy(startScreen = screen)
            viewModelScope.launch { prefs.setStartScreen(screen) }
        }

        /** Pantalla de arranque de podcast (spec 0048, US5). */
        fun onPodcastStartScreenChange(screen: PodcastStartScreen) {
            _ui.value = _ui.value.copy(podcastStartScreen = screen)
            viewModelScope.launch { prefs.setPodcastStartScreen(screen) }
        }

        /** Filtro de episodios por defecto al acceder a Inicio y Suscripciones (spec 0071). */
        fun onDefaultEpisodeFilterChange(filter: EpisodeFilter) {
            _ui.value = _ui.value.copy(defaultEpisodeFilter = filter)
            viewModelScope.launch { prefs.setDefaultEpisodeFilter(filter) }
        }

        /** Sección inicial Radio|Podcasts del arranque (spec 0046, FR-003). */
        fun onDefaultSectionChange(section: ContentMode) {
            _ui.value = _ui.value.copy(defaultSection = section)
            viewModelScope.launch { prefs.setDefaultSection(section) }
        }

        /** Perfil de buffer local; persiste y solicita aplicación inmediata (0042 FR-012/FR-013). */
        fun onBufferProfileChange(profile: BufferProfile) {
            _ui.value = _ui.value.copy(bufferProfile = profile)
            viewModelScope.launch {
                prefs.setBufferProfile(profile)
                profileController.request(profile)
            }
        }

        /** Reanudación automática al recuperar conexión (0042 FR-023). */
        fun onResumeOnConnectivityChange(enabled: Boolean) {
            _ui.value = _ui.value.copy(resumeOnConnectivity = enabled)
            viewModelScope.launch { prefs.setResumeOnConnectivity(enabled) }
        }

        /** Retención de descargas; al cambiarla se limpian las caducadas. */
        fun onDownloadRetentionChange(days: Int) {
            _ui.value = _ui.value.copy(downloadRetentionDays = days)
            viewModelScope.launch {
                prefs.setDownloadRetentionDays(days)
                cleanupDownloads()
            }
        }

        /** Salto atrás de los controles de auricular (spec 0060, FR-008). */
        fun onHeadsetSkipBackSecondsChange(seconds: Int) {
            val sanitized = HeadsetControlSettings.sanitizeBackSeconds(seconds)
            _ui.value = _ui.value.copy(headsetSkipBackSeconds = sanitized)
            viewModelScope.launch { prefs.setHeadsetSkipBackSeconds(sanitized) }
        }

        /** Salto adelante de los controles de auricular (spec 0060, FR-008). */
        fun onHeadsetSkipForwardSecondsChange(seconds: Int) {
            val sanitized = HeadsetControlSettings.sanitizeForwardSeconds(seconds)
            _ui.value = _ui.value.copy(headsetSkipForwardSeconds = sanitized)
            viewModelScope.launch { prefs.setHeadsetSkipForwardSeconds(sanitized) }
        }

        /** Activa/desactiva los gestos de salto del auricular (FR-012). */
        fun onHeadsetSkipGesturesEnabledChange(enabled: Boolean) {
            _ui.value = _ui.value.copy(headsetSkipGesturesEnabled = enabled)
            viewModelScope.launch { prefs.setHeadsetSkipGesturesEnabled(enabled) }
        }

        /** Libera la caché de episodios (spec 0058, FR-012). */
        fun onClearCache() {
            viewModelScope.launch {
                episodeCache.clear()
                _messages.tryEmit("Caché de episodios liberada")
            }
        }

        /** Estado de actualizaciones para «Acerca de» (spec 0066, FR-002). */
        val updateState: StateFlow<UpdateUiState> = updateController.state

        /** Error de la comprobación manual, solo visible en «Acerca de» (bug 0069). */
        val updateManualError: StateFlow<String?> = updateController.manualError

        /** Las builds de depuración no ofrecen actualización (spec 0066, FR-011). */
        val mostrarActualizaciones: Boolean = !buildInfo.isDebug

        /** Comprobación manual de versión nueva desde «Acerca de» (spec 0066). */
        fun checkUpdatesNow() {
            viewModelScope.launch { updateController.checkManual() }
        }

        /** Descarga e instala la versión disponible desde «Acerca de» (spec 0066). */
        fun updateNow() {
            updateController.actualizar()
        }

        /** Interruptor de comprobación automática de actualizaciones (spec 0066, FR-009). */
        fun onAutoCheckUpdatesChange(enabled: Boolean) {
            _ui.value = _ui.value.copy(autoCheckUpdates = enabled)
            viewModelScope.launch { updateController.setAutoCheckUpdates(enabled) }
        }

        /** Muestra el diálogo con la versión real del build y la configuración vigente (FR-001/FR-002). */
        fun showAppInfoDialog() {
            _appInfoUiState.value = AppInfoUiState.Showing(currentAppInfo())
        }

        /** Cierra el diálogo de información de la aplicación. */
        fun dismissAppInfoDialog() {
            _appInfoUiState.value = AppInfoUiState.Hidden
        }

        /** Resultado del copiado; solo emite un aviso, nunca cierra el diálogo (FR-006). */
        fun onCopyResult(success: Boolean) {
            _messages.tryEmit(
                if (success) "Información copiada" else "No se pudo copiar la información",
            )
        }

        private fun currentAppInfo(): AppInfo =
            AppInfo(
                appName = buildInfo.appName,
                version = buildInfo.versionName,
                versionCode = buildInfo.versionCode,
                applicationId = buildInfo.applicationId,
                buildType = buildInfo.buildType,
                developer = buildInfo.developer,
                license = buildInfo.license,
                repositoryUrl = buildInfo.repositoryUrl,
                theme = _ui.value.themeMode.label(),
                startScreen = _ui.value.startScreen.label(),
                activeServerAlias = _ui.value.activeServerAlias,
            )
    }

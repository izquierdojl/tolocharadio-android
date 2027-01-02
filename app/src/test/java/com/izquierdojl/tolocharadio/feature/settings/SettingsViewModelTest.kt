package com.izquierdojl.tolocharadio.feature.settings

import app.cash.turbine.test
import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.core.ui.navigation.PodcastStartScreen
import com.izquierdojl.tolocharadio.core.ui.navigation.StartScreen
import com.izquierdojl.tolocharadio.core.ui.theme.ThemeMode
import com.izquierdojl.tolocharadio.core.util.AppBuildInfo
import com.izquierdojl.tolocharadio.data.local.HeadsetControlSettingsCache
import com.izquierdojl.tolocharadio.data.local.InstancePrefs
import com.izquierdojl.tolocharadio.data.repo.PodcastCapabilities
import com.izquierdojl.tolocharadio.data.repo.SystemRepo
import com.izquierdojl.tolocharadio.domain.playback.BufferProfile
import com.izquierdojl.tolocharadio.domain.playback.HeadsetControlSettings
import com.izquierdojl.tolocharadio.domain.podcasts.CleanupDownloadsUseCase
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodeCache
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodeCacheStats
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodeFilter
import com.izquierdojl.tolocharadio.domain.servers.GetServersUseCase
import com.izquierdojl.tolocharadio.domain.servers.SavedServer
import com.izquierdojl.tolocharadio.feature.player.PlaybackProfileController
import com.izquierdojl.tolocharadio.feature.updates.AppUpdateController
import com.izquierdojl.tolocharadio.feature.updates.UpdateUiState
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val prefs: InstancePrefs = mockk(relaxed = true)
    private val getServers: GetServersUseCase = mockk()
    private val profileController: PlaybackProfileController = mockk(relaxed = true)
    private val cleanupDownloads: CleanupDownloadsUseCase = mockk(relaxed = true)
    private val episodeCache: EpisodeCache =
        mockk(relaxed = true) {
            every { stats } returns flowOf(EpisodeCacheStats.EMPTY)
        }
    private val headsetSettings = MutableStateFlow(HeadsetControlSettings.DEFAULT)
    private val headsetSettingsCache: HeadsetControlSettingsCache =
        mockk {
            every { settings } returns headsetSettings
        }
    private val updateController: AppUpdateController =
        mockk(relaxed = true) {
            every { state } returns MutableStateFlow(UpdateUiState.Idle)
        }

    private val system: SystemRepo =
        mockk {
            coEvery { podcastCapabilities(any()) } returns ApiResult.Ok(PodcastCapabilities())
        }

    private val buildInfo =
        AppBuildInfo(
            appName = "Tolocha Radio",
            versionName = "2.3.1",
            versionCode = 42,
            applicationId = "com.izquierdojl.tolocharadio",
            buildType = "Publicación",
            repositoryUrl = "https://github.com/izquierdojl/tolocharadio-android",
            developer = "izquierdojl",
            license = "MIT",
        )

    private fun savedServer(
        id: String,
        alias: String,
        isActive: Boolean,
    ) = SavedServer(
        id = id,
        url = "https://$id.test",
        alias = alias,
        appName = null,
        isActive = isActive,
        isDefault = isActive,
        createdAt = 0L,
    )

    private fun vm(
        info: AppBuildInfo = buildInfo,
        servers: List<SavedServer> = emptyList(),
        defaultEpisodeFilter: EpisodeFilter = EpisodeFilter.ALL,
    ): SettingsViewModel {
        every { prefs.themeMode } returns flowOf(ThemeMode.DARK)
        every { prefs.startScreen } returns flowOf(StartScreen.FAVORITES)
        every { prefs.podcastStartScreen } returns flowOf(PodcastStartScreen.HOME)
        every { prefs.defaultEpisodeFilter } returns flowOf(defaultEpisodeFilter)
        every { prefs.bufferProfile } returns flowOf(BufferProfile.BALANCED)
        every { prefs.resumeOnConnectivity } returns flowOf(true)
        every { prefs.downloadRetentionDays } returns flowOf(30)
        every { prefs.autoCheckUpdates } returns flowOf(true)
        every { getServers() } returns flowOf(servers)
        return SettingsViewModel(
            prefs,
            getServers,
            info,
            profileController,
            cleanupDownloads,
            episodeCache,
            headsetSettingsCache,
            updateController,
            system,
        )
    }

    @Test
    fun `ui refleja tema y pantalla de arranque persistidos (FR-005)`() =
        runTest {
            val v = vm()
            assertEquals(ThemeMode.DARK, v.ui.value.themeMode)
            assertEquals(StartScreen.FAVORITES, v.ui.value.startScreen)
        }

    @Test
    fun `cambio de pantalla de arranque persiste`() =
        runTest {
            val v = vm()
            v.onStartScreenChange(StartScreen.HISTORY)
            coVerify { prefs.setStartScreen(StartScreen.HISTORY) }
            assertEquals(StartScreen.HISTORY, v.ui.value.startScreen)
        }

    @Test
    fun `ui refleja la pantalla de arranque de podcast`() =
        runTest {
            val v = vm()
            assertEquals(PodcastStartScreen.HOME, v.ui.value.podcastStartScreen)
        }

    @Test
    fun `cambio de pantalla de arranque de podcast persiste`() =
        runTest {
            val v = vm()
            v.onPodcastStartScreenChange(PodcastStartScreen.QUEUE)
            coVerify { prefs.setPodcastStartScreen(PodcastStartScreen.QUEUE) }
            assertEquals(PodcastStartScreen.QUEUE, v.ui.value.podcastStartScreen)
        }

    @Test
    fun `ui refleja el filtro de episodios por defecto`() =
        runTest {
            val v = vm(defaultEpisodeFilter = EpisodeFilter.UNPLAYED)
            advanceUntilIdle()
            assertEquals(EpisodeFilter.UNPLAYED, v.ui.value.defaultEpisodeFilter)
        }

    @Test
    fun `cambio del filtro por defecto persiste`() =
        runTest {
            val v = vm()
            v.onDefaultEpisodeFilterChange(EpisodeFilter.COMPLETED)
            assertEquals(EpisodeFilter.COMPLETED, v.ui.value.defaultEpisodeFilter)
            coVerify { prefs.setDefaultEpisodeFilter(EpisodeFilter.COMPLETED) }
        }

    @Test
    fun `cambio de tema persiste localmente`() =
        runTest {
            val v = vm()
            v.onThemeModeChange(ThemeMode.LIGHT)
            coVerify { prefs.setThemeMode(ThemeMode.LIGHT) }
        }

    @Test
    fun `cambio de buffer persiste y solicita aplicacion`() =
        runTest {
            val v = vm()
            v.onBufferProfileChange(BufferProfile.MAX_STABILITY)
            coVerify { prefs.setBufferProfile(BufferProfile.MAX_STABILITY) }
            verify { profileController.request(BufferProfile.MAX_STABILITY) }
            assertEquals(BufferProfile.MAX_STABILITY, v.ui.value.bufferProfile)
        }

    @Test
    fun `cambio de reanudacion persiste`() =
        runTest {
            val v = vm()
            v.onResumeOnConnectivityChange(false)
            coVerify { prefs.setResumeOnConnectivity(false) }
            assertEquals(false, v.ui.value.resumeOnConnectivity)
        }

    @Test
    fun `showAppInfoDialog usa la version del build`() =
        runTest {
            val v = vm()
            assertEquals(AppInfoUiState.Hidden, v.appInfoUiState.value)
            v.showAppInfoDialog()
            val info = (v.appInfoUiState.value as AppInfoUiState.Showing).info
            assertEquals("2.3.1", info.version)
        }

    @Test
    fun `showAppInfoDialog incluye metadatos y configuracion activa`() =
        runTest {
            val servers =
                listOf(
                    savedServer(id = "a", alias = "Otro", isActive = false),
                    savedServer(id = "b", alias = "Mi servidor", isActive = true),
                )
            val v = vm(servers = servers)
            v.showAppInfoDialog()
            val info = (v.appInfoUiState.value as AppInfoUiState.Showing).info
            assertEquals(42L, info.versionCode)
            assertEquals("com.izquierdojl.tolocharadio", info.applicationId)
            assertEquals("Publicación", info.buildType)
            assertEquals("Oscuro", info.theme)
            assertEquals("Favoritos", info.startScreen)
            assertEquals("Mi servidor", info.activeServerAlias)
        }

    @Test
    fun `buildType refleja depuracion y publicacion`() =
        runTest {
            val debug = vm(info = buildInfo.copy(buildType = "Depuración"))
            debug.showAppInfoDialog()
            assertEquals(
                "Depuración",
                (debug.appInfoUiState.value as AppInfoUiState.Showing).info.buildType,
            )

            val release = vm(info = buildInfo.copy(buildType = "Publicación"))
            release.showAppInfoDialog()
            assertEquals(
                "Publicación",
                (release.appInfoUiState.value as AppInfoUiState.Showing).info.buildType,
            )
        }

    @Test
    fun `sin servidor activo el alias es null`() =
        runTest {
            val v = vm()
            v.showAppInfoDialog()
            val info = (v.appInfoUiState.value as AppInfoUiState.Showing).info
            assertEquals(null, info.activeServerAlias)
        }

    @Test
    fun `dismissAppInfoDialog transiciona a Hidden`() =
        runTest {
            val v = vm()
            v.showAppInfoDialog()
            assert(v.appInfoUiState.value is AppInfoUiState.Showing)
            v.dismissAppInfoDialog()
            assertEquals(AppInfoUiState.Hidden, v.appInfoUiState.value)
        }

    @Test
    fun `onCopyResult true emite exito y no cierra el dialogo`() =
        runTest {
            val v = vm()
            v.showAppInfoDialog()
            v.messages.test {
                v.onCopyResult(true)
                assertEquals("Información copiada", awaitItem())
            }
            assert(v.appInfoUiState.value is AppInfoUiState.Showing)
        }

    @Test
    fun `onCopyResult false emite error sin cerrar el dialogo`() =
        runTest {
            val v = vm()
            v.showAppInfoDialog()
            v.messages.test {
                v.onCopyResult(false)
                assertEquals("No se pudo copiar la información", awaitItem())
            }
            assert(v.appInfoUiState.value is AppInfoUiState.Showing)
        }

    @Test
    fun `headset controls reflejan los defaults y persisten cambios`() =
        runTest {
            val v = vm()
            assertEquals(15, v.ui.value.headsetSkipBackSeconds)
            assertEquals(30, v.ui.value.headsetSkipForwardSeconds)
            assertEquals(true, v.ui.value.headsetSkipGesturesEnabled)

            v.onHeadsetSkipBackSecondsChange(5)
            v.onHeadsetSkipForwardSecondsChange(60)
            v.onHeadsetSkipGesturesEnabledChange(false)

            coVerify { prefs.setHeadsetSkipBackSeconds(5) }
            coVerify { prefs.setHeadsetSkipForwardSeconds(60) }
            coVerify { prefs.setHeadsetSkipGesturesEnabled(false) }
            assertEquals(5, v.ui.value.headsetSkipBackSeconds)
            assertEquals(60, v.ui.value.headsetSkipForwardSeconds)
            assertEquals(false, v.ui.value.headsetSkipGesturesEnabled)
        }

    @Test
    fun `sin capacidad no se ofrecen los enlaces compartidos`() =
        runTest {
            assertFalse(vm().ui.value.sharing)
        }

    @Test
    fun `con capacidad se ofrecen los enlaces compartidos`() =
        runTest {
            coEvery { system.podcastCapabilities(any()) } returns ApiResult.Ok(PodcastCapabilities(sharing = true))

            assertTrue(vm().ui.value.sharing)
        }

    @Test
    fun `si no se puede confirmar la capacidad quedan ocultos`() =
        runTest {
            coEvery { system.podcastCapabilities(any()) } returns ApiResult.Err(DomainError.Unavailable(""))

            assertFalse(vm().ui.value.sharing)
        }
}

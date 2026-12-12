package com.izquierdojl.tolocharadio

import android.app.Activity
import android.app.Application
import android.app.Application.ActivityLifecycleCallbacks
import android.os.Bundle
import coil.Coil
import coil.ImageLoader
import com.izquierdojl.tolocharadio.core.shortcuts.ShortcutSyncCoordinator
import com.izquierdojl.tolocharadio.data.repo.DownloadsRepo
import com.izquierdojl.tolocharadio.di.ApplicationScope
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Duración del fundido de entrada de imágenes (spec 0068, D4). */
private const val IMAGE_CROSSFADE_MS = 200

/** Punto de entrada de la app. Hilt genera el grafo de dependencias. */
@HiltAndroidApp
class TolochaApp : Application() {
    @Inject
    lateinit var shortcutSyncCoordinator: ShortcutSyncCoordinator

    @Inject
    lateinit var downloads: Lazy<DownloadsRepo>

    @Inject
    @ApplicationScope
    lateinit var scope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        // Fundido de entrada de todas las imágenes (spec 0068, D4): un único punto de
        // configuración para que ninguna portada ni favicon aparezca de golpe.
        Coil.setImageLoader(ImageLoader.Builder(this).crossfade(IMAGE_CROSSFADE_MS).build())
        // Pone a salvo las descargas terminadas con la app cerrada (spec 0064).
        scope.launch { downloads.get().refresh() }
        // Sincroniza los accesos directos del icono con el historial (spec 0018).
        shortcutSyncCoordinator.start()
        registerActivityLifecycleCallbacks(ForegroundShortcutSync(shortcutSyncCoordinator))
    }
}

/**
 * Refresca los accesos directos al pasar la app a primer plano (FR-009).
 * Se usa [ActivityLifecycleCallbacks] para no añadir `lifecycle-process`.
 */
private class ForegroundShortcutSync(
    private val coordinator: ShortcutSyncCoordinator,
) : ActivityLifecycleCallbacks {
    override fun onActivityStarted(activity: Activity) {
        coordinator.onForeground()
    }

    override fun onActivityCreated(
        activity: Activity,
        savedInstanceState: Bundle?,
    ) = Unit

    override fun onActivityResumed(activity: Activity) = Unit

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivityStopped(activity: Activity) = Unit

    override fun onActivitySaveInstanceState(
        activity: Activity,
        outState: Bundle,
    ) = Unit

    override fun onActivityDestroyed(activity: Activity) = Unit
}

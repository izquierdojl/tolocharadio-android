package com.izquierdojl.tolocharadio.cast

import android.content.Context
import android.os.PowerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Mantiene despierta la CPU mientras suena el receptor (bug 0074): dormida,
 * se pierde la conexión Cast y no se puede enviar el siguiente de la cola.
 *
 * Al dejar de sonar espera [RELEASE_DELAY_MS] antes de soltar, para cubrir el
 * hueco entre un episodio y el siguiente.
 */
class CastWakeLock(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val lock: PowerManager.WakeLock? by lazy {
        (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "tolocharadio:cast")
            ?.apply { setReferenceCounted(false) }
    }
    private var held = false
    private var releaseJob: Job? = null

    fun update(awake: Boolean) {
        if (awake) {
            releaseJob?.cancel()
            releaseJob = null
            if (held) return
            held = true
            // Sin límite: la sesión puede durar horas y siempre acaba en [release].
            @Suppress("WakelockTimeout")
            lock?.acquire()
        } else if (held && releaseJob?.isActive != true) {
            releaseJob =
                scope.launch(Dispatchers.Main) {
                    delay(RELEASE_DELAY_MS)
                    release()
                }
        }
    }

    /** Suelta en el acto: la sesión terminó. */
    fun release() {
        releaseJob?.cancel()
        releaseJob = null
        if (!held) return
        held = false
        lock?.release()
    }

    companion object {
        const val RELEASE_DELAY_MS = 30_000L
    }
}

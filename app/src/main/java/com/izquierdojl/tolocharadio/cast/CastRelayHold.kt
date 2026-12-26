package com.izquierdojl.tolocharadio.cast

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Retiene la notificación mientras el receptor pasa de un episodio al
 * siguiente (bug 0074). En ese hueco no tiene medio, Media3 retiraría la
 * notificación y el primer plano, y en segundo plano Android no deja
 * recuperarlos.
 *
 * Hilos: todo se llama desde el hilo principal.
 */
class CastRelayHold(
    private val scope: CoroutineScope,
    private val isWaiting: () -> Boolean,
    private val onReleased: () -> Unit,
) {
    var held = false
        private set

    /** Se agotó el límite: no se vuelve a retener hasta que acabe esta espera. */
    private var expired = false
    private var limit: Job? = null
    private var settle: Job? = null

    /** Reevalúa la espera y devuelve si hay que conservar la notificación. */
    fun evaluate(): Boolean {
        if (isWaiting()) {
            settle?.cancel()
            settle = null
            if (!held && !expired) hold()
        } else {
            expired = false
            // El controlador de la notificación va por detrás del player.
            if (held && settle == null) settle = scope.launch { releaseAfter(SETTLE_MS) }
        }
        return held
    }

    private fun hold() {
        held = true
        limit =
            scope.launch {
                delay(LIMIT_MS)
                expired = true
                release()
            }
    }

    private suspend fun releaseAfter(delayMs: Long) {
        delay(delayMs)
        limit?.cancel()
        release()
    }

    private fun release() {
        held = false
        limit = null
        settle = null
        onReleased()
    }

    companion object {
        /** Margen para que el controlador vea el medio nuevo (ms). */
        const val SETTLE_MS = 1_000L

        /** Espera máxima al episodio siguiente (ms). */
        const val LIMIT_MS = 60_000L
    }
}

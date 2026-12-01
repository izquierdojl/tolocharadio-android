package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.di.ApplicationScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Cola FIFO de las escrituras sobre el episodio cargado (progreso,
 * episodio en reproducción y cola): el servidor las recibe en el orden en
 * que se pidieron (spec 0063, FR-015/FR-016).
 *
 * Hilos: [submit] se llama desde el hilo principal y los bloques se
 * ejecutan en él. Un fallo solo afecta a su [Deferred].
 */
@Singleton
class EpisodeWriteQueue
    @Inject
    constructor(
        @ApplicationScope private val scope: CoroutineScope,
    ) {
        private val mutex = Mutex()
        private var parent: Job = newParent()

        /** Escrituras enviadas que aún no han terminado. */
        var pending = 0
            private set

        /** Encola [block] detrás de las escrituras ya pedidas. */
        fun <T> submit(block: suspend () -> T): Deferred<T> {
            pending++
            val owner = parent
            val result =
                scope.async(owner + Dispatchers.Main.immediate, start = CoroutineStart.UNDISPATCHED) {
                    mutex.withLock {
                        // Al cancelar, el turno puede llegar antes que la propia cancelación.
                        if (!owner.isActive) throw CancellationException()
                        block()
                    }
                }
            result.invokeOnCompletion { pending-- }
            return result
        }

        /** Suspende hasta que termine todo lo pedido antes de esta llamada. */
        suspend fun awaitIdle() {
            submit { }.await()
        }

        /** Descarta las escrituras pendientes (cambio de cuenta). */
        fun cancelAll() {
            parent.cancel()
            parent = newParent()
        }

        private fun newParent(): Job = SupervisorJob(scope.coroutineContext[Job])
    }

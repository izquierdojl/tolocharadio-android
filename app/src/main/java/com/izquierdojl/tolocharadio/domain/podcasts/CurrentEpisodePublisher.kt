package com.izquierdojl.tolocharadio.domain.podcasts

import android.util.Log
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.repo.QueueRepo
import javax.inject.Inject
import javax.inject.Singleton

/** Código del servidor cuando el episodio registrado no existe. */
private const val EPISODE_NOT_FOUND = "EPISODE_NOT_FOUND"

private const val TAG = "CurrentEpisode"

/** Si el servidor ofrece «episodio en reproducción» (>= 0.45.0). */
enum class CurrentEpisodeSupport {
    UNKNOWN,
    SUPPORTED,
    UNSUPPORTED,
}

/**
 * Registra y libera el episodio en reproducción del usuario (spec 0063,
 * FR-014/FR-015/FR-020/FR-033). Las llamadas se encadenan en
 * [EpisodeWriteQueue]; los errores no se muestran al usuario.
 *
 * Hilos: hilo principal.
 */
@Singleton
class CurrentEpisodePublisher
    @Inject
    constructor(
        private val queue: QueueRepo,
        private val writes: EpisodeWriteQueue,
    ) {
        var support = CurrentEpisodeSupport.UNKNOWN
            private set

        /** `true` mientras la red no apunte a una cuenta válida. */
        var suspended = false

        private var retryId: Long? = null

        /**
         * Registra [episodeId]. Si falla de forma transitoria y [stillPlaying]
         * sigue siendo cierto, queda pendiente de [retry].
         */
        fun publish(
            episodeId: Long,
            stillPlaying: () -> Boolean,
        ) {
            retryId = null
            if (!enabled()) return
            writes.submit {
                if (!enabled()) return@submit
                when (val r = queue.setCurrent(episodeId)) {
                    is ApiResult.Ok -> support = CurrentEpisodeSupport.SUPPORTED
                    is ApiResult.Err -> onPublishError(r.error, episodeId, stillPlaying)
                }
            }
        }

        /** Repite el registro fallido de [episodeId], si lo hay. */
        fun retry(
            episodeId: Long,
            stillPlaying: () -> Boolean,
        ) {
            if (retryId == episodeId) publish(episodeId, stillPlaying)
        }

        /** Abandona el reintento: en pausa manda el servidor. */
        fun cancelRetry() {
            retryId = null
        }

        /** Libera [episodeId] si el servidor lo sigue considerando el actual. */
        fun release(episodeId: Long) {
            retryId = null
            if (!enabled()) return
            writes.submit {
                if (!enabled()) return@submit
                val r = queue.releaseCurrent(episodeId)
                if (r is ApiResult.Err) log("release", r.error)
            }
        }

        fun markSupported() {
            support = CurrentEpisodeSupport.SUPPORTED
        }

        fun markUnsupported() {
            support = CurrentEpisodeSupport.UNSUPPORTED
            retryId = null
        }

        /** Vuelve al estado inicial al cambiar de cuenta. */
        fun reset() {
            support = CurrentEpisodeSupport.UNKNOWN
            suspended = false
            retryId = null
        }

        private fun enabled(): Boolean = !suspended && support != CurrentEpisodeSupport.UNSUPPORTED

        private fun onPublishError(
            error: DomainError,
            episodeId: Long,
            stillPlaying: () -> Boolean,
        ) {
            log("publish", error)
            if (error is DomainError.NotFound) {
                if (error.code != EPISODE_NOT_FOUND) markUnsupported()
            } else if (stillPlaying()) {
                retryId = episodeId
            }
        }

        /** Sin PII: solo la operación y el tipo de error. */
        private fun log(
            operation: String,
            error: DomainError,
        ) {
            Log.w(TAG, "op=$operation error=${error.javaClass.simpleName}")
        }
    }

package com.izquierdojl.tolocharadio.data.repo

import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.core.network.safeCall
import com.izquierdojl.tolocharadio.data.remote.api.PodcastsApi
import com.izquierdojl.tolocharadio.data.remote.dto.AddToQueueBody
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastQueue
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastQueueCurrent
import com.izquierdojl.tolocharadio.data.remote.dto.ReorderQueueBody
import com.izquierdojl.tolocharadio.data.remote.dto.SetCurrentEpisodeBody
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Posición de inserción en cola (contrato `end|next`). */
enum class QueuePosition(val apiValue: String) {
    NEXT("next"),
    END("end"),
}

/**
 * Estado observado de la cola (FR-019–FR-022): el episodio en
 * reproducción [current] y los que vienen a continuación en [items].
 */
data class QueueState(
    val revision: Long = 0,
    val items: List<PodcastEpisode> = emptyList(),
    val limit: Int = 200,
    val current: PodcastEpisode? = null,
)

/**
 * Cola sincronizada por revisión optimista (research D6).
 * `409` recarga la versión del servidor y devuelve el conflicto
 * para avisar y reintentar (FR-022).
 */
@Singleton
@Suppress("TooManyFunctions")
class QueueRepo
    @Inject
    constructor(private val api: PodcastsApi) {
        private val _queue = MutableStateFlow(QueueState())
        val queue: StateFlow<QueueState> = _queue.asStateFlow()

        suspend fun load(): ApiResult<QueueState> {
            return when (val r = safeCall { api.queue() }) {
                is ApiResult.Ok -> {
                    publish(r.value.queue)
                    ApiResult.Ok(_queue.value)
                }
                is ApiResult.Err -> r
            }
        }

        suspend fun count(): ApiResult<Pair<Int, Int>> {
            return when (val r = safeCall { api.queueCount() }) {
                is ApiResult.Ok -> ApiResult.Ok(r.value.count to r.value.limit)
                is ApiResult.Err -> r
            }
        }

        /** Añade al final o a continuación (el servidor mueve si ya estaba). */
        suspend fun add(
            episodeId: Long,
            position: QueuePosition,
        ): ApiResult<QueueState> {
            return when (val r = safeCall { api.addToQueue(AddToQueueBody(episodeId, position.apiValue)) }) {
                is ApiResult.Ok -> {
                    publish(r.value.queue)
                    ApiResult.Ok(_queue.value)
                }
                is ApiResult.Err -> r
            }
        }

        suspend fun remove(episodeId: Long): ApiResult<QueueState> {
            return when (val r = safeCall { api.removeFromQueue(episodeId) }) {
                is ApiResult.Ok -> {
                    publish(r.value.queue)
                    ApiResult.Ok(_queue.value)
                }
                is ApiResult.Err -> r
            }
        }

        /** Vacía «a continuación»; el episodio en reproducción se conserva. */
        suspend fun clear(): ApiResult<QueueState> {
            return when (val r = safeCall { api.clearQueue() }) {
                is ApiResult.Ok -> {
                    publish(r.value.queue)
                    ApiResult.Ok(_queue.value)
                }
                is ApiResult.Err -> r
            }
        }

        /**
         * Consulta solo el episodio en reproducción, sin tocar el estado
         * observado. Un servidor anterior a 0.45.0 responde `NotFound`.
         */
        suspend fun loadCurrent(): ApiResult<PodcastQueueCurrent> = safeCall { api.queueCurrent() }

        /** Registra [episodeId] como episodio en reproducción. */
        suspend fun setCurrent(episodeId: Long): ApiResult<QueueState> {
            return when (val r = safeCall { api.setCurrentEpisode(SetCurrentEpisodeBody(episodeId)) }) {
                is ApiResult.Ok -> {
                    publish(r.value.queue)
                    ApiResult.Ok(_queue.value)
                }
                is ApiResult.Err -> r
            }
        }

        /**
         * Libera [episodeId] si sigue siendo el actual; el servidor lo
         * devuelve al principio de «a continuación».
         */
        suspend fun releaseCurrent(episodeId: Long): ApiResult<QueueState> {
            return when (val r = safeCall { api.releaseCurrentEpisode(episodeId) }) {
                is ApiResult.Ok -> {
                    publish(r.value.queue)
                    ApiResult.Ok(_queue.value)
                }
                is ApiResult.Err -> r
            }
        }

        /** Reordena «a continuación» con la revisión base del último GET. */
        suspend fun reorder(order: List<Long>): ApiResult<QueueState> {
            val body = ReorderQueueBody(_queue.value.revision, order)
            return when (val r = safeCall { api.reorderQueue(body) }) {
                is ApiResult.Ok -> {
                    publish(r.value.queue)
                    ApiResult.Ok(_queue.value)
                }
                is ApiResult.Err -> {
                    if (r.error is DomainError.Conflict) load()
                    r
                }
            }
        }

        /** Descarta el estado de la cuenta anterior. */
        fun reset() {
            _queue.value = QueueState()
        }

        /** Publica una cola recibida de otra llamada (p. ej. reproducir una lista). */
        fun applyQueue(queue: PodcastQueue): QueueState {
            publish(queue)
            return _queue.value
        }

        private fun publish(queue: PodcastQueue) {
            _queue.value =
                QueueState(
                    revision = queue.revision,
                    items = queue.items.distinctBy { it.id },
                    limit = queue.limit,
                    current = queue.current,
                )
        }
    }

package com.izquierdojl.tolocharadio.domain.podcasts

import android.util.Log
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.core.session.SessionManager
import com.izquierdojl.tolocharadio.core.session.SessionState
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.data.repo.EpisodesRepo
import com.izquierdojl.tolocharadio.data.repo.QueueRepo
import com.izquierdojl.tolocharadio.data.repo.SystemRepo
import com.izquierdojl.tolocharadio.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** Cadencia de consulta en primer plano (ms). */
const val CURRENT_EPISODE_POLL_MS = 30_000L

private const val TAG = "CurrentEpisodeSync"

/** Reproductor que se mantiene al día con el servidor. */
interface SyncTarget {
    /** `true` mientras no deba consultarse (cuenta sin servidor válido). */
    val syncSuspended: Boolean

    fun snapshot(): PlayerSnapshot

    /** Programa ya cargado con ese id, para no volver a pedirlo. */
    fun loadedPodcast(podcastId: Long): PodcastSummary?

    /** Carga en pausa el episodio en reproducción del servidor. */
    fun restore(
        episode: PodcastEpisode,
        podcast: PodcastSummary?,
    )

    /** Vacía el reproductor sin enviar nada. */
    fun clearFromServer()
}

/**
 * Consulta el episodio en reproducción al pasar a primer plano, al
 * reanudar y cada [CURRENT_EPISODE_POLL_MS] con la sesión lista, y aplica
 * [CurrentEpisodeSyncPolicy] (spec 0063, FR-007–FR-013). Un fallo no
 * cambia nada ni se muestra.
 *
 * Hilos: hilo principal.
 */
@Singleton
@Suppress("LongParameterList")
class CurrentEpisodeSynchronizer
    @Inject
    constructor(
        private val queue: QueueRepo,
        private val episodes: EpisodesRepo,
        private val system: SystemRepo,
        private val session: SessionManager,
        private val publisher: CurrentEpisodePublisher,
        @ApplicationScope private val scope: CoroutineScope,
    ) {
        private var loop: Job? = null
        private var inFlight = false

        /** Inicia las consultas periódicas mientras la app esté visible. */
        fun onForeground(target: SyncTarget) {
            loop?.cancel()
            loop =
                scope.launch(Dispatchers.Main.immediate) {
                    session.state
                        .map { it == SessionState.Ready }
                        .distinctUntilChanged()
                        .collectLatest { ready ->
                            while (ready) {
                                sync(target)
                                delay(CURRENT_EPISODE_POLL_MS)
                            }
                        }
                }
        }

        /** Consulta inmediata al reanudar. */
        fun onResume(target: SyncTarget) {
            if (loop?.isActive != true || session.state.value != SessionState.Ready) return
            scope.launch(Dispatchers.Main.immediate) { sync(target) }
        }

        /** Detiene las consultas al pasar a segundo plano. */
        fun onBackground() {
            loop?.cancel()
            loop = null
        }

        private suspend fun sync(target: SyncTarget) {
            if (inFlight || target.syncSuspended) return
            val before = target.snapshot()
            if (!CurrentEpisodeSyncPolicy.canSync(before)) return
            inFlight = true
            try {
                if (podcastsEnabled()) query(target, before)
            } finally {
                inFlight = false
            }
        }

        private suspend fun podcastsEnabled(): Boolean {
            val capabilities = system.podcastCapabilities() as? ApiResult.Ok
            return capabilities?.value?.podcasts == true
        }

        private suspend fun query(
            target: SyncTarget,
            before: PlayerSnapshot,
        ) {
            val result =
                when (val r = queue.loadCurrent()) {
                    is ApiResult.Ok -> r.value
                    is ApiResult.Err -> {
                        if (r.error is DomainError.NotFound) publisher.markUnsupported()
                        log("current", r.error)
                        return
                    }
                }
            publisher.markSupported()
            if (result.revision != queue.queue.value.revision) queue.load()
            if (!isUnchanged(target, before)) return
            when (val action = CurrentEpisodeSyncPolicy.decide(target.snapshot(), result.current)) {
                SyncAction.None -> Unit
                SyncAction.Clear -> target.clearFromServer()
                is SyncAction.Replace -> replace(target, before, action.episode)
            }
        }

        private suspend fun replace(
            target: SyncTarget,
            before: PlayerSnapshot,
            episode: PodcastEpisode,
        ) {
            val podcast =
                target.loadedPodcast(episode.podcastId)
                    ?: when (val r = episodes.detail(episode.podcastId)) {
                        is ApiResult.Ok -> r.value
                        is ApiResult.Err -> {
                            log("podcast", r.error)
                            return
                        }
                    }
            if (isUnchanged(target, before)) target.restore(episode, podcast)
        }

        private fun isUnchanged(
            target: SyncTarget,
            before: PlayerSnapshot,
        ): Boolean = !target.syncSuspended && CurrentEpisodeSyncPolicy.isUnchanged(before, target.snapshot())

        /** Sin PII: solo la operación y el tipo de error. */
        private fun log(
            operation: String,
            error: DomainError,
        ) {
            Log.w(TAG, "op=$operation error=${error.javaClass.simpleName}")
        }
    }

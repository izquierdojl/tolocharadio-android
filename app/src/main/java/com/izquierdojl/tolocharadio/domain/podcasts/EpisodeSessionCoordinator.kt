package com.izquierdojl.tolocharadio.domain.podcasts

import android.util.Log
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.userMessage
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.data.repo.EpisodesRepo
import com.izquierdojl.tolocharadio.data.repo.ProgressRepo
import com.izquierdojl.tolocharadio.data.repo.QueueRepo
import com.izquierdojl.tolocharadio.data.repo.QueueState
import com.izquierdojl.tolocharadio.di.ApplicationScope
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodePlaybackController.State
import com.izquierdojl.tolocharadio.domain.servers.AccountChangeOutcome
import com.izquierdojl.tolocharadio.domain.servers.ActiveAccountListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/** Reporte periódico de progreso mientras suena (research D4, ms). */
private const val PROGRESS_REPORT_MS = 30_000L

/** Espera máxima a los envíos propios antes de cambiar de cuenta (ms). */
private const val ACCOUNT_FLUSH_TIMEOUT_MS = 3_000L

/** Milisegundos por segundo. */
private const val MS_PER_SEC = 1_000L

private const val TAG = "EpisodeSession"

/** Episodio que muestra el reproductor, esté sonando, en pausa o resolviéndose. */
data class LoadedEpisode(
    val episode: PodcastEpisode,
    val podcast: PodcastSummary?,
    /** Se está obteniendo la fuente o el siguiente episodio. */
    val resolving: Boolean = false,
    val message: String? = null,
)

/**
 * Dueño del episodio cargado (spec 0063): reproduce, restaura, informa el
 * progreso solo ante cambios, publica el episodio en reproducción, separa
 * cerrar de parar y avanza al terminar.
 *
 * Vive en el ámbito de la aplicación para no depender de que la interfaz
 * esté visible (FR-019): reacciona a los cambios de estado del
 * [EpisodePlaybackController], vengan de la app, la notificación o los
 * auriculares.
 *
 * Hilos: todas las funciones se llaman desde el hilo principal. Los errores
 * de red no lanzan: dejan el progreso sin confirmar para reintentarlo.
 */
@Singleton
@Suppress("TooManyFunctions", "LongParameterList", "LargeClass")
class EpisodeSessionCoordinator
    @Inject
    constructor(
        private val controller: EpisodePlaybackController,
        private val progress: ProgressRepo,
        private val queue: QueueRepo,
        private val episodes: EpisodesRepo,
        private val resolve: ResolveEpisodePlaybackUseCase,
        private val loadProgress: LoadEpisodeProgressUseCase,
        private val writes: EpisodeWriteQueue,
        private val publisher: CurrentEpisodePublisher,
        private val synchronizer: CurrentEpisodeSynchronizer,
        private val radio: RadioOccupancy,
        @ApplicationScope private val scope: CoroutineScope,
    ) : SyncTarget,
        ActiveAccountListener {
        /** Episodio cuyo progreso se está siguiendo. */
        private class Current(
            val session: ListenSession,
            val episode: PodcastEpisode,
            val podcast: PodcastSummary?,
            /**
             * `false` si la sesión empezó sin conocer la posición guardada:
             * informar la pisaría (spec 0064, FR-015).
             */
            val reports: Boolean = true,
        )

        private val _loaded = MutableStateFlow<LoadedEpisode?>(null)
        val loaded: StateFlow<LoadedEpisode?> = _loaded.asStateFlow()

        private val _ownsPlayer = MutableStateFlow(false)

        /** `true` mientras un episodio ocupa el reproductor compartido. */
        val ownsPlayer: StateFlow<Boolean> = _ownsPlayer.asStateFlow()

        private val _rate = MutableStateFlow(1f)

        /** Velocidad elegida para los episodios. */
        val rate: StateFlow<Float> = _rate.asStateFlow()

        private var current: Current? = null
        private var startJob: Job? = null
        private var ticker: Job? = null
        private var actions = 0L

        /** Hay un tramo de escucha abierto (ya publicado). */
        private var listening = false
        private var pausedPositionMs: Long? = null

        /** `true` mientras cambia la cuenta: no se escribe nada. */
        private var held = false

        override val syncSuspended: Boolean get() = held || publisher.suspended

        init {
            scope.launch(Dispatchers.Main.immediate) {
                controller.state.collect(::onControllerState)
            }
            scope.launch(Dispatchers.Main.immediate) {
                controller.events.collect(::onControllerEvent)
            }
        }

        /**
         * Reproduce [episode] desde su posición reanudable. Si ya es el
         * cargado, lo reanuda donde estaba.
         */
        fun play(
            episode: PodcastEpisode,
            podcast: PodcastSummary?,
        ) {
            val shown = _loaded.value
            if (shown?.episode?.id == episode.id) {
                if (!shown.resolving) resume()
                return
            }
            actions++
            startFromList(episode, podcast)
        }

        /** Reanuda el episodio cargado; en error equivale a reintentar. */
        fun resume() {
            val shown = _loaded.value ?: return
            if (shown.resolving) return
            actions++
            if (current?.episode?.id != shown.episode.id) {
                startFromList(shown.episode, shown.podcast)
                return
            }
            val state = controller.state.value
            if (state is State.Cued) {
                _loaded.value = shown.copy(resolving = true, message = null)
                startJob = scope.launch(Dispatchers.Main.immediate) { startCued(state) }
            } else {
                takePlayer()
                controller.resume()
            }
        }

        fun pause() {
            actions++
            controller.pause()
        }

        fun toggle() {
            if ((controller.state.value as? State.Active)?.playing == true) pause() else resume()
        }

        fun seekTo(positionMs: Long) {
            actions++
            controller.seekTo(positionMs)
            flush()
        }

        fun setRate(value: Float) {
            _rate.value = value
            controller.setRate(value)
        }

        fun clearMessage() {
            _loaded.value = _loaded.value?.copy(message = null)
        }

        /**
         * Cierre pedido por el usuario: guarda la posición, vacía el
         * reproductor y libera el episodio en reproducción (FR-020).
         */
        fun dismiss() {
            val shown = _loaded.value ?: return
            actions++
            flush()
            clearPlayer()
            publisher.release(shown.episode.id)
        }

        /**
         * Parada externa o temporizador de sueño: guarda la posición y deja el
         * episodio cargado en pausa, sin liberarlo (FR-021).
         */
        fun interrupt() {
            if (_loaded.value == null) return
            actions++
            startJob?.cancel()
            val playing = current
            val state = controller.state.value
            if (playing == null || state is State.Idle) {
                clearPlayer()
                return
            }
            if (state is State.Cued) {
                _loaded.value = _loaded.value?.copy(resolving = false)
                return
            }
            flush()
            val position = controller.positionMs()
            val duration = durationOf(state) ?: playing.session.lastDurationMs
            pausedPositionMs = position
            _loaded.value = LoadedEpisode(playing.episode, playing.podcast)
            _ownsPlayer.value = false
            controller.cue(playing.episode, playing.podcast, position, _rate.value, duration)
        }

        /** La radio toma el reproductor: guarda la posición sin liberar. */
        fun handOverToRadio() {
            actions++
            startJob?.cancel()
            flush()
            forget()
            _loaded.value = null
            _ownsPlayer.value = false
            controller.stop()
        }

        /**
         * Quita [episodeId] de la cola; si está cargado, antes guarda su
         * posición y lo descarga (FR-029).
         */
        suspend fun removeFromQueue(episodeId: Long): ApiResult<QueueState> {
            if (_loaded.value?.episode?.id == episodeId || current?.episode?.id == episodeId) {
                actions++
                flush()
                clearPlayer()
            }
            // En la misma cadena que los registros para que uno pendiente no
            // vuelva a ponerlo en reproducción.
            return writes.submit { queue.remove(episodeId) }.await()
        }

        fun onForeground() = synchronizer.onForeground(this)

        fun onResume() = synchronizer.onResume(this)

        fun onBackground() {
            synchronizer.onBackground()
            flush(background = true)
        }

        override fun snapshot(): PlayerSnapshot {
            val shown = _loaded.value
            val state = controller.state.value
            val positionMs =
                if (owns(state)) controller.positionMs() else current?.session?.lastPositionMs ?: 0L
            return PlayerSnapshot(
                episodeId = shown?.episode?.id,
                positionSec = positionMs / MS_PER_SEC,
                audioActive = shown?.resolving == true || state.isAudioActive(),
                radioLoaded = shown == null && radio.isStationLoaded(),
                pendingWrites = writes.pending > 0,
                actions = actions,
                knownProgressUpdatedAt = current?.session?.knownProgressUpdatedAt ?: 0L,
            )
        }

        /**
         * Posición en segundos enteros de [episodeId] si es el episodio cargado;
         * `null` si es otro o está al principio (spec 0076). Hilo principal.
         */
        fun positionSecOf(episodeId: Long): Long? {
            val playing = current?.takeIf { it.episode.id == episodeId } ?: return null
            val state = controller.state.value
            val positionMs =
                when {
                    // Con la radio en el reproductor, la posición del controlador no es la del episodio.
                    !owns(state) -> playing.session.lastPositionMs
                    state is State.Cued -> state.positionMs
                    else -> controller.positionMs()
                }
            return (positionMs / MS_PER_SEC).takeIf { it > 0 }
        }

        override fun loadedPodcast(podcastId: Long): PodcastSummary? {
            val podcast = _loaded.value?.podcast
            return podcast?.takeIf { it.id == podcastId }
        }

        override fun restore(
            episode: PodcastEpisode,
            podcast: PodcastSummary?,
        ) {
            startJob?.cancel()
            forget()
            val positionSec = restorePositionSec(episode)
            val positionMs = positionSec * MS_PER_SEC
            val durationMs = (episode.progress?.durationSec ?: episode.durationSec ?: 0L) * MS_PER_SEC
            val session = ListenSession(episode.id, positionSec, episode.progress?.updatedAt ?: 0L)
            current = Current(session, episode, podcast)
            pausedPositionMs = positionMs
            _loaded.value = LoadedEpisode(episode, podcast)
            _ownsPlayer.value = false
            controller.cue(episode, podcast, positionMs, _rate.value, durationMs)
        }

        override fun clearFromServer() {
            actions++
            clearPlayer()
        }

        override suspend fun beforeAccountChange() {
            withContext(Dispatchers.Main.immediate) {
                flush()
                val flushed = withTimeoutOrNull(ACCOUNT_FLUSH_TIMEOUT_MS) { writes.awaitIdle() }
                if (flushed == null) Log.w(TAG, "op=account_flush error=timeout")
                held = true
            }
        }

        override suspend fun afterAccountChange(outcome: AccountChangeOutcome) {
            withContext(Dispatchers.Main.immediate) {
                if (outcome != AccountChangeOutcome.UNCHANGED) {
                    writes.cancelAll()
                    actions++
                    clearPlayer()
                    queue.reset()
                    publisher.reset()
                    publisher.suspended = outcome == AccountChangeOutcome.ACTIVE_REMOVED
                }
                held = false
            }
        }

        /** Arranque desde una lista, la cola o el auto-avance. */
        private fun startFromList(
            episode: PodcastEpisode,
            podcast: PodcastSummary?,
        ) {
            startJob?.cancel()
            val previous = _loaded.value?.takeIf { it.episode.id == current?.episode?.id }
            _loaded.value = LoadedEpisode(episode, podcast, resolving = true)
            startJob =
                scope.launch(Dispatchers.Main.immediate) {
                    val lookup = loadProgress(episode.id)
                    val remote = (lookup as? ApiResult.Ok)?.value
                    val saved = remote ?: episode.progress
                    val source =
                        when {
                            remote != null -> ResumeSource.REMOTE
                            saved != null -> ResumeSource.EMBEDDED
                            else -> ResumeSource.NONE
                        }
                    val resume = resumePoint(episode.id, saved, episode.durationSec, source)
                    when (val r = resolve(episode)) {
                        is ApiResult.Ok -> {
                            flush()
                            forget()
                            val session =
                                ListenSession(episode.id, resume.positionSec, saved?.updatedAt ?: 0L)
                            val positionUnknown =
                                r.value.local && lookup is ApiResult.Err && episode.progress == null
                            current = Current(session, episode, podcast, reports = !positionUnknown)
                            _loaded.value = LoadedEpisode(episode, podcast)
                            takePlayer()
                            controller.play(r.value, episode, podcast, resume.positionMs, _rate.value)
                        }
                        is ApiResult.Err -> {
                            val message = r.error.userMessage()
                            // Si otro episodio sigue cargado, se conserva a la vista.
                            _loaded.value =
                                previous?.copy(resolving = false, message = message)
                                    ?: LoadedEpisode(episode, podcast, message = message)
                        }
                    }
                }
        }

        /** Obtiene la fuente del episodio cargado en pausa y continúa. */
        private suspend fun startCued(cued: State.Cued) {
            val playing = current ?: return
            when (val r = resolve(playing.episode)) {
                is ApiResult.Ok -> {
                    // La posición puede haber cambiado mientras llegaba la fuente.
                    val position = (controller.state.value as? State.Cued)?.positionMs ?: cued.positionMs
                    _loaded.value = LoadedEpisode(playing.episode, playing.podcast)
                    takePlayer()
                    controller.play(r.value, playing.episode, playing.podcast, position, _rate.value)
                }
                is ApiResult.Err ->
                    _loaded.value =
                        _loaded.value?.copy(resolving = false, message = r.error.userMessage())
            }
        }

        private fun takePlayer() {
            radio.release()
            _ownsPlayer.value = true
        }

        private fun onControllerState(state: State) {
            val playing = current ?: return
            val id = playing.episode.id
            when (state) {
                is State.Active ->
                    if (state.episode.id != id) {
                        Unit
                    } else if (state.playing) {
                        playing.session.sample(state.positionMs, state.durationMs, playing = true)
                        if (!listening) startListening(playing)
                    } else {
                        onStopped(playing, state.positionMs, state.durationMs)
                    }
                is State.Cued ->
                    if (state.episode.id == id) onStopped(playing, state.positionMs, state.durationMs)
                is State.Error ->
                    if (state.episode.id == id) {
                        onStopped(playing, state.positionMs, playing.session.lastDurationMs)
                    }
                // Reconectando o cargando: el tramo de escucha sigue abierto.
                else -> Unit
            }
        }

        private fun onControllerEvent(event: EpisodePlayerEvent) {
            when (event) {
                is EpisodePlayerEvent.Ended -> onEnded(event.episodeId, event.durationSec)
                is EpisodePlayerEvent.StoppedExternally ->
                    if (current?.episode?.id == event.episodeId) interrupt()
                is EpisodePlayerEvent.Failed -> Unit
            }
        }

        private fun startListening(playing: Current) {
            listening = true
            pausedPositionMs = null
            val id = playing.episode.id
            val stillPlaying = { listening && current === playing }
            if (!held) publisher.publish(id, stillPlaying)
            ticker?.cancel()
            ticker =
                scope.launch(Dispatchers.Main.immediate) {
                    while (current === playing) {
                        delay(PROGRESS_REPORT_MS)
                        if ((controller.state.value as? State.Active)?.playing != true) continue
                        if (!held) publisher.retry(id, stillPlaying)
                        flush()
                    }
                }
        }

        /** Pausa, error o salto en pausa: guarda la posición si cambió. */
        private fun onStopped(
            playing: Current,
            positionMs: Long,
            durationMs: Long,
        ) {
            if (listening) {
                playing.session.sample(positionMs, durationMs, playing = false, closing = true)
                listening = false
                ticker?.cancel()
                publisher.cancelRetry()
                flush()
            } else if (positionMs != pausedPositionMs) {
                flush()
            }
            pausedPositionMs = positionMs
        }

        /** Envía el progreso si cambió desde el último envío. */
        private fun flush(background: Boolean = false) {
            val playing = current ?: return
            if (held || !playing.reports) return
            val state = controller.state.value
            val owns = owns(state)
            val report =
                playing.session.nextReport(
                    positionMs = if (owns) controller.positionMs() else playing.session.lastPositionMs,
                    durationMs =
                        durationOf(state)?.takeIf { owns && it > 0L } ?: playing.session.lastDurationMs,
                    playing = owns && (state as? State.Active)?.playing == true,
                ) ?: return
            send(playing.session, report, background)
        }

        private fun send(
            session: ListenSession,
            report: ProgressReport,
            background: Boolean,
        ) {
            writes.submit {
                val snapshot = report.snapshot
                val result =
                    if (background) {
                        progress.keepalive(
                            episodeId = report.episodeId,
                            sessionId = report.sessionId,
                            sequence = report.sequence,
                            positionSec = snapshot.positionSec,
                            listenedMs = snapshot.listenedMs,
                            durationSec = report.durationSec,
                        )
                    } else {
                        progress.report(
                            episodeId = report.episodeId,
                            sessionId = report.sessionId,
                            sequence = report.sequence,
                            positionSec = snapshot.positionSec,
                            listenedMs = snapshot.listenedMs,
                            durationSec = report.durationSec,
                            completed = if (snapshot.completed) true else null,
                        )
                    }
                when (result) {
                    is ApiResult.Ok -> session.confirm(report, result.value.updatedAt)
                    is ApiResult.Err -> {
                        session.reject(report)
                        Log.w(TAG, "op=progress error=${result.error.javaClass.simpleName}")
                    }
                }
            }
        }

        /**
         * Final natural: completa, quita el terminado y sigue con la cola que
         * devuelve el servidor (FR-024).
         */
        private fun onEnded(
            episodeId: Long,
            durationSec: Long,
        ) {
            val ended = current?.takeIf { it.episode.id == episodeId } ?: return
            val durationMs = durationSec * MS_PER_SEC
            if (!held && ended.reports) {
                ended.session
                    .nextReport(durationMs, durationMs, playing = false, completed = true)
                    ?.let { send(ended.session, it, background = false) }
            }
            forget()
            val removal = writes.submit { queue.remove(episodeId) }
            val shown = _loaded.value
            // Si ya se está cargando otro, no hay nada que avanzar.
            if (shown?.episode?.id != episodeId) return
            _loaded.value = shown.copy(resolving = true)
            val stamp = actions
            startJob =
                scope.launch(Dispatchers.Main.immediate) {
                    val result = removal.await()
                    if (actions != stamp) return@launch
                    val next =
                        (result as? ApiResult.Ok)?.value?.let { nextQueueEpisode(it.items, episodeId) }
                    if (next == null) {
                        clearPlayer()
                        return@launch
                    }
                    val podcast =
                        ended.podcast?.takeIf { it.id == next.podcastId }
                            ?: (episodes.detail(next.podcastId) as? ApiResult.Ok)?.value
                    if (actions == stamp) startFromList(next, podcast)
                }
        }

        /** Deja de seguir el episodio actual sin enviar nada. */
        private fun forget() {
            current = null
            listening = false
            pausedPositionMs = null
            ticker?.cancel()
            publisher.cancelRetry()
        }

        /** Vacía el reproductor sin enviar nada. */
        private fun clearPlayer() {
            // Se mira antes de soltar el estado: si la radio suena, no se toca.
            val occupied = _ownsPlayer.value || controller.state.value !is State.Idle
            startJob?.cancel()
            forget()
            _loaded.value = null
            _ownsPlayer.value = false
            if (occupied) controller.stop()
        }

        private fun owns(state: State): Boolean = state.episodeId() == current?.episode?.id && current != null

        private fun durationOf(state: State): Long? =
            when (state) {
                is State.Active -> state.durationMs
                is State.Cued -> state.durationMs
                else -> null
            }
    }

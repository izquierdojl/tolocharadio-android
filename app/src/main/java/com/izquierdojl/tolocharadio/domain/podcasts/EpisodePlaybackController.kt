package com.izquierdojl.tolocharadio.domain.podcasts

import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.izquierdojl.tolocharadio.cast.CastPlayerManager
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.ConnectivityMonitor
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.di.ApplicationScope
import com.izquierdojl.tolocharadio.domain.playback.ContentKind
import com.izquierdojl.tolocharadio.domain.playback.RecoveryPolicy
import com.izquierdojl.tolocharadio.feature.player.EpisodeMediaSourceFactory
import com.izquierdojl.tolocharadio.feature.player.PlaybackClock
import com.izquierdojl.tolocharadio.feature.player.PlaybackEngine
import com.izquierdojl.tolocharadio.feature.player.PlaybackErrorClassifier
import com.izquierdojl.tolocharadio.feature.player.VoiceBoostController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** Intervalo de muestreo de posición del episodio en curso (ms). */
private const val POSITION_POLL_MS = 1_000L

/** Milisegundos por segundo. */
private const val MS_PER_SEC = 1_000L

/** Cadencia de comprobación del player durante una reconexión (ms). */
private const val READY_POLL_MS = 100L

/** Hueco de eventos pendientes sin bloquear al player. */
private const val EVENT_BUFFER = 4

/** Eventos del controlador VOD hacia el coordinador. */
sealed interface EpisodePlayerEvent {
    data class Ended(val episodeId: Long, val durationSec: Long) : EpisodePlayerEvent

    data class Failed(val episodeId: Long, val message: String) : EpisodePlayerEvent

    /** Alguien ajeno al controlador detuvo el player (mando externo, servicio). */
    data class StoppedExternally(val episodeId: Long, val positionMs: Long) : EpisodePlayerEvent
}

/** Episodio del estado, o null si no hay ninguno. */
fun EpisodePlaybackController.State.episodeId(): Long? =
    when (this) {
        EpisodePlaybackController.State.Idle -> null
        is EpisodePlaybackController.State.Loading -> episode.id
        is EpisodePlaybackController.State.Active -> episode.id
        is EpisodePlaybackController.State.WaitingForNetwork -> episode.id
        is EpisodePlaybackController.State.Reconnecting -> episode.id
        is EpisodePlaybackController.State.Error -> episode.id
        is EpisodePlaybackController.State.Cued -> episode.id
    }

/** Hay audio sonando, preparándose o recuperándose (local o Cast). */
fun EpisodePlaybackController.State.isAudioActive(): Boolean =
    when (this) {
        is EpisodePlaybackController.State.Loading,
        is EpisodePlaybackController.State.WaitingForNetwork,
        is EpisodePlaybackController.State.Reconnecting,
        -> true
        is EpisodePlaybackController.State.Active -> playing
        else -> false
    }

/**
 * Pilota el reproductor para episodios (research D10): fichero finito
 * con URL firmada o archivo local, sin reconexión live.
 *
 * Un fallo de red en streaming no es terminal: el controlador espera a que
 * vuelva la conectividad y reintenta en la última posición conocida con el
 * presupuesto de [RecoveryPolicy] (bug 0057).
 *
 * Emite al receptor cuando hay sesión Cast (misma política que la
 * radio, T042). Una suspensión no lo devuelve al móvil, porque el receptor
 * sigue sonando; si la sesión termina, queda en local en la última posición
 * conocida, sonando solo si el usuario la paró (bug 0074). La radio y los episodios nunca suenan a
 * la vez: quien arranca corta al otro (PlayerViewModel ↔ [stopExternal]).
 */
@Singleton
@Suppress("TooManyFunctions", "LongParameterList")
class EpisodePlaybackController
    @Inject
    constructor(
        private val engine: PlaybackEngine,
        private val cast: CastPlayerManager,
        private val episodeSources: EpisodeMediaSourceFactory,
        private val episodePrefetch: EpisodePrefetch,
        private val voiceBoost: VoiceBoostController,
        private val connectivity: ConnectivityMonitor,
        private val resolve: ResolveEpisodePlaybackUseCase,
        private val clock: PlaybackClock,
        @ApplicationScope private val scope: CoroutineScope,
    ) {
        /** Estado observable del VOD. */
        sealed interface State {
            data object Idle : State

            data class Loading(val episode: PodcastEpisode) : State

            data class Active(
                val episode: PodcastEpisode,
                val podcast: PodcastSummary?,
                val playing: Boolean,
                val positionMs: Long,
                val durationMs: Long,
                val rate: Float,
                val local: Boolean,
                val casting: Boolean,
            ) : State

            /** Sin red: espera indefinida (no consume intentos) hasta recuperarla. */
            data class WaitingForNetwork(
                val episode: PodcastEpisode,
                val podcast: PodcastSummary?,
                val positionMs: Long,
            ) : State

            /** Con red: reconectando en la posición guardada. */
            data class Reconnecting(
                val episode: PodcastEpisode,
                val podcast: PodcastSummary?,
                val positionMs: Long,
                val attempt: Int,
                val maxAttempts: Int,
            ) : State

            data class Error(
                val episode: PodcastEpisode,
                val podcast: PodcastSummary?,
                val positionMs: Long,
                val rate: Float,
                val message: String,
            ) : State

            /**
             * Cargado en pausa sin fuente (spec 0063): restaurado de otro
             * dispositivo o tras una parada que no lo libera. No ocupa el
             * player ni crea notificación.
             */
            data class Cued(
                val episode: PodcastEpisode,
                val podcast: PodcastSummary?,
                val positionMs: Long,
                val durationMs: Long,
                val rate: Float,
            ) : State
        }

        private val _state = MutableStateFlow<State>(State.Idle)
        val state: StateFlow<State> = _state.asStateFlow()

        private val _events = MutableSharedFlow<EpisodePlayerEvent>(extraBufferCapacity = EVENT_BUFFER)
        val events: SharedFlow<EpisodePlayerEvent> = _events.asSharedFlow()

        private val policy = RecoveryPolicy()
        private var pollJob: Job? = null
        private var recoveryJob: Job? = null
        private var finalized = false
        private var userPaused = false
        private var listenedPlayer: Player? = null
        private var lastSource: EpisodePlaybackSource? = null
        private var lastEpisode: PodcastEpisode? = null
        private var lastPodcast: PodcastSummary? = null
        private var lastRate: Float = 1f
        private var lastPositionMs: Long = 0L
        private var pendingReload = false

        /** El episodio actual aún no se ha enviado al receptor (sesión suspendida). */
        private var pendingSend = false

        /** El receptor llegó a cargar el episodio actual: un final previo no es suyo. */
        private var remoteStarted = false

        /** Se perdió el receptor mientras sonaba: al volver a conectar, continúa. */
        private var lostWhilePlaying = false

        /** `true` cuando un episodio ocupa el player (la radio debe ignorar eventos). */
        fun isEpisodeActive(): Boolean = _state.value.let { it !is State.Idle && it !is State.Cued }

        private val listener =
            object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        Player.STATE_BUFFERING, Player.STATE_READY -> remoteStarted = cast.isCastActive
                        Player.STATE_ENDED -> onEnded()
                        Player.STATE_IDLE -> onPlayerIdle()
                        else -> Unit
                    }
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    val failed = _state.value as? State.Error ?: return
                    if (isPlaying) {
                        userPaused = false
                        recovered(failed.episode, failed.podcast, knownPosition())
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (finalized || userPaused || recoveryJob?.isActive == true) return
                    val episode = lastEpisode ?: return
                    // Sin PII: solo código y tipo de causa para diagnóstico.
                    Log.e(
                        "EpisodePlayback",
                        "code=${error.errorCode} cause=${error.cause?.javaClass?.simpleName}",
                    )
                    val position = knownPosition()
                    if (!shouldRecover(error)) {
                        fail(episode, position, "No se pudo reproducir el episodio.")
                        return
                    }
                    startRecovery(position)
                }

                override fun onPlayWhenReadyChanged(
                    playWhenReady: Boolean,
                    reason: Int,
                ) {
                    if (playWhenReady) {
                        // Reanudado desde la notificación, los auriculares o el receptor.
                        if ((_state.value as? State.Active)?.playing == false) this@EpisodePlaybackController.resume()
                    } else if (reason != Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
                        // Usuario, pérdida de foco, auriculares desconectados o receptor.
                        userPaused = true
                        episodePrefetch.stop()
                        cancelRecovery()
                        markPaused()
                        reattach()
                    }
                }
            }

        init {
            // El player exige el hilo main (Media3): tanto la escucha de
            // desconexiones Cast como el muestreo corren confinados a Main.
            scope.launch(Dispatchers.Main.immediate) {
                cast.connectionState.collect {
                    val current = _state.value as? State.Active ?: return@collect
                    when {
                        cast.isCastConnected && !current.casting -> handOffToCast(current)
                        cast.isCastConnected && pendingSend -> sendToCast(current)
                        !cast.isCastActive && current.casting -> resumeLocally(current)
                    }
                }
            }
        }

        /** Reproduce desde `startMs` con la velocidad dada. */
        @OptIn(UnstableApi::class)
        fun play(
            source: EpisodePlaybackSource,
            episode: PodcastEpisode,
            podcast: PodcastSummary?,
            startMs: Long,
            rate: Float,
        ) {
            finalized = false
            userPaused = false
            pendingReload = false
            pendingSend = false
            remoteStarted = false
            lostWhilePlaying = false
            cancelRecovery()
            stopTicker()
            lastSource = source
            lastEpisode = episode
            lastPodcast = podcast
            lastRate = rate
            lastPositionMs = startMs
            _state.value = State.Loading(episode)
            val casting = cast.isCastActive
            voiceBoost.setEpisodeActive(true)
            voiceBoost.setCastConnected(casting)
            if (casting) {
                if (cast.isCastConnected) {
                    cast.connectToEpisode(source.uri, episode.title, podcast?.title, startMs)
                } else {
                    // Suspendida: se envía cuando el receptor vuelva.
                    pendingSend = true
                }
                attach(activePlayer())
            } else {
                engine.ensureKind(ContentKind.VOD)
                loadLocally(source, episode, podcast, startMs)
                episodePrefetch.start(source, episode.id, startMs)
            }
            applyRate(rate, casting)
            activePlayer().playWhenReady = true
            _state.value =
                State.Active(episode, podcast, playing = true, startMs, durationOf(), rate, source.local, casting)
            startTicker()
        }

        /**
         * Carga [episode] en pausa sin fuente ([State.Cued]), soltando antes
         * la anterior para que ningún mando externo pueda reanudarla.
         */
        fun cue(
            episode: PodcastEpisode,
            podcast: PodcastSummary?,
            positionMs: Long,
            rate: Float,
            durationMs: Long = knownDurationMs(episode),
        ) {
            if (isEpisodeActive()) releaseEngine()
            finish(positionMs)
            _state.value =
                State.Cued(episode, podcast, positionMs.coerceAtLeast(0), durationMs, rate)
        }

        fun pause() {
            if (_state.value is State.Cued) return
            userPaused = true
            lostWhilePlaying = false
            episodePrefetch.stop()
            cancelRecovery()
            markPaused()
            activePlayer().playWhenReady = false
            cast.deferPlayWhenReady(false)
            reattach()
        }

        /**
         * Reanuda. Si el episodio quedó en [State.Error], reintenta desde la
         * última posición conocida con la misma fuente (botón play = reintentar).
         */
        fun resume() {
            // Sin fuente no hay nada que reanudar: la resuelve el coordinador.
            if (_state.value is State.Cued) return
            userPaused = false
            lostWhilePlaying = false
            val source = lastSource
            val episode = lastEpisode
            val failed = _state.value as? State.Error
            val retry = pendingReload || failed != null
            if (retry && source != null && episode != null) {
                val position = failed?.positionMs ?: knownPosition()
                play(source, episode, failed?.podcast ?: lastPodcast, position, failed?.rate ?: lastRate)
                return
            }
            reattach()
            // El estado va antes que el player: su listener ya lo ve reproduciendo.
            val paused = _state.value as? State.Active
            if (paused != null) _state.value = paused.copy(playing = true)
            activePlayer().playWhenReady = true
            cast.deferPlayWhenReady(true)
            if (paused != null && !paused.playing) {
                startTicker()
                lastSource?.let { episodePrefetch.start(it, paused.episode.id, knownPosition()) }
            }
        }

        fun seekTo(positionMs: Long) {
            val position = positionMs.coerceAtLeast(0)
            val cued = _state.value as? State.Cued
            if (cued != null) {
                _state.value = cued.copy(positionMs = clampTo(position, cued.durationMs))
                return
            }
            // Suspendida, el receptor no puede atender el salto: no se finge.
            if (cast.isCastActive && !cast.isCastConnected && !pendingSend) return
            lastPositionMs = position
            activePlayer().seekTo(position)
            syncPosition()
        }

        fun skip(deltaMs: Long) {
            val from = (_state.value as? State.Cued)?.positionMs ?: activePlayer().currentPosition
            seekTo(from + deltaMs)
        }

        /**
         * Velocidad: se aplica al motor local; emitiendo se conserva
         * y se aplica al volver a local.
         */
        fun setRate(rate: Float) {
            val value = rate.coerceIn(1f, 2f)
            lastRate = value
            val cued = _state.value as? State.Cued
            if (cued != null) {
                _state.value = cued.copy(rate = value)
                return
            }
            if (!((_state.value as? State.Active)?.casting == true)) {
                engine.player.setPlaybackSpeed(value)
            }
            (_state.value as? State.Active)?.let { _state.value = it.copy(rate = value) }
        }

        /** Posición actual validada (0 si no hay nada cargado). */
        fun positionMs(): Long =
            when (val current = _state.value) {
                State.Idle -> 0
                is State.Cued -> current.positionMs
                else -> knownPosition()
            }

        /**
         * Corte externo (la radio toma el reproductor): finaliza el
         * seguimiento y devuelve la última posición sin tocar el motor.
         */
        fun stopExternal(): Long = finish(positionMs())

        /**
         * Detiene el motor activo, descarta su contenido y finaliza. En
         * [State.Cued] no hay motor que detener.
         */
        fun stop(): Long {
            val position = positionMs()
            if (_state.value !is State.Cued) releaseEngine()
            return finish(position)
        }

        /**
         * Para el motor y descarta su contenido. La escucha se suelta antes
         * para no tomarlo por una parada externa.
         */
        private fun releaseEngine() {
            finalized = true
            detach()
            activePlayer().stop()
            activePlayer().clearMediaItems()
            cast.deferStop()
        }

        private fun finish(position: Long): Long {
            finalized = true
            userPaused = true
            pendingReload = false
            pendingSend = false
            lostWhilePlaying = false
            episodePrefetch.stop()
            cancelRecovery()
            stopTicker()
            detach()
            _state.value = State.Idle
            lastSource = null
            lastEpisode = null
            lastPodcast = null
            voiceBoost.setEpisodeActive(false)
            return position
        }

        private fun activePlayer(): Player = cast.activePlayer

        private fun attach(player: Player) {
            if (listenedPlayer === player) return
            detach()
            player.addListener(listener)
            listenedPlayer = player
        }

        private fun detach() {
            listenedPlayer?.removeListener(listener)
            listenedPlayer = null
        }

        private fun reattach() {
            if (_state.value is State.Idle || _state.value is State.Cued) return
            if (cast.isCastActive) attach(activePlayer()) else attach(engine.player)
        }

        private fun markPaused() {
            when (val current = _state.value) {
                is State.WaitingForNetwork ->
                    _state.value =
                        stateFrom(current.episode, current.podcast, current.positionMs, playing = false)
                is State.Reconnecting ->
                    _state.value =
                        stateFrom(current.episode, current.podcast, current.positionMs, playing = false)
                is State.Active ->
                    _state.value = current.copy(playing = false, positionMs = knownPosition())
                else -> Unit
            }
        }

        private fun applyRate(
            rate: Float,
            casting: Boolean,
        ) {
            if (!casting) engine.player.setPlaybackSpeed(rate.coerceIn(1f, 2f))
        }

        /**
         * Pasa al receptor el episodio que estaba en local al conectar, desde su
         * posición y respetando la pausa (spec 011 FR-004, bug 0073).
         */
        private suspend fun handOffToCast(current: State.Active) {
            val local = lastSource ?: return
            // Se suelta antes la escucha: el foco que pide Cast pausa el motor local.
            detach()
            val position = localPosition()
            lastPositionMs = position
            episodePrefetch.stop()
            engine.player.stop()
            engine.player.clearMediaItems()
            voiceBoost.setCastConnected(true)
            val handedOff =
                current.copy(playing = current.playing || lostWhilePlaying, positionMs = position, casting = true)
            lostWhilePlaying = false
            _state.value = handedOff
            sendToCast(handedOff)
        }

        /** Envía al receptor el episodio [current]; si se suspende antes, queda pendiente. */
        private suspend fun sendToCast(current: State.Active) {
            val local = lastSource ?: return
            pendingSend = true
            remoteStarted = false
            // El receptor no puede leer una descarga ni una URL firmada ya vencida.
            val unusable = local.local || resolve.needsRefresh(local, System.currentTimeMillis() / MS_PER_SEC)
            val source = if (unusable) remoteSource(current.episode) else local
            val latest = _state.value as? State.Active
            // Durante la espera pudo cambiar el episodio o terminar la sesión.
            if (latest?.episode?.id != current.episode.id || lastSource !== local || !cast.isCastConnected) return
            pendingSend = false
            if (source == null) {
                fail(current.episode, lastPositionMs, "No se pudo enviar el episodio al dispositivo.")
                return
            }
            lastSource = source
            _state.value = latest.copy(local = false)
            if (cast.isRemoteMedia(source.uri)) {
                remoteStarted = true
                activePlayer().playWhenReady = latest.playing
            } else {
                cast.connectToEpisode(
                    uri = source.uri,
                    title = latest.episode.title,
                    artist = latest.podcast?.title,
                    startMs = lastPositionMs,
                    playWhenReady = latest.playing,
                )
            }
            attach(activePlayer())
            if (latest.playing) startTicker()
        }

        /** Tras horas emitiendo, la URL firmada puede haber vencido. */
        private suspend fun refreshed(
            source: EpisodePlaybackSource,
            episode: PodcastEpisode,
        ): EpisodePlaybackSource {
            if (!resolve.needsRefresh(source, System.currentTimeMillis() / MS_PER_SEC)) return source
            return (resolve(episode) as? ApiResult.Ok)?.value ?: source
        }

        private suspend fun remoteSource(episode: PodcastEpisode): EpisodePlaybackSource? =
            (resolve(episode) as? ApiResult.Ok)?.value?.takeIf { !it.local }

        /** Posición del motor local; a 0 (sin preparar) manda la última conocida. */
        private fun localPosition(): Long = engine.player.currentPosition.takeIf { it > 0 } ?: lastPositionMs

        @OptIn(UnstableApi::class)
        private suspend fun resumeLocally(current: State.Active) {
            val sent = lastSource ?: return
            // Si se vuelve a conectar durante la espera, el episodio sigue sin enviar.
            pendingSend = true
            val source = refreshed(sent, current.episode)
            val latest = _state.value as? State.Active
            if (latest?.episode?.id != current.episode.id || lastSource !== sent || cast.isCastActive) return
            lastSource = source
            // Si el usuario no lo paró, el receptor puede seguir sonando: en pausa.
            val playing = latest.playing && cast.endedByUser
            lostWhilePlaying = latest.playing && !playing
            pendingSend = false
            detach()
            if (!playing) stopTicker()
            engine.ensureKind(ContentKind.VOD)
            loadLocally(source, latest.episode, latest.podcast, latest.positionMs)
            engine.player.setPlaybackSpeed(latest.rate)
            engine.player.playWhenReady = playing
            attach(engine.player)
            voiceBoost.setCastConnected(false)
            _state.value = latest.copy(playing = playing, local = source.local, casting = false)
        }

        private fun onEnded() {
            if (recoveryJob?.isActive == true) return
            val current = (_state.value as? State.Active) ?: return
            if (finalized) return
            finalized = true
            pendingReload = false
            episodePrefetch.stop()
            cancelRecovery()
            stopTicker()
            // El receptor ya descargó el medio al terminar: vale la última duración vista.
            val durationMs =
                durationOf().takeIf { it > 0 }
                    ?: current.durationMs.takeIf { it > 0 }
                    ?: knownDurationMs(current.episode)
            val durationSec = durationMs / MS_PER_SEC
            _events.tryEmit(EpisodePlayerEvent.Ended(current.episode.id, durationSec))
            detach()
            _state.value = State.Idle
            lastSource = null
            lastEpisode = null
            lastPodcast = null
            voiceBoost.setEpisodeActive(false)
        }

        /**
         * El player quedó en reposo sin error y sin que lo pidiera el
         * controlador. Emitiendo, el final de sesión lo gestiona Cast.
         */
        private fun onPlayerIdle() {
            if (cast.isCastActive) {
                endIfRemoteFinished()
                return
            }
            if (finalized || recoveryJob?.isActive == true) return
            if (activePlayer().playerError != null) return
            val current = _state.value as? State.Active ?: return
            _events.tryEmit(EpisodePlayerEvent.StoppedExternally(current.episode.id, knownPosition()))
        }

        /**
         * Final natural en el receptor, que Media3 publica como `IDLE` y nunca
         * como `ENDED`: sin esto la cola no avanza emitiendo (bug 0074).
         */
        private fun endIfRemoteFinished(): Boolean {
            val loaded = remoteStarted && !pendingSend
            if (!loaded || !cast.isCastConnected || !cast.hasRemoteFinished()) return false
            onEnded()
            return true
        }

        private fun knownDurationMs(episode: PodcastEpisode): Long =
            (episode.progress?.durationSec ?: episode.durationSec ?: 0L) * MS_PER_SEC

        private fun clampTo(
            positionMs: Long,
            durationMs: Long,
        ): Long = if (durationMs > 0L) positionMs.coerceAtMost(durationMs) else positionMs

        private fun durationOf(): Long {
            val duration = activePlayer().duration
            return duration.coerceAtLeast(0).takeIf { it != Long.MAX_VALUE } ?: 0
        }

        private fun syncPosition() {
            (_state.value as? State.Active)?.let {
                val position = knownPosition()
                lastPositionMs = position
                episodePrefetch.update(position)
                _state.value = it.copy(positionMs = position, durationMs = durationOf())
            }
        }

        private fun startTicker() {
            pollJob?.cancel()
            pollJob =
                // Main obligatorio: getCurrentPosition/getDuration exigen el hilo de creación.
                scope.launch(Dispatchers.Main.immediate) {
                    while (true) {
                        delay(POSITION_POLL_MS)
                        val current = _state.value as? State.Active ?: return@launch
                        // Pudo terminar con la sesión suspendida, sin evento que lo cuente.
                        if (current.casting && endIfRemoteFinished()) return@launch
                        syncPosition()
                    }
                }
        }

        private fun stopTicker() {
            pollJob?.cancel()
            pollJob = null
        }

        /** Carga en el player local la fuente del episodio desde [positionMs]. */
        @OptIn(UnstableApi::class)
        private fun loadLocally(
            source: EpisodePlaybackSource,
            episode: PodcastEpisode,
            podcast: PodcastSummary?,
            positionMs: Long,
        ) {
            engine.player.setMediaSource(
                episodeSources.create(mediaItemFor(source, episode, podcast), episode.id, source.local),
            )
            engine.player.prepare()
            if (positionMs > 0) engine.player.seekTo(positionMs)
            attach(engine.player)
        }

        private fun mediaItemFor(
            source: EpisodePlaybackSource,
            episode: PodcastEpisode,
            podcast: PodcastSummary?,
        ): MediaItem =
            MediaItem.Builder()
                .setUri(source.uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(episode.title)
                        .setArtist(podcast?.title)
                        .setArtworkUri(podcast?.imageUrl?.let { android.net.Uri.parse(it) })
                        .build(),
                )
                .build()

        private fun currentPosition(): Long {
            return runCatching { activePlayer().currentPosition }
                .getOrDefault(lastPositionMs)
                .coerceAtLeast(0)
        }

        /**
         * La posición del player puede quedar a 0 tras un error; manda la última
         * conocida. Con el envío pendiente, el receptor aún tiene el medio anterior.
         */
        private fun knownPosition(): Long {
            if (pendingSend) return lastPositionMs
            return maxOf(currentPosition(), lastPositionMs)
        }

        /**
         * Un fallo de red se reintenta; formato, decodificación, auth o 4xx no
         * mejoran repitiendo la misma URL.
         */
        private fun shouldRecover(error: PlaybackException): Boolean {
            val source = lastSource ?: return false
            if (source.local || cast.isCastActive) return false
            val http = PlaybackErrorClassifier.httpStatus(error)
            if (http != null && http in HTTP_CLIENT_ERROR_MIN..HTTP_CLIENT_ERROR_MAX) return false
            return when (error.errorCode) {
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                -> true
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                -> false
                else -> http == null || http >= HTTP_SERVER_ERROR_MIN
            }
        }

        /**
         * Espera a la red sin consumir intentos y, ya online, reintenta con
         * backoff acotado. Al agotar el presupuesto deja [State.Error] y la
         * posición para que el botón play reintente a mano.
         */
        @Suppress("CyclomaticComplexMethod", "LoopWithTooManyJumpStatements")
        private fun startRecovery(position: Long) {
            if (recoveryJob?.isActive == true) return
            val episode = lastEpisode ?: return
            val podcast = lastPodcast
            pendingReload = true
            episodePrefetch.stop()
            stopTicker()
            recoveryJob =
                scope.launch(Dispatchers.Main.immediate) {
                    var attempt = 0
                    var startedAt = clock.nowMs()
                    while (isActive && attempt < policy.maxAttempts) {
                        if (userPaused || finalized) return@launch
                        if (!connectivity.isOnline.value) {
                            _state.value = State.WaitingForNetwork(episode, podcast, position)
                            connectivity.awaitOnline()
                            if (userPaused || finalized) return@launch
                            startedAt = clock.nowMs()
                        }
                        if (clock.nowMs() - startedAt >= policy.totalTimeoutMs) break
                        attempt++
                        _state.value =
                            State.Reconnecting(
                                episode = episode,
                                podcast = podcast,
                                positionMs = position,
                                attempt = attempt,
                                maxAttempts = policy.maxAttempts,
                            )
                        policy.delayForAttempt(attempt).takeIf { it > 0 }?.let { delay(it) }
                        if (userPaused || finalized) return@launch
                        if (!connectivity.isOnline.value) continue
                        val source = lastSource ?: break
                        engine.ensureKind(ContentKind.VOD)
                        loadLocally(source, episode, podcast, position)
                        engine.player.playWhenReady = true
                        attach(engine.player)
                        if (awaitReady(policy.attemptTimeoutMs)) {
                            recovered(episode, podcast, position)
                            return@launch
                        }
                    }
                    if (!finalized && !userPaused) {
                        fail(episode, position, "No se pudo reanudar el episodio. Comprueba tu conexión.")
                    }
                }
        }

        private suspend fun awaitReady(timeoutMs: Long): Boolean {
            val deadline = clock.nowMs() + timeoutMs
            while (clock.nowMs() < deadline) {
                if (userPaused || finalized) return false
                val player = engine.player
                if (player.isPlaying || player.playbackState == Player.STATE_READY) return true
                delay(READY_POLL_MS)
            }
            return false
        }

        private fun recovered(
            episode: PodcastEpisode,
            podcast: PodcastSummary?,
            position: Long,
        ) {
            pendingReload = false
            _state.value =
                stateFrom(episode, podcast, position, playing = true)
            lastSource?.let { episodePrefetch.start(it, episode.id, position) }
            startTicker()
        }

        private fun stateFrom(
            episode: PodcastEpisode,
            podcast: PodcastSummary?,
            position: Long,
            playing: Boolean,
        ): State.Active =
            State.Active(
                episode = episode,
                podcast = podcast,
                playing = playing,
                positionMs = position,
                durationMs = durationOf(),
                rate = lastRate,
                local = lastSource?.local == true,
                casting = false,
            )

        private fun fail(
            episode: PodcastEpisode,
            position: Long,
            message: String,
        ) {
            pendingReload = true
            episodePrefetch.stop()
            cancelRecovery()
            stopTicker()
            // La escucha se conserva: un play externo puede recuperar la reproducción.
            _state.value = State.Error(episode, lastPodcast, position, lastRate, message)
            _events.tryEmit(EpisodePlayerEvent.Failed(episode.id, message))
            voiceBoost.setEpisodeActive(false)
        }

        private fun cancelRecovery() {
            recoveryJob?.cancel()
            recoveryJob = null
        }

        private companion object {
            const val HTTP_CLIENT_ERROR_MIN = 400
            const val HTTP_CLIENT_ERROR_MAX = 499
            const val HTTP_SERVER_ERROR_MIN = 500
        }
    }

package com.izquierdojl.tolocharadio.cast

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.annotation.OptIn
import androidx.annotation.VisibleForTesting
import androidx.media3.cast.CastPlayer
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastReasonCodes
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.izquierdojl.tolocharadio.core.util.CastPermissions
import com.izquierdojl.tolocharadio.data.local.InstancePrefs
import com.izquierdojl.tolocharadio.data.remote.dto.StationDto
import com.izquierdojl.tolocharadio.domain.playback.HlsStation
import com.izquierdojl.tolocharadio.domain.playback.PlaybackRoute
import com.izquierdojl.tolocharadio.domain.playback.PlaybackSource
import com.izquierdojl.tolocharadio.feature.player.ActiveStationHolder
import com.izquierdojl.tolocharadio.feature.player.PlaybackEngine
import com.izquierdojl.tolocharadio.feature.player.PlaybackSessionState
import com.izquierdojl.tolocharadio.feature.player.PlaybackVolumeController
import com.izquierdojl.tolocharadio.feature.player.PlayerState
import com.izquierdojl.tolocharadio.feature.player.PlayerStateType
import com.izquierdojl.tolocharadio.feature.player.StationMediaItemFactory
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

/** Avisos de sesión Cast que la UI debe reflejar (bug 0031). */
sealed interface CastNotice {
    /** La sesión se perdió con el receptor posiblemente aún reproduciendo. */
    data class SessionLost(val deviceName: String) : CastNotice
}

@Singleton
@OptIn(UnstableApi::class)
@Suppress("LongParameterList", "TooManyFunctions")
class CastPlayerManager
    @Inject
    constructor(
        private val context: Context,
        private val activeStationHolder: ActiveStationHolder,
        private val prefs: InstancePrefs,
        private val engine: PlaybackEngine,
        private val mediaItemFactory: StationMediaItemFactory,
        private val volume: PlaybackVolumeController,
        private val sessionState: PlaybackSessionState,
        private val localSessionPlayer: Player,
        private val scope: CoroutineScope,
    ) {
        val exoPlayer: ExoPlayer
            get() = engine.player
        private val _connectionState = MutableStateFlow(CastConnectionState.DISCONNECTED)
        val connectionState: StateFlow<CastConnectionState> = _connectionState.asStateFlow()

        private val _castState = MutableStateFlow<CastPlayerState>(CastPlayerState.Local(PlayerState.Idle))
        val castState: StateFlow<CastPlayerState> = _castState.asStateFlow()

        private val _notices = MutableSharedFlow<CastNotice>(extraBufferCapacity = 1)
        val notices: SharedFlow<CastNotice> = _notices.asSharedFlow()

        private val _handoffs = MutableSharedFlow<StationDto>(extraBufferCapacity = 1)

        /** Emisora que sonaba en local al conectar y debe pasar al receptor (bug 0073). */
        val handoffs: SharedFlow<StationDto> = _handoffs.asSharedFlow()

        /** La app pidió desconectar: implica receptor detenido de forma segura. */
        private var userDisconnectRequested = false

        /** Último nombre conocido del receptor (la sesión lo pierde al desconectar). */
        private var lastDeviceName = "Chromecast"

        private var castPlayer: CastPlayer? = null
        private var castContext: CastContext? = null
        private var sessionManagerListener: SessionManagerListener<CastSession>? = null
        private var mediaSession: androidx.media3.session.MediaSession? = null

        /** Error de reproducción remoto pendiente de mostrar (se limpia al recargar). */
        private var castError: PlayerState.Error? = null

        /** Emisora enviada (o a punto de enviarse) que el receptor aún no ha empezado a cargar. */
        private var loadPending = false
        private var loadTimeout: Job? = null

        /** Órdenes dadas con la sesión suspendida; `CastPlayer` las descarta (bug 0074). */
        private var pendingStation: StationDto? = null
        private var pendingPlay: Boolean? = null
        private var pendingStop = false

        private var resumeJob: Job? = null
        private var suspendTimeout: Job? = null
        private val wakeLock = CastWakeLock(context, scope)

        /** La última sesión terminó porque el usuario la paró (receptor en silencio). */
        var endedByUser = false
            private set

        @VisibleForTesting
        internal var createPlayer: (CastContext) -> CastPlayer = { CastPlayer(it) }

        // FR-009: Audio focus management
        private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        private var audioFocusRequest: AudioFocusRequest? = null
        private val audioFocusChangeListener =
            AudioManager.OnAudioFocusChangeListener { focusChange ->
                when (focusChange) {
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                        castPlayer?.playWhenReady = false
                    }
                    AudioManager.AUDIOFOCUS_LOSS -> {
                        castPlayer?.playWhenReady = false
                    }
                    AudioManager.AUDIOFOCUS_GAIN -> {
                        castPlayer?.playWhenReady = true
                    }
                }
            }

        val isCastConnected: Boolean
            get() = _connectionState.value == CastConnectionState.CONNECTED

        /**
         * El receptor es el dueño de la reproducción, aunque la conexión esté
         * suspendida. Es lo que debe mirar quien decida si suena el móvil;
         * [isCastConnected] solo indica que se le pueden enviar órdenes.
         */
        val isCastActive: Boolean
            get() = CastSessionPolicy.isActive(_connectionState.value, castPlayer != null)

        private val isSuspended: Boolean
            get() = isCastActive && !isCastConnected

        val activePlayer: Player
            get() = if (isCastActive) castPlayer ?: exoPlayer else exoPlayer

        init {
            initCastContext()
        }

        fun setMediaSession(session: androidx.media3.session.MediaSession) {
            this.mediaSession = session
            castPlayer?.let { session.setPlayer(it) }
        }

        /** El servicio libera su sesión: el gestor vive más que ella (bug 0073). */
        fun clearMediaSession(session: androidx.media3.session.MediaSession) {
            if (mediaSession === session) mediaSession = null
        }

        private fun initCastContext() {
            if (!CastPermissions.areGranted(context)) {
                android.util.Log.w(
                    "CastPlayerManager",
                    "Faltan permisos de descubrimiento Cast: el selector no mostrará dispositivos",
                )
            }
            runCatching {
                castContext = CastContext.getSharedInstance(context)
                sessionManagerListener = createSessionManagerListener()
                castContext?.sessionManager?.addSessionManagerListener(
                    sessionManagerListener!!,
                    CastSession::class.java,
                )
            }.onFailure { e ->
                android.util.Log.e("CastPlayerManager", "Failed to initialize CastContext", e)
            }
        }

        private fun createSessionManagerListener() =
            object : SessionManagerListener<CastSession> {
                override fun onSessionStarting(session: CastSession) {
                    _connectionState.value = CastConnectionState.CONNECTING
                }

                override fun onSessionStarted(
                    session: CastSession,
                    sessionId: String,
                ) {
                    userDisconnectRequested = false
                    // Antes de crear el player: pedir el foco pausa el motor local.
                    val handoff = CastHandoffPolicy.onSessionStarted(activeStationHolder.playerState)
                    onConnected(session) { handoff }
                }

                override fun onSessionStartFailed(
                    session: CastSession,
                    error: Int,
                ) {
                    userDisconnectRequested = false
                    android.util.Log.w("CastPlayerManager", "Fallo al iniciar la sesión Cast code=$error")
                    endedByUser = false
                    _connectionState.value = CastConnectionState.DISCONNECTED
                    releaseCastPlayer()
                }

                override fun onSessionEnding(session: CastSession) {
                    // Will be handled in onSessionEnded
                }

                override fun onSessionEnded(
                    session: CastSession,
                    error: Int,
                ) {
                    if (alreadyEnded()) return
                    val reasonCode = castContext?.getCastReasonCodeForCastStatusCode(error)
                    val userInitiated =
                        userDisconnectRequested || reasonCode == CastReasonCodes.CASTING_STOPPED
                    val remoteWasPlaying = castPlayer?.isPlaying == true
                    userDisconnectRequested = false
                    android.util.Log.i(
                        "CastPlayerManager",
                        "Sesión Cast terminada: userInitiated=$userInitiated code=$error reason=$reasonCode",
                    )
                    handleSessionEnd(
                        userInitiated = userInitiated,
                        remoteWasPlaying = remoteWasPlaying,
                        deviceName = session.castDevice?.friendlyName ?: lastDeviceName,
                    )
                }

                override fun onSessionResuming(
                    session: CastSession,
                    sessionId: String,
                ) {
                    _connectionState.value = CastConnectionState.RECONNECTING
                }

                override fun onSessionResumed(
                    session: CastSession,
                    wasSuspended: Boolean,
                ) {
                    val radioState = activeStationHolder.playerState
                    val localActive = exoPlayer.playWhenReady && exoPlayer.playbackState != Player.STATE_IDLE
                    onConnected(session) {
                        CastHandoffPolicy.onSessionResumed(
                            radioState = radioState,
                            localEngineActive = localActive,
                            remoteHasMedia = (castPlayer?.mediaItemCount ?: 0) > 0,
                        )
                    }
                }

                override fun onSessionResumeFailed(
                    session: CastSession,
                    error: Int,
                ) {
                    if (alreadyEnded()) return
                    val reasonCode = castContext?.getCastReasonCodeForCastStatusCode(error)
                    val userInitiated =
                        userDisconnectRequested || reasonCode == CastReasonCodes.CASTING_STOPPED
                    userDisconnectRequested = false
                    android.util.Log.w(
                        "CastPlayerManager",
                        "Fallo al reanudar la sesión Cast code=$error reason=$reasonCode",
                    )
                    handleSessionEnd(
                        userInitiated = userInitiated,
                        remoteWasPlaying = castPlayer?.isPlaying == true,
                        deviceName = session.castDevice?.friendlyName ?: lastDeviceName,
                    )
                }

                override fun onSessionSuspended(
                    session: CastSession,
                    reason: Int,
                ) {
                    android.util.Log.w("CastPlayerManager", "Sesión Cast suspendida reason=$reason")
                    resumeJob?.cancel()
                    _connectionState.value = CastConnectionState.RECONNECTING
                    updateCastState()
                    if (castPlayer != null) startSuspendTimeout()
                }
            }

        /** El final ya se resolvió (p. ej. por tiempo): `release()` lo vuelve a notificar. */
        private fun alreadyEnded(): Boolean {
            val disconnected = _connectionState.value == CastConnectionState.DISCONNECTED
            return disconnected && castPlayer == null
        }

        /** Una suspensión que no se recupera acaba como pérdida, no como espera eterna. */
        private fun startSuspendTimeout() {
            suspendTimeout?.cancel()
            suspendTimeout =
                scope.launch(Dispatchers.Main) {
                    delay(SUSPEND_TIMEOUT_MS)
                    if (!isSuspended) return@launch
                    android.util.Log.w("CastPlayerManager", "La sesión Cast suspendida no se ha recuperado")
                    handleSessionEnd(userInitiated = false, remoteWasPlaying = false, deviceName = lastDeviceName)
                }
        }

        /**
         * Publica `CONNECTED` con el `CastPlayer` ya creado: quien reacciona a la
         * conexión envía el medio en el acto y antes se perdía (bug 0073).
         *
         * Con un player reutilizado se espera al siguiente turno del hilo: su
         * escucha de sesión se registró después que esta y todavía no tiene la
         * sesión, así que descartaría las órdenes (bug 0074).
         */
        private fun onConnected(
            session: CastSession,
            shouldHandOff: () -> Boolean,
        ) {
            suspendTimeout?.cancel()
            resumeJob?.cancel()
            val reused = castPlayer != null
            createCastPlayer(session)
            if (reused) {
                resumeJob = scope.launch(Dispatchers.Main) { publishConnected(shouldHandOff) }
            } else {
                publishConnected(shouldHandOff)
            }
        }

        private fun publishConnected(shouldHandOff: () -> Boolean) {
            applyPendingOrders()
            val station =
                pendingStation?.takeIf { it.id == activeStationHolder.station?.id }
                    ?: activeStationHolder.station?.takeIf { shouldHandOff() }
            pendingStation = null
            if (station != null) markLoadPending()
            _connectionState.value = CastConnectionState.CONNECTED
            updateCastState()
            station?.let { _handoffs.tryEmit(it) }
            updateWakeLock()
        }

        private fun applyPendingOrders() {
            val player = castPlayer
            if (pendingStop) {
                player?.stop()
                player?.clearMediaItems()
            } else {
                pendingPlay?.let { player?.playWhenReady = it }
            }
            pendingStop = false
            pendingPlay = null
        }

        /** Recuerda play/pausa si la sesión está suspendida; si no, no hace nada. */
        fun deferPlayWhenReady(playWhenReady: Boolean) {
            if (!isSuspended) return
            pendingPlay = playWhenReady
            updateCastState()
        }

        /** Recuerda la parada si la sesión está suspendida; si no, no hace nada. */
        fun deferStop() {
            if (!isSuspended) return
            pendingStop = true
            pendingPlay = null
            pendingStation = null
        }

        /** El receptor terminó el medio por sí solo (bug 0074). */
        fun hasRemoteFinished(): Boolean {
            val client = castContext?.sessionManager?.currentCastSession?.remoteMediaClient
            return CastSessionPolicy.hasFinished(client?.playerState, client?.idleReason)
        }

        private fun updateWakeLock() {
            val player = castPlayer
            wakeLock.update(
                player != null &&
                    CastSessionPolicy.shouldStayAwake(isCastActive, player.playWhenReady, player.playbackState),
            )
        }

        /**
         * Crea el `CastPlayer` solo si no existe. En `onSessionResumed` NO se
         * recrea: `CastPlayer.release()` termina la sesión (`endCurrentSession`)
         * y mataría la sesión recién reanudada (bug 0031). Media3 soporta la
         * suspensión/reanudación con el mismo player.
         *
         * La sesión recibe el `CastPlayer` crudo, cuyo volumen de dispositivo es nativo
         * desde media3 1.11.0: las teclas y la barra del sistema se alimentan del
         * `MediaSession` sin wrappers ni escrituras de la app (spec 0037).
         */
        @OptIn(UnstableApi::class)
        private fun createCastPlayer(session: CastSession) {
            castError = null
            if (castPlayer == null) {
                castContext?.let { ctx ->
                    castPlayer =
                        createPlayer(ctx).apply {
                            addListener(castPlayerListener)
                        }
                }
                castPlayer?.let { player ->
                    mediaSession?.setPlayer(player)
                }
            }
            if (!volume.isRemoteActive) {
                volume.bind(CastSessionVolumeDevice(session))
            }
            // FR-009: Request audio focus when connecting to Cast
            requestAudioFocus()
            lastDeviceName = currentDeviceName()
        }

        /**
         * Resuelve el final de una sesión Cast sin duplicar audio (bug 0031) y
         * recupera la escucha tras una parada manual (bug 0032): solo reanuda
         * local si la app/usuario detuvieron el receptor; ante una pérdida no
         * intencionada avisa, porque el receptor puede seguir sonando.
         */
        private fun handleSessionEnd(
            userInitiated: Boolean,
            remoteWasPlaying: Boolean,
            deviceName: String,
        ) {
            // Antes de publicar el estado: quien reacciona decide con ello si suena el móvil.
            endedByUser = userInitiated
            _connectionState.value = CastConnectionState.DISCONNECTED
            releaseCastPlayer()
            when (CastFallbackPolicy.decide(userInitiated, remoteWasPlaying)) {
                CastFallbackDecision.RESUME_LOCAL -> resumeLocalPlayback(play = true)
                CastFallbackDecision.RESUME_LOCAL_PAUSED -> resumeLocalPlayback(play = false)
                CastFallbackDecision.DO_NOT_RESUME_LOCAL ->
                    _notices.tryEmit(CastNotice.SessionLost(deviceName))
            }
        }

        private fun releaseCastPlayer() {
            suspendTimeout?.cancel()
            resumeJob?.cancel()
            pendingStop = false
            pendingPlay = null
            volume.unbind()
            // `release()` cierra la sesión y puede reentrar: el campo se suelta antes.
            val released = castPlayer
            castPlayer = null
            released?.removeListener(castPlayerListener)
            released?.release()
            wakeLock.release()
            castError = null
            clearLoadPending()
            // FR-009: Abandon audio focus when disconnecting from Cast
            abandonAudioFocus()
            // Restore MediaSession to ExoPlayer
            mediaSession?.setPlayer(localSessionPlayer)
            updateCastState()
        }

        // FR-009: Request audio focus for Cast playback
        private fun requestAudioFocus() {
            val attrs =
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            val request =
                AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setOnAudioFocusChangeListener(audioFocusChangeListener)
                    .setAcceptsDelayedFocusGain(true)
                    .build()
            audioFocusRequest = request
            audioManager.requestAudioFocus(request)
        }

        // FR-009: Abandon audio focus
        private fun abandonAudioFocus() {
            audioFocusRequest?.let { request ->
                audioManager.abandonAudioFocusRequest(request)
            }
            audioFocusRequest = null
        }

        // FR-008/bug 0031: reanuda en local solo con el receptor ya detenido
        private fun resumeLocalPlayback(play: Boolean = true) {
            val station = activeStationHolder.station ?: return
            val holderState = activeStationHolder.playerState
            if (holderState == PlayerStateType.PLAYING || holderState == PlayerStateType.BUFFERING) {
                val baseUrl = runBlocking { prefs.baseUrl.first() }
                val source = PlaybackSource(station.id, HlsStation.isHls(station.url))
                val route = sessionState.route
                val sequence = sessionState.nextSequence()
                val item =
                    when (route) {
                        PlaybackRoute.CONTINUOUS -> mediaItemFactory.createLive(station, baseUrl, sequence)
                        PlaybackRoute.LEGACY -> mediaItemFactory.createLegacy(station, source, baseUrl, sequence)
                        // Episodios: la reanudación la pilota el controlador VOD (T042), no la emisora.
                        PlaybackRoute.EPISODE -> return
                    }
                exoPlayer.setMediaSource(mediaItemFactory.createMediaSource(item, source, route))
                exoPlayer.prepare()
                exoPlayer.playWhenReady = play
            }
        }

        private val castPlayerListener =
            object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_BUFFERING || playbackState == Player.STATE_READY) {
                        clearLoadPending()
                        castError = null
                    }
                    updateCastState()
                    updateWakeLock()
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    updateCastState()
                }

                override fun onPlayWhenReadyChanged(
                    playWhenReady: Boolean,
                    reason: Int,
                ) {
                    updateWakeLock()
                }

                override fun onPlayerError(error: PlaybackException) {
                    val station = activeStationHolder.station ?: return
                    android.util.Log.w("CastPlayerManager", "Error de reproducción Cast code=${error.errorCode}", error)
                    clearLoadPending()
                    castError = PlayerState.Error(station, "No se pudo reproducir en el dispositivo.")
                    updateCastState()
                }
            }

        private fun updateCastState() {
            val current = activeStationHolder.station ?: return
            _castState.value =
                if (isCastActive) {
                    CastPlayerState.Cast(
                        castError ?: castPlaybackState(current),
                        currentDeviceName(),
                        _connectionState.value,
                    )
                } else {
                    CastPlayerState.Local(localPlaybackState(current))
                }
        }

        /** Estado real del reproductor remoto (`CastPlayer`), no del holder local. */
        private fun castPlaybackState(station: StationDto): PlayerState =
            when {
                loadPending -> PlayerState.Buffering(station)
                castPlayer?.playbackState == Player.STATE_READY -> {
                    val playing = pendingPlay ?: (castPlayer?.isPlaying == true)
                    if (playing) PlayerState.Playing(station) else PlayerState.Paused(station)
                }
                castPlayer?.playbackState == Player.STATE_ENDED ||
                    castPlayer?.playbackState == Player.STATE_IDLE -> PlayerState.Idle
                else -> PlayerState.Buffering(station)
            }

        /**
         * «Cargando…» hasta que el receptor empiece. `CastPlayer` no notifica los
         * `LOAD` fallidos (`getPlayerError()` es siempre `null`): sin este límite
         * el fallo sería mudo.
         */
        private fun markLoadPending() {
            castError = null
            loadPending = true
            loadTimeout?.cancel()
            loadTimeout =
                scope.launch(Dispatchers.Main.immediate) {
                    delay(LOAD_TIMEOUT_MS)
                    android.util.Log.w("CastPlayerManager", "El receptor no ha empezado a cargar la emisora")
                    reportLoadError("No se pudo reproducir en el dispositivo.")
                }
        }

        private fun clearLoadPending() {
            loadPending = false
            pendingStation = null
            loadTimeout?.cancel()
            loadTimeout = null
        }

        /** El usuario canceló o paró antes de que el receptor empezara. */
        fun cancelPendingLoad() {
            if (!loadPending) return
            clearLoadPending()
            updateCastState()
        }

        /** La emisora activa no puede sonar en el receptor: se muestra como error. */
        fun reportLoadError(message: String) {
            clearLoadPending()
            castError = PlayerState.Error(activeStationHolder.station ?: return, message)
            updateCastState()
        }

        /** `true` si el receptor ya tiene cargado [uri]. */
        fun isRemoteMedia(uri: String): Boolean {
            val remote = castPlayer?.currentMediaItem?.localConfiguration?.uri
            return remote?.toString() == uri
        }

        /** Player remoto, o `null` con aviso: un envío perdido no debe ser mudo. */
        private fun connectedPlayer(): CastPlayer? {
            val player = castPlayer.takeIf { isCastConnected }
            if (player == null) {
                android.util.Log.w("CastPlayerManager", "Envío descartado: sin receptor (${_connectionState.value})")
            }
            return player
        }

        /** Estado del reproductor local (se refleja en el holder). */
        private fun localPlaybackState(station: StationDto): PlayerState =
            when (activeStationHolder.playerState) {
                PlayerStateType.PLAYING -> PlayerState.Playing(station)
                PlayerStateType.PAUSED -> PlayerState.Paused(station)
                PlayerStateType.BUFFERING -> PlayerState.Buffering(station)
                PlayerStateType.ERROR -> PlayerState.Error(station, "Se ha interrumpido la reproducción.")
                PlayerStateType.IDLE -> PlayerState.Idle
            }

        private fun currentDeviceName(): String {
            val name = castContext?.sessionManager?.currentCastSession?.castDevice?.friendlyName
            // Suspendida, el SDK no tiene sesión actual: sigue siendo el mismo receptor.
            return name ?: lastDeviceName
        }

        @OptIn(UnstableApi::class)
        fun connectToStation(
            station: StationDto,
            source: PlaybackSource,
        ) {
            if (isSuspended) {
                // Se envía al recuperar la sesión; si no vuelve, avisa el límite de carga.
                markLoadPending()
                pendingStation = station
                updateCastState()
                return
            }
            val player = connectedPlayer() ?: return

            val baseUrl = runBlocking { prefs.baseUrl.first() }
            val item = mediaItemFactory.createForCast(station, source, baseUrl)
            markLoadPending()
            // Antes del item: Media3 envía el LOAD con `autoplay = playWhenReady`.
            player.playWhenReady = true
            player.setMediaItem(item)
            player.prepare()
            updateCastState()
        }

        /**
         * Episodio al receptor (spec 0046, T042): la URL firmada viaja en
         * el item y el receptor descarga por su cuenta, misma política
         * de conexión que la radio.
         */
        fun connectToEpisode(
            uri: String,
            title: String,
            artist: String?,
            startMs: Long,
            playWhenReady: Boolean = true,
        ) {
            val player = connectedPlayer() ?: return

            clearLoadPending()
            castError = null
            player.playWhenReady = playWhenReady
            player.setMediaItem(
                mediaItemFactory.createEpisodeCastItem(uri, title, artist),
                startMs.coerceAtLeast(0),
            )
            player.prepare()
        }

        /**
         * Desconexión manual pedida por la app: cierra la sesión con
         * `stopCasting=true` para detener el receptor. `onSessionEnded` resuelve
         * la reanudación local de forma segura (bug 0031).
         */
        fun disconnect() {
            userDisconnectRequested = true
            castContext?.sessionManager?.endCurrentSession(true)
        }

        fun updateLocalState(state: PlayerState) {
            _castState.value = CastPlayerState.Local(state)
        }

        private companion object {
            /** Margen sobre el arranque más lento medido en un receptor real (~5 s). */
            const val LOAD_TIMEOUT_MS = 30_000L

            /** Margen para que el SDK recupere solo una sesión suspendida. */
            const val SUSPEND_TIMEOUT_MS = 300_000L
        }
    }

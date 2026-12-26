package com.izquierdojl.tolocharadio.cast

import androidx.media3.common.Player
import com.google.android.gms.cast.MediaStatus

/** Reglas puras sobre la sesión Cast y su receptor (bug 0074). */
object CastSessionPolicy {
    /**
     * El receptor es el dueño de la reproducción. Una suspensión no lo libera:
     * sigue sonando por su cuenta, así que el móvil no debe arrancar. Sin
     * [hasPlayer] se intenta recuperar una sesión de otra ejecución y aún no
     * hay nada que proteger.
     */
    fun isActive(
        state: CastConnectionState,
        hasPlayer: Boolean,
    ): Boolean =
        state == CastConnectionState.CONNECTED ||
            (state != CastConnectionState.DISCONNECTED && hasPlayer)

    /** El medio terminó solo. Media3 lo publica como `IDLE`, nunca como `ENDED`. */
    fun hasFinished(
        playerState: Int?,
        idleReason: Int?,
    ): Boolean =
        playerState == MediaStatus.PLAYER_STATE_IDLE &&
            idleReason == MediaStatus.IDLE_REASON_FINISHED

    /**
     * El receptor está sin medio entre dos episodios: uno se está resolviendo o
     * ya se envió y aún no carga.
     */
    fun isRelaying(
        active: Boolean,
        resolving: Boolean,
        episodePlaying: Boolean,
        playbackState: Int,
    ): Boolean =
        active && (resolving || episodePlaying) &&
            playbackState != Player.STATE_READY && playbackState != Player.STATE_BUFFERING

    /** El móvil solo debe seguir despierto mientras el receptor reproduce o carga. */
    fun shouldStayAwake(
        active: Boolean,
        playWhenReady: Boolean,
        playbackState: Int,
    ): Boolean =
        active && playWhenReady &&
            (playbackState == Player.STATE_READY || playbackState == Player.STATE_BUFFERING)
}

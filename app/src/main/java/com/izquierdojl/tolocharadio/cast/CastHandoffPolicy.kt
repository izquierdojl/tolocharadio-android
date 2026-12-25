package com.izquierdojl.tolocharadio.cast

import com.izquierdojl.tolocharadio.feature.player.PlayerStateType

/**
 * Decide si la radio que suena en el móvil debe pasar al receptor al
 * establecerse una sesión Cast (spec 011 FR-004, bug 0073).
 */
object CastHandoffPolicy {
    /** Sesión nueva: se transfiere lo que suena o está cargando, nunca lo pausado. */
    fun onSessionStarted(radioState: PlayerStateType): Boolean =
        radioState == PlayerStateType.PLAYING || radioState == PlayerStateType.BUFFERING

    /**
     * Sesión reanudada: el receptor pudo seguir sonando por su cuenta, así que
     * solo se transfiere si suena el motor local y el receptor está vacío.
     */
    fun onSessionResumed(
        radioState: PlayerStateType,
        localEngineActive: Boolean,
        remoteHasMedia: Boolean,
    ): Boolean = onSessionStarted(radioState) && localEngineActive && !remoteHasMedia
}

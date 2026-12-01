package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode

/** Foto del reproductor en el momento de sincronizar. */
data class PlayerSnapshot(
    /** Episodio cargado, o null si no hay ninguno. */
    val episodeId: Long?,
    val positionSec: Long,
    /** Hay audio sonando, preparándose o recuperándose (local o Cast). */
    val audioActive: Boolean,
    /** Hay una emisora de radio cargada. */
    val radioLoaded: Boolean,
    /** Quedan envíos propios sin respuesta. */
    val pendingWrites: Boolean,
    /** Contador de acciones que cambian lo cargado. */
    val actions: Long,
    /** Última escritura del progreso del episodio cargado que se conoce. */
    val knownProgressUpdatedAt: Long,
)

/** Qué hacer con el reproductor tras consultar el servidor. */
sealed interface SyncAction {
    data object None : SyncAction

    /** El servidor ya no tiene episodio en reproducción. */
    data object Clear : SyncAction

    /** Cargar en pausa [episode] en su posición guardada. */
    data class Replace(val episode: PodcastEpisode) : SyncAction
}

/**
 * Posición en la que se restaura el episodio en reproducción: la guardada
 * tal cual, o 0 si alcanza la duración (spec 0063, FR-002). Las reglas de
 * listas y auto-avance siguen en [resumePositionSec].
 */
fun restorePositionSec(episode: PodcastEpisode): Long {
    val position = episode.progress?.positionSec ?: 0L
    val duration = episode.progress?.durationSec ?: episode.durationSec ?: 0L
    if (duration > 0L && position >= duration) return 0L
    return position.coerceAtLeast(0L)
}

/** Reglas puras de sincronización de un reproductor parado (FR-008–FR-011). */
object CurrentEpisodeSyncPolicy {
    /** Nunca se toca un reproductor activo, con emisora o con envíos en curso. */
    fun canSync(player: PlayerSnapshot): Boolean = !player.audioActive && !player.radioLoaded && !player.pendingWrites

    /** La respuesta solo vale si el reproductor no cambió mientras llegaba. */
    fun isUnchanged(
        before: PlayerSnapshot,
        now: PlayerSnapshot,
    ): Boolean =
        canSync(now) &&
            now.actions == before.actions &&
            now.episodeId == before.episodeId &&
            now.positionSec == before.positionSec

    /**
     * Para el episodio ya cargado solo manda el servidor si alguien escribió
     * después de lo último conocido aquí; cualquier otro episodio lo
     * sustituye.
     */
    fun decide(
        player: PlayerSnapshot,
        current: PodcastEpisode?,
    ): SyncAction =
        when {
            current == null -> if (player.episodeId == null) SyncAction.None else SyncAction.Clear
            current.id != player.episodeId -> SyncAction.Replace(current)
            hasNewerPosition(player, current) -> SyncAction.Replace(current)
            else -> SyncAction.None
        }

    private fun hasNewerPosition(
        player: PlayerSnapshot,
        current: PodcastEpisode,
    ): Boolean =
        (current.progress?.updatedAt ?: 0L) > player.knownProgressUpdatedAt &&
            restorePositionSec(current) != player.positionSec
}

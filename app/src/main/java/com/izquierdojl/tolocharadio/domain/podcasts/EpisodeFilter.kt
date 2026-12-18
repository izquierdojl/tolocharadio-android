package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode

/**
 * Filtros de episodio (paridad web: todos, sin empezar, en progreso,
 * completados). El valor [apiValue] conserva el contrato de la API para la
 * ficha y el predicado [matches] se usa en las listas filtradas en cliente.
 */
enum class EpisodeFilter(val apiValue: String) {
    ALL("all"),
    UNPLAYED("unplayed"),
    IN_PROGRESS("in_progress"),
    COMPLETED("completed"),
    ;

    /** `true` si el episodio cumple este estado de escucha. */
    fun matches(episode: PodcastEpisode): Boolean {
        val state =
            progressState(
                positionSec = episode.progress?.positionSec ?: 0L,
                completed = episode.progress?.completed == true,
            )
        return when (this) {
            ALL -> true
            UNPLAYED -> state == EpisodeProgressState.NOT_STARTED
            IN_PROGRESS -> state == EpisodeProgressState.IN_PROGRESS
            COMPLETED -> state == EpisodeProgressState.COMPLETED
        }
    }
}

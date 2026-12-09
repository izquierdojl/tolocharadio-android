package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastList
import com.izquierdojl.tolocharadio.data.repo.PodcastListsRepo
import javax.inject.Inject

/** Resultado de añadir o quitar un episodio de una lista. */
sealed interface ToggleOutcome {
    /** Hecho: [contains] es el nuevo estado de pertenencia y [list] la lista actualizada. */
    data class Changed(val contains: Boolean, val list: PodcastList) : ToggleOutcome

    data class Failed(val message: String) : ToggleOutcome
}

/**
 * Alterna un episodio en una lista (spec 0065, FR-011/FR-012): si ya estaba
 * lo quita y si no, lo añade. El servidor es idempotente, así que repetir
 * una alta no duplica el episodio.
 */
class ToggleEpisodeInListUseCase
    @Inject
    constructor(private val repo: PodcastListsRepo) {
        suspend operator fun invoke(
            listId: Long,
            episodeId: Long,
            contains: Boolean,
        ): ToggleOutcome {
            val result = if (contains) repo.removeItem(listId, episodeId) else repo.addItem(listId, episodeId)
            return when (result) {
                is ApiResult.Ok -> ToggleOutcome.Changed(contains = !contains, list = result.value)
                is ApiResult.Err -> ToggleOutcome.Failed(result.error.toListMessage())
            }
        }
    }

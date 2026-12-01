package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode

/**
 * Siguiente episodio tras terminar [endedEpisodeId], según la cola que
 * devuelve el servidor al quitarlo; null si no queda otro.
 */
fun nextQueueEpisode(
    items: List<PodcastEpisode>,
    endedEpisodeId: Long,
): PodcastEpisode? = items.firstOrNull { it.id != endedEpisodeId }

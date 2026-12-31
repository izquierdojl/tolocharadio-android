package com.izquierdojl.tolocharadio.core.ui.components

import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary

/**
 * Contenido que se puede compartir (spec 0076). [Episode] puede llevar el
 * programa resuelto o `null` si aún no se conoce; [Podcast] comparte el
 * programa completo.
 */
sealed interface ShareTarget {
    data class Episode(
        val episode: PodcastEpisode,
        val podcast: PodcastSummary?,
    ) : ShareTarget

    data class Podcast(
        val podcast: PodcastSummary,
    ) : ShareTarget
}

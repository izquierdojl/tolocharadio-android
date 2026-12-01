package com.izquierdojl.tolocharadio.feature.podcasts.queue

import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary

/** Lo que muestra la cabecera «En reproducción» de la cola. */
data class QueueNowPlaying(
    val episode: PodcastEpisode,
    val podcast: PodcastSummary?,
    val playing: Boolean,
    val positionMs: Long,
    val durationMs: Long,
)

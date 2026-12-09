package com.izquierdojl.tolocharadio.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Resumen de una lista de episodios del usuario (spec 0065). `containsEpisode`
 * solo llega cuando se consulta con `?episodeId=`.
 */
@Serializable
data class PodcastListSummary(
    val id: Long,
    val name: String,
    val description: String? = null,
    val revision: Int = 0,
    val episodeCount: Int = 0,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val containsEpisode: Boolean? = null,
)

/** Lista con sus episodios en el orden del usuario. */
@Serializable
data class PodcastList(
    val id: Long,
    val name: String,
    val description: String? = null,
    val revision: Int = 0,
    val episodeCount: Int = 0,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val items: List<PodcastEpisode> = emptyList(),
) {
    fun toSummary() =
        PodcastListSummary(
            id = id,
            name = name,
            description = description,
            revision = revision,
            episodeCount = episodeCount,
            createdAt = createdAt,
            updatedAt = updatedAt,
        )
}

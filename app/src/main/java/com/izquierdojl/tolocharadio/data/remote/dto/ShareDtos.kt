package com.izquierdojl.tolocharadio.data.remote.dto

import kotlinx.serialization.Serializable

/** Enlace compartido visto por su propietario; las fechas van en milisegundos. */
@Serializable
data class SharedLinkDto(
    val id: Long,
    val kind: String,
    val podcastId: Long,
    val podcastTitle: String,
    val episodeId: Long? = null,
    val episodeTitle: String? = null,
    val createdAt: Long,
    val expiresAt: Long,
)

/** Alta de un enlace: exactamente uno de [episodeId] o [podcastId]. */
@Serializable
data class CreateShareBody(
    val episodeId: Long? = null,
    val podcastId: Long? = null,
    val expiresInDays: Int? = null,
)

/** Enlace recién creado. El `token` va dentro de [path] y no se vuelve a entregar. */
@Serializable
data class CreatedShareDto(
    val share: SharedLinkDto,
    val path: String,
)

/** Enlaces vigentes, del más reciente al más antiguo. */
@Serializable
data class SharedLinksDto(
    val items: List<SharedLinkDto> = emptyList(),
)

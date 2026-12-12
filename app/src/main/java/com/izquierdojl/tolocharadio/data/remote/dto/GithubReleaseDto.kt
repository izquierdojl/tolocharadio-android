package com.izquierdojl.tolocharadio.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Subconjunto de la respuesta de la API pública de GitHub
 * `GET /repos/{owner}/{repo}/releases/latest` que consume spec 0066
 * (contrato `contracts/github-releases-api.md`). Todos los campos son
 * anulables a propósito: el DTO se parsea con el `Json` tolerante del repo
 * y la conversión a dominio decide si la respuesta es utilizable.
 */
@Serializable
data class GithubReleaseDto(
    @SerialName("tag_name") val tagName: String? = null,
    @SerialName("assets") val assets: List<GithubAssetDto>? = null,
)

/** Asset publicado en la release (solo los campos que lee la feature). */
@Serializable
data class GithubAssetDto(
    @SerialName("name") val name: String? = null,
    @SerialName("browser_download_url") val browserDownloadUrl: String? = null,
    @SerialName("size") val size: Long? = null,
    @SerialName("digest") val digest: String? = null,
)

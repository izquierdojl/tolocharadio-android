package com.izquierdojl.tolocharadio.data.remote.dto

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/**
 * Reglas de una lista inteligente (spec 0067). El servidor evalúa siempre; la app
 * solo construye el objeto completo normalizado y muestra el resultado. `status` y
 * `sort` son texto del contrato (valores validados en dominio): un valor futuro del
 * servidor no debe romper la decodificación. Al codificar se emiten también los
 * valores por defecto (`@EncodeDefault`) para enviar el objeto completo; los
 * `null` se omiten por `explicitNulls=false` de `TolochaJson`, como el resto del API.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class SmartListRules(
    @EncodeDefault val version: Int = 1,
    @EncodeDefault val subscribedOnly: Boolean = true,
    @EncodeDefault val podcastIds: List<Long> = emptyList(),
    @EncodeDefault val categories: List<String> = emptyList(),
    val q: String? = null,
    val publishedWithinDays: Int? = null,
    @EncodeDefault val status: String = "all",
    @EncodeDefault val favoritesOnly: Boolean = false,
    val minDurationSec: Int? = null,
    val maxDurationSec: Int? = null,
    val seasonNumber: Int? = null,
    @EncodeDefault val sort: String = "recent",
    @EncodeDefault val limit: Int = 200,
)

/**
 * Resumen de una lista de episodios del usuario (specs 0065 y 0067). `containsEpisode`
 * solo llega cuando se consulta con `?episodeId=`. `kind`/`rules` ausentes en
 * servidores anteriores a 0.49.0: se tratan como manual/`null`.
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
    val kind: String = "manual",
    val rules: SmartListRules? = null,
) {
    /** `true` si es una lista inteligente (spec 0067). */
    val isSmart: Boolean get() = kind == "smart"
}

/**
 * Lista con sus episodios en el orden del usuario; en smart, el resultado evaluado
 * ahora por el servidor (tras sort+limit).
 */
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
    val kind: String = "manual",
    val rules: SmartListRules? = null,
) {
    /** `true` si es una lista inteligente (spec 0067). */
    val isSmart: Boolean get() = kind == "smart"

    fun toSummary() =
        PodcastListSummary(
            id = id,
            name = name,
            description = description,
            revision = revision,
            episodeCount = episodeCount,
            createdAt = createdAt,
            updatedAt = updatedAt,
            kind = kind,
            rules = rules,
        )
}

/** Vista previa de reglas sin persistir (spec 0067): total antes del limit e ítems. */
@Serializable
data class PodcastListPreview(
    val totalCount: Int = 0,
    val limit: Int = 200,
    val items: List<PodcastEpisode> = emptyList(),
)

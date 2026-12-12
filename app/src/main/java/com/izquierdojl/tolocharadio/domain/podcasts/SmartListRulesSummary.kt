package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.data.remote.dto.SmartListRules

/**
 * Resumen legible en español de las reglas de una lista inteligente (spec 0067),
 * para el índice y la cabecera del detalle. Los valores por defecto no aportan
 * parte: sin reglas activas el resumen es vacío y la UI no pinta nada.
 */
object SmartListRulesSummary {
    /** Límite por defecto del contrato: no aporta parte al resumen. */
    const val DEFAULT_LIMIT = 200

    /** Partes legibles de [rules] en orden estable; `null` (manual) ⇒ lista vacía. */
    @Suppress("CyclomaticComplexMethod")
    fun of(rules: SmartListRules?): List<String> {
        if (rules == null) return emptyList()
        return buildList {
            when {
                rules.podcastIds.isNotEmpty() ->
                    add(
                        if (rules.podcastIds.size == 1) {
                            "1 podcast concreto"
                        } else {
                            "${rules.podcastIds.size} podcasts concretos"
                        },
                    )
                !rules.subscribedOnly -> add("Todos los podcasts")
                else -> Unit
            }
            if (rules.categories.isNotEmpty()) {
                add("Categorías: ${rules.categories.joinToString(", ")}")
            }
            rules.q?.takeIf { it.isNotBlank() }?.let { add("Título con «$it»") }
            rules.publishedWithinDays?.let { add(if (it == 1) "Último día" else "Últimos $it días") }
            when (rules.status) {
                "unplayed" -> add("Sin escuchar")
                "in_progress" -> add("En curso")
                "completed" -> add("Completados")
                else -> Unit
            }
            if (rules.favoritesOnly) add("Solo favoritos")
            durationLabel(rules.minDurationSec, rules.maxDurationSec)?.let { add(it) }
            rules.seasonNumber?.let { add("Temporada $it") }
            when (rules.sort) {
                "oldest" -> add("orden: más antiguos primero")
                "title" -> add("orden: por título")
                "duration_desc" -> add("orden: más largos primero")
                "duration_asc" -> add("orden: más cortos primero")
                else -> Unit
            }
            if (rules.limit != DEFAULT_LIMIT) add("Máximo ${rules.limit} episodios")
        }
    }

    private fun durationLabel(
        minSec: Int?,
        maxSec: Int?,
    ): String? {
        if (minSec == null && maxSec == null) return null

        fun fmt(sec: Int): String =
            if (sec % SmartListRulesValidation.SECONDS_PER_MINUTE == 0) {
                "${sec / SmartListRulesValidation.SECONDS_PER_MINUTE} min"
            } else {
                "$sec s"
            }
        return when {
            minSec != null && maxSec != null -> "Duración ${fmt(minSec)}–${fmt(maxSec)}"
            minSec != null -> "Desde ${fmt(minSec)}"
            else -> "Hasta ${fmt(maxSec!!)}"
        }
    }
}

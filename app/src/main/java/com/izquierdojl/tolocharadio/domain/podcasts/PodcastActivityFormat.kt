package com.izquierdojl.tolocharadio.domain.podcasts

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val DAY_MS = 24L * 60 * 60 * 1000
private const val DAYS_PER_WEEK = 7
private const val DAYS_PER_MONTH = 30
private const val DAYS_PER_YEAR = 365

/**
 * Textos de actividad de un programa (spec 0065, FR-017 a FR-019).
 *
 * Replica la redacción y los umbrales de `podcastFormat.ts` de la web. Es
 * Kotlin puro: todas las funciones reciben `now`/`zone` para ser
 * deterministas y devuelven `null` cuando el dato falta o no es válido.
 */
object PodcastActivityFormat {
    private val frequencyLabels =
        mapOf(
            "daily" to "~diario",
            "several-per-week" to "~varias veces por semana",
            "weekly" to "~semanal",
            "biweekly" to "~quincenal",
            "monthly" to "~mensual",
            "quarterly" to "~trimestral",
            "sporadic" to "~esporádico",
        )

    private val dateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.forLanguageTag("es-ES"))

    /** Etiqueta de la frecuencia estimada, o `null` si falta o es desconocida. */
    fun frequencyLabel(raw: String?): String? = raw?.let { frequencyLabels[it] }

    /**
     * Antigüedad relativa: «hoy», «ayer», «hace N días|semanas|meses|años».
     * Una fecha futura es «hoy»; `null` o ≤ 0 se omite.
     */
    fun relativeAge(
        timestampMs: Long?,
        now: Long,
    ): String? {
        if (timestampMs == null || timestampMs <= 0) return null
        val diff = now - timestampMs
        val days = if (diff <= 0) 0L else diff / DAY_MS
        return when {
            days == 0L -> "hoy"
            days == 1L -> "ayer"
            days < DAYS_PER_WEEK -> "hace $days días"
            days < DAYS_PER_MONTH -> plural(days / DAYS_PER_WEEK, "semana", "semanas")
            days < DAYS_PER_YEAR -> plural(days / DAYS_PER_MONTH, "mes", "meses")
            else -> plural(days / DAYS_PER_YEAR, "año", "años")
        }
    }

    /** `true` si el último episodio supera un año de antigüedad. */
    fun isStale(
        timestampMs: Long?,
        now: Long,
    ): Boolean = timestampMs != null && timestampMs > 0 && now - timestampMs > DAYS_PER_YEAR * DAY_MS

    /** Fecha corta en español (`03 mar 2026`), o `null` si falta o no es válida. */
    fun formatDate(
        timestampMs: Long?,
        zone: ZoneId = ZoneId.systemDefault(),
    ): String? {
        if (timestampMs == null || timestampMs <= 0) return null
        return dateFormatter.format(Instant.ofEpochMilli(timestampMs).atZone(zone))
    }

    /** «1 episodio» / «N episodios», o `null` si no se conoce el número. */
    fun episodeCountLabel(count: Int?): String? = count?.let { if (it == 1) "1 episodio" else "$it episodios" }

    private fun plural(
        n: Long,
        singular: String,
        plural: String,
    ): String = if (n == 1L) "hace 1 $singular" else "hace $n $plural"
}

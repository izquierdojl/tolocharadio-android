package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.data.remote.dto.SmartListRules

/**
 * Validación espejo de las reglas de una lista inteligente (spec 0067) y sus dos
 * plantillas. Es solo UX para deshabilitar Guardar antes de enviar: el servidor
 * evalúa y manda (400 `VALIDATION_ERROR`), con los rangos del contrato v0.49.0.
 */
object SmartListRulesValidation {
    /** Valores de estado admitidos por el contrato. */
    val STATUSES = setOf("all", "unplayed", "in_progress", "completed")

    /** Valores de orden admitidos por el contrato. */
    val SORTS = setOf("recent", "oldest", "title", "duration_desc", "duration_asc")

    const val MAX_PODCASTS = 200
    const val MAX_CATEGORIES = 20
    const val MAX_CATEGORY_LENGTH = 80
    const val MAX_QUERY_LENGTH = 200
    const val MAX_LIMIT = 200
    const val MAX_DAYS = 365
    const val SECONDS_PER_MINUTE = 60

    /** Plantilla «Novedades de la semana»: últimos 7 días, más recientes primero. */
    val templateNovedades: SmartListRules =
        SmartListRules(publishedWithinDays = 7, sort = "recent")

    /** Plantilla «Sin escuchar»: solo cambia el estado sobre los defaults. */
    val templateSinEscuchar: SmartListRules =
        SmartListRules(status = "unplayed")

    /**
     * Primer error en español para mostrar junto al formulario, o `null` si las
     * reglas pasan la validación espejo. No evalúa la lista: eso es solo del servidor.
     */
    @Suppress("CyclomaticComplexMethod")
    fun validate(rules: SmartListRules): String? =
        when {
            rules.version != 1 -> "La versión de reglas no es compatible"
            rules.podcastIds.size > MAX_PODCASTS ->
                "Demasiados podcasts seleccionados (máximo $MAX_PODCASTS)"
            rules.categories.size > MAX_CATEGORIES ->
                "Demasiadas categorías (máximo $MAX_CATEGORIES)"
            rules.categories.any { it.length !in 1..MAX_CATEGORY_LENGTH } ->
                "Cada categoría debe tener entre 1 y $MAX_CATEGORY_LENGTH caracteres"
            (rules.q?.length ?: 0) > MAX_QUERY_LENGTH ->
                "El texto del título admite hasta $MAX_QUERY_LENGTH caracteres"
            rules.publishedWithinDays?.let { it !in 1..MAX_DAYS } == true ->
                "La ventana debe estar entre 1 y $MAX_DAYS días"
            rules.status !in STATUSES -> "Estado no válido"
            rules.minDurationSec?.let { it < 0 } == true ||
                rules.maxDurationSec?.let { it < 0 } == true ||
                (
                    rules.minDurationSec != null && rules.maxDurationSec != null &&
                        rules.minDurationSec > rules.maxDurationSec
                ) ->
                "La duración mínima no puede superar la máxima"
            rules.seasonNumber?.let { it <= 0 } == true ->
                "La temporada debe ser mayor que cero"
            rules.sort !in SORTS -> "Orden no válido"
            rules.limit !in 1..MAX_LIMIT -> "El límite debe estar entre 1 y $MAX_LIMIT"
            else -> null
        }

    /**
     * Parsea el texto por comas de categorías: recorta espacios, descarta vacíos
     * y retira duplicados conservando el orden.
     */
    fun parseCategories(text: String): List<String> {
        return text.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    /** Convierte los minutos tecleados en la UI a segundos del contrato (`null` si vacío). */
    fun minutesToSeconds(minutes: Int?): Int? = minutes?.times(SECONDS_PER_MINUTE)

    /** Inverso de [minutesToSeconds] para precargar los campos de la UI (`null` si vacío). */
    fun secondsToMinutes(seconds: Int?): Int? = seconds?.div(SECONDS_PER_MINUTE)
}

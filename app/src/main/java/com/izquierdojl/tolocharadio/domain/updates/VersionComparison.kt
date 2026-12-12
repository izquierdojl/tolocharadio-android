package com.izquierdojl.tolocharadio.domain.updates

/**
 * Normalización y comparación puras de versiones `X.Y.Z` (spec 0066, FR-003).
 *
 * Sin dependencias Android: testeable en JVM pura. La regla completa vive en
 * `research.md` (D3): se recorta la `v`/`V` inicial, se ignoran los sufijos
 * `-pre` y `+build`, se admiten de 1 a 3 componentes numéricos rellenando
 * con ceros (la `versionName` local puede ser `"1.0"`) y cualquier otra
 * forma devuelve `null`.
 */
object VersionComparison {
    /** Componentes de la tripleta canónica `X.Y.Z`. */
    private const val COMPONENTES: Int = 3

    /**
     * Normaliza [texto] a la tripleta `X.Y.Z`, o `null` si no es una versión
     * numérica admisible.
     */
    fun normalizar(texto: String): String? {
        var limpio = texto.trim()
        if (limpio.startsWith("v") || limpio.startsWith("V")) limpio = limpio.substring(1)
        limpio = limpio.substringBefore('-').substringBefore('+')
        val partes = limpio.split('.')
        val valores = partes.map(String::toIntOrNull)
        val validos = partes.size in 1..COMPONENTES && valores.none { it == null || it < 0 }
        return if (validos) {
            val seguros = valores.filterNotNull()
            (seguros + List(COMPONENTES - seguros.size) { 0 }).joinToString(".")
        } else {
            null
        }
    }

    /**
     * Compara dos versiones ya normalizables: negativo si [a] es menor,
     * cero si son iguales, positivo si [a] es mayor; `null` si alguna no
     * es normalizable.
     */
    fun comparar(
        a: String,
        b: String,
    ): Int? {
        val partesA = normalizar(a)?.split('.')?.mapNotNull(String::toIntOrNull) ?: return null
        val partesB = normalizar(b)?.split('.')?.mapNotNull(String::toIntOrNull) ?: return null
        for (i in 0..2) {
            val diferencia = partesA[i] - partesB[i]
            if (diferencia != 0) return diferencia
        }
        return 0
    }

    /** `true` solo si [candidata] es estrictamente mayor que [instalada] (FR-003). */
    fun esMayor(
        candidata: String,
        instalada: String,
    ): Boolean = (comparar(candidata, instalada) ?: return false) > 0
}

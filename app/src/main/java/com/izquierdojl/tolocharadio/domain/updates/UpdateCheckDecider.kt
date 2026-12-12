package com.izquierdojl.tolocharadio.domain.updates

/**
 * Decisión pura del throttle de la comprobación automática (spec 0066, FR-001).
 *
 * La fecha ([ultimoMs]) solo se sella cuando hubo respuesta del servicio, así
 * que `0` significa «nunca comprobado» y siempre toca comprobar. Un reloj
 * adelantado ([ahoraMs] < [ultimoMs]) se trata como «aún no toca» para no
 * castigar con peticiones extra.
 */
object UpdateCheckDecider {
    /** Intervalo mínimo entre comprobaciones automáticas: 24 horas. */
    const val INTERVALO_MS: Long = 24L * 60L * 60L * 1000L

    /**
     * `true` si procede comprobar ahora: solo con la preferencia activada y
     * habiendo transcurrido al menos [Intervalo] desde la última respuesta.
     */
    fun debeComprobar(
        ahoraMs: Long,
        ultimoMs: Long,
        automatico: Boolean,
    ): Boolean {
        if (!automatico) return false
        if (ultimoMs <= 0L) return true
        val transcurrido = ahoraMs - ultimoMs
        return transcurrido in INTERVALO_MS..Long.MAX_VALUE
    }
}

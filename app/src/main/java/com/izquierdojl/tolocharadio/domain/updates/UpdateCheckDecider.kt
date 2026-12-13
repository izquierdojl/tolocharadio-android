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
    /**
     * Intervalo mínimo entre comprobaciones automáticas: 6 horas (bug 0069).
     *
     * La 0066 fijaba 24 h, pero el proyecto publica varias releases al día y
     * el aviso se quedaba desfasado. Con 6 h se consulta como mucho 4 veces
     * al día, muy por debajo del límite de 60 peticiones/hora de GitHub.
     */
    const val INTERVALO_MS: Long = 6L * 60L * 60L * 1000L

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

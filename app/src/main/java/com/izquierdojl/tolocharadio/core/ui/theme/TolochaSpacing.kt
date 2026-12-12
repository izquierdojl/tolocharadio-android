package com.izquierdojl.tolocharadio.core.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Escala única de espaciado de la app (spec 0068, D2).
 *
 * Material 3 no define tokens de espaciado; esta escala es el equivalente propio que
 * ya existía para superficies (`TolochaColors`). Solo cubre márgenes, rellenos y
 * separaciones entre elementos: los tamaños de iconos/controles y las alturas fijadas
 * por la spec 0061 no forman parte de la escala.
 */
object TolochaSpacing {
    val micro = 4.dp
    val small = 8.dp
    val medium = 12.dp
    val large = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

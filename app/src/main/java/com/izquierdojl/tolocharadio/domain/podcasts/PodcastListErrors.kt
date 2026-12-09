package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.core.network.userMessage

internal val listCodeMessages =
    mapOf(
        "LIST_NAME_TAKEN" to "Ya tienes una lista con ese nombre",
        "LIST_CONFLICT" to "La lista cambió en otro dispositivo; se ha recargado",
        "VALIDATION_ERROR" to "Revisa el nombre (1 a 100 caracteres) y la descripción (hasta 500)",
        "LISTS_LIMIT_REACHED" to "Has llegado al máximo de listas",
        "LIST_ITEMS_LIMIT_REACHED" to "Esta lista está llena",
        "LIST_EMPTY" to "La lista no tiene episodios",
        "LIST_MISMATCH" to "El orden de la lista no coincide; se ha recargado",
        "QUEUE_LIMIT_REACHED" to "La cola está llena",
        "LIST_NOT_FOUND" to "Esa lista ya no existe",
        "EPISODE_NOT_FOUND" to "Ese episodio ya no existe",
    )

private const val GENERIC_VALIDATION = "Revisa el nombre (1 a 100 caracteres) y la descripción (hasta 500)"

/**
 * Mensaje en español para un error de listas (spec 0065). Se resuelve por
 * código y nunca vuelca el texto del servidor; lo no reconocido cae en el
 * mensaje general.
 */
fun DomainError.toListMessage(): String =
    when (this) {
        is DomainError.Conflict -> listCodeMessages[code] ?: userMessage()
        is DomainError.Rejected -> listCodeMessages[code] ?: userMessage()
        is DomainError.NotFound -> listCodeMessages[code] ?: userMessage()
        is DomainError.Validation -> GENERIC_VALIDATION
        else -> userMessage()
    }

package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.core.network.userMessage

internal val listCodeMessages =
    mapOf(
        "LIST_NAME_TAKEN" to "Ya tienes una lista con ese nombre",
        "LIST_CONFLICT" to "La lista cambió en otro dispositivo; se ha recargado",
        "VALIDATION_ERROR" to "Revisa los datos de la lista: nombre de 1 a 100 caracteres, " +
            "descripción de hasta 500 y reglas válidas",
        "LIST_SMART_READONLY" to "Es una lista inteligente: su contenido se actualiza solo " +
            "y no se edita a mano",
        "PODCASTS_DISABLED" to "Los podcasts están desactivados en este servidor",
        "LISTS_LIMIT_REACHED" to "Has llegado al máximo de listas",
        "LIST_ITEMS_LIMIT_REACHED" to "Esta lista está llena",
        "LIST_EMPTY" to "La lista no tiene episodios",
        "LIST_MISMATCH" to "El orden de la lista no coincide; se ha recargado",
        "QUEUE_LIMIT_REACHED" to "La cola está llena",
        "LIST_NOT_FOUND" to "Esa lista ya no existe",
        "EPISODE_NOT_FOUND" to "Ese episodio ya no existe",
    )

private const val GENERIC_VALIDATION =
    "Revisa los datos de la lista: nombre de 1 a 100 caracteres, descripción de hasta 500 y reglas válidas"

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
        // 403 con código propio (podcasts desactivados) no es un fallo de sesión.
        is DomainError.Unauthorized -> listCodeMessages[code] ?: userMessage()
        else -> userMessage()
    }

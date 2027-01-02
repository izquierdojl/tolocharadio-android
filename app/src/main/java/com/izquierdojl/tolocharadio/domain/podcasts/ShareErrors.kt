package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.core.network.userMessage

private const val INVALID_REQUEST = "No se pudo completar la petición. Inténtalo de nuevo."

/**
 * Texto para un fallo de los enlaces compartidos: el mensaje del servidor
 * cuando está redactado para la persona; en validación, uno propio, porque
 * el suyo puede ser técnico.
 */
fun DomainError.shareMessage(): String =
    when (this) {
        is DomainError.Rejected -> message.ifBlank { userMessage() }
        is DomainError.Validation -> INVALID_REQUEST
        else -> userMessage()
    }

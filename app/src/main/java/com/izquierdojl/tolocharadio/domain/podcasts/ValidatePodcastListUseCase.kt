package com.izquierdojl.tolocharadio.domain.podcasts

import javax.inject.Inject

private const val MAX_NAME = 100
private const val MAX_DESCRIPTION = 500

/** Resultado de validar el formulario de una lista. */
sealed interface ListValidation {
    /** Datos listos para enviar: nombre recortado y descripción `null` si está vacía. */
    data class Valid(val name: String, val description: String?) : ListValidation

    /** Errores por campo, para mostrarlos junto al control. */
    data class Invalid(val nameError: String?, val descriptionError: String?) : ListValidation
}

/**
 * Reglas de nombre (1 a 100) y descripción (hasta 500) de una lista, tras
 * recortar espacios. La longitud se mide en unidades UTF-16 igual que el
 * servidor, de modo que un emoji cuenta como dos. La UI no duplica estas
 * reglas (spec 0065, data-model.md `PodcastListSummary.name` y
 * `PodcastListSummary.description`).
 */
class ValidatePodcastListUseCase
    @Inject
    constructor() {
        operator fun invoke(
            name: String,
            description: String?,
        ): ListValidation {
            val trimmedName = name.trim()
            val trimmedDescription = description?.trim()?.ifEmpty { null }
            val nameError =
                when {
                    trimmedName.isEmpty() -> "Escribe un nombre"
                    trimmedName.length > MAX_NAME -> "El nombre admite hasta $MAX_NAME caracteres"
                    else -> null
                }
            val descriptionError =
                if ((trimmedDescription?.length ?: 0) > MAX_DESCRIPTION) {
                    "La descripción admite hasta $MAX_DESCRIPTION caracteres"
                } else {
                    null
                }
            return if (nameError == null && descriptionError == null) {
                ListValidation.Valid(trimmedName, trimmedDescription)
            } else {
                ListValidation.Invalid(nameError, descriptionError)
            }
        }

        /** Mensaje junto al campo del nombre para un error del servidor, o `null` si no es del formulario. */
        fun nameErrorFor(code: String): String? =
            when (code) {
                "LIST_NAME_TAKEN", "VALIDATION_ERROR" -> listCodeMessages[code]
                else -> null
            }
    }

package com.izquierdojl.tolocharadio.feature.podcasts.share

import com.izquierdojl.tolocharadio.domain.podcasts.DEFAULT_SHARE_EXPIRY_DAYS

/** Estado del diálogo de enlace compartido (spec 0076, data-model). */
sealed interface ShareLinkUi {
    data object Hidden : ShareLinkUi

    /** Eligiendo caducidad; [startSec] es nulo si no se puede empezar en un momento concreto. */
    data class Choosing(
        val days: Int = DEFAULT_SHARE_EXPIRY_DAYS,
        val startSec: Long? = null,
        val startSelected: Boolean = false,
        val privateServer: Boolean = false,
        val error: String? = null,
        val canEditServer: Boolean = false,
    ) : ShareLinkUi

    /** Petición en curso; no se puede cerrar. */
    data class Creating(val choice: Choosing) : ShareLinkUi

    /** Enlace creado. Solo vive en memoria. */
    data class Created(
        val url: String,
        val privateServer: Boolean,
    ) : ShareLinkUi
}

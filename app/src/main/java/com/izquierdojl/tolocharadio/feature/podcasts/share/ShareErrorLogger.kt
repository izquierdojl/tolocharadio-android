package com.izquierdojl.tolocharadio.feature.podcasts.share

import android.util.Log
import com.izquierdojl.tolocharadio.core.network.DomainError
import javax.inject.Inject

/**
 * Registro de los fallos de enlaces compartidos (Principio IV): tag fijo, tipo,
 * código y causa; sin URL, clave, títulos ni mensaje del servidor.
 */
class ShareErrorLogger
    @Inject
    constructor() {
        /** Registra [error] ocurrido en [operation] (`create`, `list` o `revoke`). */
        fun log(
            operation: String,
            error: DomainError,
        ) {
            val (kind, code, cause) =
                when (error) {
                    is DomainError.Unauthorized -> Triple("unauthorized", error.code, null)
                    is DomainError.NotFound -> Triple("not_found", error.code, null)
                    is DomainError.Conflict -> Triple("conflict", error.code, null)
                    is DomainError.Rejected -> Triple("rejected", error.code, null)
                    is DomainError.Validation -> Triple("validation", null, null)
                    is DomainError.Unavailable -> Triple("unavailable", null, error.cause)
                    is DomainError.Unknown -> Triple("unknown", null, error.cause)
                }
            Log.e(TAG, "share $operation failed: $kind code=${code.orEmpty()}", cause)
        }

        private companion object {
            const val TAG = "ShareLinks"
        }
    }

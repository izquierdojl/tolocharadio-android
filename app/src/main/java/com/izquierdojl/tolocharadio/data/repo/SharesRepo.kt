package com.izquierdojl.tolocharadio.data.repo

import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.safeMessageCall
import com.izquierdojl.tolocharadio.data.remote.api.SharesApi
import com.izquierdojl.tolocharadio.data.remote.dto.CreateShareBody
import com.izquierdojl.tolocharadio.data.remote.dto.CreatedShareDto
import com.izquierdojl.tolocharadio.data.remote.dto.SharedLinkDto
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Base del servidor contra el que trabaja la red, sin `api/v1/`. Los enlaces
 * se forman con ella para que apunten al servidor que creó la clave.
 */
data class ServerBaseUrl(val value: String)

/** Qué se comparte con un enlace. */
sealed interface ShareSubject {
    data class Episode(val episodeId: Long) : ShareSubject

    data class Podcast(val podcastId: Long) : ShareSubject
}

/**
 * Enlaces compartidos del servidor (spec 0076). No lanza: los errores llegan
 * como [ApiResult.Err] y conservan el mensaje del servidor. No guarda nada.
 */
@Singleton
class SharesRepo
    @Inject
    constructor(private val api: SharesApi) {
        /** Crea un enlace nuevo; cada llamada genera uno distinto. */
        suspend fun create(
            subject: ShareSubject,
            expiresInDays: Int,
        ): ApiResult<CreatedShareDto> {
            val body =
                when (subject) {
                    is ShareSubject.Episode ->
                        CreateShareBody(episodeId = subject.episodeId, expiresInDays = expiresInDays)
                    is ShareSubject.Podcast ->
                        CreateShareBody(podcastId = subject.podcastId, expiresInDays = expiresInDays)
                }
            return safeMessageCall { api.create(body) }
        }

        /** Enlaces vigentes, en el orden del servidor. */
        suspend fun list(): ApiResult<List<SharedLinkDto>> =
            when (val r = safeMessageCall { api.list() }) {
                is ApiResult.Ok -> ApiResult.Ok(r.value.items)
                is ApiResult.Err -> r
            }

        /** Retira el enlace [id]. */
        suspend fun revoke(id: Long): ApiResult<Unit> =
            when (val r = safeMessageCall { api.revoke(id) }) {
                is ApiResult.Ok -> ApiResult.Ok(Unit)
                is ApiResult.Err -> r
            }
    }

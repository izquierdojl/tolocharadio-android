package com.izquierdojl.tolocharadio.core.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import retrofit2.Response
import java.io.IOException

/** Resultado de una llamada al backend `/api/v1`. */
sealed interface ApiResult<out T> {
    data class Ok<T>(val value: T) : ApiResult<T>

    data class Err(val error: DomainError) : ApiResult<Nothing>
}

@Serializable
private data class ErrorEnvelope(val error: ErrorBody)

@Serializable
private data class ErrorBody(
    val code: String = "UNKNOWN",
    val message: String = "",
    val status: Int = 0,
    val details: List<ErrorDetail> = emptyList(),
)

@Serializable
private data class ErrorDetail(val field: String = "", val message: String = "")

private val envelopeJson = Json { ignoreUnknownKeys = true }

private const val HTTP_BAD_REQUEST = 400
private const val HTTP_UNAUTHORIZED = 401
private const val HTTP_FORBIDDEN = 403
private const val HTTP_NOT_FOUND = 404
private const val HTTP_CONFLICT = 409
private const val HTTP_UNPROCESSABLE = 422
private const val HTTP_UNAVAILABLE = 503

/**
 * Mapea un `Response` HTTP al error de dominio (FR-011). Con
 * [codedBadRequest] un 400 conserva su código de negocio como
 * [DomainError.Rejected]; sin él sigue siendo [DomainError.Unknown].
 */
fun mapHttpError(
    code: Int,
    rawBody: String?,
    codedBadRequest: Boolean = false,
): DomainError {
    if (code == HTTP_UNAUTHORIZED || code == HTTP_FORBIDDEN) return DomainError.Unauthorized(extractCode(rawBody))
    val body = rawBody?.let { runCatching { envelopeJson.decodeFromString<ErrorEnvelope>(it).error }.getOrNull() }
    return when (code) {
        HTTP_BAD_REQUEST -> badRequest(body, code, codedBadRequest)
        HTTP_NOT_FOUND -> DomainError.NotFound(body?.code ?: "NOT_FOUND")
        HTTP_CONFLICT -> DomainError.Conflict(body?.code ?: "CONFLICT", body?.message.orEmpty())
        HTTP_UNPROCESSABLE -> DomainError.Validation(body?.details?.map { FieldError(it.field, it.message) }.orEmpty())
        HTTP_UNAVAILABLE -> DomainError.Unavailable("")
        else -> unknown(body, code)
    }
}

private fun unknown(
    body: ErrorBody?,
    code: Int,
): DomainError = DomainError.Unknown(body?.message?.ifBlank { null } ?: "Error $code")

private fun extractCode(rawBody: String?): String =
    rawBody?.let { runCatching { envelopeJson.decodeFromString<ErrorEnvelope>(it).error.code }.getOrNull() }
        ?: "UNAUTHORIZED"

/** Ejecuta una llamada Retrofit capturando red y HTTP a [ApiResult]. */
@Suppress("TooGenericExceptionCaught") // Fallback intencional: todo error no-IO mapea a Unknown (FR-011).
suspend fun <T> safeCall(call: suspend () -> Response<T>): ApiResult<T> = executeCall(codedBadRequest = false, call)

/** Como [safeCall], pero un 400 conserva su código de negocio ([DomainError.Rejected]). */
suspend fun <T> safeCodedCall(call: suspend () -> Response<T>): ApiResult<T> = executeCall(codedBadRequest = true, call)

@Suppress("TooGenericExceptionCaught")
private suspend fun <T> executeCall(
    codedBadRequest: Boolean,
    call: suspend () -> Response<T>,
): ApiResult<T> {
    return try {
        val response = call()
        if (response.isSuccessful) {
            val body = response.body()
            if (body != null) ApiResult.Ok(body) else ApiResult.Err(DomainError.Unknown("Respuesta vacía"))
        } else {
            ApiResult.Err(mapHttpError(response.code(), response.errorBody()?.string(), codedBadRequest))
        }
    } catch (e: IOException) {
        ApiResult.Err(DomainError.Unavailable("Sin conexión a internet.", e))
    } catch (e: Exception) {
        ApiResult.Err(DomainError.Unknown(e.message ?: "Error inesperado", e))
    }
}

private fun badRequest(
    body: ErrorBody?,
    code: Int,
    coded: Boolean,
): DomainError = if (coded && body != null) DomainError.Rejected(body.code, body.message) else unknown(body, code)

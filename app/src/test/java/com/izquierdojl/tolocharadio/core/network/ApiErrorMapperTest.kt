package com.izquierdojl.tolocharadio.core.network

import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class ApiErrorMapperTest {
    @Test
    fun `401 mapea a Unauthorized`() {
        val e = mapHttpError(401, null)
        assertTrue(e is DomainError.Unauthorized)
    }

    @Test
    fun `404 mapea a NotFound con codigo del servidor`() {
        val e = mapHttpError(404, """{"error":{"code":"STATION_GONE","message":"x","status":404}}""")
        assertEquals(DomainError.NotFound("STATION_GONE"), e)
    }

    @Test
    fun `409 mapea a Conflict`() {
        val e = mapHttpError(409, """{"error":{"code":"EMAIL_TAKEN","message":"En uso","status":409}}""")
        assertTrue(e is DomainError.Conflict)
    }

    @Test
    fun `422 mapea a Validation con detalles por campo`() {
        val e =
            mapHttpError(
                422,
                """{"error":{"code":"INVALID","message":"m","status":422,
                "details":[{"field":"password","message":"Mínimo 8"}]}}""",
            )
        assertEquals(DomainError.Validation(listOf(FieldError("password", "Mínimo 8"))), e)
    }

    @Test
    fun `503 mapea a Unavailable`() {
        assertTrue(mapHttpError(503, null) is DomainError.Unavailable)
    }

    @Test
    fun `403 mapea a Unauthorized`() {
        assertTrue(mapHttpError(403, null) is DomainError.Unauthorized)
    }

    @Test
    fun `mensajes de usuario en espanol sin texto tecnico`() {
        assertTrue(DomainError.Unauthorized("X").userMessage().contains("autenticar"))
        assertTrue(DomainError.Unavailable("").userMessage().contains("conexión"))
    }

    private fun errorBody(
        code: String,
        status: Int,
    ) = """{"error":{"code":"$code","message":"Mensaje del servidor","status":$status}}"""
        .toResponseBody()

    private suspend fun messageError(
        status: Int,
        body: okhttp3.ResponseBody,
    ) = (safeMessageCall<Unit> { Response.error(status, body) } as ApiResult.Err).error

    @Test
    fun `safeMessageCall conserva codigo y mensaje en 403, 404 y 409`() =
        runTest {
            listOf(403 to "SHARING_DISABLED", 404 to "SHARE_NOT_FOUND", 409 to "SHARE_LIMIT_REACHED")
                .forEach { (status, code) ->
                    assertEquals(
                        DomainError.Rejected(code, "Mensaje del servidor"),
                        messageError(status, errorBody(code, status)),
                    )
                }
        }

    @Test
    fun `safeMessageCall mantiene el mapeo de 401, 422 y cuerpos ilegibles`() =
        runTest {
            assertTrue(messageError(401, errorBody("UNAUTHORIZED", 401)) is DomainError.Unauthorized)
            assertTrue(messageError(422, errorBody("VALIDATION_ERROR", 422)) is DomainError.Validation)
            assertTrue(messageError(403, "<html>".toResponseBody()) is DomainError.Unauthorized)
            assertTrue(messageError(404, "".toResponseBody()) is DomainError.NotFound)
        }
}

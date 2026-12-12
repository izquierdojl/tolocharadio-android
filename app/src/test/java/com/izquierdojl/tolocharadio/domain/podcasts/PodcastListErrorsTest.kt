package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.core.network.DomainError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Mensajes en español de los errores de listas (spec 0065, contracts/api-listas.md). */
class PodcastListErrorsTest {
    private val serverText = "texto crudo del servidor"

    @Test
    fun `nombre repetido`() {
        val error = DomainError.Conflict("LIST_NAME_TAKEN", serverText)
        assertEquals("Ya tienes una lista con ese nombre", error.toListMessage())
    }

    @Test
    fun `conflicto de orden`() {
        val error = DomainError.Conflict("LIST_CONFLICT", serverText)
        assertEquals("La lista cambió en otro dispositivo; se ha recargado", error.toListMessage())
    }

    @Test
    fun `rechazos 400 por codigo`() {
        val esperado =
            mapOf(
                "VALIDATION_ERROR" to "Revisa los datos de la lista: nombre de 1 a 100 caracteres, " +
                    "descripción de hasta 500 y reglas válidas",
                "LISTS_LIMIT_REACHED" to "Has llegado al máximo de listas",
                "LIST_ITEMS_LIMIT_REACHED" to "Esta lista está llena",
                "LIST_EMPTY" to "La lista no tiene episodios",
                "LIST_MISMATCH" to "El orden de la lista no coincide; se ha recargado",
                "LIST_SMART_READONLY" to "Es una lista inteligente: su contenido se actualiza solo " +
                    "y no se edita a mano",
                "QUEUE_LIMIT_REACHED" to "La cola está llena",
            )
        esperado.forEach { (code, message) ->
            assertEquals(code, message, DomainError.Rejected(code, serverText).toListMessage())
        }
    }

    @Test
    fun `podcasts desactivados en el servidor`() {
        val error = DomainError.Unauthorized("PODCASTS_DISABLED")
        assertEquals("Los podcasts están desactivados en este servidor", error.toListMessage())
    }

    @Test
    fun `la cola llena tambien llega como conflicto`() {
        val error = DomainError.Conflict("QUEUE_LIMIT_REACHED", serverText)
        assertEquals("La cola está llena", error.toListMessage())
    }

    @Test
    fun `no encontrados`() {
        assertEquals("Esa lista ya no existe", DomainError.NotFound("LIST_NOT_FOUND").toListMessage())
        assertEquals("Ese episodio ya no existe", DomainError.NotFound("EPISODE_NOT_FOUND").toListMessage())
    }

    @Test
    fun `rechazo desconocido no vuelca el texto del servidor`() {
        val message = DomainError.Rejected("OTRO", serverText).toListMessage()
        assertFalse(message.contains(serverText))
        assertEquals("Algo ha fallado. Inténtalo de nuevo.", message)
    }

    @Test
    fun `red y sesion delegan en el mensaje general`() {
        assertEquals(
            "Servicio no disponible. Comprueba tu conexión e inténtalo de nuevo.",
            DomainError.Unavailable("").toListMessage(),
        )
        assertEquals(
            "No se pudo autenticar con el servidor. Revisa el email y la contraseña.",
            DomainError.Unauthorized("UNAUTHORIZED").toListMessage(),
        )
    }
}

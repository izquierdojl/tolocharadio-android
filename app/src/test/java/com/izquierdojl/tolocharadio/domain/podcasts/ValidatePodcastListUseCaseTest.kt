package com.izquierdojl.tolocharadio.domain.podcasts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Validación de nombre y descripción de una lista (spec 0065, data-model.md). */
class ValidatePodcastListUseCaseTest {
    private val validate = ValidatePodcastListUseCase()

    private fun valid(result: ListValidation) = result as ListValidation.Valid

    private fun invalid(result: ListValidation) = result as ListValidation.Invalid

    @Test
    fun `recorta nombre y descripcion`() {
        val r = valid(validate("  Para el coche  ", "  Viajes largos \n"))
        assertEquals("Para el coche", r.name)
        assertEquals("Viajes largos", r.description)
    }

    @Test
    fun `descripcion vacia o en blanco pasa a null`() {
        assertNull(valid(validate("Coche", "")).description)
        assertNull(valid(validate("Coche", "   ")).description)
        assertNull(valid(validate("Coche", null)).description)
    }

    @Test
    fun `nombre vacio o solo espacios se rechaza junto al campo`() {
        listOf("", "   ", "\n\t").forEach {
            assertEquals("Escribe un nombre", invalid(validate(it, null)).nameError)
        }
    }

    @Test
    fun `nombre de 100 caracteres vale y de 101 no`() {
        valid(validate("a".repeat(100), null))
        assertEquals("El nombre admite hasta 100 caracteres", invalid(validate("a".repeat(101), null)).nameError)
    }

    @Test
    fun `los emojis cuentan como el servidor, en unidades UTF-16`() {
        // Cada emoji ocupa 2 unidades: 50 caben y 51 no.
        valid(validate("😀".repeat(50), null))
        assertTrue(invalid(validate("😀".repeat(51), null)).nameError != null)
    }

    @Test
    fun `descripcion de 500 caracteres vale y de 501 no`() {
        valid(validate("Coche", "d".repeat(500)))
        val r = invalid(validate("Coche", "d".repeat(501)))
        assertEquals("La descripción admite hasta 500 caracteres", r.descriptionError)
        assertNull(r.nameError)
    }

    @Test
    fun `informa de ambos errores a la vez`() {
        val r = invalid(validate("", "d".repeat(501)))
        assertEquals("Escribe un nombre", r.nameError)
        assertEquals("La descripción admite hasta 500 caracteres", r.descriptionError)
    }

    @Test
    fun `el servidor repetido o invalido se mapea al campo del nombre`() {
        assertEquals("Ya tienes una lista con ese nombre", validate.nameErrorFor("LIST_NAME_TAKEN"))
        assertEquals(
            "Revisa los datos de la lista: nombre de 1 a 100 caracteres, " +
                "descripción de hasta 500 y reglas válidas",
            validate.nameErrorFor("VALIDATION_ERROR"),
        )
        assertNull(validate.nameErrorFor("LISTS_LIMIT_REACHED"))
    }
}

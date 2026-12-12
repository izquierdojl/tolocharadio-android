package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.data.remote.dto.SmartListRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Validación espejo y plantillas de reglas inteligentes (spec 0067, T007). */
class SmartListRulesValidatorTest {
    private fun validate(rules: SmartListRules = SmartListRules()) = SmartListRulesValidation.validate(rules)

    @Test
    fun `los defaults son validos`() {
        assertNull(validate())
        val rules = SmartListRules()
        assertEquals(1, rules.version)
        assertTrue(rules.subscribedOnly)
        assertEquals(emptyList<Long>(), rules.podcastIds)
        assertEquals(emptyList<String>(), rules.categories)
        assertEquals("all", rules.status)
        assertEquals(false, rules.favoritesOnly)
        assertEquals("recent", rules.sort)
        assertEquals(200, rules.limit)
    }

    @Test
    fun `version obligatoria`() {
        assertEquals("La versión de reglas no es compatible", validate(SmartListRules(version = 2)))
    }

    @Test
    fun `podcastIds con limite 200`() {
        assertNull(validate(SmartListRules(podcastIds = (1L..200L).toList())))
        assertTrue(validate(SmartListRules(podcastIds = (1L..201L).toList()))!!.contains("200"))
    }

    @Test
    fun `categorias parseo y limites`() {
        assertEquals(listOf("humor", "cienes"), SmartListRulesValidation.parseCategories(" humor, cienes ,"))
        assertEquals(emptyList<String>(), SmartListRulesValidation.parseCategories(" , ,"))
        assertNull(validate(SmartListRules(categories = listOf("a"))))
        assertTrue(validate(SmartListRules(categories = List(21) { "c$it" }))!!.contains("20"))
        assertTrue(validate(SmartListRules(categories = listOf("x".repeat(81))))!!.contains("80"))
        assertTrue(validate(SmartListRules(categories = listOf(""))).isNullOrBlank().not())
    }

    @Test
    fun `texto ventana estado y limite`() {
        assertTrue(validate(SmartListRules(q = "x".repeat(201)))!!.contains("200"))
        assertTrue(validate(SmartListRules(publishedWithinDays = 0)).isNullOrBlank().not())
        assertTrue(validate(SmartListRules(publishedWithinDays = 366))!!.contains("365"))
        assertEquals("Estado no válido", validate(SmartListRules(status = "bogus")))
        assertTrue(validate(SmartListRules(limit = 0))!!.contains("límite"))
        assertTrue(validate(SmartListRules(limit = 201))!!.contains("límite"))
        assertNull(validate(SmartListRules(limit = 1)))
    }

    @Test
    fun `duracion y temporada`() {
        assertTrue(validate(SmartListRules(minDurationSec = -1)).isNullOrBlank().not())
        assertTrue(validate(SmartListRules(minDurationSec = 600, maxDurationSec = 300))!!.contains("mínima"))
        assertNull(validate(SmartListRules(minDurationSec = 0, maxDurationSec = 0)))
        assertTrue(validate(SmartListRules(seasonNumber = 0))!!.contains("temporada"))
        assertNull(validate(SmartListRules(seasonNumber = 3)))
    }

    @Test
    fun `orden solo valores del contrato`() {
        assertEquals("Orden no válido", validate(SmartListRules(sort = "random")))
        listOf("recent", "oldest", "title", "duration_desc", "duration_asc").forEach {
            assertNull(validate(SmartListRules(sort = it)))
        }
    }

    @Test
    fun `subscribedOnly se conserva aunque haya podcasts`() {
        val rules = SmartListRules(subscribedOnly = false, podcastIds = listOf(7L))
        assertNull(validate(rules))
        assertNull(SmartListRulesValidation.validate(rules.copy(subscribedOnly = true)))
    }

    @Test
    fun `plantilla novedades de la semana`() {
        val rules = SmartListRulesValidation.templateNovedades
        assertEquals(7, rules.publishedWithinDays)
        assertEquals("recent", rules.sort)
        assertNull(validate(rules))
    }

    @Test
    fun `plantilla sin escuchar solo cambia el estado`() {
        val rules = SmartListRulesValidation.templateSinEscuchar
        assertEquals("unplayed", rules.status)
        assertTrue(rules.subscribedOnly)
        assertEquals("recent", rules.sort)
        assertEquals(200, rules.limit)
        assertNull(validate(rules))
    }
}

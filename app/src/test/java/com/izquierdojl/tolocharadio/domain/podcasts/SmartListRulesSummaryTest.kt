package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.data.remote.dto.SmartListRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Resumen legible de reglas inteligentes (spec 0067, T008). */
class SmartListRulesSummaryTest {
    @Test
    fun `sin reglas no hay resumen`() {
        assertEquals(emptyList<String>(), SmartListRulesSummary.of(null))
    }

    @Test
    fun `los defaults no ensucian el resumen`() {
        assertEquals(emptyList<String>(), SmartListRulesSummary.of(SmartListRules()))
    }

    @Test
    fun `cada campo presente aporta su parte`() {
        val parts =
            SmartListRulesSummary.of(
                SmartListRules(
                    subscribedOnly = false,
                    podcastIds = listOf(7L, 8L),
                    categories = listOf("humor", "ciencia"),
                    q = "tren",
                    publishedWithinDays = 7,
                    status = "unplayed",
                    favoritesOnly = true,
                    minDurationSec = 600,
                    seasonNumber = 2,
                    sort = "oldest",
                    limit = 50,
                ),
            )

        assertTrue(parts.any { it.contains("2 podcasts") })
        assertTrue(parts.any { it.contains("humor") && it.contains("ciencia") })
        assertTrue(parts.any { it.contains("tren") })
        assertTrue(parts.any { it.contains("7 días") })
        assertTrue(parts.any { it.contains("Sin escuchar") })
        assertTrue(parts.any { it.contains("favoritos") })
        assertTrue(parts.any { it.contains("10 min") })
        assertTrue(parts.any { it.contains("Temporada 2") })
        assertTrue(parts.any { it.contains("más antiguos") })
        assertTrue(parts.any { it.contains("50") })
    }

    @Test
    fun `el resumen es estable para el mismo objeto`() {
        val rules = SmartListRules(status = "in_progress", favoritesOnly = true)
        assertEquals(SmartListRulesSummary.of(rules), SmartListRulesSummary.of(rules))
        assertTrue(SmartListRulesSummary.of(rules).any { it.contains("En curso") })
    }
}

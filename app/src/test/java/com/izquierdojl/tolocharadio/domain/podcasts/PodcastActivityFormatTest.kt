package com.izquierdojl.tolocharadio.domain.podcasts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

/**
 * Paridad con `podcastFormat.ts` de la web (spec 0065, research D8).
 * Todas las funciones reciben `now` para ser deterministas.
 */
class PodcastActivityFormatTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = 1_800_000_000_000L

    @Test
    fun `las siete etiquetas de frecuencia`() {
        val esperado =
            mapOf(
                "daily" to "~diario",
                "several-per-week" to "~varias veces por semana",
                "weekly" to "~semanal",
                "biweekly" to "~quincenal",
                "monthly" to "~mensual",
                "quarterly" to "~trimestral",
                "sporadic" to "~esporádico",
            )
        esperado.forEach { (raw, etiqueta) ->
            assertEquals(raw, etiqueta, PodcastActivityFormat.frequencyLabel(raw))
        }
    }

    @Test
    fun `frecuencia ausente o desconocida se omite`() {
        assertNull(PodcastActivityFormat.frequencyLabel(null))
        assertNull(PodcastActivityFormat.frequencyLabel(""))
        assertNull(PodcastActivityFormat.frequencyLabel("hourly"))
    }

    @Test
    fun `antiguedad hoy y ayer`() {
        assertEquals("hoy", PodcastActivityFormat.relativeAge(now - 1_000, now))
        assertEquals("hoy", PodcastActivityFormat.relativeAge(now - 23 * 60 * 60 * 1000L, now))
        assertEquals("ayer", PodcastActivityFormat.relativeAge(now - day, now))
        assertEquals("ayer", PodcastActivityFormat.relativeAge(now - day - 1_000, now))
    }

    @Test
    fun `antiguedad en dias hasta una semana`() {
        assertEquals("hace 2 días", PodcastActivityFormat.relativeAge(now - 2 * day, now))
        assertEquals("hace 6 días", PodcastActivityFormat.relativeAge(now - 6 * day, now))
    }

    @Test
    fun `antiguedad en semanas hasta los 30 dias`() {
        assertEquals("hace 1 semana", PodcastActivityFormat.relativeAge(now - 7 * day, now))
        assertEquals("hace 1 semana", PodcastActivityFormat.relativeAge(now - 13 * day, now))
        assertEquals("hace 2 semanas", PodcastActivityFormat.relativeAge(now - 14 * day, now))
        assertEquals("hace 4 semanas", PodcastActivityFormat.relativeAge(now - 29 * day, now))
    }

    @Test
    fun `antiguedad en meses hasta el anio`() {
        assertEquals("hace 1 mes", PodcastActivityFormat.relativeAge(now - 30 * day, now))
        assertEquals("hace 1 mes", PodcastActivityFormat.relativeAge(now - 59 * day, now))
        assertEquals("hace 2 meses", PodcastActivityFormat.relativeAge(now - 60 * day, now))
        assertEquals("hace 12 meses", PodcastActivityFormat.relativeAge(now - 364 * day, now))
    }

    @Test
    fun `antiguedad en anios`() {
        assertEquals("hace 1 año", PodcastActivityFormat.relativeAge(now - 365 * day, now))
        assertEquals("hace 1 año", PodcastActivityFormat.relativeAge(now - 729 * day, now))
        assertEquals("hace 2 años", PodcastActivityFormat.relativeAge(now - 730 * day, now))
    }

    @Test
    fun `fecha futura se trata como hoy y la invalida se omite`() {
        assertEquals("hoy", PodcastActivityFormat.relativeAge(now + 5 * day, now))
        assertNull(PodcastActivityFormat.relativeAge(null, now))
        assertNull(PodcastActivityFormat.relativeAge(0L, now))
        assertNull(PodcastActivityFormat.relativeAge(-5L, now))
    }

    @Test
    fun `inactividad al superar un anio`() {
        assertFalse(PodcastActivityFormat.isStale(now - 365 * day, now))
        assertTrue(PodcastActivityFormat.isStale(now - 365 * day - 1, now))
        assertFalse(PodcastActivityFormat.isStale(now - day, now))
        assertFalse(PodcastActivityFormat.isStale(null, now))
        assertFalse(PodcastActivityFormat.isStale(0L, now))
    }

    @Test
    fun `fecha del episodio en espanol`() {
        val ts = ZonedDateTime.of(2026, 3, 3, 12, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
        assertEquals("03 mar 2026", PodcastActivityFormat.formatDate(ts, ZoneOffset.UTC))
        assertNull(PodcastActivityFormat.formatDate(null, ZoneOffset.UTC))
        assertNull(PodcastActivityFormat.formatDate(0L, ZoneOffset.UTC))
    }

    @Test
    fun `numero de episodios en singular y plural`() {
        assertEquals("1 episodio", PodcastActivityFormat.episodeCountLabel(1))
        assertEquals("120 episodios", PodcastActivityFormat.episodeCountLabel(120))
        assertEquals("0 episodios", PodcastActivityFormat.episodeCountLabel(0))
        assertNull(PodcastActivityFormat.episodeCountLabel(null))
    }
}

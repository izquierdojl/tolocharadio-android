package com.izquierdojl.tolocharadio.data.remote.dto

import com.izquierdojl.tolocharadio.core.network.TolochaJson
import kotlinx.serialization.decodeFromString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Datos de actividad de Descubrir (spec 0065, US4). Los ejemplos salen de
 * `contracts/api-listas.md`; los campos pueden faltar o ser `null`.
 */
class PodcastSearchResultActivityTest {
    @Test
    fun `resultado con los tres datos de actividad`() {
        val json =
            """{"title":"Programa","feedUrl":"https://example.org/feed.xml","categories":["Noticias"],""" +
                """"latestEpisodeAt":1760000000000,"episodeCount":120,"estimatedFrequency":"weekly"}"""
        val result = TolochaJson.decodeFromString<PodcastSearchResult>(json)
        assertEquals(1_760_000_000_000L, result.latestEpisodeAt)
        assertEquals(120, result.episodeCount)
        assertEquals("weekly", result.estimatedFrequency)
    }

    @Test
    fun `servidor antiguo sin datos de actividad`() {
        val result =
            TolochaJson.decodeFromString<PodcastSearchResult>(
                """{"title":"Programa","feedUrl":"https://example.org/feed.xml"}""",
            )
        assertNull(result.latestEpisodeAt)
        assertNull(result.episodeCount)
        assertNull(result.estimatedFrequency)
    }

    @Test
    fun `datos de actividad nulos`() {
        val json =
            """{"title":"P","feedUrl":"https://example.org/f.xml","latestEpisodeAt":null,""" +
                """"episodeCount":null,"estimatedFrequency":null}"""
        val result = TolochaJson.decodeFromString<PodcastSearchResult>(json)
        assertNull(result.latestEpisodeAt)
        assertNull(result.episodeCount)
        assertNull(result.estimatedFrequency)
    }

    @Test
    fun `una frecuencia desconocida no rompe la deserializacion`() {
        val json = """{"title":"P","feedUrl":"https://example.org/f.xml","estimatedFrequency":"hourly"}"""
        val result = TolochaJson.decodeFromString<PodcastSearchResult>(json)
        assertEquals("hourly", result.estimatedFrequency)
    }
}

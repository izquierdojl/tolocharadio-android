package com.izquierdojl.tolocharadio.data.remote.dto

import com.izquierdojl.tolocharadio.core.network.TolochaJson
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Contrato de enlaces compartidos (T025). */
class ShareDtosTest {
    @Test
    fun `respuesta de creacion de un episodio`() {
        val raw =
            """
            {"share":{"id":3,"kind":"episode","podcastId":7,"podcastTitle":"Programa",
             "episodeId":42,"episodeTitle":"Episodio","createdAt":1000,"expiresAt":2000},
             "token":"abc","path":"/compartido/abc"}
            """.trimIndent()

        val created = TolochaJson.decodeFromString<CreatedShareDto>(raw)

        assertEquals("/compartido/abc", created.path)
        assertEquals(SharedLinkDto(3, "episode", 7, "Programa", 42, "Episodio", 1000, 2000), created.share)
    }

    @Test
    fun `lista con un podcast sin episodio`() {
        val raw =
            """
            {"items":[{"id":4,"kind":"podcast","podcastId":7,"podcastTitle":"Programa",
             "episodeId":null,"episodeTitle":null,"createdAt":1000,"expiresAt":2000}]}
            """.trimIndent()

        val item = TolochaJson.decodeFromString<SharedLinksDto>(raw).items.single()

        assertNull(item.episodeId)
        assertNull(item.episodeTitle)
    }

    @Test
    fun `la peticion serializa solo el identificador indicado`() {
        assertEquals(
            """{"episodeId":42,"expiresInDays":7}""",
            TolochaJson.encodeToString(CreateShareBody(episodeId = 42, expiresInDays = 7)),
        )
        assertEquals(
            """{"podcastId":7,"expiresInDays":30}""",
            TolochaJson.encodeToString(CreateShareBody(podcastId = 7, expiresInDays = 30)),
        )
    }
}

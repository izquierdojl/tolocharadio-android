package com.izquierdojl.tolocharadio.data.remote.dto

import com.izquierdojl.tolocharadio.core.network.TolochaJson
import com.izquierdojl.tolocharadio.data.remote.api.CreateListBody
import com.izquierdojl.tolocharadio.data.remote.api.PodcastListWrapper
import com.izquierdojl.tolocharadio.data.remote.api.PodcastListsWrapper
import com.izquierdojl.tolocharadio.data.remote.api.ReorderListBody
import com.izquierdojl.tolocharadio.data.remote.api.UpdateListBody
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contrato de listas de episodios (spec 0065). Los ejemplos salen de
 * `contracts/api-listas.md`.
 */
class PodcastListDtosTest {
    @Test
    fun `resumen de listas del servidor`() {
        val json =
            """{"lists":[{"id":3,"name":"Para el coche","description":null,"revision":4,"episodeCount":2,""" +
                """"createdAt":1760000000000,"updatedAt":1760500000000}]}"""
        val list = TolochaJson.decodeFromString<PodcastListsWrapper>(json).lists.single()
        assertEquals(3L, list.id)
        assertEquals("Para el coche", list.name)
        assertNull(list.description)
        assertEquals(4, list.revision)
        assertEquals(2, list.episodeCount)
        assertEquals(1_760_000_000_000L, list.createdAt)
        assertEquals(1_760_500_000_000L, list.updatedAt)
        assertNull(list.containsEpisode)
        assertEquals("manual", list.kind)
        assertNull(list.rules)
    }

    @Test
    fun `resumen y detalle inteligentes traen kind y rules`() {
        val rulesJson =
            """{"version":1,"subscribedOnly":true,"podcastIds":[7],"categories":["humor"],""" +
                """"q":"tren","publishedWithinDays":7,"status":"unplayed","favoritesOnly":false,""" +
                """"sort":"recent","limit":200}"""
        val summaryJson =
            """{"lists":[{"id":9,"name":"Smart","revision":2,"episodeCount":1,"createdAt":1,""" +
                """"updatedAt":2,"kind":"smart","rules":$rulesJson}]}"""
        val summary = TolochaJson.decodeFromString<PodcastListsWrapper>(summaryJson).lists.single()
        assertEquals("smart", summary.kind)
        assertEquals(listOf(7L), summary.rules?.podcastIds)
        assertEquals(listOf("humor"), summary.rules?.categories)
        assertEquals("tren", summary.rules?.q)
        assertEquals(7, summary.rules?.publishedWithinDays)
        assertEquals("unplayed", summary.rules?.status)
        assertEquals("recent", summary.rules?.sort)
        assertEquals(200, summary.rules?.limit)

        val detailJson =
            """{"list":{"id":9,"name":"Smart","revision":2,"episodeCount":1,"createdAt":1,""" +
                """"updatedAt":2,"kind":"smart","rules":$rulesJson,""" +
                """"items":[{"id":11,"podcastId":7,"title":"E1"}]}}"""
        val detail = TolochaJson.decodeFromString<PodcastListWrapper>(detailJson).list
        assertEquals("smart", detail.kind)
        assertEquals(7, detail.rules?.publishedWithinDays)
        assertEquals(listOf(11L), detail.items.map { it.id })
        assertEquals(summary.kind, detail.toSummary().kind)
        assertEquals(summary.rules, detail.toSummary().rules)
    }

    @Test
    fun `preview decodifica total antes del limit`() {
        val items = (1..200).joinToString(",") { """{"id":$it,"podcastId":7,"title":"E$it"}""" }
        val json = """{"totalCount":250,"limit":200,"items":[$items]}"""
        val preview = TolochaJson.decodeFromString<PodcastListPreview>(json)
        assertEquals(250, preview.totalCount)
        assertEquals(200, preview.limit)
        assertEquals(200, preview.items.size)
    }

    @Test
    fun `el envio de reglas es el objeto completo normalizado`() {
        val encoded = TolochaJson.encodeToString(SmartListRules())
        assertTrue(encoded.contains(""""version":1"""))
        assertTrue(encoded.contains(""""subscribedOnly":true"""))
        assertTrue(encoded.contains(""""podcastIds":[]"""))
        assertTrue(encoded.contains(""""categories":[]"""))
        assertTrue(encoded.contains(""""status":"all""""))
        assertTrue(encoded.contains(""""favoritesOnly":false"""))
        assertTrue(encoded.contains(""""sort":"recent""""))
        assertTrue(encoded.contains(""""limit":200"""))

        val create =
            TolochaJson.encodeToString(
                CreateListBody(name = "Smart", description = null, kind = "smart", rules = SmartListRules()),
            )
        assertTrue(create.contains(""""kind":"smart""""))
        assertTrue(create.contains(""""rules":{"""))

        val rulesOnly = TolochaJson.encodeToString(UpdateListBody(rules = SmartListRules()))
        assertTrue(rulesOnly.contains(""""rules":{"""))
        assertTrue(!rulesOnly.contains("kind"))
        assertTrue(!rulesOnly.contains("name"))
    }

    @Test
    fun `containsEpisode llega cuando se consulta por episodio`() {
        val json =
            """{"lists":[{"id":1,"name":"A","revision":0,"episodeCount":0,"createdAt":1,"updatedAt":1,""" +
                """"containsEpisode":true},{"id":2,"name":"B","revision":0,"episodeCount":0,"createdAt":1,""" +
                """"updatedAt":1,"containsEpisode":false}]}"""
        val lists = TolochaJson.decodeFromString<PodcastListsWrapper>(json).lists
        assertEquals(listOf(true, false), lists.map { it.containsEpisode })
    }

    @Test
    fun `detalle con episodios en orden`() {
        val json =
            """{"list":{"id":3,"name":"Para el coche","description":"Viajes","revision":5,"episodeCount":2,""" +
                """"createdAt":1,"updatedAt":2,"items":[{"id":11,"podcastId":7,"title":"E1"},""" +
                """{"id":12,"podcastId":7,"title":"E2","isFavorite":true}]}}"""
        val list = TolochaJson.decodeFromString<PodcastListWrapper>(json).list
        assertEquals("Viajes", list.description)
        assertEquals(listOf(11L, 12L), list.items.map { it.id })
        assertTrue(list.items[1].isFavorite)
    }

    @Test
    fun `respuesta sin items se tolera`() {
        val json = """{"list":{"id":3,"name":"X","revision":0,"episodeCount":0,"createdAt":1,"updatedAt":1}}"""
        assertEquals(emptyList<PodcastEpisode>(), TolochaJson.decodeFromString<PodcastListWrapper>(json).list.items)
    }

    @Test
    fun `campos desconocidos se ignoran`() {
        val json =
            """{"lists":[{"id":1,"name":"A","revision":0,"episodeCount":0,"createdAt":1,"updatedAt":1,"nuevo":"x"}]}"""
        assertEquals(1, TolochaJson.decodeFromString<PodcastListsWrapper>(json).lists.size)
    }

    @Test
    fun `cuerpos de peticion`() {
        val create = TolochaJson.encodeToString(CreateListBody("Coche", null))
        assertTrue(create.contains(""""name":"Coche""""))
        assertTrue(!create.contains("description"))

        val update = TolochaJson.encodeToString(UpdateListBody("Coche", ""))
        assertTrue(update.contains(""""description":"""""))

        val order = TolochaJson.encodeToString(ReorderListBody(baseRevision = 4, episodeIds = listOf(2L, 1L)))
        assertEquals("""{"baseRevision":4,"episodeIds":[2,1]}""", order)
    }
}

package com.izquierdojl.tolocharadio.core.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Barra inferior con «Listas» en modo podcast (spec 0065, US1, FR-001). */
class BottomDestTest {
    @Test
    fun `la barra de podcast ofrece Listas y no Favoritos`() {
        assertEquals(
            listOf("Inicio", "Descubrir", "Suscripciones", "Cola", "Listas"),
            PODCAST_DESTS.map { it.label },
        )
        assertEquals(Routes.PODCAST_LISTS, PODCAST_DESTS.last().route)
    }

    @Test
    fun `la barra de radio conserva Favoritos`() {
        assertEquals(
            listOf("Explorar", "Favoritos", "Historial", "Mis emisoras"),
            BOTTOM_DESTS.map { it.label },
        )
    }

    @Test
    fun `las rutas de listas son de podcast`() {
        assertTrue(Routes.PODCAST_LISTS in PODCAST_ROUTES)
        assertTrue(Routes.PODCAST_LIST_DETAIL in PODCAST_ROUTES)
    }

    @Test
    fun `Listas queda seleccionada en sus cuatro rutas`() {
        val listas = Routes.PODCAST_LISTS
        listOf(
            Routes.PODCAST_LISTS,
            Routes.PODCAST_LIST_DETAIL,
            Routes.PODCAST_FAVORITES,
            Routes.DOWNLOADS,
        ).forEach { assertEquals(it, listas, selectedPodcastDest(it)) }
        assertEquals(Routes.PODCAST_QUEUE, selectedPodcastDest(Routes.PODCAST_QUEUE))
        assertFalse(selectedPodcastDest(Routes.PODCAST_HOME) == listas)
    }
}

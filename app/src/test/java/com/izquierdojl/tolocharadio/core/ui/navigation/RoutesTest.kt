package com.izquierdojl.tolocharadio.core.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class RoutesTest {
    @Test
    fun `detalle construye ruta con id`() {
        assertEquals("station/uuid-1", Routes.stationDetail("uuid-1"))
    }

    @Test
    fun `rutas de contenido`() {
        assertEquals("explore", Routes.EXPLORE)
        assertEquals("favorites", Routes.FAVORITES)
        assertEquals("history", Routes.HISTORY)
        assertEquals("custom-stations", Routes.CUSTOM_STATIONS)
        assertEquals("settings", Routes.SETTINGS)
        assertEquals("servers", Routes.SERVERS)
    }

    @Test
    fun `rutas de listas de podcast`() {
        assertEquals("podcasts/lists", Routes.PODCAST_LISTS)
        assertEquals("podcasts/lists/{listId}", Routes.PODCAST_LIST_DETAIL)
        assertEquals("podcasts/lists/7", Routes.podcastListDetail(7))
    }

    @Test
    fun `al volver a radio se expulsan las rutas de listas`() {
        listOf(Routes.PODCAST_LISTS, Routes.PODCAST_LIST_DETAIL).forEach { route ->
            val toRadio = Routes.routeAfterModeChange(route, podcastMode = false, podcastsEnabled = true)
            val disabled = Routes.routeAfterModeChange(route, podcastMode = true, podcastsEnabled = false)
            assertEquals(Routes.EXPLORE, toRadio)
            assertEquals(Routes.EXPLORE, disabled)
            assertEquals(null, Routes.routeAfterModeChange(route, podcastMode = true, podcastsEnabled = true))
        }
    }

    @Test
    fun `cambiar de modo en descargas no navega`() {
        assertEquals("downloads", Routes.DOWNLOADS)
        listOf(true, false).forEach { podcastMode ->
            assertEquals(
                null,
                Routes.routeAfterModeChange(Routes.DOWNLOADS, podcastMode, podcastsEnabled = podcastMode),
            )
        }
    }
}

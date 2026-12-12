package com.izquierdojl.tolocharadio.core.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.ui.graphics.vector.ImageVector

/** Destino de la barra inferior (spec 012, TolochaNavigationBar). */
internal data class BottomDest(val route: String, val label: String, val icon: ImageVector)

/** Explorar, Favoritos, Historial y Mis emisoras (contenido; spec 0047). */
internal val BOTTOM_DESTS =
    listOf(
        BottomDest(Routes.EXPLORE, "Explorar", Icons.Filled.Search),
        BottomDest(Routes.FAVORITES, "Favoritos", Icons.Filled.Favorite),
        BottomDest(Routes.HISTORY, "Historial", Icons.Filled.History),
        BottomDest(Routes.CUSTOM_STATIONS, "Mis emisoras", Icons.Filled.Radio),
    )

/** Barra de podcast (spec 0065): Inicio, Descubrir, Suscripciones, Cola, Listas. */
internal val PODCAST_DESTS =
    listOf(
        BottomDest(Routes.PODCAST_HOME, "Inicio", Icons.Filled.Home),
        BottomDest(Routes.PODCAST_DISCOVER, "Descubrir", Icons.Filled.Search),
        BottomDest(Routes.PODCAST_SUBSCRIPTIONS, "Suscripciones", Icons.Filled.Subscriptions),
        BottomDest(Routes.PODCAST_QUEUE, "Cola", Icons.Filled.QueueMusic),
        BottomDest(Routes.PODCAST_LISTS, "Listas", Icons.Filled.VideoLibrary),
    )

internal val PODCAST_ROUTES =
    setOf(
        Routes.PODCAST_HOME,
        Routes.PODCAST_DISCOVER,
        Routes.PODCAST_SUBSCRIPTIONS,
        Routes.PODCAST_QUEUE,
        Routes.PODCAST_FAVORITES,
        Routes.PODCAST_LISTS,
        Routes.PODCAST_LIST_DETAIL,
        Routes.PODCAST_SMART_LIST_NEW,
        Routes.PODCAST_SMART_LIST_EDIT,
        Routes.PODCAST_STATS,
        Routes.PODCAST_SHOW,
    )

internal val RADIO_CONTENT_ROUTES =
    setOf(
        Routes.EXPLORE,
        Routes.STATION_DETAIL,
        Routes.FAVORITES,
        Routes.HISTORY,
        Routes.CUSTOM_STATIONS,
    )

/**
 * Destino de la barra de podcast que se marca como seleccionado: «Listas»
 * agrupa también Favoritos, Descargas y el detalle de una lista (spec 0065).
 */
internal fun selectedPodcastDest(route: String?): String? =
    when (route) {
        Routes.PODCAST_LISTS,
        Routes.PODCAST_LIST_DETAIL,
        Routes.PODCAST_SMART_LIST_NEW,
        Routes.PODCAST_SMART_LIST_EDIT,
        Routes.PODCAST_FAVORITES,
        Routes.DOWNLOADS,
        -> Routes.PODCAST_LISTS
        else -> route
    }

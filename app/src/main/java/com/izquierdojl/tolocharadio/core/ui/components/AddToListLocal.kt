package com.izquierdojl.tolocharadio.core.ui.components

import androidx.compose.runtime.staticCompositionLocalOf
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode

/**
 * Abre la hoja «Añadir a lista» para un episodio (spec 0065, US3). La
 * provee `AddToListProvider` en la raíz de la app; sin proveedor (tests,
 * previsualizaciones) vale `null` y la acción no se ofrece.
 */
val LocalAddToList = staticCompositionLocalOf<((PodcastEpisode) -> Unit)?> { null }

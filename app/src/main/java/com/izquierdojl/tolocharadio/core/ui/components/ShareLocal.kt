package com.izquierdojl.tolocharadio.core.ui.components

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Abre el panel para compartir el contenido indicado (spec 0076). La provee
 * `ShareProvider` en la raíz de la app; sin proveedor (tests, previsualizaciones)
 * vale `null` y la acción no se ofrece.
 */
val LocalShare = staticCompositionLocalOf<((ShareTarget) -> Unit)?> { null }

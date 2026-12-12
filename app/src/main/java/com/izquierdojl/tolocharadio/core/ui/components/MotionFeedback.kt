package com.izquierdojl.tolocharadio.core.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback

// Movimiento y feedback compartidos (spec 0068, D5–D8).
//
// Tono sutil y profesional (clarificación Q4): sin rebotes marcados. Todo lo que anima
// aquí tiene equivalente estático cuando el sistema pide reducir animaciones (D6).

/**
 * `true` si el sistema tiene desactivada la duración de animaciones
 * (escala de animador a 0, el ajuste de accesibilidad «Reducir animaciones»).
 * Se lee una vez por composición; el ayudante es de solo UI y no pide permisos.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }
}

/**
 * Reduce el control al 92 % mientras está pulsado, sin cambiar su tamaño de layout
 * (escala gráfica), para que el contenido vecino no se desplace. Con reducción de
 * movimiento el control no se escala. El *ripple* habitual se conserva: esta pieza
 * actúa sobre la fuente de interacción que el propio botón ya expone.
 */
@Composable
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    reducedMotion: Boolean = false,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by
        animateFloatAsState(
            targetValue = if (pressed && !reducedMotion) 0.92f else 1f,
            animationSpec =
                spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
            label = "press-scale",
        )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Háptica breve de confirmación para las acciones de escucha (spec 0068, FR-024):
 * solo play/pausa y saltos. Reutiliza el mecanismo de UI ya usado al arrastrar en
 * listas; si el sistema desactiva la háptica, simplemente no vibra.
 */
@Composable
fun rememberSeekHaptic(): () -> Unit {
    val haptics = LocalHapticFeedback.current
    return remember(haptics) {
        { haptics.performHapticFeedback(HapticFeedbackType.Confirm) }
    }
}

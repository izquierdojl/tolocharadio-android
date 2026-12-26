package com.izquierdojl.tolocharadio.core.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.height
import com.izquierdojl.tolocharadio.core.ui.playback.StationPlaybackUiState
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** El badge no puede cambiar de tamaño: arrastraría a la fila que lo contiene (bug 0075). */
class StationPlaybackBadgeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun sonando_conservaLaAlturaDuranteLaAnimacion() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            TolochaTheme {
                StationPlaybackBadge(
                    state = StationPlaybackUiState.Playing,
                    modifier = Modifier.testTag("badge"),
                    compact = true,
                )
            }
        }
        val heights =
            List(FRAMES) {
                compose.mainClock.advanceTimeBy(FRAME_STEP_MS)
                compose.onNodeWithTag("badge").getUnclippedBoundsInRoot().height
            }
        assertSameHeight(heights)
    }

    @Test
    fun compacto_mideLoMismoEnTodosLosEstados() {
        val states = StationPlaybackUiState.entries - StationPlaybackUiState.Inactive
        compose.mainClock.autoAdvance = false
        compose.setContent {
            TolochaTheme {
                Column {
                    states.forEach {
                        StationPlaybackBadge(state = it, modifier = Modifier.testTag(it.name), compact = true)
                    }
                }
            }
        }
        val heights = states.map { compose.onNodeWithTag(it.name).getUnclippedBoundsInRoot().height }
        assertSameHeight(heights)
    }

    private fun assertSameHeight(heights: List<Dp>) {
        heights.forEach { assertEquals("Alturas medidas: $heights", heights.first().value, it.value, TOLERANCE_DP) }
    }

    private companion object {
        /** Solo absorbe el redondeo en coma flotante; un píxel son ~0,25 dp o más. */
        const val TOLERANCE_DP = 0.01f
        const val FRAMES = 20
        const val FRAME_STEP_MS = 48L
    }
}

package com.izquierdojl.tolocharadio.feature.podcasts.lists

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaTheme
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastList
import com.izquierdojl.tolocharadio.data.remote.dto.SmartListRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/**
 * Detalle inteligente (spec 0067, US2): estado vacío diferenciado y resumen de
 * reglas visible. La solo-lectura (sin quitar/reordenar) se verifica en el
 * ViewModel (PodcastListDetailViewModelTest); aquí se renderizan las piezas.
 */
class PodcastListDetailSmartTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun estadoVacioInteligenteUsaElTextoDiferenciado() {
        compose.setContent {
            TolochaTheme { ListDetailEmptyState(smart = true) }
        }

        compose
            .onNodeWithText("Sin episodios ahora — ninguna regla coincide ahora mismo")
            .assertIsDisplayed()
    }

    @Test
    fun estadoVacioManualConservaSuTexto() {
        compose.setContent {
            TolochaTheme { ListDetailEmptyState(smart = false) }
        }

        compose.onNodeWithText("La lista no tiene episodios").assertIsDisplayed()
    }

    @Test
    fun elResumenSoloApareceEnInteligentes() {
        val smart =
            PodcastList(
                id = 1,
                name = "Smart",
                kind = "smart",
                rules = SmartListRules(publishedWithinDays = 7, status = "unplayed"),
            )
        val manual = PodcastList(id = 2, name = "Manual")

        assertEquals("últimos 7 días · sin escuchar", smartSummaryLine(smart)?.lowercase())
        assertNull(smartSummaryLine(manual))
        assertNull(smartSummaryLine(null))
    }
}

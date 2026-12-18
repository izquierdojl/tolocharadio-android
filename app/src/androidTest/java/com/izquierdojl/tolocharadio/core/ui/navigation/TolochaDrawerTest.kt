package com.izquierdojl.tolocharadio.core.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaTheme
import com.izquierdojl.tolocharadio.feature.player.SleepTimerUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Cajón con Temporizador, Servidores, Gráficas y Configuración (US3/US5). */
class TolochaDrawerTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun muestraLasCuatroEntradasYNavega() {
        var servers = false
        var stats = false
        var settings = false
        compose.setContent {
            TolochaTheme {
                TolochaDrawerContent(
                    sleepTimerUiState = SleepTimerUiState.Inactive,
                    onStartTimer = { },
                    onCancelTimer = { },
                    onServers = { servers = true },
                    onStats = { stats = true },
                    onSettings = { settings = true },
                )
            }
        }

        compose.onNodeWithText("Temporizador").assertIsDisplayed()
        compose.onNodeWithText("Servidores").assertIsDisplayed()
        compose.onNodeWithText("Gráficas").assertIsDisplayed()
        compose.onNodeWithText("Configuración").assertIsDisplayed()

        val timerY = compose.onNodeWithText("Temporizador").fetchSemanticsNode().positionInRoot.y
        val serversY = compose.onNodeWithText("Servidores").fetchSemanticsNode().positionInRoot.y
        val statsY = compose.onNodeWithText("Gráficas").fetchSemanticsNode().positionInRoot.y
        val settingsY = compose.onNodeWithText("Configuración").fetchSemanticsNode().positionInRoot.y
        assertTrue(timerY < serversY && serversY < statsY && statsY < settingsY)

        compose.onNodeWithText("Servidores").performClick()
        assertTrue(servers)
        compose.onNodeWithText("Gráficas").performClick()
        assertTrue(stats)
        compose.onNodeWithText("Configuración").performClick()
        assertTrue(settings)
    }

    @Test
    fun elTemporizadorActivoMuestraMinutosYCancelacion() {
        var cancelled = false
        compose.setContent {
            TolochaTheme {
                var state by remember { mutableStateOf<SleepTimerUiState>(SleepTimerUiState.Active(15)) }
                TolochaDrawerContent(
                    sleepTimerUiState = state,
                    onStartTimer = { },
                    onCancelTimer = {
                        cancelled = true
                        state = SleepTimerUiState.Inactive
                    },
                    onServers = { },
                    onStats = { },
                    onSettings = { },
                )
            }
        }

        compose.onNodeWithText("Temporizador").performClick()
        compose.onNodeWithText("Quedan 15 minutos").assertIsDisplayed()
        compose.onNodeWithText("Cancelar temporizador").performClick()
        assertTrue(cancelled)
    }

    @Test
    fun elMenuYaNoOfreceDescargas() {
        compose.setContent {
            TolochaTheme {
                TolochaDrawerContent(
                    sleepTimerUiState = SleepTimerUiState.Inactive,
                    onStartTimer = { },
                    onCancelTimer = { },
                    onServers = { },
                    onStats = { },
                    onSettings = { },
                )
            }
        }

        // «Listas» es el único acceso a las descargas (spec 0065, FR-005).
        compose.onNodeWithText("Descargas").assertDoesNotExist()
        compose.onNodeWithText("Servidores").assertIsDisplayed()
        compose.onNodeWithText("Gráficas").assertIsDisplayed()
        compose.onNodeWithText("Configuración").assertIsDisplayed()
    }
}

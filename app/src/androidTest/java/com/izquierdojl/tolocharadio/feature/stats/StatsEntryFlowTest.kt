package com.izquierdojl.tolocharadio.feature.stats

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.izquierdojl.tolocharadio.core.ui.navigation.TolochaDrawerContent
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaTheme
import com.izquierdojl.tolocharadio.domain.stats.StatsPeriod
import com.izquierdojl.tolocharadio.feature.player.SleepTimerUiState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Flujo crítico de UI (FR-001/FR-007/FR-028): la entrada "Gráficas" del
 * menú lateral abre la vista y el estado de error ofrece reintento.
 * Componentes puros sin Hilt (patrón de `CommonUiTest`).
 */
class StatsEntryFlowTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun entradaGraficas_enMenuLateral_abreLaVista() {
        var opened = false
        compose.setContent {
            TolochaTheme {
                TolochaDrawerContent(
                    sleepTimerUiState = SleepTimerUiState.Inactive,
                    onStartTimer = {},
                    onCancelTimer = {},
                    onServers = {},
                    onStats = { opened = true },
                    onSettings = {},
                )
            }
        }

        compose.onNodeWithText("Gráficas").assertIsDisplayed().performClick()
        assertTrue(opened)
    }

    @Test
    fun estadoDeError_ofreceReintento() {
        var retried = false
        compose.setContent {
            TolochaTheme {
                StatsScreenContent(
                    state =
                        StatsUiState.Error(
                            "Servicio no disponible. Comprueba tu conexión e inténtalo de nuevo.",
                        ),
                    period = StatsPeriod.THIRTY,
                    onPeriodChange = {},
                    onRetry = { retried = true },
                )
            }
        }

        compose.onNodeWithText("Tus estadísticas de radio").assertIsDisplayed()
        compose.onNodeWithText("Reintentar").performClick()
        assertTrue(retried)
    }

    @Test
    fun estadoDeErrorDeCredenciales_ofreceEditarServidor() {
        var retried = false
        var edited = false
        compose.setContent {
            TolochaTheme {
                StatsScreenContent(
                    state =
                        StatsUiState.Error(
                            "No se pudo autenticar con el servidor. Revisa el email y la contraseña.",
                            isAuthError = true,
                        ),
                    period = StatsPeriod.THIRTY,
                    onPeriodChange = {},
                    onRetry = { retried = true },
                    onEditServer = { edited = true },
                )
            }
        }

        compose.onNodeWithText("Editar servidor").assertIsDisplayed().performClick()
        assertTrue(edited)
        assertFalse(retried)
    }
}
